package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.stentik.ctccore.sky.SkyRewards;
import dev.stentik.ctccore.sky.SkySites;
import dev.stentik.ctccore.sky.SkyWorld;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 3.5 The Endless Crown: what a full set of VoidSteel is for. The last sealed ruin of the Sky is open, a gate in the High
 * Harbour leads there. Waves come until nobody stands: more of them, with more health and harder hits; every fifth one brings
 * a champion of the planets, from the sixth on every five waves have a twist. After a champion the party picks one of three
 * boons for the rest of the run, and whoever fell comes back. Nobody dies here: who falls watches from a balcony and keeps
 * everything. The best runs stand on a board over the arena.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class EndlessArena {
    /** The site is 77 wide, its floor 24 up; see tools/sky/endless.py. */
    public static final BlockPos CENTRE = new BlockPos(0, 195 + 24, -2500);
    static final int RADIUS = 24, BREAK = 80, CHOOSE = 500;
    static final String TAG = "ctc_endless_mob", TEXT = "ctc_endless_text", BOARD = "ctc_endless_board";
    private static final int COLOR = 0xFFB77CFF, GOLD = 0xFFFFD25A;

    private EndlessArena() {
    }

    /** What a party can pick after a champion; all of it ends with the run. */
    enum Boon {
        MIGHT("Might", "+12% damage", 0xFF6A4A), VIGOR("Vigor", "+2 hearts, everybody healed", 0xFF7AA8), WARD("Ward", "8% less damage taken", 0x7AB8FF),
        SWIFT("Swiftness", "+8% speed, a longer jump", 0x9BE07A), LEECH("Leech", "3% of your damage heals you", 0xD04A6A), CALM("Calm", "The next waves are 10% smaller", 0xE0D8A0);

        final String title, text;
        final int color;

        Boon(String title, String text, int color) {
            this.title = title;
            this.text = text;
            this.color = color;
        }
    }

    enum Twist {
        NONE("", ""), SWIFT("Swift", "They run faster"), RAGE("Rage", "They hit 15% harder"), STONE("Stone", "Thick armor"), METEORS("Meteors", "Watch the floor"), MOON("Moon", "Everybody jumps high and falls slowly"), CROWD("Crowd", "A third more of them");

        final String title, text;

        Twist(String title, String text) {
            this.title = title;
            this.text = text;
        }
    }

    enum Phase { BREAK, FIGHT, CHOOSE }

    static final class Run {
        final ServerLevel level;
        final Set<UUID> party = new LinkedHashSet<>(), fallen = new LinkedHashSet<>();
        final Map<UUID, String> names = new HashMap<>();
        final List<UUID> mobs = new ArrayList<>();
        final Map<Boon, Integer> boons = new HashMap<>();
        final List<Boon> offer = new ArrayList<>();
        Phase phase = Phase.BREAK;
        Twist twist = Twist.NONE;
        int wave, max = 1;
        long until, begin, since, alone;
        ServerBossEvent bar;
        /** CI: stands in for the players in the arena. */
        List<ServerPlayer> test;

        Run(ServerLevel level) {
            this.level = level;
        }

        int boon(Boon b) {
            return boons.getOrDefault(b, 0);
        }
    }

    static Run run;

    static Vec3 mid() {
        return new Vec3(CENTRE.getX() + 0.5, CENTRE.getY() + 1, CENTRE.getZ() + 0.5);
    }

    /** The three stones, on the north side of the middle. */
    static BlockPos stone(int i) {
        double a = Math.toRadians(-90 + (i - 1) * 40);
        return CENTRE.offset((int) Math.round(Math.cos(a) * 11), 1, (int) Math.round(Math.sin(a) * 11));
    }

    private static Vec3 balcony(int i) {
        double a = Math.toRadians(45 + 90 * (i & 3));
        return mid().add(Math.cos(a) * 31, 6, Math.sin(a) * 31);
    }

    // ================= who may come =================

    /** The whole set of VoidSteel armor. */
    public static boolean worthy(Player p) {
        return p.isCreative() || "voidsteel".equals(Armors.fullSet(p));
    }

    /** From the gate in the High Harbour. */
    public static void enter(ServerPlayer p) {
        ServerLevel l = p.server.getLevel(SkyWorld.DIM);
        if (l == null) return;
        SkySites.ensure(l, "endless");
        boolean late = run != null && !run.party.contains(p.getUUID());
        Vec3 at = late || !worthy(p) ? balcony(0) : mid().add(0, 0, 15);
        p.stopRiding();
        p.fallDistance = 0;
        p.teleportTo(l, at.x, at.y + 0.1, at.z, late || !worthy(p) ? 135 : 180, 0);
        sound(l, at, SoundEvents.END_PORTAL_SPAWN, 0.6f, 1.6f);
        p.sendSystemMessage(Component.translatable(!worthy(p) ? "ctccore.endless.watch" : late ? "ctccore.endless.late" : "ctccore.endless.welcome").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    // ================= clicks =================

    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel l) || l.dimension() != SkyWorld.DIM || !(event.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = event.getPos();
        if (pos.distSqr(CENTRE) > 14 * 14) return;
        int stone = -1;
        for (int i = 0; i < 3; i++) if (stone(i).equals(pos)) stone = i;
        boolean start = pos.equals(CENTRE) && l.getBlockState(pos).is(Blocks.LODESTONE);
        if (!start && (stone < 0 || run == null || run.phase != Phase.CHOOSE)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!start) {
            if (run.party.contains(p.getUUID()) && stone < run.offer.size()) choose(run, run.offer.get(stone), p);
            return;
        }
        if (run != null) {
            if (run.phase == Phase.BREAK && run.party.contains(p.getUUID())) run.until = Math.min(run.until, l.getGameTime() + 5);   // not waiting for the next wave
            else p.displayClientMessage(Component.translatable("ctccore.sky.arena.busy"), true);
            return;
        }
        if (p.isShiftKeyDown()) {   // the way home
            dev.stentik.ctccore.sky.SkyHarbour.send(p, false);
            return;
        }
        if (!worthy(p)) {
            p.displayClientMessage(Component.translatable("ctccore.endless.need").withStyle(ChatFormatting.RED), true);
            return;
        }
        begin(l);
    }

    private static Run begin(ServerLevel l) {
        Run r = new Run(l);
        for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator() && worthy(p) && p.position().distanceTo(mid()) < RADIUS + 1 && Math.abs(p.getY() - mid().y) < 8) join(r, p);
        if (r.party.isEmpty()) return null;
        start(r);
        return r;
    }

    private static void join(Run r, ServerPlayer p) {
        r.party.add(p.getUUID());
        r.names.put(p.getUUID(), p.getGameProfile().getName());
    }

    private static void start(Run r) {
        run = r;
        r.begin = r.level.getGameTime();
        r.until = r.begin + 60;
        r.bar = new ServerBossEvent(Component.translatable("ctccore.endless.wave", 1), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        Fx.at(r.level, Fx.Shape.RING, mid(), RADIUS, COLOR, 40);
        Fx.at(r.level, Fx.Shape.PILLAR, mid(), 3, GOLD, 50);
        sound(r.level, mid(), SoundEvents.WITHER_SPAWN, 1f, 1.4f);
        for (ServerPlayer p : active(r)) {
            Momentum.burst(p, null, "THE ENDLESS CROWN", COLOR & 0xFFFFFF, 4);
            p.sendSystemMessage(Component.translatable("ctccore.endless.start").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    // ================= waves =================

    static double hp(int wave) {
        return 2.1 * (1 + 0.11 * (wave - 1) + 0.004 * wave * wave);
    }

    static double damage(int wave) {
        return 1.15 * (1 + 0.055 * (wave - 1));
    }

    /** How many small ones, for so many players. */
    static int size(Run r, int players) {
        double n = 5 + r.wave * 0.45 + (players - 1) * 2.5;
        if (r.twist == Twist.CROWD) n *= 1.33;
        n *= Math.pow(0.9, Math.min(5, r.boon(Boon.CALM)));
        return (int) Math.max(3, Math.min(26, Math.round(n)));
    }

    private static List<CtcGeoMob.Kind> pool(int wave) {
        List<CtcGeoMob.Kind> out = new ArrayList<>(List.of(CtcGeoMob.Kind.RIFT_SKITTER, CtcGeoMob.Kind.MOON_HOPPER, CtcGeoMob.Kind.DUST_BURROWER));
        if (wave >= 4) out.addAll(List.of(CtcGeoMob.Kind.ACID_SPITTER, CtcGeoMob.Kind.GLARE_DRONE, CtcGeoMob.Kind.DRILL_BREAKER));
        if (wave >= 7) out.addAll(List.of(CtcGeoMob.Kind.RIFT_BULWARK, CtcGeoMob.Kind.RIFT_MENDER, CtcGeoMob.Kind.RIFT_BULWARK));
        return out;
    }

    static final CtcGeoMob.Kind[] CHAMPIONS = { CtcGeoMob.Kind.NULL_STRIDER, CtcGeoMob.Kind.DUNE_DEVOURER, CtcGeoMob.Kind.CAUSTIC_BREWER, CtcGeoMob.Kind.HELIOS_ENGINE };
    private static final CtcGeoMob.Kind[] MINIS = { CtcGeoMob.Kind.TWIN_BORER, CtcGeoMob.Kind.RIFT_CALLER, CtcGeoMob.Kind.CORE_COLOSSUS };

    private static void wave(Run r) {
        r.wave++;
        r.phase = Phase.FIGHT;
        r.since = r.level.getGameTime();
        r.mobs.clear();
        int players = Math.max(1, active(r).size()), w = r.wave;
        boolean champion = w % 5 == 0, mini = w >= 8 && w % 5 == 3;
        if (w % 5 == 1 && w > 1) {
            Twist old = r.twist;
            while (r.twist == old || r.twist == Twist.NONE) r.twist = Twist.values()[1 + r.level.random.nextInt(Twist.values().length - 1)];
        }
        List<CtcGeoMob.Kind> pool = pool(w);
        int n = size(r, players) / (champion ? 2 : 1);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + r.level.random.nextDouble() * 0.6, d = 15 + r.level.random.nextDouble() * 6;
            spawn(r, pool.get(r.level.random.nextInt(pool.size())), mid().add(Math.cos(a) * d, 0, Math.sin(a) * d), hp(w), damage(w));
        }
        double party = 1 + 0.45 * (players - 1);
        if (champion) {
            int c = w / 5 - 1;
            CtcGeoMob.Kind k = CHAMPIONS[c % 4];
            // the first round of champions is easier than on their planets, the second harder
            CtcGeoMob m = spawn(r, k, mid(), (0.75 + 0.17 * c) * party, 0.95 + 0.07 * c);
            if (m != null) {
                m.mind.home = mid();
                m.mind.wait = 50;
                m.playSpecial(1);
            }
            Fx.at(r.level, Fx.Shape.PILLAR, mid(), 3, PlanetMobs.color(k), 50);
            sound(r.level, mid(), SoundEvents.WARDEN_ROAR, 2f, 1f);
        } else if (mini) spawn(r, MINIS[(w / 5 - 1) % 3], mid(), (0.55 + 0.03 * w) * party, 0.9 + 0.025 * w);
        r.max = Math.max(1, r.mobs.size());
        MutableComponent name = Component.translatable("ctccore.endless.wave", w);
        if (r.twist != Twist.NONE) name.append(Component.literal("  " + r.twist.title).withStyle(ChatFormatting.LIGHT_PURPLE));
        r.bar.setName(name);
        r.bar.setColor(champion ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
        for (ServerPlayer p : active(r)) {
            Momentum.burst(p, null, champion ? CHAMPIONS[(w / 5 - 1) % 4].title().toUpperCase(java.util.Locale.ROOT) : "WAVE " + w, champion ? 0xFF6A4A : COLOR & 0xFFFFFF, champion ? 6 : 1);
            if (w % 5 == 1 && r.twist != Twist.NONE) p.sendSystemMessage(Component.translatable("ctccore.endless.twist", r.twist.title, r.twist.text).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        sound(r.level, mid(), SoundEvents.BELL_BLOCK, 2f, 0.6f);
    }

    private static CtcGeoMob spawn(Run r, CtcGeoMob.Kind k, Vec3 at, double hp, double dmg) {
        CtcGeoMob m = GeoMobs.create(k, r.level);
        if (m == null) return null;
        m.moveTo(at.x, at.y, at.z, r.level.random.nextFloat() * 360, 0);
        m.finalizeSpawn(r.level, r.level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null);
        m.setPersistenceRequired();
        m.health(k.hp * hp);
        set(m.getAttribute(Attributes.ATTACK_DAMAGE), k.damage * dmg * (r.twist == Twist.RAGE ? 1.15 : 1));
        if (r.twist == Twist.SWIFT) set(m.getAttribute(Attributes.MOVEMENT_SPEED), k.speed * 1.18);
        if (r.twist == Twist.STONE) set(m.getAttribute(Attributes.ARMOR), k.armor + 6);
        m.addTag(TAG);
        r.mobs.add(m.getUUID());
        r.level.addFreshEntity(m);
        target(r, m);
        r.level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 14, 0.4, 0.7, 0.4, 0.05);
        return m;
    }

    private static void set(net.minecraft.world.entity.ai.attributes.AttributeInstance a, double v) {
        if (a != null) a.setBaseValue(v);
    }

    private static void target(Run r, CtcGeoMob m) {
        List<ServerPlayer> ps = active(r);
        if (!ps.isEmpty()) m.setTarget(ps.get(r.level.random.nextInt(ps.size())));
    }

    /** Everything is down: what this wave was worth, then a rest or a boon. */
    private static void cleared(Run r) {
        Omen.cancel(r);
        long now = r.level.getGameTime();
        r.bar.setProgress(1);
        if (r.wave % 5 != 0) {
            r.phase = Phase.BREAK;
            r.until = now + BREAK;
            for (ServerPlayer p : active(r)) p.heal(p.getMaxHealth() * 0.15f);
            return;
        }
        for (ServerPlayer p : everybody(r)) reward(r, p);
        for (UUID id : List.copyOf(r.fallen)) if (r.level.getPlayerByUUID(id) instanceof ServerPlayer p) back(r, p);
        r.offer.clear();
        List<Boon> all = new ArrayList<>(List.of(Boon.values()));
        for (int i = 0; i < 3; i++) r.offer.add(all.remove(r.level.random.nextInt(all.size())));
        r.phase = Phase.CHOOSE;
        r.until = now + CHOOSE;
        for (int i = 0; i < 3; i++) {
            Boon b = r.offer.get(i);
            r.level.setBlock(stone(i), new Block[] { Blocks.AMETHYST_BLOCK, Blocks.GOLD_BLOCK, Blocks.PURPUR_BLOCK }[i].defaultBlockState(), 3);
            text(r.level, stone(i).getCenter().add(0, 1.5, 0), TEXT, 1.1f, Component.literal(b.title).withStyle(s -> s.withColor(b.color).withBold(true)).append(Component.literal("\n" + b.text).withStyle(s -> s.withColor(0xF2F0E6).withBold(false))));
            Fx.at(r.level, Fx.Shape.PILLAR, stone(i).getBottomCenter(), 1, 0xFF000000 | b.color, 40);
        }
        for (ServerPlayer p : active(r)) p.sendSystemMessage(Component.translatable("ctccore.endless.choose").withStyle(ChatFormatting.GOLD));
        r.bar.setName(Component.translatable("ctccore.endless.choose_bar"));
        sound(r.level, mid(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 2f, 1f);
    }

    private static void choose(Run r, Boon b, ServerPlayer by) {
        clearStones(r.level);
        r.phase = Phase.BREAK;
        r.until = r.level.getGameTime() + BREAK;
        if (b == null) return;
        r.boons.merge(b, 1, Integer::sum);
        for (ServerPlayer p : active(r)) {
            attributes(r, p);
            if (b == Boon.VIGOR) p.heal(p.getMaxHealth());
            Momentum.burst(p, null, b.title.toUpperCase(java.util.Locale.ROOT), b.color, 2);
            p.sendSystemMessage(Component.translatable("ctccore.endless.chosen", by.getDisplayName(), b.title, b.text).withStyle(ChatFormatting.GOLD));
        }
        sound(r.level, mid(), SoundEvents.BEACON_POWER_SELECT, 2f, 1.3f);
    }

    private static void clearStones(ServerLevel l) {
        for (int i = 0; i < 3; i++) if (!l.getBlockState(stone(i)).isAir()) l.setBlock(stone(i), Blocks.AIR.defaultBlockState(), 3);
        for (Entity e : l.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new AABB(CENTRE).inflate(16))) if (e.getTags().contains(TEXT)) e.discard();
    }

    // ================= the players =================

    private static void attributes(Run r, ServerPlayer p) {
        mod(p, Attributes.MAX_HEALTH, "endless_vigor", 4 * r.boon(Boon.VIGOR), AttributeModifier.Operation.ADD_VALUE);
        mod(p, Attributes.MOVEMENT_SPEED, "endless_swift", 0.08 * r.boon(Boon.SWIFT), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        mod(p, Attributes.JUMP_STRENGTH, "endless_jump", 0.05 * r.boon(Boon.SWIFT), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        mod(p, Attributes.SAFE_FALL_DISTANCE, "endless_fall", 2 * r.boon(Boon.SWIFT), AttributeModifier.Operation.ADD_VALUE);
    }

    private static void mod(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, String id, double v, AttributeModifier.Operation op) {
        var a = p.getAttribute(what);
        if (a == null) return;
        a.removeModifier(CtcCore.id(id));
        if (v != 0) a.addTransientModifier(new AttributeModifier(CtcCore.id(id), v, op));
    }

    private static void plain(ServerPlayer p) {
        for (var x : List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.SAFE_FALL_DISTANCE))
            for (String id : new String[] { "endless_vigor", "endless_swift", "endless_jump", "endless_fall" }) if (p.getAttribute(x) != null) p.getAttribute(x).removeModifier(CtcCore.id(id));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    /** Who fights right now. */
    static List<ServerPlayer> active(Run r) {
        if (r.test != null) return r.test;
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : r.party) if (!r.fallen.contains(id) && r.level.getPlayerByUUID(id) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && p.position().distanceTo(mid()) < 60) out.add(p);
        return out;
    }

    /** The whole party that is still here, also those on a balcony. */
    private static List<ServerPlayer> everybody(Run r) {
        if (r.test != null) return r.test;
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : r.party) if (r.level.getPlayerByUUID(id) instanceof ServerPlayer p && p.position().distanceTo(mid()) < 80) out.add(p);
        return out;
    }

    /** Beaten: onto a balcony, whole again, with everything still in the bag. */
    private static void fall(Run r, ServerPlayer p) {
        r.fallen.add(p.getUUID());
        plain(p);
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.removeAllEffects();
        p.fallDistance = 0;
        Vec3 at = balcony(r.fallen.size() - 1);
        r.level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.1);
        p.stopRiding();
        p.teleportTo(r.level, at.x, at.y + 0.1, at.z, (float) Math.toDegrees(Math.atan2(mid().z - at.z, mid().x - at.x)) - 90, 20);
        p.setDeltaMovement(Vec3.ZERO);
        for (ServerPlayer x : everybody(r)) x.sendSystemMessage(Component.translatable("ctccore.endless.fell", p.getDisplayName(), r.wave).withStyle(ChatFormatting.RED));
        sound(r.level, mid(), SoundEvents.BELL_RESONATE, 2f, 0.5f);
    }

    private static void back(Run r, ServerPlayer p) {
        r.fallen.remove(p.getUUID());
        if (p.position().distanceTo(mid()) > 80) return;
        attributes(r, p);
        p.setHealth(p.getMaxHealth());
        p.fallDistance = 0;
        p.teleportTo(r.level, mid().x, mid().y + 0.1, mid().z + 8, 180, 0);
        p.sendSystemMessage(Component.translatable("ctccore.endless.back").withStyle(ChatFormatting.GREEN));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        Run r = run;
        if (r == null || !(event.getEntity() instanceof ServerPlayer p) || !r.party.contains(p.getUUID()) || p.level() != r.level || p.position().distanceTo(mid()) > 90) return;
        if (event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        event.setCanceled(true);
        fall(r, p);
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        Run r = run;
        if (r == null || event.getEntity().level() != r.level) return;
        if (event.getEntity() instanceof ServerPlayer p && r.party.contains(p.getUUID())) {
            if (r.fallen.contains(p.getUUID())) event.setCanceled(true);
            else event.setAmount(event.getAmount() * (float) Math.pow(0.92, r.boon(Boon.WARD)));
        } else if (event.getEntity().getTags().contains(TAG) && event.getSource().getEntity() instanceof ServerPlayer p) {
            if (!r.party.contains(p.getUUID()) || r.fallen.contains(p.getUUID())) event.setCanceled(true);   // no help from the balcony
            else event.setAmount(event.getAmount() * (1 + 0.12f * r.boon(Boon.MIGHT)));
        }
    }

    @SubscribeEvent
    public static void leech(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        Run r = run;
        if (r != null && r.boon(Boon.LEECH) > 0 && event.getEntity().getTags().contains(TAG) && event.getSource().getEntity() instanceof ServerPlayer p && r.party.contains(p.getUUID()))
            p.heal(Math.min(4, event.getNewDamage() * 0.03f * r.boon(Boon.LEECH)));
    }

    // ================= what it is worth =================

    /** After each champion, for everybody in the party. */
    private static void reward(Run r, ServerPlayer p) {
        int n = r.wave / 5;
        CombatMastery.skyXp(p, 3, n >= 2);
        SkyRewards.give(p, SkyRewards.stack("ctccore:mastery_shard_cache", Math.min(6, 1 + n)));
        SkyRewards.give(p, SkyRewards.stack("create:precision_mechanism", Math.min(8, 2 + n)));
        SkyRewards.give(p, SkyRewards.stack("ctc:voidsteel_ingot", Math.min(4, n)));
        if (n >= 2 && p.getRandom().nextInt(3) == 0) SkyRewards.give(p, SkyRewards.stack("ctccore:sky_core_t3", 1));
        Scores s = scores(r.level);
        int best = s.best.getOrDefault(p.getUUID(), 0);
        for (int t : new int[] { 5, 10, 20, 30 }) if (r.wave >= t) {
            Challenges.award(p, "endless_" + t);   // the quest book has a title for 10, 20 and 30
            if (best < t && t > 5) SkyRewards.give(p, SkyRewards.stack("ctccore:voidsteel_amplifier", 1));
        }
        if (r.wave > best) {
            s.best.put(p.getUUID(), r.wave);
            s.setDirty();
        }
        p.sendSystemMessage(Component.translatable("ctccore.endless.reward", r.wave).withStyle(ChatFormatting.GREEN));
    }

    record Score(int waves, int seconds, List<String> names) {
    }

    static final class Scores extends SavedData {
        final List<Score> top = new ArrayList<>();
        final Map<UUID, Integer> best = new HashMap<>();

        /** Returns the place on the board, 0 when it is not on it. */
        int add(Score s) {
            if (s.waves <= 0) return 0;
            // a party stands on the board once, with its best run
            Score old = top.stream().filter(x -> x.names.equals(s.names)).findFirst().orElse(null);
            Comparator<Score> order = Comparator.<Score>comparingInt(x -> -x.waves).thenComparingInt(x -> x.seconds);
            if (old != null && order.compare(old, s) <= 0) return 0;
            top.remove(old);
            top.add(s);
            top.sort(order);
            while (top.size() > 10) top.remove(10);
            setDirty();
            return top.indexOf(s) + 1;
        }

        static Scores load(CompoundTag tag, HolderLookup.Provider lookup) {
            Scores s = new Scores();
            for (Tag x : tag.getList("top", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) x;
                s.top.add(new Score(t.getInt("waves"), t.getInt("seconds"), List.of(t.getString("names").split(", "))));
            }
            CompoundTag b = tag.getCompound("best");
            for (String k : b.getAllKeys()) s.best.put(UUID.fromString(k), b.getInt(k));
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag l = new ListTag();
            for (Score s : top) {
                CompoundTag t = new CompoundTag();
                t.putInt("waves", s.waves);
                t.putInt("seconds", s.seconds);
                t.putString("names", String.join(", ", s.names));
                l.add(t);
            }
            tag.put("top", l);
            CompoundTag b = new CompoundTag();
            best.forEach((k, v) -> b.putInt(k.toString(), v));
            tag.put("best", b);
            return tag;
        }
    }

    static Scores scores(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Scores::new, Scores::load, null), "ctccore_endless");
    }

    private static MutableComponent board(ServerLevel l) {
        MutableComponent c = Component.literal("THE ENDLESS CROWN").withStyle(s -> s.withColor(GOLD & 0xFFFFFF).withBold(true));
        List<Score> top = scores(l).top;
        if (top.isEmpty()) return c.append(Component.literal("\nNobody has been here yet").withStyle(s -> s.withColor(0xB8AFA6).withBold(false)));
        for (int i = 0; i < Math.min(8, top.size()); i++) {
            Score s = top.get(i);
            int color = i == 0 ? 0xFFD25A : i == 1 ? 0xD8DCE4 : i == 2 ? 0xE09A5A : 0xF2F0E6;
            c.append(Component.literal("\n" + (i + 1) + ".  Wave " + s.waves + "  " + String.join(", ", s.names) + String.format("  %d:%02d", s.seconds / 60, s.seconds % 60)).withStyle(x -> x.withColor(color).withBold(false)));
        }
        return c;
    }

    private static void showBoard(ServerLevel l) {
        for (Entity e : l.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new AABB(CENTRE).inflate(24, 30, 24))) if (e.getTags().contains(BOARD)) e.discard();
        text(l, mid().add(0, 9, -20), BOARD, 3f, board(l));
    }

    static void text(ServerLevel l, Vec3 at, String tag, float scale, Component what) {
        CompoundTag t = new CompoundTag();
        t.putString("id", "minecraft:text_display");
        t.putString("text", Component.Serializer.toJson(what, l.registryAccess()));
        t.putString("billboard", "center");
        t.putInt("background", 0x70100818);
        t.putInt("line_width", 400);
        t.putFloat("view_range", 2f);
        CompoundTag light = new CompoundTag();   // readable in the dark
        light.putInt("sky", 15);
        light.putInt("block", 15);
        t.put("brightness", light);
        ListTag pos = new ListTag();
        for (double d : new double[] { at.x, at.y, at.z }) pos.add(DoubleTag.valueOf(d));
        t.put("Pos", pos);
        CompoundTag m = new CompoundTag();
        m.put("translation", floats(0, 0, 0));
        m.put("scale", floats(scale, scale, scale));
        m.put("left_rotation", floats(0, 0, 0, 1));
        m.put("right_rotation", floats(0, 0, 0, 1));
        t.put("transformation", m);
        Entity e = EntityType.loadEntityRecursive(t, l, x -> x);
        if (e == null) return;
        e.addTag(tag);
        l.addFreshEntity(e);
    }

    private static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v) l.add(FloatTag.valueOf(f));
        return l;
    }

    // ================= every tick =================

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel l = event.getServer().getLevel(SkyWorld.DIM);
        if (l == null) return;
        if (run == null) {
            if (l.getGameTime() % 100 == 0 && l.players().stream().anyMatch(p -> p.position().distanceTo(mid()) < 60)
                    && l.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new AABB(CENTRE).inflate(24, 30, 24)).stream().noneMatch(e -> e.getTags().contains(BOARD))) showBoard(l);
            return;
        }
        step(run);
    }

    static void step(Run r) {
        long now = r.level.getGameTime();
        List<ServerPlayer> ps = active(r);
        if (ps.isEmpty()) {
            if (r.alone == 0) r.alone = now;
            if (now - r.alone > 30) end(r);
            return;
        }
        r.alone = 0;
        if (r.test == null) {
            for (ServerPlayer p : r.level.players()) if (r.party.contains(p.getUUID()) || p.position().distanceTo(mid()) < 60) r.bar.addPlayer(p); else r.bar.removePlayer(p);
            if (now % 10 == 0) for (ServerPlayer p : ps) {
                double out = Math.hypot(p.getX() - mid().x, p.getZ() - mid().z);
                if (p.getY() < mid().y - 6 || out > RADIUS + 3) {   // over the edge or out of the ring: back into the middle, with a bruise
                    p.fallDistance = 0;
                    p.teleportTo(r.level, mid().x, mid().y + 0.1, mid().z, p.getYRot(), p.getXRot());
                    p.hurt(r.level.damageSources().magic(), 4);
                }
                if (r.twist == Twist.MOON && r.phase == Phase.FIGHT) {
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP, 30, 2, true, false, false));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, true, false, false));
                }
            }
            if (now % 20 == 0) for (UUID id : r.fallen) if (r.level.getPlayerByUUID(id) instanceof ServerPlayer p && p.position().distanceTo(mid()) < 90 && (Math.hypot(p.getX() - mid().x, p.getZ() - mid().z) < RADIUS + 1 || p.getY() < mid().y - 3)) {
                Vec3 at = balcony(0);
                p.fallDistance = 0;
                p.teleportTo(r.level, at.x, at.y + 0.1, at.z, p.getYRot(), p.getXRot());
            }
        }
        switch (r.phase) {
            case BREAK -> {
                r.bar.setProgress(Math.max(0, Math.min(1, (r.until - now) / (float) BREAK)));
                if (now >= r.until) wave(r);
            }
            case CHOOSE -> {
                r.bar.setProgress(Math.max(0, Math.min(1, (r.until - now) / (float) CHOOSE)));
                if (now >= r.until) choose(r, r.offer.get(r.level.random.nextInt(r.offer.size())), ps.get(0));
            }
            case FIGHT -> fight(r, now);
        }
    }

    private static void fight(Run r, long now) {
        r.mobs.removeIf(id -> !(r.level.getEntity(id) instanceof CtcGeoMob m) || !m.isAlive());
        double left = 0;
        for (UUID id : r.mobs) if (r.level.getEntity(id) instanceof CtcGeoMob m) left += m.kind.champion() ? m.getHealth() / m.getMaxHealth() * r.max : 1;
        r.bar.setProgress((float) Math.max(0, Math.min(1, left / r.max)));
        if (r.mobs.isEmpty()) {
            cleared(r);
            return;
        }
        if (now % 40 == 0) for (UUID id : r.mobs) if (r.level.getEntity(id) instanceof CtcGeoMob m) {
            double out = m.position().subtract(mid()).horizontalDistance();
            if (out > RADIUS + 1 || m.getY() < mid().y - 3 || m.getY() > mid().y + 9 || now - r.since > 900 && now % 200 == 0 && out > 10)
                m.teleportTo(mid().x + r.level.random.nextGaussian() * 4, mid().y, mid().z + r.level.random.nextGaussian() * 4);
            if (now - r.since > 700 && !m.hasGlowingTag()) m.setGlowingTag(true);
            if (!(m.getTarget() instanceof ServerPlayer p) || r.fallen.contains(p.getUUID()) || now % 200 == 0) target(r, m);
        }
        if (r.twist == Twist.METEORS && now % 50 == 0) for (ServerPlayer p : active(r)) {
            Vec3 at = new Vec3(p.getX() + r.level.random.nextGaussian() * 2.5, mid().y, p.getZ() + r.level.random.nextGaussian() * 2.5);
            float hurt = (float) (6 * damage(r.wave));
            Omen.cast(r.level, r, null, Omen.Shape.CIRCLE, at, 2.6, 0, 0, Omen.DANGER, 32, null, x -> x.hurt(r.level.damageSources().magic(), hurt), () -> {
                Fx.shot(r.level, Fx.Shape.BEAM, at.add(3, 22, 2), at, 0.7f, GOLD, 8);
                r.level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 3, 0.8, 0.2, 0.8, 0);
                sound(r.level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.3f);
            });
        }
    }

    /** Pictures only. */
    static void show(Run r, int wave) {
        if (r == null) {
            Scores s = scores(((ServerLevel) net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().getLevel(SkyWorld.DIM)));
            s.add(new Score(14, 1130, List.of("Buchta", "KingStentik")));
            s.add(new Score(9, 640, List.of("KingAdamoss")));
            showBoard(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().getLevel(SkyWorld.DIM));
            return;
        }
        if (wave < 0) {
            for (UUID id : r.mobs) if (r.level.getEntity(id) instanceof Entity e) e.discard();
            r.mobs.clear();
            fight(r, r.level.getGameTime());
            return;
        }
        if (run == null) start(r);
        for (UUID id : r.mobs) if (r.level.getEntity(id) instanceof Entity e) e.discard();
        r.wave = wave - 1;
        wave(r);
    }

    static void end(Run r) {
        run = null;
        Omen.cancel(r);
        clearStones(r.level);
        for (UUID id : r.mobs) if (r.level.getEntity(id) instanceof Entity e) {
            Omen.cancel(e);
            e.discard();
        }
        r.bar.removeAllPlayers();
        int done = r.phase == Phase.FIGHT ? r.wave - 1 : r.wave, seconds = (int) ((r.level.getGameTime() - r.begin) / 20);
        List<String> names = new ArrayList<>(r.names.values());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        Scores s = scores(r.level);
        for (UUID id : r.party) if (done > s.best.getOrDefault(id, 0)) {
            s.best.put(id, done);
            s.setDirty();
        }
        int place = s.add(new Score(done, seconds, names));
        for (ServerPlayer p : everybody(r)) {
            plain(p);
            Momentum.burst(p, null, "WAVE " + done, GOLD & 0xFFFFFF, 2);
            p.sendSystemMessage(Component.translatable("ctccore.endless.over", done, String.format("%d:%02d", seconds / 60, seconds % 60)).withStyle(ChatFormatting.GOLD));
            if (place > 0) p.sendSystemMessage(Component.translatable("ctccore.endless.place", place).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (r.test == null) showBoard(r.level);
    }

    // ================= the crown stays whole =================

    private static boolean mine(Level l, BlockPos p) {
        return l.dimension() == SkyWorld.DIM && Math.abs(p.getX() - CENTRE.getX()) <= 40 && Math.abs(p.getZ() - CENTRE.getZ()) <= 40 && Math.abs(p.getY() - CENTRE.getY()) <= 45;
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

    /** They would drop what they drop at home, without end. */
    @SubscribeEvent
    public static void noDrops(LivingDropsEvent e) {
        if (e.getEntity().getTags().contains(TAG)) e.getDrops().clear();
    }

    @SubscribeEvent
    public static void gone(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && run != null && run.party.contains(p.getUUID())) {
            plain(p);
            run.fallen.add(p.getUUID());
        }
    }

    @SubscribeEvent
    public static void away(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && run != null && run.party.contains(p.getUUID())) {
            plain(p);
            run.fallen.add(p.getUUID());
        }
    }

    @SubscribeEvent
    public static void stale(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() || e.getLevel().isClientSide()) return;
        Set<String> tags = e.getEntity().getTags();
        if (tags.contains(TEXT) || tags.contains(BOARD) || tags.contains(TAG) && (run == null || !run.mobs.contains(e.getEntity().getUUID()))) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e) {
        run = null;
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float volume, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
    }

    // ================= CI =================

    /** Thirty waves with a stand-in player: everything spawns, dies, pays and is written down. */
    static String selfTest(ServerLevel l, ServerPlayer fake) {
        SkySites.ensure(l, "endless");
        if (!l.getBlockState(CENTRE).is(Blocks.LODESTONE)) return "no lodestone but " + l.getBlockState(CENTRE);
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
            if (x * x + z * z > 23 * 23) continue;
            if (l.getBlockState(CENTRE.offset(x, 0, z)).isAir()) return "a hole at " + x + " " + z;
            for (int y = 1; y < 5; y++) if (!l.getBlockState(CENTRE.offset(x, y, z)).isAir()) return l.getBlockState(CENTRE.offset(x, y, z)) + " in the way at " + x + " " + y + " " + z;
        }
        for (int i = 0; i < 4; i++) {
            BlockPos b = BlockPos.containing(balcony(i));
            if (l.getBlockState(b.below()).isAir() || !l.getBlockState(b).isAir() || !l.getBlockState(b.above()).isAir()) return "balcony " + i + ": " + l.getBlockState(b.below()) + " " + l.getBlockState(b);
        }
        String gate = dev.stentik.ctccore.sky.SkyHarbour.crownTest(l);
        if (gate != null) return gate;
        Run r = new Run(l);
        r.test = List.of(fake);
        join(r, fake);
        start(r);
        int last = 0;
        java.util.EnumSet<Twist> twists = java.util.EnumSet.noneOf(Twist.class);
        for (int w = 1; w <= 30; w++) {
            wave(r);
            twists.add(r.twist);
            if (r.wave != w || r.mobs.size() < 3) return "wave " + w + ": " + r.mobs.size() + " mobs";
            double strongest = 0;
            for (UUID id : r.mobs) {
                if (!(l.getEntity(id) instanceof CtcGeoMob m)) return "wave " + w + ": a mob is missing";
                if (!m.kind.champion() && !m.kind.mini && Math.abs(m.getHealth() - Math.min(m.getMaxHealth(), m.kind.hp * hp(w))) > 1) return "wave " + w + ": " + m.kind + " has " + m.getHealth();
                strongest = Math.max(strongest, m.getMaxHealth());
            }
            if (w % 5 == 0 && strongest < 500) return "wave " + w + ": no champion";
            for (UUID id : List.copyOf(r.mobs)) l.getEntity(id).discard();
            fight(r, l.getGameTime());
            if (w % 5 == 0) {
                if (r.phase != Phase.CHOOSE || r.offer.size() != 3 || l.getBlockState(stone(0)).isAir()) return "wave " + w + ": no boons, " + r.phase;
                choose(r, r.offer.get(w / 5 % 3), fake);
                if (!l.getBlockState(stone(0)).isAir()) return "the stones stay";
            } else if (r.phase != Phase.BREAK) return "wave " + w + ": " + r.phase;
            last = w;
        }
        if (twists.size() < 3) return "twists: " + twists;
        end(r);
        Scores s = scores(l), again = Scores.load(s.save(new CompoundTag(), l.registryAccess()), l.registryAccess());
        if (again.top.size() != 1 || again.top.get(0).waves != last || again.best.size() != 1) return "scores: " + again.top;
        if (s.add(new Score(12, 100, List.of("a", "b"))) != 2 || s.add(new Score(12, 90, List.of("a", "b"))) != 2 || s.add(new Score(11, 5, List.of("a", "b"))) != 0 || s.top.size() != 2) return "the board: " + s.top;
        s.top.clear();
        s.best.clear();
        if (fake.getAttribute(Attributes.MAX_HEALTH).getModifiers().stream().anyMatch(m -> m.id().getPath().startsWith("endless"))) return "a boon stays on";
        return null;
    }
}
