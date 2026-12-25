package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.stentik.ctccore.sky.SkyRewards;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 3.5 The Last Throne: the end of the pack. In full VoidSteel a player sneaks and uses a Void Sigil in a sanctum: the Void
 * Herald wakes up and takes everybody into the void between the dragon's island and the outer End. Four stages: a duel, the
 * same on a floor that falls apart, a dark copy of every player, and the giant in the ring gate with his two hands. Nobody
 * dies here: who falls watches from a balcony and is back at the next stage; when all have fallen they can start again.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class LastFight {
    /** The lodestone in the middle of the floor; the site is 95 x 74 x 95 with its floor 26 up (tools/sky/throne.py). */
    public static final BlockPos CENTRE = new BlockPos(0, 176, -520);
    static final int HEART = 15, RIM = 27;
    static final String TEXT = "ctc_throne_text";
    static final int VIOLET = 0xFFB45CFF, PALE = 0xFFEDE6FF, GOLD = 0xFFFFD25A;

    enum Stage { INTRO, DUEL, BROKEN, MIRROR, RISE, GIANT, END }

    private LastFight() {
    }

    static final class Run {
        final ServerLevel level;
        final Set<UUID> party = new LinkedHashSet<>(), fallen = new LinkedHashSet<>();
        final Map<UUID, String> names = new HashMap<>();
        final List<HeraldEcho> echoes = new ArrayList<>();
        final boolean[] down = new boolean[8];
        Stage stage = Stage.INTRO;
        HeraldForm duel, titan, right, left;
        /** Game time: since when this stage runs, when the next attack comes, until when the giant's heart is open. */
        long since, next, open, begin, alone, music, swap;
        int last = -1, count, falls, echoMax = 1;
        ServerBossEvent bar;
        /** CI: stands in for the players, and lets the clock run ahead. */
        List<ServerPlayer> test;
        long skip;

        Run(ServerLevel level) {
            this.level = level;
        }

        long now() {
            return level.getGameTime() + skip;
        }
    }

    static Run run;

    static Vec3 mid() {
        return new Vec3(CENTRE.getX() + 0.5, CENTRE.getY() + 1, CENTRE.getZ() + 0.5);
    }

    private static Vec3 balcony(int i) {
        double a = Math.toRadians(45 + 90 * (i + 1 & 3));
        return mid().add(Math.cos(a) * 36, 6, Math.sin(a) * 36);
    }

    /** In front of the gate; the giant rises here. */
    static Vec3 gate() {
        return mid().add(0, -10, -35);
    }

    static Vec3 home(HeraldForm hand) {
        return mid().add(hand.form == HeraldForm.Form.RIGHT ? -16 : 16, 4, -21);   // he looks south: his right is in the west
    }

    /** Does this body still belong to a fight? */
    static boolean owns(Entity e) {
        Run r = run;
        return r != null && (e == r.duel || e == r.titan || e == r.right || e == r.left || e instanceof HeraldEcho h && r.echoes.contains(h)) || e.getTags().contains("ctc_throne_show");
    }

    /** Only who fights may hit, not somebody on a balcony. */
    static boolean mayHit(Entity e) {
        Run r = run;
        return r == null || r.test != null || r.party.contains(e.getUUID()) && !r.fallen.contains(e.getUUID());
    }

    // ================= the arena =================

    /** Builds the site when it is not there yet or when a piece of it is missing. */
    static boolean build(ServerLevel l) {
        boolean whole = l.getBlockState(CENTRE).is(Blocks.LODESTONE);
        for (int i = 0; whole && i < 8; i++) whole = !l.getBlockState(BlockPos.containing(lamp(i))).isAir();
        if (whole) return true;
        var t = l.getStructureManager().get(CtcCore.id("sky/sky_last_throne"));
        if (t.isEmpty()) return false;
        var size = t.get().getSize();
        BlockPos at = CENTRE.offset(-size.getX() / 2, -26, -size.getZ() / 2);
        for (int x = at.getX() >> 4; x <= at.getX() + size.getX() >> 4; x++) for (int z = at.getZ() >> 4; z <= at.getZ() + size.getZ() >> 4; z++) l.getChunk(x, z);
        t.get().placeInWorld(l, at, at, new StructurePlaceSettings(), l.random, 2);
        PIECES.clear();
        return l.getBlockState(CENTRE).is(Blocks.LODESTONE);
    }

    /** The lamp in the middle of an outer piece. */
    private static Vec3 lamp(int i) {
        double a = Math.toRadians(i * 45 + 22.5);
        return new Vec3(CENTRE.getX() + Math.round(Math.cos(a) * 24.4), CENTRE.getY(), CENTRE.getZ() + Math.round(Math.sin(a) * 24.4));
    }

    /** Which of the eight outer pieces a column belongs to, -1 for the heart of the floor and the void. */
    static int piece(double dx, double dz) {
        double d = Math.hypot(dx, dz);
        if (d <= HEART + 0.5 || d > RIM + 0.6) return -1;
        return (int) ((Math.toDegrees(Math.atan2(dz, dx)) + 360) % 360 / 45) & 7;
    }

    /** What the outer pieces are made of, taken from the world while they are all there. */
    private static final Map<Integer, Map<BlockPos, BlockState>> PIECES = new HashMap<>();

    private static Map<BlockPos, BlockState> blocks(ServerLevel l, int i) {
        if (PIECES.isEmpty()) for (BlockPos p : BlockPos.betweenClosed(CENTRE.offset(-RIM - 1, -8, -RIM - 1), CENTRE.offset(RIM + 1, 0, RIM + 1))) {
            int k = piece(p.getX() - CENTRE.getX(), p.getZ() - CENTRE.getZ());
            BlockState s = l.getBlockState(p);
            if (k >= 0 && !s.isAir()) PIECES.computeIfAbsent(k, x -> new HashMap<>()).put(p.immutable(), s);
        }
        return PIECES.getOrDefault(i, Map.of());
    }

    /** One outer piece breaks away. */
    static void drop(Run r, int i) {
        if (r.down[i]) return;
        r.down[i] = true;
        ServerLevel l = r.level;
        int n = 0;
        for (var e : blocks(l, i).entrySet()) {
            boolean show = e.getKey().getY() == CENTRE.getY() && r.test == null && ++n % 4 == 0;
            if (show) {
                FallingBlockEntity f = FallingBlockEntity.fall(l, e.getKey(), e.getValue());
                f.disableDrop();
                f.setDeltaMovement(l.random.nextGaussian() * 0.05, -0.1 - l.random.nextDouble() * 0.2, l.random.nextGaussian() * 0.05);
                f.addTag("ctc_throne_rock");
            } else l.setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        Vec3 at = lamp(i).add(0.5, 1, 0.5);
        puff(l, ParticleTypes.EXPLOSION, at, 8, 3, 0);
        puff(l, ParticleTypes.REVERSE_PORTAL, at, 60, 4, 0.1);
        sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.5f);
    }

    /** ... and comes back. */
    static void raise(Run r, int i) {
        if (!r.down[i]) return;
        r.down[i] = false;
        for (var e : blocks(r.level, i).entrySet()) r.level.setBlock(e.getKey(), e.getValue(), 2 | 16);
        Vec3 at = lamp(i).add(0.5, 1, 0.5);
        puff(r.level, ParticleTypes.END_ROD, at, 40, 3.5, 0.05);
        sound(r.level, at, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2f, 0.7f);
    }

    /** Is there floor under this point? */
    static boolean floor(Run r, Vec3 at) {
        double dx = at.x - mid().x, dz = at.z - mid().z;
        int k = piece(dx, dz);
        return k >= 0 ? !r.down[k] : Math.hypot(dx, dz) <= HEART + 0.5;
    }

    // ================= who comes and how =================

    /** Sneak + Void Sigil in a sanctum, in full VoidSteel. Returns what is wrong, or null when he wakes up. */
    static String awaken(ServerPlayer p, BlockPos at) {
        if (HeraldForm.TYPES.isEmpty()) return "ctccore.throne.need";
        if (!EndlessArena.worthy(p)) return "ctccore.throne.need";
        if (run != null) return "ctccore.throne.busy";
        ServerLevel l = p.serverLevel();
        Vec3 c = Vec3.atBottomCenterOf(at);
        Fx.at(l, Fx.Shape.VORTEX, c, 12, VIOLET, 70);
        Fx.at(l, Fx.Shape.PILLAR, c, 5, VIOLET, 80);
        sound(l, c, SoundEvents.WARDEN_EMERGE, 3f, 0.6f);
        List<ServerPlayer> near = l.getPlayers(x -> x.isAlive() && !x.isSpectator() && x.position().distanceTo(c) < 48);
        for (ServerPlayer x : near) {
            Momentum.burst(x, null, "HE OPENS HIS EYES", VIOLET & 0xFFFFFF, 6);
            x.sendSystemMessage(Component.translatable(EndlessArena.worthy(x) ? "ctccore.throne.wake" : "ctccore.throne.watch").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        build(l);
        Object group = new Object();
        Omen.later(l, group, 40, () -> {
            Fx.at(l, Fx.Shape.IMPLODE, c.add(0, 2, 0), 14, VIOLET, 24);
            sound(l, c, SoundEvents.WARDEN_ROAR, 3f, 0.6f);
        });
        Omen.later(l, group, 64, () -> {
            int n = 0;
            for (ServerPlayer x : near) if (x.isAlive() && x.level() == l) enter(x, n++, near.size());
            Omen.later(l, group, 50, () -> {
                if (run == null) begin(l);
            });
        });
        return null;
    }

    /** Onto the south side of the floor, or onto a balcony. */
    static void enter(ServerPlayer p, int i, int n) {
        ServerLevel l = p.serverLevel();
        boolean fights = EndlessArena.worthy(p) && run == null;
        double a = Math.toRadians(90 + (i - (n - 1) / 2.0) * 16);
        Vec3 at = fights ? mid().add(Math.cos(a) * 11.5, 0, Math.sin(a) * 11.5) : balcony(i);
        if (p.position().distanceTo(mid()) > 100) {
            CompoundTag t = new CompoundTag();
            t.putDouble("x", p.getX());
            t.putDouble("y", p.getY());
            t.putDouble("z", p.getZ());
            p.getPersistentData().put("ctcThroneFrom", t);
        }
        p.stopRiding();
        p.fallDistance = 0;
        p.teleportTo(l, at.x, at.y + 0.1, at.z, 180, 0);
        p.setDeltaMovement(Vec3.ZERO);
        sound(l, at, SoundEvents.END_PORTAL_SPAWN, 0.5f, 1.4f);
        if (i == 0) showBoard(l);
    }

    /** Back to where he came from. */
    static void leave(ServerPlayer p) {
        CompoundTag t = p.getPersistentData().getCompound("ctcThroneFrom");
        p.fallDistance = 0;
        if (t.isEmpty()) dev.stentik.ctccore.sky.SkyHarbour.send(p, false);
        else p.teleportTo(p.serverLevel(), t.getDouble("x"), t.getDouble("y") + 0.2, t.getDouble("z"), p.getYRot(), 0);
    }

    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel l) || l.dimension() != Level.END || !(event.getEntity() instanceof ServerPlayer p) || !event.getPos().equals(CENTRE)
                || !l.getBlockState(CENTRE).is(Blocks.LODESTONE)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (run != null) return;
        if (p.isShiftKeyDown()) leave(p);
        else if (!EndlessArena.worthy(p)) p.displayClientMessage(Component.translatable("ctccore.throne.need").withStyle(ChatFormatting.RED), true);
        else begin(l);
    }

    static Run begin(ServerLevel l) {
        if (HeraldForm.TYPES.isEmpty() || !build(l)) return null;
        Run r = new Run(l);
        for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator() && EndlessArena.worthy(p) && p.position().distanceTo(mid()) < RIM + 2) join(r, p);
        if (r.party.isEmpty()) return null;
        start(r);
        return r;
    }

    private static void join(Run r, ServerPlayer p) {
        r.party.add(p.getUUID());
        r.names.put(p.getUUID(), p.getGameProfile().getName());
    }

    static void start(Run r) {
        run = r;
        r.begin = r.since = r.now();
        blocks(r.level, 0);
        r.bar = new ServerBossEvent(name(0), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        r.duel = spawn(r, HeraldForm.Form.DUEL, mid().add(0, 22, -8), 0);
        r.duel.health(DUEL * scale(r));
        r.duel.go(mid().add(0, 0, -8), 80, false);
        Fx.at(r.level, Fx.Shape.PILLAR, mid().add(0, 0, -8), 4, VIOLET, 90);
        for (ServerPlayer p : active(r)) Momentum.burst(p, null, "THE LAST THRONE", VIOLET & 0xFFFFFF, 4);
        sound(r.level, mid(), SoundEvents.BELL_RESONATE, 3f, 0.5f);
        later(r, 80, () -> {
            r.duel.act("roar");
            sound(r.level, mid(), SoundEvents.WARDEN_ROAR, 3f, 0.7f);
            Fx.at(r.level, Fx.Shape.RING, mid().add(0, 0, -8), 24, VIOLET, 24);
            shout(r, "VOID HERALD, AWAKENED", VIOLET, 7);
        });
    }

    /** How much more health for how many players. */
    static double scale(Run r) {
        return 1 + 0.55 * (Math.max(1, r.party.size()) - 1);
    }

    private static Component name(int n) {
        MutableComponent c = Component.translatable("entity.ctccore.awakened_herald").withStyle(s -> s.withColor(PALE & 0xFFFFFF));
        return n <= 0 ? c : c.append(Component.literal("  " + new String[] { "I", "II", "III", "IV" }[n - 1]).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    static HeraldForm spawn(Run r, HeraldForm.Form f, Vec3 at, double yaw) {
        HeraldForm h = HeraldForm.TYPES.get(f).get().create(r.level);
        h.moveTo(at.x, at.y, at.z, (float) yaw, 0);
        h.face(yaw);
        switch (f) {
            case DUEL -> r.duel = h;
            case TITAN -> r.titan = h;
            case RIGHT -> r.right = h;
            case LEFT -> r.left = h;
        }
        r.level.addFreshEntity(h);
        return h;
    }

    // ================= small things =================

    /** Later in this stage; forgotten when the stage or the fight ends. */
    private static void later(Run r, int ticks, Runnable what) {
        Stage s = r.stage;
        Omen.later(r.level, r, ticks, () -> {
            if (run == r && r.stage == s) what.run();
        });
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float volume, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
    }

    private static void puff(ServerLevel l, ParticleOptions o, Vec3 at, int n, double spread, double speed) {
        l.sendParticles(o, at.x, at.y, at.z, n, spread, spread * 0.3, spread, speed);
    }

    private static void shout(Run r, String text, int color, int shake) {
        for (ServerPlayer p : everybody(r)) Momentum.burst(p, null, text, color & 0xFFFFFF, shake);
    }

    private static void tell(Run r, String key, ChatFormatting color, Object... with) {
        for (ServerPlayer p : everybody(r)) p.sendSystemMessage(Component.translatable(key, with).withStyle(color));
    }

    private static double yaw(Vec3 from, Vec3 to) {
        return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static Vec3 dir(double yaw) {
        return Vec3.directionFromRotation(0, (float) yaw);
    }

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, mid().y, v.z);
    }

    /** Not farther than that from the middle. */
    private static Vec3 within(Vec3 v, double r) {
        Vec3 d = flat(v).subtract(mid());
        return d.length() <= r ? flat(v) : mid().add(d.normalize().scale(r));
    }

    static void hit(LivingEntity by, ServerPlayer p, double k, Vec3 from, double side, double up) {
        p.hurt(by.damageSources().mobAttack(by), (float) (by.getAttributeValue(Attributes.ATTACK_DAMAGE) * k));
        Vec3 d = p.position().subtract(from).multiply(1, 0, 1);
        d = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(side);
        p.push(d.x, up, d.z);
        p.hurtMarked = true;
    }

    private static void circle(Run r, HeraldForm by, Vec3 at, double radius, int warn, double k, ParticleOptions burst) {
        Vec3 f = flat(at);
        Omen.cast(r.level, r, by, Omen.Shape.CIRCLE, f, radius, 0, 0, Omen.DANGER, warn, null, p -> hit(by, p, k, f, 0.3, 0.3), () -> {
            puff(r.level, burst, f.add(0, 0.4, 0), (int) (10 + radius * 6), radius * 0.4, 0.06);
            Fx.at(r.level, Fx.Shape.RING, f, (float) radius, VIOLET, 10);
            sound(r.level, f, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.2f);
        });
    }

    private static void line(Run r, LivingEntity by, Vec3 from, double yaw, double length, double width, int warn, double k) {
        Vec3 f = flat(from), e = f.add(dir(yaw).scale(length));
        Omen.cast(r.level, r, by, Omen.Shape.LINE, f, length, width, yaw, Omen.DANGER, warn, null, p -> hit(by, p, k, p.position(), 0, 0.35),
                () -> Fx.shot(r.level, Fx.Shape.BEAM, f.add(0, 0.6, 0), e.add(0, 0.6, 0), (float) Math.max(0.5, width * 0.35), VIOLET, 9));
    }

    // ================= the players =================

    static List<ServerPlayer> active(Run r) {
        if (r.test != null) return r.test;
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : r.party) if (!r.fallen.contains(id) && r.level.getPlayerByUUID(id) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && p.position().distanceTo(mid()) < 90) out.add(p);
        return out;
    }

    static List<ServerPlayer> everybody(Run r) {
        if (r.test != null) return r.test;
        return r.level.getPlayers(p -> p.position().distanceTo(mid()) < 100);
    }

    private static ServerPlayer nearest(Run r, Vec3 at) {
        return active(r).stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(at))).orElse(null);
    }

    private static ServerPlayer anyone(Run r) {
        List<ServerPlayer> ps = active(r);
        return ps.isEmpty() ? null : ps.get(r.level.random.nextInt(ps.size()));
    }

    private static void fall(Run r, ServerPlayer p) {
        r.fallen.add(p.getUUID());
        r.falls++;
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.removeAllEffects();
        p.fallDistance = 0;
        puff(r.level, ParticleTypes.REVERSE_PORTAL, p.position().add(0, 1, 0), 60, 0.5, 0.1);
        Vec3 at = balcony(r.fallen.size() - 1);
        p.stopRiding();
        p.teleportTo(r.level, at.x, at.y + 0.1, at.z, (float) yaw(at, mid()), 20);
        p.setDeltaMovement(Vec3.ZERO);
        tell(r, "ctccore.throne.fell", ChatFormatting.RED, p.getDisplayName());
        sound(r.level, mid(), SoundEvents.BELL_RESONATE, 2f, 0.5f);
    }

    /** At the start of every stage the fallen come back, and everybody gets some health. */
    private static void rally(Run r) {
        if (r.test != null) return;
        for (UUID id : List.copyOf(r.fallen)) if (r.level.getPlayerByUUID(id) instanceof ServerPlayer p && p.position().distanceTo(mid()) < 100) {
            r.fallen.remove(id);
            p.setHealth(p.getMaxHealth());
            p.fallDistance = 0;
            p.teleportTo(r.level, mid().x + r.level.random.nextGaussian() * 3, mid().y + 0.1, mid().z + 10, 180, 0);
            p.sendSystemMessage(Component.translatable("ctccore.endless.back").withStyle(ChatFormatting.GREEN));
        }
        for (ServerPlayer p : active(r)) p.heal(p.getMaxHealth() * 0.5f);
    }

    // ================= the stages =================

    private static void stage(Run r, Stage s) {
        Omen.cancel(r);
        r.stage = s;
        r.since = r.now();
        r.last = -1;
        r.count = 0;
        r.next = r.now() + 60;
        r.falls = 0;
    }

    static void step(Run r) {
        long now = r.now();
        if (r.test == null) {
            List<ServerPlayer> ps = active(r);
            if (ps.isEmpty() && r.stage != Stage.END) {
                if (r.alone == 0) r.alone = now;
                if (now - r.alone > 30) lost(r);
                return;
            }
            r.alone = 0;
            for (ServerPlayer p : r.level.players()) if (p.position().distanceTo(mid()) < 100) r.bar.addPlayer(p); else r.bar.removePlayer(p);
            guard(r, ps, now);
            music(r, now);
        }
        switch (r.stage) {
            case INTRO -> {
                r.bar.setProgress(Math.min(1, (now - r.since) / 130f));
                if (now - r.since >= 140) duel(r);
            }
            case DUEL -> {
                r.bar.setProgress(Math.max(0, (r.duel.getHealth() - 500) / 500));
                if (r.duel.beaten()) broken(r);
                else fight(r, now);
            }
            case BROKEN -> {
                r.bar.setProgress(Math.max(0, r.duel.getHealth() / 500));
                if (r.duel.beaten()) mirror(r);
                else {
                    pieces(r, now);
                    fight(r, now);
                }
            }
            case MIRROR -> echoes(r, now);
            case RISE -> {
                r.bar.setProgress(Math.min(1, (now - r.since) / 260f));
                if (now - r.since >= 270) giant(r);
            }
            case GIANT -> {
                r.bar.setProgress(Math.max(0, r.titan.getHealth() / 1000));
                if (r.titan.beaten()) finale(r);
                else titan(r, now);
            }
            case END -> {
                r.bar.setProgress(Math.max(0, 1 - (now - r.since) / 150f));
                if (now - r.since >= 200) won(r);
            }
        }
    }

    /** Off the edge, too high up, away from the balcony. */
    private static void guard(Run r, List<ServerPlayer> ps, long now) {
        for (ServerPlayer p : ps) {
            double up = p.getY() - mid().y;
            if (up < -9 || Math.hypot(p.getX() - mid().x, p.getZ() - mid().z) > 60) {
                p.fallDistance = 0;
                p.stopRiding();
                p.teleportTo(r.level, mid().x, mid().y + 0.1, mid().z + 5, p.getYRot(), p.getXRot());
                p.setDeltaMovement(Vec3.ZERO);
                p.hurtMarked = true;
                if (r.stage != Stage.END && r.stage != Stage.RISE) p.hurt(r.level.damageSources().magic(), p.getMaxHealth() * 0.3f);
                sound(r.level, mid(), SoundEvents.ENDERMAN_TELEPORT, 1f, 0.6f);
            } else if (up > 7 && now % 2 == 0) {   // nobody flies over his attacks
                if (p.isFallFlying()) p.stopFallFlying();
                p.setDeltaMovement(p.getDeltaMovement().x * 0.6, -0.7, p.getDeltaMovement().z * 0.6);
                p.fallDistance = 0;
                p.hurtMarked = true;
            }
            if (up > -9) p.fallDistance = Math.min(p.fallDistance, 3);
        }
        if (now % 20 == 0) for (UUID id : r.fallen) if (r.level.getPlayerByUUID(id) instanceof ServerPlayer p && p.position().distanceTo(mid()) < 140
                && (Math.hypot(p.getX() - mid().x, p.getZ() - mid().z) < 30 || p.getY() < mid().y)) {
            Vec3 at = balcony(0);
            p.fallDistance = 0;
            p.teleportTo(r.level, at.x, at.y + 0.1, at.z, p.getYRot(), p.getXRot());
        }
    }

    private static void music(Run r, long now) {
        if (now < r.music || r.stage == Stage.END) return;
        r.music = now + 20 * 340;
        for (ServerPlayer p : everybody(r)) {
            p.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
            p.connection.send(new ClientboundSoundPacket(SoundEvents.MUSIC_DRAGON, SoundSource.RECORDS, mid().x, mid().y, mid().z, 12f, 1f, 0));
        }
    }

    private static void quiet(Run r) {
        if (r.test == null) for (ServerPlayer p : everybody(r)) p.connection.send(new ClientboundStopSoundPacket(SoundEvents.MUSIC_DRAGON.value().getLocation(), SoundSource.RECORDS));
    }

    // ---------- I and II: the duel ----------

    static void duel(Run r) {
        stage(r, Stage.DUEL);
        r.next = r.now() + 20;
        r.bar.setName(name(1));
        r.duel.open = true;
        r.duel.least = 500;
    }

    static void broken(Run r) {
        stage(r, Stage.BROKEN);
        rally(r);
        r.next = r.now() + 150;
        r.swap = r.now() + 60;
        r.bar.setName(name(2));
        r.duel.open = false;
        r.duel.least = 1;
        r.duel.hold("idle");
        r.duel.act("roar");
        r.duel.go(mid(), 20, false);
        sound(r.level, mid(), SoundEvents.ENDER_DRAGON_GROWL, 3f, 0.6f);
        shout(r, "THE FLOOR BREAKS", VIOLET, 8);
        later(r, 60, () -> r.duel.open = true);
    }

    /** Every twelve seconds the four pieces that hang there fall and the other four come back. */
    private static void pieces(Run r, long now) {
        if (now < r.swap) return;
        r.swap = now + 240;
        int odd = r.down[0] ? 1 : 0;
        for (int i = odd; i < 8; i += 2) warn(r, i, 50);
        later(r, 50, () -> {
            for (int i = 0; i < 8; i++) if (i % 2 == odd) drop(r, i);
            else raise(r, i);
        });
    }

    private static void warn(Run r, int i, int ticks) {
        for (int k = -1; k <= 1; k++) {
            double a = Math.toRadians(i * 45 + 22.5 + k * 13);
            Omen.cast(r.level, r, null, Omen.Shape.CIRCLE, mid().add(Math.cos(a) * 21.5, 0, Math.sin(a) * 21.5), k == 0 ? 5 : 3, 0, 0, 0xFFFFD25A, ticks, null, p -> { }, null);
        }
        sound(r.level, lamp(i), SoundEvents.DEEPSLATE_BREAK, 2f, 0.5f);
    }

    private static void fight(Run r, long now) {
        HeraldForm h = r.duel;
        ServerPlayer t = nearest(r, h.position());
        if (t == null) return;
        if (now < r.next) {
            // between two attacks he glides after the nearest one
            if (!h.moving() && Omen.planned(r) == 0) {
                Vec3 d = flat(t.position()).subtract(flat(h.position()));
                h.face(yaw(h.position(), t.position()));
                boolean far = d.length() > 4.6;
                if (far) {
                    Vec3 to = within(h.position().add(d.normalize().scale(0.24)), 24);
                    h.setPos(to.x, to.y, to.z);
                } else if (now % 24 == 0) {   // too close for too long: a quick cut
                    h.act("slash1");
                    cone(r, h.position(), yaw(h.position(), t.position()), 7, 60, 22, 0.6);
                }
                h.hold(far ? "glide" : "idle");
            }
            return;
        }
        boolean two = r.stage == Stage.BROKEN;
        int n = two ? 7 : 4, pick;
        do pick = r.level.random.nextInt(n); while (pick == r.last);
        attack(r, pick);
    }

    /** 0 cuts, 1 rifts, 2 the fall, 3 the whirl; from the second stage also 4 collapse, 5 falling stars, 6 the grid. */
    static void attack(Run r, int pick) {
        r.last = pick;
        r.count++;
        boolean two = r.stage == Stage.BROKEN;
        r.duel.hold("idle");
        int busy = switch (pick) {
            case 0 -> cuts(r, two ? 4 : 3);
            case 1 -> rifts(r, two ? 3 : 2);
            case 2 -> plunge(r, two ? 2 : 1);
            case 3 -> whirl(r);
            case 4 -> collapse(r);
            case 5 -> stars(r, r.duel, 3, "cast");
            default -> grid(r);
        };
        r.next = r.now() + busy + (two ? 30 : 42);
    }

    private static void cone(Run r, Vec3 at, double yaw, double radius, double half, int warn, double k) {
        HeraldForm h = r.duel;
        Vec3 f = flat(at);
        Omen.cast(r.level, r, h, Omen.Shape.CONE, f, radius, half, yaw, Omen.DANGER, warn, null, p -> hit(h, p, k, f, 0.4, 0.25), () -> {
            Fx.shot(r.level, Fx.Shape.ARC, f.add(0, 1.2, 0), f.add(dir(yaw)).add(0, 1.2, 0), (float) radius, VIOLET, 8);
            puff(r.level, ParticleTypes.SWEEP_ATTACK, f.add(dir(yaw).scale(radius * 0.5)).add(0, 1.2, 0), 6, 1.5, 0);
            sound(r.level, f, SoundEvents.PLAYER_ATTACK_SWEEP, 2f, 0.5f);
        });
    }

    private static int cuts(Run r, int n) {
        HeraldForm h = r.duel;
        for (int i = 0; i < n; i++) {
            int k = i;
            later(r, 1 + i * 27, () -> {
                ServerPlayer t = nearest(r, h.position());
                if (t == null) return;
                double y = yaw(h.position(), t.position());
                double d = flat(h.position()).distanceTo(flat(t.position()));
                Vec3 at = d < 4.4 ? flat(h.position()) : within(t.position().subtract(dir(y).scale(4.2)), 24);
                h.face(y);
                h.go(at, 8, false);
                h.act(k % 2 == 0 ? "slash1" : "slash2");
                cone(r, at, y, k == n - 1 ? 11 : 9.5, k == n - 1 ? 85 : 62, 22, 1);
                sound(r.level, at, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.5f);
            });
        }
        return n * 27 + 6;
    }

    private static int rifts(Run r, int n) {
        HeraldForm h = r.duel;
        h.act("cast");
        Vec3 at = flat(h.position());
        double base = r.level.random.nextDouble() * 72;
        for (int i = 0; i < n; i++) {
            int k = i;
            later(r, 1 + i * 18, () -> {
                for (int j = 0; j < 5; j++) line(r, h, at, base + j * 72 + k * 36, 44, 2.6, 26, 1);
                sound(r.level, at, SoundEvents.RESPAWN_ANCHOR_CHARGE, 2f, 0.6f + 0.15f * k);
            });
        }
        return 26 + n * 18;
    }

    private static int plunge(Run r, int n) {
        HeraldForm h = r.duel;
        for (int i = 0; i < n; i++) {
            later(r, 1 + i * 64, () -> {
                ServerPlayer t = anyone(r);
                if (t == null) return;
                h.act("vanish");
                sound(r.level, h.position(), SoundEvents.ENDERMAN_TELEPORT, 2f, 0.5f);
                Omen.cast(r.level, r, h, Omen.Shape.CIRCLE, flat(t.position()), 5.5, 0, 0, 0xFFFFD25A, 24, t, p -> { }, null);
                later(r, 10, () -> h.put(mid().add(0, 30, 0)));
                later(r, 24, () -> {
                    Vec3 at = within(t.position(), 25);
                    h.put(at.add(0, 13, 0));
                    h.act("fall");
                    h.go(at, 17, true);
                    Omen.cast(r.level, r, h, Omen.Shape.CIRCLE, at, 5.5, 0, 0, Omen.DANGER, 17, null, p -> hit(h, p, 1.4, at, 0.5, 0.5), () -> {
                        puff(r.level, ParticleTypes.EXPLOSION, at, 8, 2, 0);
                        Fx.at(r.level, Fx.Shape.SPHERE, at, 5, VIOLET, 10);
                        sound(r.level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2f, 0.6f);
                        Omen.cast(r.level, r, h, Omen.Shape.WAVE, at, 30, 36, 0, Omen.DANGER, 4, null, p -> hit(h, p, 0.7, at, 0.2, 0.3), null);
                    });
                });
            });
        }
        return n * 64 + 10;
    }

    private static int whirl(Run r) {
        HeraldForm h = r.duel;
        ServerPlayer t = anyone(r);
        if (t == null) return 1;
        Vec3 at = within(t.position().subtract(t.getLookAngle().multiply(1, 0, 1).scale(2.5)), 14);
        h.put(at);
        h.act("spin");
        sound(r.level, at, SoundEvents.ENDERMAN_TELEPORT, 2f, 0.6f);
        circle(r, h, at, 6, 24, 1.1, ParticleTypes.SWEEP_ATTACK);
        later(r, 18, () -> Omen.cast(r.level, r, h, Omen.Shape.DONUT, at, 6, 13, 0, Omen.DANGER, 26, null, p -> hit(h, p, 1.1, at, 0.3, 0.3), () -> {
            Fx.at(r.level, Fx.Shape.RING, at, 13, VIOLET, 12);
            sound(r.level, at, SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 1.2f);
        }));
        return 52;
    }

    /** He pulls everybody in, then the middle bursts. */
    private static int collapse(Run r) {
        HeraldForm h = r.duel;
        h.go(mid(), 14, false);
        h.act("roar");
        Fx.at(r.level, Fx.Shape.VORTEX, mid(), 14, VIOLET, 60);
        sound(r.level, mid(), SoundEvents.WARDEN_SONIC_CHARGE, 3f, 0.6f);
        circle(r, h, mid(), 10, 62, 1.6, ParticleTypes.DRAGON_BREATH);
        for (int i = 10; i < 40; i += 2) later(r, i, () -> {
            for (ServerPlayer p : active(r)) {
                Vec3 d = mid().subtract(p.position()).multiply(1, 0, 1);
                if (d.length() < 2) continue;
                d = d.normalize().scale(0.13);
                p.push(d.x, 0, d.z);
                p.hurtMarked = true;
            }
        });
        return 70;
    }

    /** Stars fall on everybody and on the places between. */
    private static int stars(Run r, HeraldForm by, int waves, String anim) {
        if (anim != null) by.act(anim);
        for (int w = 0; w < waves; w++) later(r, 1 + w * 18, () -> {
            List<Vec3> at = new ArrayList<>();
            for (ServerPlayer p : active(r)) at.add(p.position());
            for (int i = 0; i < 7; i++) {
                double a = r.level.random.nextDouble() * Math.PI * 2, d = Math.sqrt(r.level.random.nextDouble()) * (r.stage == Stage.GIANT ? HEART : 25);
                at.add(mid().add(Math.cos(a) * d, 0, Math.sin(a) * d));
            }
            for (Vec3 v : at) {
                if (!floor(r, v)) continue;
                Vec3 f = flat(v);
                circle(r, by, f, 2.8, 30, 0.9, ParticleTypes.END_ROD);
                later(r, 24, () -> Fx.shot(r.level, Fx.Shape.BOLT, f.add(4, 26, -5), f, 0.9f, PALE, 7));
            }
        });
        return waves * 18 + 34;
    }

    /** Beams from wall to wall, then the same the other way. */
    private static int grid(Run r) {
        HeraldForm h = r.duel;
        h.go(mid(), 12, false);
        h.act("cast");
        boolean flip = r.level.random.nextBoolean();
        for (int k = 0; k < 2; k++) {
            boolean x = k == 0 == flip;
            later(r, 6 + k * 26, () -> {
                for (int i = -3; i <= 3; i++) line(r, h, x ? mid().add(-27, 0, i * 8) : mid().add(i * 8, 0, -27), x ? -90 : 0, 54, 4, 30, 1);
                sound(r.level, mid(), SoundEvents.BEACON_POWER_SELECT, 3f, 0.6f);
            });
        }
        return 72;
    }

    // ---------- III: the copies ----------

    static void mirror(Run r) {
        stage(r, Stage.MIRROR);
        rally(r);
        r.bar.setName(name(3));
        r.bar.setColor(BossEvent.BossBarColor.WHITE);
        for (int i = 0; i < 8; i++) raise(r, i);
        HeraldForm h = r.duel;
        h.open = false;
        h.put(mid());
        h.hold("kneel");
        h.act("stagger");
        shout(r, "FACE YOURSELF", PALE, 5);
        tell(r, "ctccore.throne.mirror", ChatFormatting.LIGHT_PURPLE);
        sound(r.level, mid(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 3f, 0.6f);
        later(r, 50, () -> copies(r));
        r.next = r.now() + 200;
    }

    static void copies(Run r) {
        List<ServerPlayer> ps = active(r);
        for (int i = 0; i < ps.size(); i++) {
            ServerPlayer p = ps.get(i);
            HeraldEcho e = HERALD_ECHO.get().create(r.level);
            if (e == null) continue;
            double a = i * Math.PI * 2 / ps.size() - Math.PI / 2;
            Vec3 at = mid().add(Math.cos(a) * 9, 0, Math.sin(a) * 9);
            e.moveTo(at.x, at.y, at.z, (float) yaw(at, p.position()), 0);
            e.copy(p);
            var hp = e.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(ECHO);
            e.setHealth(e.getMaxHealth());
            e.setTarget(p);
            r.echoes.add(e);
            r.level.addFreshEntity(e);
            Fx.at(r.level, Fx.Shape.PILLAR, at, 1.5f, VIOLET, 24);
            puff(r.level, ParticleTypes.REVERSE_PORTAL, at.add(0, 1, 0), 50, 0.5, 0.1);
        }
        r.echoMax = Math.max(1, r.echoes.size());
        sound(r.level, mid(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 3f, 0.6f);
    }

    static final double ECHO = 300;

    private static void echoes(Run r, long now) {
        if (now - r.since < 55 || r.test != null && r.echoes.isEmpty() && r.count == 0) return;
        for (HeraldEcho e : List.copyOf(r.echoes)) if (!e.isAlive()) {
            r.echoes.remove(e);
            Omen.cancel(e);
            Vec3 at = e.position().add(0, 1, 0);
            Fx.shot(r.level, Fx.Shape.BOLT, at, mid().add(0, 3, 0), 1, PALE, 14);
            puff(r.level, ParticleTypes.SOUL_FIRE_FLAME, at, 40, 0.5, 0.08);
            if (r.level.getPlayerByUUID(e.owner() == null ? new UUID(0, 0) : e.owner()) instanceof ServerPlayer p && !r.fallen.contains(p.getUUID())) p.heal(p.getMaxHealth() * 0.4f);
        }
        double left = 0;
        for (HeraldEcho e : r.echoes) left += e.getHealth() / e.getMaxHealth();
        r.bar.setProgress((float) Math.max(0, Math.min(1, left / r.echoMax)));
        if (r.echoes.isEmpty()) {
            rise(r);
            return;
        }
        if (now % 30 == 0) Fx.at(r.level, Fx.Shape.SHIELD, mid().add(0, 3.6, 0), 6, VIOLET, 32);
        for (HeraldEcho e : r.echoes) {
            if (e.getTarget() == null || !e.getTarget().isAlive() || r.fallen.contains(e.getTarget().getUUID()) || now % 100 == 0) {
                ServerPlayer own = e.owner() != null && !r.fallen.contains(e.owner()) && r.level.getPlayerByUUID(e.owner()) instanceof ServerPlayer p ? p : nearest(r, e.position());
                e.setTarget(own);
            }
            if (!floor(r, e.position()) || e.getY() < mid().y - 2) e.teleportTo(mid().x, mid().y, mid().z + 6);
            if (now - r.since > 1800 && now % 20 == 0) e.setHealth(e.getHealth() - e.getMaxHealth() * 0.02f);   // it does not go on for ever
            trick(r, e, now);
        }
        if (now >= r.next) {   // he helps them now and then
            r.next = now + 170;
            double base = r.level.random.nextDouble() * 60;
            for (int j = 0; j < 6; j++) line(r, r.duel, mid(), base + j * 60, 28, 2.4, 36, 0.8);
            sound(r.level, mid(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 2f, 0.6f);
        }
    }

    /** What a copy does besides hitting: a dash along a line, a whirl. */
    private static void trick(Run r, HeraldEcho e, long now) {
        if (!(e.getTarget() instanceof ServerPlayer t) || (now + e.getId() * 17L) % 70 != 0) return;
        Vec3 at = flat(e.position());
        if (e.step++ % 2 == 0) {
            double y = yaw(at, t.position());
            Vec3 to = within(at.add(dir(y).scale(11)), 26);
            e.getNavigation().stop();
            Omen.cast(r.level, e, e, Omen.Shape.LINE, at, at.distanceTo(to), 2.4, y, Omen.DANGER, 20, null, p -> hit(e, p, 1.2, at, 0.3, 0.3), () -> {
                e.teleportTo(to.x, to.y, to.z);
                e.swing(InteractionHand.MAIN_HAND);
                Fx.shot(r.level, Fx.Shape.BEAM, at.add(0, 1, 0), to.add(0, 1, 0), 0.5f, VIOLET, 8);
                sound(r.level, to, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.6f);
            });
        } else Omen.cast(r.level, e, e, Omen.Shape.CIRCLE, at, 3.8, 0, 0, Omen.DANGER, 18, e, p -> hit(e, p, 1, e.position(), 0.5, 0.3), () -> {
            e.swing(InteractionHand.MAIN_HAND);
            Fx.at(r.level, Fx.Shape.RING, e.position(), 3.8f, VIOLET, 8);
            sound(r.level, e.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.8f);
        });
    }

    // ---------- IV: the giant ----------

    /** The shield bursts, the ring of the floor goes down for good, and he rises in the gate. */
    static void rise(Run r) {
        stage(r, Stage.RISE);
        rally(r);
        HeraldForm h = r.duel;
        h.hold("idle");
        h.act("roar");
        h.go(mid().add(0, 5, 0), 40, false);
        r.bar.setName(name(0));
        r.bar.setColor(BossEvent.BossBarColor.PURPLE);
        sound(r.level, mid(), SoundEvents.WARDEN_ROAR, 3f, 0.5f);
        shout(r, "ENOUGH", VIOLET, 8);
        later(r, 46, () -> {
            Fx.at(r.level, Fx.Shape.IMPLODE, mid().add(0, 5, 0), 16, VIOLET, 22);
            h.act("vanish");
        });
        later(r, 58, () -> {
            h.put(mid().add(0, 60, -34));
            Fx.shot(r.level, Fx.Shape.BOLT, mid().add(0, 6, 0), gate().add(0, 24, 0), 3, VIOLET, 20);
        });
        for (int i = 0; i < 8; i++) {
            int k = i;
            later(r, 40 + i * 9, () -> warn(r, k, 34));
            later(r, 74 + i * 9, () -> drop(r, k));
        }
        later(r, 110, () -> {
            h.discard();
            titans(r, gate().add(0, -40, 0));
            r.titan.go(gate(), 110, false);
            for (HeraldForm x : List.of(r.right, r.left)) x.go(home(x), 130, false);
            sound(r.level, gate(), SoundEvents.WARDEN_EMERGE, 4f, 0.5f);
        });
        for (int i = 120; i < 220; i += 12) later(r, i, () -> {
            puff(r.level, ParticleTypes.REVERSE_PORTAL, gate().add(0, 8, 2), 80, 8, 0.2);
            sound(r.level, mid(), SoundEvents.WARDEN_HEARTBEAT, 3f, 0.5f);
        });
        later(r, 222, () -> {
            r.titan.act("roar");
            sound(r.level, mid(), SoundEvents.ENDER_DRAGON_GROWL, 4f, 0.4f);
            Fx.at(r.level, Fx.Shape.RING, mid(), 40, VIOLET, 30);
            shout(r, "THE VOID HAS A FACE", VIOLET, 10);
        });
    }

    static void titans(Run r, Vec3 at) {
        spawn(r, HeraldForm.Form.TITAN, at, 0).health(TITAN * scale(r));
        for (HeraldForm.Form f : List.of(HeraldForm.Form.RIGHT, HeraldForm.Form.LEFT)) {
            HeraldForm x = spawn(r, f, at.add(f == HeraldForm.Form.RIGHT ? -14 : 14, 0, 14), 0);
            x.body = r.titan;
        }
    }

    /** Real health for one player: the first two stages together, the giant. */
    static final double DUEL = 2700, TITAN = 2000;

    static void giant(Run r) {
        stage(r, Stage.GIANT);
        if (r.titan == null) titans(r, gate());
        r.next = r.now() + 30;
        r.bar.setName(name(4));
        r.bar.setColor(BossEvent.BossBarColor.RED);
        for (HeraldForm x : List.of(r.right, r.left)) {
            x.open = true;
            x.factor = 0.8f;
        }
        r.titan.factor = 1.4f;
        tell(r, "ctccore.throne.hands", ChatFormatting.LIGHT_PURPLE);
    }

    private static void titan(Run r, long now) {
        boolean rage = r.titan.getHealth() < 450;
        if (r.open > 0) {
            if (now % 20 == 0) sound(r.level, r.titan.position().add(0, 12, 4), SoundEvents.WARDEN_HEARTBEAT, 3f, 1f);
            if (now < r.open) return;
            close(r);
            return;
        }
        if (now < r.next) return;
        if (r.count >= 4 + (r.level.random.nextBoolean() ? 1 : 0)) {
            heart(r);
            return;
        }
        int pick;
        do pick = r.level.random.nextInt(5); while (pick == r.last);
        strike(r, pick, rage);
    }

    /** 0 palms, 1 sweep, 2 clap, 3 the gaze, 4 falling stars. */
    static void strike(Run r, int pick, boolean rage) {
        r.last = pick;
        r.count++;
        int busy = switch (pick) {
            case 0 -> palms(r, rage ? 3 : 2);
            case 1 -> sweep(r);
            case 2 -> clap(r);
            case 3 -> gaze(r, rage);
            default -> stars(r, r.titan, rage ? 5 : 4, "right");
        };
        r.next = r.now() + busy + (rage ? 12 : 26);
    }

    private static void home(Run r, HeraldForm x) {
        x.hold("idle");
        x.go(home(x), 24, false);
    }

    private static int palms(Run r, int n) {
        boolean first = r.level.random.nextBoolean();
        for (int i = 0; i < n; i++) {
            HeraldForm x = i % 2 == 0 == first ? r.right : r.left;
            later(r, 1 + i * 46, () -> {
                ServerPlayer t = anyone(r);
                if (t == null) return;
                r.titan.act(x == r.right ? "right" : "left");
                x.hold("raise");
                Omen.cast(r.level, r, x, Omen.Shape.CIRCLE, flat(t.position()), 5, 0, 0, 0xFFFFD25A, 26, t, p -> { }, null);
                for (int k = 0; k < 26; k += 5) later(r, k, () -> x.go(within(t.position(), HEART).add(0, 9, -1.5), 6, false));
                later(r, 27, () -> {
                    Vec3 at = within(t.position(), HEART - 1);
                    x.put(at.add(0, 9, -1.5));
                    later(r, 9, () -> {
                        x.hold("rest");
                        x.go(at.add(0, 0, -1.5), 6, true);
                    });
                    Omen.cast(r.level, r, x, Omen.Shape.CIRCLE, at, 5.2, 0, 0, Omen.DANGER, 15, null, p -> hit(x, p, 1.4, at, 0.4, 0.4), () -> {
                        puff(r.level, ParticleTypes.EXPLOSION, at, 6, 2.5, 0);
                        sound(r.level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3f, 0.4f);
                        for (ServerPlayer p : active(r)) Momentum.burst(p, null, "", 0, 4);
                        Omen.cast(r.level, r, x, Omen.Shape.WAVE, at, 28, 34, 0, Omen.DANGER, 4, null, p -> hit(x, p, 0.7, at, 0.2, 0.3), null);
                    });
                    later(r, 88, () -> home(r, x));
                });
            });
        }
        return n * 46 + 80;
    }

    /** One half of the floor, then the other. */
    private static int sweep(Run r) {
        boolean south = r.level.random.nextBoolean();
        for (int i = 0; i < 2; i++) {
            HeraldForm x = i == 0 ? r.right : r.left;
            double z = i == 0 == south ? 8.2 : -8.2, side = x == r.right ? -1 : 1;
            later(r, 1 + i * 36, () -> {
                x.hold("wall");
                x.go(mid().add(side * 21, 0, z), 20, false);
                Omen.cast(r.level, r, x, Omen.Shape.LINE, mid().add(side * 18, 0, z), 36, 16, side < 0 ? -90 : 90, Omen.DANGER, 38, null, p -> hit(x, p, 1.3, p.position().subtract(-side, 0, 0), 0.5, 0.5), () ->
                        sound(r.level, mid().add(0, 0, z), SoundEvents.WARDEN_ATTACK_IMPACT, 3f, 0.5f));
                later(r, 33, () -> {
                    x.go(mid().add(-side * 21, 0, z), 11, false);
                    sound(r.level, mid(), SoundEvents.PHANTOM_FLAP, 4f, 0.4f);
                });
                later(r, 56, () -> home(r, x));
            });
        }
        return 96;
    }

    /** Both hands close over a strip and stay there for a moment. */
    private static int clap(Run r) {
        ServerPlayer t = anyone(r);
        if (t == null) return 1;
        double z = Math.max(-9, Math.min(10, t.getZ() - mid().z));
        for (HeraldForm x : List.of(r.right, r.left)) {
            double side = x == r.right ? -1 : 1;
            x.hold("wall");
            x.go(mid().add(side * 20, 0, z), 18, false);
            later(r, 29, () -> x.go(mid().add(side * 2.6, 0, z), 6, true));
            later(r, 44, () -> x.hold("rest"));
            later(r, 112, () -> home(r, x));
        }
        r.titan.act("right");
        Vec3 at = mid().add(0, 0, z);
        Omen.cast(r.level, r, r.titan, Omen.Shape.LINE, at.add(-18, 0, 0), 36, 7.5, -90, Omen.DANGER, 34, null, p -> hit(r.right, p, 1.5, p.position(), 0, 0.5), () -> {
            Fx.at(r.level, Fx.Shape.SPHERE, at.add(0, 2, 0), 5, PALE, 10);
            Fx.at(r.level, Fx.Shape.RING, at, 14, VIOLET, 14);
            sound(r.level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 2f, 0.6f);
        });
        return 118;
    }

    /** A beam from his eyes walks across the floor: step over behind it. */
    private static int gaze(Run r, boolean twice) {
        r.titan.act("gaze");
        sound(r.level, mid(), SoundEvents.BEACON_ACTIVATE, 4f, 0.5f);
        Vec3 from = mid().add(0, 0, -30);
        int n = 11;
        for (int i = 0; i < n; i++) {
            double y = 33 - i * 66.0 / (n - 1);   // from the east to the west ... yaw 33 is west of south
            later(r, 1 + i * 4, () -> beam(r, from, y));
            if (twice) later(r, 58 + i * 4, () -> beam(r, from, -y));
        }
        if (twice) later(r, 56, () -> r.titan.act("gaze"));
        return twice ? 135 : 78;
    }

    private static void beam(Run r, Vec3 from, double yaw) {
        Vec3 end = from.add(dir(yaw).scale(50));
        Omen.cast(r.level, r, r.titan, Omen.Shape.LINE, from, 50, 5.6, yaw, Omen.DANGER, 26, null, p -> hit(r.titan, p, 1.1, p.position(), 0, 0.2), () -> {
            Vec3 eyes = r.titan.position().add(0, 25.5, 4.6);
            Fx.shot(r.level, Fx.Shape.BEAM, eyes, from.add(dir(yaw).scale(30)), 1.4f, VIOLET, 7);
            Fx.shot(r.level, Fx.Shape.BEAM, from.add(dir(yaw).scale(16)).add(0, 0.3, 0), end.add(0, 0.3, 0), 1.6f, PALE, 7);
            sound(r.level, from.add(dir(yaw).scale(30)), SoundEvents.WARDEN_SONIC_BOOM, 0.7f, 1.5f);
        });
    }

    /** He is tired: he bows over the edge and his ribs open. */
    static void heart(Run r) {
        r.count = 0;
        r.open = r.now() + 190;
        HeraldForm h = r.titan;
        h.hold("bow");
        h.go(gate().add(0, 0, 12), 26, false);
        for (HeraldForm x : List.of(r.right, r.left)) {
            x.hold("rest");
            x.go(mid().add(x == r.right ? -11.5 : 11.5, 0, -9), 26, false);
        }
        later(r, 24, () -> h.open = true);
        shout(r, "HIS HEART IS OPEN", GOLD, 3);
        sound(r.level, h.position().add(0, 15, 0), SoundEvents.WARDEN_AGITATED, 4f, 0.5f);
        for (int i = 20; i < 180; i += 20) later(r, i, () -> Fx.at(r.level, Fx.Shape.RING, h.position().add(0, 15, 6), 3.5f, GOLD, 14));
    }

    private static void close(Run r) {
        r.open = 0;
        HeraldForm h = r.titan;
        h.open = false;
        h.hold("idle");
        h.act("roar");
        h.go(gate(), 26, false);
        home(r, r.right);
        home(r, r.left);
        sound(r.level, mid(), SoundEvents.WARDEN_ROAR, 3f, 0.5f);
        Vec3 at = mid().add(0, 0, -17);
        Omen.cast(r.level, r, h, Omen.Shape.WAVE, at, 36, 40, 0, Omen.DANGER, 14, null, p -> hit(h, p, 0.9, at, 0.6, 0.4), null);
        r.next = r.now() + 60;
    }

    // ================= the end =================

    static void finale(Run r) {
        stage(r, Stage.END);
        rally(r);
        r.open = 0;
        quiet(r);
        HeraldForm h = r.titan;
        h.open = false;
        h.hold("idle");
        h.act("death");
        h.go(gate(), 30, false);
        for (HeraldForm x : List.of(r.right, r.left)) {
            x.open = false;
            x.act("death");
            x.go(x.position().add(0, 7, -4), 60, false);
        }
        sound(r.level, mid(), SoundEvents.WARDEN_DEATH, 4f, 0.5f);
        shout(r, "", 0, 10);
        for (int i = 10; i < 140; i += 9) later(r, i, () -> {
            Vec3 at = h.position().add(r.level.random.nextGaussian() * 6, 6 + r.level.random.nextDouble() * 18, 4);
            Fx.at(r.level, Fx.Shape.SPHERE, at, 2 + r.level.random.nextFloat() * 3, r.level.random.nextBoolean() ? VIOLET : PALE, 14);
            puff(r.level, ParticleTypes.EXPLOSION, at, 4, 1.5, 0);
            sound(r.level, at, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.5f + r.level.random.nextFloat() * 0.4f);
        });
        later(r, 118, () -> {
            Fx.at(r.level, Fx.Shape.IMPLODE, h.position().add(0, 17, 3), 34, PALE, 30);
            sound(r.level, mid(), SoundEvents.WARDEN_SONIC_CHARGE, 4f, 0.5f);
        });
        later(r, 148, () -> {
            Vec3 at = h.position().add(0, 17, 3);
            Fx.at(r.level, Fx.Shape.SPHERE, at, 30, PALE, 26);
            Fx.at(r.level, Fx.Shape.RING, at, 60, VIOLET, 34);
            puff(r.level, ParticleTypes.FLASH, at, 6, 6, 0);
            puff(r.level, ParticleTypes.END_ROD, at, 300, 10, 0.5);
            sound(r.level, mid(), SoundEvents.END_PORTAL_SPAWN, 4f, 0.7f);
            shout(r, "", 0, 12);
        });
        for (int i = 0; i < 8; i++) {
            int k = i;
            later(r, 152 + i * 5, () -> raise(r, k));
        }
    }

    static void won(Run r) {
        ServerLevel l = r.level;
        int seconds = (int) ((r.now() - r.begin) / 20);
        List<String> names = new ArrayList<>(r.names.values());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        String time = String.format("%d:%02d", seconds / 60, seconds % 60);
        List<ServerPlayer> winners = r.test != null ? r.test : r.party.stream().map(l::getPlayerByUUID).filter(p -> p != null && p.position().distanceTo(mid()) < 110).map(p -> (ServerPlayer) p).toList();
        int place = scores(l).add(new EndlessArena.Score(1, seconds, names));
        end(r);
        for (ServerPlayer p : winners) {
            Momentum.burst(p, null, "THE VOID IS SILENT", GOLD & 0xFFFFFF, 0);
            reward(p);
        }
        sound(l, mid(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 4f, 0.8f);
        MutableComponent c = Component.literal("THE VOID IS SILENT").withStyle(s -> s.withColor(GOLD & 0xFFFFFF).withBold(true));
        c.append(Component.literal("\nThe Void Herald, Awakened, was beaten by").withStyle(s -> s.withColor(0xB8AFC6).withBold(false)));
        for (int i = 0; i < names.size(); i += 3) c.append(Component.literal("\n" + String.join("   ", names.subList(i, Math.min(names.size(), i + 3)))).withStyle(s -> s.withColor(PALE & 0xFFFFFF).withBold(true)));
        c.append(Component.literal("\nin " + time).withStyle(s -> s.withColor(0xB8AFC6).withBold(false)));
        clearText(l);
        EndlessArena.text(l, mid().add(0, 10, -24), TEXT, 6.5f, c);
        if (r.test == null) {
            l.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("ctccore.throne.won", String.join(", ", names), time).withStyle(ChatFormatting.LIGHT_PURPLE), false);
            for (int i = 0; i < 24; i++) Omen.later(l, TEXT, 10 + i * 12, () -> {
                double a = l.random.nextDouble() * Math.PI * 2;
                Vec3 at = mid().add(Math.cos(a) * 30, 6 + l.random.nextDouble() * 16, Math.sin(a) * 30);
                Fx.at(l, Fx.Shape.SPHERE, at, 3 + l.random.nextFloat() * 3, new int[] { VIOLET, PALE, GOLD }[l.random.nextInt(3)], 16);
                puff(l, ParticleTypes.END_ROD, at, 30, 1, 0.25);
                sound(l, at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 3f, 0.8f);
            });
            for (ServerPlayer p : winners) {
                if (place > 0) p.sendSystemMessage(Component.translatable("ctccore.throne.place", place).withStyle(ChatFormatting.GOLD));
                p.sendSystemMessage(Component.translatable("ctccore.throne.leave").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private static void reward(ServerPlayer p) {
        var a = p.server.getAdvancements().get(CtcCore.id("challenge/last_throne"));
        boolean first = a == null || !p.getAdvancements().getOrStartProgress(a).isDone();
        Challenges.award(p, "last_throne");
        CombatMastery.skyXp(p, 3, true);
        if (first) {
            ItemStack t = new ItemStack(Seismic.TROPHY_BLOCK.get());
            t.set(RiftTrophy.PLACE.get(), "throne");
            SkyRewards.give(p, t);
            SkyRewards.give(p, SkyRewards.stack("ctccore:voidsteel_amplifier", 2));
        }
        SkyRewards.give(p, SkyRewards.stack("ctccore:void_heart", first ? 5 : 2));
        SkyRewards.give(p, SkyRewards.stack("ctc:voidsteel_ingot", first ? 8 : 4));
        SkyRewards.give(p, SkyRewards.stack("ctccore:mastery_shard_cache", 6));
        p.sendSystemMessage(Component.translatable("ctccore.throne.reward").withStyle(ChatFormatting.GREEN));
    }

    /** Everybody has fallen: he goes back to sleep, they are on the floor again and may try at once. */
    private static void lost(Run r) {
        int n = r.stage.ordinal();
        List<ServerPlayer> all = r.party.stream().map(r.level::getPlayerByUUID).filter(p -> p != null && p.position().distanceTo(mid()) < 110).map(p -> (ServerPlayer) p).toList();
        float left = r.stage == Stage.GIANT ? r.titan.getHealth() / 10 : r.stage == Stage.DUEL || r.stage == Stage.BROKEN ? r.duel.getHealth() / 10 : 100;
        end(r);
        for (int i = 0; i < all.size(); i++) {
            ServerPlayer p = all.get(i);
            p.setHealth(p.getMaxHealth());
            enter(p, i, all.size());
            Momentum.burst(p, null, "HE STILL STANDS", 0xFF6A4A, 2);
            p.sendSystemMessage(Component.translatable("ctccore.throne.lost", new String[] { "I", "I", "II", "III", "III", "IV", "IV" }[n], Math.max(1, Math.round(left)) + "%").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    static void end(Run r) {
        Omen.cancel(r);
        quiet(r);
        for (HeraldEcho e : r.echoes) {
            Omen.cancel(e);
            e.discard();
        }
        r.echoes.clear();
        for (HeraldForm h : new HeraldForm[] { r.duel, r.titan, r.right, r.left }) if (h != null) h.discard();
        for (int i = 0; i < 8; i++) raise(r, i);
        if (r.bar != null) r.bar.removeAllPlayers();
        run = null;
    }

    static EndlessArena.Scores scores(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(new net.minecraft.world.level.saveddata.SavedData.Factory<>(EndlessArena.Scores::new, EndlessArena.Scores::load, null), "ctccore_last_throne");
    }

    private static void clearText(ServerLevel l) {
        for (Entity e : l.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new AABB(CENTRE).inflate(45))) if (e.getTags().contains(TEXT)) e.discard();
    }

    /** The fastest parties, over the south side. */
    static void showBoard(ServerLevel l) {
        clearText(l);
        MutableComponent c = Component.literal("THE LAST THRONE").withStyle(s -> s.withColor(GOLD & 0xFFFFFF).withBold(true));
        var top = scores(l).top;
        if (top.isEmpty()) c.append(Component.literal("\nNobody has beaten him yet").withStyle(s -> s.withColor(0xB8AFC6).withBold(false)));
        for (int i = 0; i < Math.min(6, top.size()); i++) {
            var s = top.get(i);
            int color = i == 0 ? 0xFFD25A : 0xF2F0E6;
            c.append(Component.literal("\n" + (i + 1) + ".  " + String.format("%d:%02d", s.seconds() / 60, s.seconds() % 60) + "  " + String.join(", ", s.names())).withStyle(x -> x.withColor(color).withBold(false)));
        }
        EndlessArena.text(l, mid().add(0, 9, 31), TEXT, 2.4f, c);
    }

    // ================= events =================

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (run != null && run.test == null) step(run);
        ServerLevel l = event.getServer().getLevel(Level.END);
        if (l == null || run != null || event.getServer().getTickCount() % 10 != 0) return;
        // nobody falls out of the world here, also without a fight
        for (ServerPlayer p : l.players()) if (!p.isSpectator() && p.getY() < CENTRE.getY() - 30 && p.getY() > -70 && Math.hypot(p.getX() - mid().x, p.getZ() - mid().z) < 48 && l.getBlockState(CENTRE).is(Blocks.LODESTONE)
                && p.getDeltaMovement().y < -0.5) {
            p.fallDistance = 0;
            p.teleportTo(l, mid().x, mid().y + 0.1, mid().z + 8, 180, 0);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        Run r = run;
        if (r == null || r.test != null || !(event.getEntity() instanceof ServerPlayer p) || !r.party.contains(p.getUUID()) || p.level() != r.level || p.position().distanceTo(mid()) > 140) return;
        if (event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        event.setCanceled(true);
        fall(r, p);
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        Run r = run;
        if (r != null && event.getEntity() instanceof ServerPlayer p && p.level() == r.level && (r.fallen.contains(p.getUUID()) || r.stage == Stage.END || r.stage == Stage.RISE) && r.party.contains(p.getUUID())
                && !event.getSource().is(DamageTypes.GENERIC_KILL)) event.setCanceled(true);
    }

    private static boolean mine(Level l, BlockPos p) {
        return l.dimension() == Level.END && Math.abs(p.getX() - CENTRE.getX()) <= 50 && Math.abs(p.getZ() - CENTRE.getZ()) <= 50 && Math.abs(p.getY() - CENTRE.getY()) <= 60;
    }

    @SubscribeEvent
    public static void noBreak(BlockEvent.BreakEvent e) {
        if (!e.getPlayer().isCreative() && e.getLevel() instanceof Level l && mine(l, e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void noPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof Player p && p.isCreative()) return;
        if (e.getLevel() instanceof Level l && mine(l, e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void noBoom(ExplosionEvent.Detonate e) {
        e.getAffectedBlocks().removeIf(p -> mine(e.getLevel(), p));
    }

    @SubscribeEvent
    public static void gone(PlayerEvent.PlayerLoggedOutEvent e) {
        if (run != null && run.party.contains(e.getEntity().getUUID())) run.fallen.add(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void away(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (run != null && run.party.contains(e.getEntity().getUUID())) run.fallen.add(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stale(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && !e.getLevel().isClientSide() && (e.getEntity().getTags().contains(TEXT) || e.getEntity().getTags().contains("ctc_throne_rock"))) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void stopping(net.neoforged.neoforge.event.server.ServerStoppingEvent e) {
        if (run != null) end(run);   // the floor is saved whole
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        run = null;
        PIECES.clear();
    }

    // ================= registration =================

    public static final java.util.function.Supplier<net.minecraft.world.entity.EntityType<HeraldEcho>> HERALD_ECHO = CtcCore.ENTITY_TYPES.register("herald_echo",
            () -> net.minecraft.world.entity.EntityType.Builder.<HeraldEcho>of(HeraldEcho::new, net.minecraft.world.entity.MobCategory.MONSTER).sized(0.6f, 1.8f).fireImmune().noSummon()
                    .clientTrackingRange(10).build("herald_echo"));

    static void init(net.neoforged.bus.api.IEventBus modBus) {
        for (HeraldForm.Form f : HeraldForm.Form.values()) HeraldForm.TYPES.put(f, CtcCore.ENTITY_TYPES.register(f.id,
                () -> net.minecraft.world.entity.EntityType.Builder.<HeraldForm>of((t, l) -> new HeraldForm(t, l, f), net.minecraft.world.entity.MobCategory.MONSTER).sized(f.width, f.height).fireImmune().noSummon()
                        .clientTrackingRange(14).updateInterval(1).build(f.id)));
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) -> {
            for (var t : HeraldForm.TYPES.values()) e.put(t.get(), HeraldForm.attributes().build());
            e.put(HERALD_ECHO.get(), HeraldEcho.attributes().build());
        });
    }

    // ================= CI =================

    /** The whole fight with a stand-in player: the site, the falling floor, every attack, every stage, the reward. */
    static String selfTest(ServerLevel l, ServerPlayer fake) {
        if (!build(l)) return "no arena";
        for (int x = -RIM; x <= RIM; x++) for (int z = -RIM; z <= RIM; z++) {
            double d = Math.hypot(x, z);
            if (d <= HEART && l.getBlockState(CENTRE.offset(x, 0, z)).isAir()) return "a hole at " + x + " " + z;
            if (d < RIM) for (int y = 1; y < 6; y++) if (!l.getBlockState(CENTRE.offset(x, y, z)).isAir()) return l.getBlockState(CENTRE.offset(x, y, z)) + " in the way at " + x + " " + y + " " + z;
        }
        for (int i = 0; i < 4; i++) {
            BlockPos b = BlockPos.containing(balcony(i));
            if (l.getBlockState(b.below()).isAir() || !l.getBlockState(b).isAir() || !l.getBlockState(b.above()).isAir()) return "balcony " + i + ": " + l.getBlockState(b.below()) + " " + l.getBlockState(b);
        }
        Run r = new Run(l);
        r.test = List.of(fake);
        fake.setPos(mid().x, mid().y, mid().z + 8);
        join(r, fake);
        start(r);
        if (r.duel == null || !r.duel.isAlive() || r.duel.getHealth() < 999) return "no herald: " + r.duel;
        int whole = 0;
        for (int i = 0; i < 8; i++) {
            if (blocks(l, i).size() < 150) return "piece " + i + " has " + blocks(l, i).size() + " blocks";
            whole += blocks(l, i).size();
        }
        r.skip = 200;
        step(r);
        if (r.stage != Stage.DUEL || !r.duel.open) return "no duel: " + r.stage;
        for (int i = 0; i < 4; i++) attack(r, i);
        if (Omen.planned(r) < 8) return "attacks: " + Omen.planned(r);
        // a hit counts, and it ends at half
        r.duel.hurt(l.damageSources().playerAttack(fake), 40);
        if (r.duel.getHealth() >= 1000) return "he feels nothing";
        r.duel.setHealth(1);
        if (r.duel.getHealth() != 500) return "stage I ends at " + r.duel.getHealth();
        step(r);
        if (r.stage != Stage.BROKEN || Omen.running(r) != 0) return "stage II: " + r.stage + " " + Omen.running(r);
        for (int i = 0; i < 7; i++) attack(r, i);
        for (int i = 0; i < 8; i++) drop(r, i);
        for (int i = 0; i < 8; i++) for (BlockPos p : blocks(l, i).keySet()) if (!l.getBlockState(p).isAir()) return "piece " + i + " still has " + l.getBlockState(p);
        if (floor(r, mid().add(20, 0, 5)) || !floor(r, mid().add(10, 0, 5))) return "floor";
        r.duel.setHealth(1);
        step(r);
        if (r.stage != Stage.MIRROR || r.down[3]) return "stage III: " + r.stage;
        int back = 0;
        for (int i = 0; i < 8; i++) for (var e : blocks(l, i).entrySet()) if (l.getBlockState(e.getKey()).is(e.getValue().getBlock())) back++;
        if (back != whole) return "the floor came back with " + back + " of " + whole;
        copies(r);
        if (r.echoes.size() != 1 || !fake.getUUID().equals(r.echoes.get(0).owner())) return "copies: " + r.echoes;
        r.count = 1;
        r.echoes.get(0).discard();
        r.skip += 100;
        step(r);
        if (r.stage != Stage.RISE) return "stage IV does not start: " + r.stage;
        r.skip += 300;
        step(r);
        if (r.stage != Stage.GIANT || r.titan == null || r.left.body != r.titan) return "no giant: " + r.stage;
        for (int i = 0; i < 5; i++) strike(r, i, i % 2 == 0);
        float before = r.titan.getHealth();
        r.left.hurt(l.damageSources().playerAttack(fake), 50);
        if (r.titan.getHealth() >= before || r.left.getHealth() < 999) return "the hand: " + r.titan.getHealth() + " " + r.left.getHealth();
        if (r.titan.hurt(l.damageSources().playerAttack(fake), 50)) return "the heart is not closed";
        heart(r);
        r.titan.open = true;
        if (!r.titan.hurt(l.damageSources().playerAttack(fake), 50)) return "the heart is closed";
        r.titan.setHealth(1);
        step(r);
        if (r.stage != Stage.END) return "no end: " + r.stage;
        r.skip += 300;
        step(r);
        if (run != null || scores(l).top.size() != 1) return "not over: " + run + " " + scores(l).top;
        for (int i = 0; i < 8; i++) if (l.getBlockState(BlockPos.containing(lamp(i))).isAir()) return "piece " + i + " is missing at the end";
        scores(l).top.clear();
        clearText(l);
        fake.getInventory().clearContent();
        return null;
    }
}
