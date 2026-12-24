package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.joml.Vector3f;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Fx;
import dev.stentik.ctccore.Momentum;
import dev.stentik.ctccore.Omen;
import dev.stentik.ctccore.Omen.Move;
import dev.stentik.ctccore.Omen.Shape;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 3.3 Sky Tier 2 and 3: Astral Observatory, Tidal Bastion, Eclipse Orrery; Storm Spire, Chrono Cathedral.
 * Right-click the lodestone in the middle (sneak = Overclock). First the four seals and their guards, then the boss:
 * it paints its attacks on the ground ({@link Omen}) and plays them with its body; below half health it gathers itself
 * for one great attack and gets faster. The four seals come back as lenses: each arena's counter.
 * Everything here is planned per fight ("group" = the fight), so ending a fight takes all of it back.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SkyBoss {
    static final String BOSS = "ctc_high_boss", MINION = "ctc_high_minion";
    /** The floor where you can fight, and how far out the four seals stand. */
    static final int RADIUS = 22, SEALS = 12;

    public enum Trial {
        OBSERVATORY(2, "t2a_0", 18, "Star Cartographer", 850, 8, 11, 0xFF7FB2FF, "Star Gazer", "Orbit Drone"),
        BASTION(2, "t2a_1", 18, "Tide Marshal", 720, 12, 10, 0xFF3FD8C8, "Pressure Diver", "Harpooner"),
        ORRERY(2, "t2a_2", 18, "Eclipse Regent", 880, 10, 12, 0xFFFFC44A, "Umbral Acolyte", "Solar Sentry"),
        SPIRE(3, "t3a_0", 20, "Tempest Engine", 1500, 14, 13, 0xFF8FE8FF, "Volt Hound", "Coil Trooper"),
        CATHEDRAL(3, "t3a_1", 20, "Grand Horologist", 1600, 12, 13, 0xFFC58CFF, "Hour Hand", "Broken Minute");

        public final int tier, floor, color;
        public final String site, boss, melee, second;
        final double hp, armor, dmg;

        Trial(int tier, String site, int floor, String boss, double hp, double armor, double dmg, int color, String melee, String second) {
            this.tier = tier;
            this.site = site;
            this.floor = floor;
            this.boss = boss;
            this.hp = hp;
            this.armor = armor;
            this.dmg = dmg;
            this.color = color;
            this.melee = melee;
            this.second = second;
        }

        /** The number this arena has in the saved clears and the parkour routes (0-2 are the Tier 1 arenas). */
        public int index() {
            return 3 + ordinal();
        }

        public BlockPos centre() {
            for (SkySites.Site s : SkySites.fixed()) if (s.key().equals(site)) return new BlockPos(s.x(), s.y() + floor, s.z());
            return null;
        }
    }

    static final class Fight {
        final Trial trial;
        final BlockPos centre;
        final Vec3 mid;            // on the floor
        final boolean overclock;
        int phase = 1;             // 1 seals, 2 the boss
        long seen, next, stunned, summon, weak, shellOff, landing;
        int step;
        boolean overdrive, busy;
        float soak = 1;
        final List<BlockPos> seals = new ArrayList<>();
        final long[] ready = new long[4];
        final List<UUID> minions = new ArrayList<>();
        UUID boss;
        ServerBossEvent bar;
        final java.util.Map<UUID, Boolean> polarity = new java.util.HashMap<>();
        final java.util.Map<UUID, Vec3> rewind = new java.util.HashMap<>();

        Fight(Trial trial, BlockPos centre, boolean overclock) {
            this.trial = trial;
            this.centre = centre;
            this.mid = new Vec3(centre.getX() + 0.5, centre.getY() + 1, centre.getZ() + 0.5);
            this.overclock = overclock;
        }

        float hit(double base) {
            return (float) (base * (overclock ? 1.22 : 1));
        }

        int ticks(int t) {
            return Math.max(8, (int) (t * (overclock ? 0.85 : 1) * (overdrive ? 0.85 : 1)));
        }
    }

    private static final Fight[] FIGHTS = new Fight[Trial.values().length];

    private SkyBoss() {
    }

    // ------------------------------------------------------------------ start, lenses

    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != SkyWorld.DIM || !(event.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = event.getPos();
        for (Trial t : Trial.values()) {
            Fight f = FIGHTS[t.ordinal()];
            boolean start = pos.equals(t.centre()) && level.getBlockState(pos).is(Blocks.LODESTONE);
            int lens = f != null && f.phase == 2 ? f.seals.indexOf(pos) : -1;
            if (!start && lens < 0) continue;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getHand() != InteractionHand.MAIN_HAND) return;
            if (lens >= 0) lens(level, f, lens, p);
            else if (f != null) p.displayClientMessage(Component.translatable("ctccore.sky.arena.busy"), true);
            else start(level, t, p.isShiftKeyDown());
            return;
        }
    }

    static Fight start(ServerLevel l, Trial t, boolean overclock) {
        Fight f = new Fight(t, t.centre(), overclock);
        FIGHTS[t.ordinal()] = f;
        f.seen = l.getGameTime();
        for (int i = 0; i < 4; i++) {
            BlockPos s = f.centre.offset(i == 0 ? SEALS : i == 1 ? -SEALS : 0, 1, i == 2 ? SEALS : i == 3 ? -SEALS : 0);
            f.seals.add(s);
            l.setBlock(s, Blocks.OXIDIZED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true), 3);
        }
        for (int i = 0; i < (overclock ? 8 : 6); i++) minion(l, f, i % 2 == 1);
        f.bar = new ServerBossEvent(Component.translatable("ctccore.sky.high.seals"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_6);
        sound(l, f.mid, SoundEvents.BELL_RESONATE, 2f, 0.6f);
        Fx.at(l, Fx.Shape.RING, f.mid, RADIUS, t.color, 30);
        for (ServerPlayer p : players(l, f)) {
            Momentum.burst(p, null, "BREAK THE FOUR SEALS", t.color & 0xFFFFFF, 1);
            p.sendSystemMessage(Component.translatable(overclock ? "ctccore.sky.arena.start_oc_high" : "ctccore.sky.arena.start_high", t.boss).withStyle(overclock ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD));
        }
        return f;
    }

    /** The counter of the arena: a charged lens. */
    private static void lens(ServerLevel l, Fight f, int i, ServerPlayer p) {
        long now = l.getGameTime();
        if (now < f.ready[i]) {
            p.displayClientMessage(Component.translatable("ctccore.sky.arena.recharging", (f.ready[i] - now + 19) / 20), true);
            return;
        }
        Mob b = boss(l, f);
        if (b == null) return;
        f.ready[i] = now + (f.overclock ? 420 : 520);
        lit(l, f, i, false);
        Vec3 at = Vec3.atCenterOf(f.seals.get(i)).add(0, 0.6, 0), to = b.position().add(0, b.getBbHeight() * 0.6, 0);
        Fx.shot(l, Fx.Shape.BEAM, at, to, 0.5f, f.trial.color, 14);
        sound(l, at, SoundEvents.BEACON_POWER_SELECT, 1.6f, 1.4f);
        switch (f.trial) {
            case OBSERVATORY, SPIRE -> stagger(l, f, b, 50);
            case BASTION -> {   // the flood tears his shell off
                f.shellOff = now + 200;
                Omen.cast(l, f, null, Shape.WAVE, at.subtract(0, 1.1, 0), 14, 22, 0, Omen.SAFE, 1, null, q -> { }, null);
                tell(l, f, "SHELL BROKEN", 0x7FFFF0);
            }
            case ORRERY -> {    // light and dark let go of everybody
                f.polarity.clear();
                stagger(l, f, b, 40);
            }
            case CATHEDRAL -> { // time runs back: what was coming never comes
                Omen.cancel(f);
                f.busy = false;
                f.next = now + 50;
                f.rewind.clear();
                for (ServerPlayer q : players(l, f)) q.heal(6);
                stagger(l, f, b, 30);
                tell(l, f, "TIME TURNED BACK", 0xD8B0FF);
            }
        }
    }

    private static void stagger(ServerLevel l, Fight f, Mob b, int ticks) {
        long now = l.getGameTime();
        f.stunned = now + ticks;
        f.weak = now + ticks + 60;
        Omen.play(b, Move.STAGGER, ticks);
        tell(l, f, "STAGGERED", 0xFFE08A);
    }

    private static void lit(ServerLevel l, Fight f, int i, boolean on) {
        l.setBlock(f.seals.get(i), Blocks.WAXED_OXIDIZED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, on), 3);
    }

    // ------------------------------------------------------------------ mobs

    /** What the look (client/SkyMobRenderer) goes by is the name; the vanilla mob under it does the walking. */
    private static Mob minion(ServerLevel l, Fight f, boolean second) {
        Trial t = f.trial;
        EntityType<? extends Mob> type = !second ? t == Trial.SPIRE ? EntityType.SPIDER : EntityType.HUSK
                : switch (t) {
                    case OBSERVATORY, CATHEDRAL -> EntityType.VEX;
                    case SPIRE -> EntityType.HUSK;
                    default -> EntityType.SKELETON;
                };
        if (t == Trial.OBSERVATORY && !second) type = EntityType.SKELETON;
        Mob m = type.create(l);
        if (m == null) return null;
        double a = l.random.nextDouble() * Math.PI * 2, r = 7 + l.random.nextDouble() * 6;
        m.moveTo(f.mid.x + Math.cos(a) * r, f.mid.y, f.mid.z + Math.sin(a) * r, l.random.nextFloat() * 360, 0);
        m.setCustomName(Component.literal(second ? t.second : t.melee));
        m.setCustomNameVisible(false);
        m.addTag(MINION);
        m.setPersistenceRequired();
        if (type == EntityType.SKELETON) {
            m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            m.setDropChance(EquipmentSlot.HEAD, 0);
            m.setDropChance(EquipmentSlot.MAINHAND, 0);
        }
        set(m, Attributes.MAX_HEALTH, (type == EntityType.VEX ? 16 : 34) * (t.tier == 3 ? 1.6 : 1) * (f.overclock ? 1.25 : 1));
        set(m, Attributes.ATTACK_DAMAGE, f.hit(t.tier == 3 ? 9 : 6));
        set(m, Attributes.FOLLOW_RANGE, 40);
        m.setHealth(m.getMaxHealth());
        f.minions.add(m.getUUID());
        l.addFreshEntity(m);
        l.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 1, m.getZ(), 12, 0.4, 0.7, 0.4, 0.02);
        return m;
    }

    private static void champion(ServerLevel l, Fight f) {
        Trial t = f.trial;
        Mob m = EntityType.VINDICATOR.create(l);
        if (m == null) return;
        m.moveTo(f.mid.x, f.mid.y + DROP, f.mid.z, 0, 0);
        m.setNoAi(true);
        m.setNoGravity(true);
        m.setInvulnerable(true);
        m.setCustomName(Component.literal(t.boss));
        m.setCustomNameVisible(false);
        m.addTag(BOSS);
        m.setPersistenceRequired();
        m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        m.setDropChance(EquipmentSlot.MAINHAND, 0);
        double hp = t.hp * (f.overclock ? 1.25 : 1) * (1 + 0.4 * Math.max(0, players(l, f).size() - 1));
        f.soak = (float) Math.max(1, hp / 1000);   // 3.4: the attribute ends at 1024, the rest makes every hit smaller
        hp = Math.min(1000, hp);
        set(m, Attributes.MAX_HEALTH, hp);
        m.getPersistentData().putInt("ctcTier", t.tier);
        set(m, Attributes.ARMOR, t.armor);
        set(m, Attributes.ATTACK_DAMAGE, f.hit(t.dmg));
        set(m, Attributes.KNOCKBACK_RESISTANCE, 0.8);
        set(m, Attributes.FOLLOW_RANGE, 48);
        set(m, Attributes.SCALE, t.tier == 3 ? 1.45 : 1.2);
        set(m, Attributes.STEP_HEIGHT, 1.1);
        m.setHealth((float) hp);
        f.boss = m.getUUID();
        l.addFreshEntity(m);
        f.phase = 2;
        long now = l.getGameTime();
        f.landing = now + ENTRANCE;
        f.next = now + ENTRANCE + 60;
        f.summon = now + 500;
        for (int i = 0; i < 4; i++) {
            lit(l, f, i, true);
            f.ready[i] = now;
        }
        f.bar.setName(Component.literal(t.boss));
        f.bar.setColor(f.overclock ? BossEvent.BossBarColor.PURPLE : t.tier == 3 ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.BLUE);
        f.bar.setOverlay(BossEvent.BossBarOverlay.PROGRESS);
        Omen.play(m, Move.CAST, ENTRANCE);
        Fx.at(l, Fx.Shape.PILLAR, f.mid, 2.4f, t.color, ENTRANCE);
        Fx.at(l, Fx.Shape.IMPLODE, f.mid.add(0, 0.2, 0), 16, t.color, ENTRANCE);
        sound(l, f.mid, SoundEvents.BEACON_ACTIVATE, 3f, 0.5f);
        sound(l, f.mid, SoundEvents.WARDEN_SONIC_CHARGE, 2f, 0.6f);
        for (ServerPlayer p : players(l, f)) {
            p.sendSystemMessage(Component.translatable("ctccore.sky.high.counter." + t.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.AQUA));
        }
    }

    private static final int ENTRANCE = 64, DROP = 16;

    /** The champion sinks out of the sky while the four lenses feed him with light. */
    private static void descend(ServerLevel l, Fight f, Mob b, long now) {
        double k = Math.max(0, (f.landing - now) / (double) ENTRANCE);
        b.setNoAi(true);
        b.setPos(f.mid.x, f.mid.y + DROP * k * k, f.mid.z);
        b.setYRot((float) (k * 540));
        b.setYBodyRot(b.getYRot());
        b.setYHeadRot(b.getYRot());
        b.hurtMarked = true;
        long t = ENTRANCE - (f.landing - now);
        if (t % 10 == 0) {
            BlockPos s = f.seals.get((int) (t / 10) % 4);
            Fx.shot(l, Fx.Shape.BEAM, Vec3.atCenterOf(s), b.position().add(0, b.getBbHeight() * 0.5, 0), 0.7f, f.trial.color, 16);
            Fx.at(l, Fx.Shape.RING, f.mid.add(0, 0.1, 0), (float) (4 + 10 * k), f.trial.color, 14);
            sound(l, f.mid, SoundEvents.NOTE_BLOCK_BELL.value(), 2f, (float) (0.6 + 0.8 * (1 - k)));
        }
        l.sendParticles(dust(f.trial.color, 2f), b.getX(), b.getY() + 1, b.getZ(), 8, 0.7, 1, 0.7, 0);
        if (now >= f.landing) land(l, f, b);
    }

    private static void land(ServerLevel l, Fight f, Mob b) {
        f.landing = 0;
        b.setPos(f.mid.x, f.mid.y, f.mid.z);
        b.setNoGravity(false);
        b.setInvulnerable(false);
        Omen.play(b, Move.ROAR, 40);
        for (int i = 0; i < 3; i++) Fx.at(l, Fx.Shape.RING, f.mid.add(0, 0.1 + i * 0.7, 0), 20 - i * 5, f.trial.color, 26 + i * 4);
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, f.mid.x, f.mid.y + 0.5, f.mid.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, f.mid.x + Math.cos(a) * 3, f.mid.y + 0.2, f.mid.z + Math.sin(a) * 3, 0, Math.cos(a), 0.05, Math.sin(a), 0.35);
        }
        sound(l, f.mid, SoundEvents.WARDEN_ROAR, 3f, f.trial.tier == 3 ? 0.8f : 1.2f);
        sound(l, f.mid, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.6f);
        for (ServerPlayer p : players(l, f)) {
            Momentum.burst(p, null, f.trial.boss.toUpperCase(java.util.Locale.ROOT), f.trial.color & 0xFFFFFF, 8);
            if (p.position().distanceTo(f.mid) < 7) push(p, f.mid, 0.9, 0.45);   // out from under his feet
        }
    }

    private static void set(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        var i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    // ------------------------------------------------------------------ the loop

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel l = event.getServer().getLevel(SkyWorld.DIM);
        if (l == null) return;
        long now = l.getGameTime();
        for (Fight f : FIGHTS) if (f != null) tick(l, f, now);
        if (now % 20 == 0) for (ServerPlayer p : l.players()) for (Trial t : Trial.values()) {   // a light over what you have not beaten yet
            BlockPos c = t.centre();
            if (p.distanceToSqr(Vec3.atCenterOf(c)) > 320 * 320 || SkyRewards.hasCleared(l, p.getUUID(), t.index())) continue;
            ParticleOptions light = dust(t.color, 2.5f);
            for (int y = 30; y < 110; y += 3) l.sendParticles(p, light, true, c.getX() + 0.5, c.getY() + y, c.getZ() + 0.5, 1, 0.05, 0.5, 0.05, 0);
        }
    }

    private static void tick(ServerLevel l, Fight f, long now) {
        List<ServerPlayer> ps = players(l, f);
        if (!ps.isEmpty()) f.seen = now;
        if (now - f.seen > 600) {
            end(l, f, false);
            return;
        }
        for (ServerPlayer p : l.players()) if (ps.contains(p)) f.bar.addPlayer(p); else f.bar.removePlayer(p);
        f.minions.removeIf(id -> !(l.getEntity(id) instanceof LivingEntity e) || !e.isAlive());
        if (f.phase == 1) {
            int left = 0;
            for (BlockPos s : f.seals) if (l.getBlockState(s).is(Blocks.OXIDIZED_COPPER_BULB)) {
                left++;
                if (now % 10 == 0) l.sendParticles(dust(f.trial.color, 1.4f), s.getX() + 0.5, s.getY() + 1.2, s.getZ() + 0.5, 6, 0.3, 0.4, 0.3, 0);
            }
            f.bar.setProgress(left / 4f);
            if (left == 0) champion(l, f);
            return;
        }
        Mob b = boss(l, f);
        if (b == null || !b.isAlive()) return;
        f.bar.setProgress(b.getHealth() / b.getMaxHealth());
        if (f.landing > 0) {
            descend(l, f, b, now);
            return;
        }
        if (now % 20 == 0) for (int i = 0; i < 4; i++) {
            boolean ready = now >= f.ready[i];
            if (l.getBlockState(f.seals.get(i)).getValue(CopperBulbBlock.LIT) != ready) lit(l, f, i, ready);
        }
        // pushed over the edge or up a wall: back to the middle
        if (b.position().distanceToSqr(f.mid) > (RADIUS + 5) * (RADIUS + 5) || b.getY() < f.mid.y - 4 || b.getY() > f.mid.y + 7) b.teleportTo(f.mid.x, f.mid.y, f.mid.z);
        passive(l, f, b, ps, now);
        boolean still = now < f.stunned || f.busy;
        b.setNoAi(still);
        if (now < f.weak && now % 6 == 0) l.sendParticles(ParticleTypes.CRIT, b.getX(), b.getY() + 1.4, b.getZ(), 6, 0.5, 0.8, 0.5, 0.1);
        if (now < f.stunned || ps.isEmpty()) return;
        if (!f.overdrive && b.getHealth() < b.getMaxHealth() * 0.5f && !f.busy) {
            f.overdrive = true;
            ultimate(l, f, b, ps);
            return;
        }
        if (now >= f.summon && !f.busy) {
            f.summon = now + f.ticks(800);
            for (int i = 0; i < 2 && f.minions.size() < 4; i++) minion(l, f, i == 1);
        }
        if (now < f.next || f.busy) return;
        ServerPlayer target = ps.get(l.random.nextInt(ps.size()));
        b.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        b.setYBodyRot(b.getYRot());
        int pause = switch (f.trial) {
            case OBSERVATORY -> cartographer(l, f, b, ps, target);
            case BASTION -> marshal(l, f, b, ps, target);
            case ORRERY -> regent(l, f, b, ps, target);
            case SPIRE -> tempest(l, f, b, ps, target);
            case CATHEDRAL -> horologist(l, f, b, ps, target);
        };
        f.step++;
        f.next = now + f.ticks(pause);
    }

    // ------------------------------------------------------------------ building bricks

    private static void cast(ServerLevel l, Fight f, Mob b, Shape s, Vec3 at, double a, double w, double yaw, int warn, double dmg, Consumer<ServerPlayer> also, Runnable then) {
        Omen.cast(l, f, b, s, new Vec3(at.x, f.mid.y, at.z), a, w, yaw, Omen.DANGER, warn, null, p -> {
            p.hurt(b.damageSources().mobAttack(b), f.hit(dmg));
            if (also != null) also.accept(p);
        }, then);
    }

    private static void circle(ServerLevel l, Fight f, Mob b, Vec3 at, double r, int warn, double dmg, ParticleOptions burst, SoundEvent snd) {
        cast(l, f, b, Shape.CIRCLE, at, r, 0, 0, warn, dmg, null, () -> {
            l.sendParticles(burst, at.x, f.mid.y + 0.6, at.z, (int) (14 + r * 6), r * 0.35, 0.5, r * 0.35, 0.08);
            Fx.at(l, Fx.Shape.RING, new Vec3(at.x, f.mid.y, at.z), (float) r, f.trial.color, 10);
            if (snd != null) sound(l, at, snd, 0.9f, 0.9f + l.random.nextFloat() * 0.3f);
        });
    }

    private static void later(ServerLevel l, Fight f, int ticks, Runnable r) {
        Omen.later(l, f, ticks, r);
    }

    /** The boss stands still and acts until then. */
    private static void act(ServerLevel l, Fight f, Mob b, Move move, int windUp, int hold) {
        f.busy = true;
        Omen.play(b, move, windUp);
        later(l, f, hold, () -> f.busy = false);
    }

    private static void push(ServerPlayer p, Vec3 from, double side, double up) {
        Vec3 d = p.position().subtract(from).multiply(1, 0, 1);
        d = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(side);
        p.setDeltaMovement(d.x, up, d.z);
        p.hurtMarked = true;
    }

    private static Vec3 spot(ServerLevel l, Fight f, double max) {
        double a = l.random.nextDouble() * Math.PI * 2, r = Math.sqrt(l.random.nextDouble()) * max;
        return f.mid.add(Math.cos(a) * r, 0, Math.sin(a) * r);
    }

    private static double yaw(Vec3 from, Vec3 to) {
        return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static void jumpTo(ServerLevel l, Mob b, Vec3 to) {
        Fx.at(l, Fx.Shape.IMPLODE, b.position().add(0, 0.2, 0), 3, 0xFFFFFFFF, 10);
        b.teleportTo(to.x, to.y, to.z);
        Fx.at(l, Fx.Shape.RING, to, 4, 0xFFFFFFFF, 12);
        sound(l, to, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.7f);
    }

    // ------------------------------------------------------------------ Star Cartographer

    private static int cartographer(ServerLevel l, Fight f, Mob b, List<ServerPlayer> ps, ServerPlayer t) {
        switch (f.step % (f.overdrive ? 5 : 4)) {
            case 0 -> {   // Starfall: three stars after every player
                act(l, f, b, Move.CAST, 30, 45);
                sound(l, b.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 2f, 0.6f);
                for (int i = 0; i < 3; i++) later(l, f, 1 + i * 11, () -> {
                    for (ServerPlayer p : players(l, f)) star(l, f, b, p.position(), 2.8, 30, 8);
                });
                return 85;
            }
            case 1 -> {   // Constellation: lines between five stars
                act(l, f, b, Move.POINT, 40, 50);
                List<Vec3> star = new ArrayList<>();
                for (int i = 0; i < 6; i++) star.add(i == 0 ? t.position() : spot(l, f, 18));
                for (int i = 0; i < 5; i++) {
                    Vec3 p = star.get(i), q = star.get(i + 1);
                    int n = i;
                    later(l, f, 1 + i * 4, () -> cast(l, f, b, Shape.LINE, p, p.distanceTo(q), 2.2, yaw(p, q), 40, 9, null, () -> {
                        Fx.shot(l, Fx.Shape.BEAM, new Vec3(p.x, f.mid.y + 0.4, p.z), new Vec3(q.x, f.mid.y + 0.4, q.z), 1.1f, f.trial.color, 12);
                        sound(l, p, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5f, 0.7f + n * 0.1f);
                    }));
                }
                return 95;
            }
            case 2 -> {   // Void Lens: first out, then in
                act(l, f, b, Move.SPIN, 34, 66);
                Vec3 c = b.position();
                cast(l, f, b, Shape.CIRCLE, c, 7, 0, 0, 34, 10, p -> push(p, c, 0.6, 0.35), () -> {
                    Fx.at(l, Fx.Shape.SPHERE, c.add(0, 1, 0), 7, f.trial.color, 12);
                    sound(l, c, SoundEvents.WARDEN_SONIC_BOOM, 0.8f, 1.4f);
                    cast(l, f, b, Shape.DONUT, c, 6, 24, 0, 28, 10, null, () -> Fx.at(l, Fx.Shape.RING, c, 24, f.trial.color, 14));
                });
                return 100;
            }
            case 3 -> {   // Comet: a dash through everybody
                dash(l, f, b, t, 10, 3);
                return 80;
            }
            default -> {  // Orrery: three pairs of blades that turn
                act(l, f, b, Move.SWEEP, 26, 75);
                Vec3 c = b.position();
                double y0 = yaw(c, t.position());
                for (int i = 0; i < 4; i++) {
                    int n = i;
                    later(l, f, 1 + i * 13, () -> {
                        for (int k = 0; k < 3; k++) cast(l, f, b, Shape.CONE, c, 20, 18, y0 + k * 120 + n * 34, 26, 8, null, null);
                        sound(l, c, SoundEvents.TRIDENT_RIPTIDE_1.value(), 1f, 0.7f + n * 0.12f);
                    });
                }
                return 110;
            }
        }
    }

    private static void star(ServerLevel l, Fight f, Mob b, Vec3 at, double r, int warn, double dmg) {
        circle(l, f, b, at, r, warn, dmg, ParticleTypes.END_ROD, SoundEvents.FIREWORK_ROCKET_BLAST);
        later(l, f, Math.max(1, warn - 7), () -> Fx.shot(l, Fx.Shape.BEAM, at.add(3, 16, 2), new Vec3(at.x, f.mid.y, at.z), 0.7f, f.trial.color, 9));
    }

    /** Aim, then cross the arena along the line. */
    private static void dash(ServerLevel l, Fight f, Mob b, ServerPlayer t, double dmg, double width) {
        Vec3 from = b.position(), dir = t.position().subtract(from).multiply(1, 0, 1);
        Vec3 d = dir.lengthSqr() < 0.1 ? new Vec3(1, 0, 0) : dir.normalize();
        double len = 6;
        while (len < 26 && from.add(d.scale(len + 1)).distanceTo(new Vec3(f.mid.x, from.y, f.mid.z)) < RADIUS - 1) len++;
        Vec3 to = from.add(d.scale(len));
        act(l, f, b, Move.LEAP, 26, 34);
        cast(l, f, b, Shape.LINE, from, len, width, yaw(from, to), 26, dmg, p -> push(p, p.position().subtract(d), 0.4, 0.5), () -> {
            b.teleportTo(to.x, f.mid.y, to.z);
            Fx.shot(l, Fx.Shape.BEAM, from.add(0, 1, 0), to.add(0, 1, 0), 1.6f, f.trial.color, 12);
            sound(l, to, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.4f, 0.9f);
        });
    }

    // ------------------------------------------------------------------ Tide Marshal

    private static int marshal(ServerLevel l, Fight f, Mob b, List<ServerPlayer> ps, ServerPlayer t) {
        switch (f.step % 5) {
            case 0 -> {   // Tidal Wave: jump over it
                act(l, f, b, Move.SLAM, 26, 36);
                for (int i = 0; i < (f.overdrive ? 3 : 1); i++) wave(l, f, b, b.position(), 26 + i * 18, 9);
                return 95;
            }
            case 1 -> {   // Harpoon: pulls whoever it hits to him
                act(l, f, b, Move.POINT, 26, 32);
                Vec3 from = b.position();
                double y = yaw(from, t.position());
                for (int k = f.overdrive ? -1 : 0; k <= (f.overdrive ? 1 : 0); k++) {
                    double yy = y + k * 28;
                    Vec3 d = Vec3.directionFromRotation(0, (float) yy);
                    cast(l, f, b, Shape.LINE, from, 24, 2, yy, 26, 8, p -> push(p, p.position().add(p.position().subtract(from)), 1.5, 0.35),
                            () -> Fx.shot(l, Fx.Shape.BEAM, from.add(0, 1.2, 0), from.add(d.scale(24)).add(0, 1.2, 0), 0.6f, f.trial.color, 12));
                }
                later(l, f, 26, () -> sound(l, from, SoundEvents.TRIDENT_THROW.value(), 1.6f, 0.7f));
                return 70;
            }
            case 2 -> {   // Geysers
                act(l, f, b, Move.CAST, 32, 40);
                for (ServerPlayer p : ps) geyser(l, f, b, p.position());
                for (int i = 0; i < (f.overdrive ? 11 : 7); i++) geyser(l, f, b, spot(l, f, 19));
                return 80;
            }
            case 3 -> {   // Whirlpool: pulls in, then the slam
                act(l, f, b, Move.SPIN, 45, 70);
                Vec3 c = b.position();
                Fx.at(l, Fx.Shape.VORTEX, c.add(0, 0.5, 0), 9, f.trial.color, 50);
                sound(l, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 2f, 0.6f);
                for (int i = 0; i < 22; i++) later(l, f, 1 + i * 2, () -> {
                    for (ServerPlayer p : players(l, f)) if (p.distanceToSqr(c) < 18 * 18) {
                        Vec3 d = c.subtract(p.position()).multiply(1, 0, 1).normalize().scale(p.isShiftKeyDown() ? 0.05 : 0.11);
                        p.push(d.x, 0, d.z);
                        p.hurtMarked = true;
                    }
                });
                cast(l, f, b, Shape.CIRCLE, c, 7.5, 0, 0, 52, 13, p -> push(p, c, 1, 0.8), () -> splash(l, f, c, 7));
                return 115;
            }
            default -> {  // Undertow: half the arena, then the other half
                act(l, f, b, Move.SWEEP, 32, 72);
                double y = yaw(b.position(), t.position());
                Vec3 c = b.position();
                cast(l, f, b, Shape.CONE, c, 24, 90, y, 32, 11, p -> push(p, c, 0.9, 0.4), () -> {
                    splash(l, f, c.add(Vec3.directionFromRotation(0, (float) y).scale(7)), 5);
                    cast(l, f, b, Shape.CONE, c, 24, 90, y + 180, 26, 11, p -> push(p, c, 0.9, 0.4), () -> splash(l, f, c.add(Vec3.directionFromRotation(0, (float) y + 180).scale(7)), 5));
                });
                return 110;
            }
        }
    }

    private static void wave(ServerLevel l, Fight f, Mob b, Vec3 at, int warn, double dmg) {
        Omen.cast(l, f, b, Shape.WAVE, new Vec3(at.x, f.mid.y, at.z), 26, 46, 0, 0xFF6FE8FF, warn, null, p -> {
            p.hurt(b.damageSources().mobAttack(b), f.hit(dmg));
            push(p, at, 0.9, 0.45);
        }, null);
        later(l, f, warn, () -> {
            splash(l, f, at, 2);
            sound(l, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2f, 0.5f);
        });
    }

    private static void splash(ServerLevel l, Fight f, Vec3 at, double r) {
        l.sendParticles(ParticleTypes.SPLASH, at.x, f.mid.y + 0.5, at.z, 120, r, 0.6, r, 0.3);
        l.sendParticles(ParticleTypes.BUBBLE_POP, at.x, f.mid.y + 0.7, at.z, 50, r, 0.8, r, 0.1);
        sound(l, at, SoundEvents.GENERIC_SPLASH, 1.5f, 0.6f);
    }

    private static void geyser(ServerLevel l, Fight f, Mob b, Vec3 at) {
        cast(l, f, b, Shape.CIRCLE, at, 2.4, 0, 0, 32, 7, p -> p.setDeltaMovement(p.getDeltaMovement().x, 1.05, p.getDeltaMovement().z), () -> {
            for (int i = 0; i < 6; i++) l.sendParticles(dust(0xFF8FE8FF, 2.2f), at.x, f.mid.y + i * 0.9, at.z, 6, 0.4, 0.3, 0.4, 0);
            l.sendParticles(ParticleTypes.SPLASH, at.x, f.mid.y + 2, at.z, 40, 0.6, 1.6, 0.6, 0.2);
            sound(l, at, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.4f, 0.8f);
        });
    }

    // ------------------------------------------------------------------ Eclipse Regent

    /** The bright half of the floor lies in the north. */
    private static final double DAY = 180;

    private static int regent(ServerLevel l, Fight f, Mob b, List<ServerPlayer> ps, ServerPlayer t) {
        switch (f.step % 5) {
            case 0 -> {   // Daybreak / Nightfall: one half of the floor burns, in Overdrive the other follows
                boolean day = l.random.nextBoolean();
                act(l, f, b, Move.CAST, 44, 60);
                half(l, f, b, day, 44);
                if (f.overdrive) later(l, f, 46, () -> half(l, f, b, !day, 26));
                return f.overdrive ? 105 : 85;
            }
            case 1 -> {   // Sunspears
                act(l, f, b, Move.POINT, 26, 40);
                Vec3 c = b.position();
                double y = yaw(c, t.position());
                for (int k = -2; k <= 2; k++) {
                    double yy = y + k * 24;
                    int n = Math.abs(k);
                    later(l, f, 1 + n * 7, () -> cast(l, f, b, Shape.LINE, c, 24, 2, yy, 26, 9, p -> p.igniteForSeconds(3), () -> {
                        Fx.shot(l, Fx.Shape.BEAM, c.add(0, 1, 0), c.add(Vec3.directionFromRotation(0, (float) yy).scale(24)).add(0, 1, 0), 0.9f, 0xFFFFD060, 10);
                        if (n == 0) sound(l, c, SoundEvents.BLAZE_SHOOT, 1.6f, 0.7f);
                    }));
                }
                return 85;
            }
            case 2 -> {   // Crescent: the moon takes the middle or the rim
                act(l, f, b, Move.SPIN, 34, 44);
                Vec3 c = b.position();
                boolean in = l.random.nextBoolean();
                cast(l, f, b, in ? Shape.CIRCLE : Shape.DONUT, c, in ? 9 : 6, 24, 0, 34, 11, null, () -> {
                    Fx.at(l, Fx.Shape.RING, c, in ? 9 : 24, 0xFFB080FF, 14);
                    sound(l, c, SoundEvents.WARDEN_SONIC_BOOM, 0.9f, 1.1f);
                });
                return 75;
            }
            case 3 -> {   // Polarity: everybody belongs to the sun or the moon and has to stand on that half
                act(l, f, b, Move.ROAR, 40, 50);
                f.polarity.clear();
                boolean flip = l.random.nextBoolean();
                for (ServerPlayer p : ps) {
                    flip = !flip;
                    f.polarity.put(p.getUUID(), flip);
                    Momentum.burst(p, null, flip ? "SUN: STAND ON THE LIGHT" : "MOON: STAND ON THE DARK", flip ? 0xFFD060 : 0xB080FF, 1);
                }
                for (int i = 1; i <= 5; i++) {
                    int left = 5 - i;
                    later(l, f, i * 20, () -> polarity(l, f, b, left));
                }
                return 125;
            }
            default -> {
                dash(l, f, b, t, 11, 3.4);
                return 70;
            }
        }
    }

    private static boolean lightSide(Fight f, ServerPlayer p) {
        return p.getZ() < f.mid.z;
    }

    private static void half(ServerLevel l, Fight f, Mob b, boolean day, int warn) {
        tell(l, f, day ? "DAYBREAK: GO TO THE DARK SIDE" : "NIGHTFALL: GO TO THE LIGHT SIDE", day ? 0xFFD060 : 0xB080FF);
        cast(l, f, b, Shape.CONE, f.mid, RADIUS + 1.5, 90, day ? DAY : DAY + 180, warn, 14, null, () -> {
            Vec3 at = f.mid.add(0, 0, day ? -11 : 11);
            l.sendParticles(day ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.6, at.z, 220, 9, 0.6, 4.5, 0.06);
            sound(l, at, day ? SoundEvents.FIRECHARGE_USE : SoundEvents.WITHER_SHOOT, 2f, 0.6f);
        });
    }

    private static void polarity(ServerLevel l, Fight f, Mob b, int left) {
        for (ServerPlayer p : players(l, f)) {
            Boolean sun = f.polarity.get(p.getUUID());
            if (sun == null) continue;
            boolean good = lightSide(f, p) == sun;
            if (left > 0) {
                p.displayClientMessage(Component.literal((sun ? "Sun" : "Moon") + "  " + left + (good ? "  You are safe here" : "  Wrong side!")).withStyle(good ? ChatFormatting.GREEN : ChatFormatting.RED), true);
                l.sendParticles(dust(sun ? 0xFFFFD060 : 0xFFB080FF, 1.6f), p.getX(), p.getY() + 2.4, p.getZ(), 8, 0.2, 0.1, 0.2, 0);
            } else if (!good) {
                Omen.strike(b, p, f.hit(14));
                Fx.at(l, Fx.Shape.PILLAR, p.position(), 1.2f, sun ? 0xFFB080FF : 0xFFFFD060, 14);
            } else l.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 10, 0.4, 0.6, 0.4, 0);
        }
        if (left == 0) f.polarity.clear();
    }

    // ------------------------------------------------------------------ Tempest Engine

    private static int tempest(ServerLevel l, Fight f, Mob b, List<ServerPlayer> ps, ServerPlayer t) {
        switch (f.step % 5) {
            case 0 -> {   // Chain Lightning: keep away from each other
                act(l, f, b, Move.CAST, 60, 66);
                tell(l, f, ps.size() > 1 ? "LIGHTNING: SPREAD OUT" : "LIGHTNING: GET READY", 0x9FF0FF);
                for (ServerPlayer p : ps) Omen.cast(l, f, b, Shape.CIRCLE, new Vec3(p.getX(), f.mid.y, p.getZ()), 4.5, 0, 0, 0xFF6FD8FF, 60, p, q -> q.hurt(b.damageSources().mobAttack(b), f.hit(q == p ? 6 : 12)), () -> {
                    Fx.shot(l, Fx.Shape.BOLT, p.position().add(0, 22, 0), p.position(), 0.8f, f.trial.color, 14);
                    sound(l, p.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2f, 1.2f);
                });
                return 95;
            }
            case 1 -> {   // Rotor: two beams that turn around it; walk with them
                act(l, f, b, Move.SPIN, 24, 132);
                Vec3 c = f.mid;
                b.teleportTo(c.x, c.y, c.z);
                double y0 = yaw(c, t.position()) + 45, turn = l.random.nextBoolean() ? 5.5 : -5.5;
                int arms = f.overdrive ? 4 : 2;
                for (int i = 0; i < 26; i++) {
                    int n = i;
                    later(l, f, 1 + i * 4, () -> {
                        for (int k = 0; k < arms; k++) {
                            double yy = y0 + n * turn + k * 360.0 / arms;
                            Vec3 end = c.add(Vec3.directionFromRotation(0, (float) yy).scale(22));
                            cast(l, f, b, Shape.LINE, c, 22, 1.6, yy, 18, 7, p -> push(p, c, 0.3, 0.25), () -> Fx.shot(l, Fx.Shape.BEAM, c.add(0, 0.8, 0), end.add(0, 0.8, 0), 0.7f, f.trial.color, 5));
                        }
                        if (n % 3 == 0) sound(l, c, SoundEvents.BEACON_AMBIENT, 2f, 1.8f);
                    });
                }
                return 165;
            }
            case 2 -> {   // Magnet: everybody is dragged in, then the shock
                act(l, f, b, Move.ROAR, 40, 62);
                Vec3 c = b.position();
                Fx.at(l, Fx.Shape.IMPLODE, c.add(0, 0.2, 0), 20, f.trial.color, 40);
                for (int i = 0; i < 18; i++) later(l, f, 1 + i * 2, () -> {
                    for (ServerPlayer p : players(l, f)) {
                        Vec3 d = c.subtract(p.position()).multiply(1, 0, 1).normalize().scale(p.isShiftKeyDown() ? 0.07 : 0.15);
                        p.push(d.x, 0, d.z);
                        p.hurtMarked = true;
                    }
                });
                cast(l, f, b, Shape.CIRCLE, c, 8, 0, 0, 52, 15, p -> push(p, c, 1.2, 0.7), () -> {
                    Fx.at(l, Fx.Shape.SPHERE, c.add(0, 1, 0), 8, f.trial.color, 14);
                    sound(l, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f, 1.3f);
                });
                return 105;
            }
            case 3 -> {   // Static Field: a board of sparks, black squares first, then white
                act(l, f, b, Move.SLAM, 34, 78);
                for (int turn = 0; turn < 2; turn++) {
                    int n = turn;
                    later(l, f, 1 + turn * 30, () -> {
                        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                            if ((x + z & 1) != n || Math.hypot(x, z) * 6 > 20) continue;
                            circle(l, f, b, f.mid.add(x * 6, 0, z * 6), 3.1, 34, 10, ParticleTypes.ELECTRIC_SPARK, (x + z) % 4 == 0 ? SoundEvents.FIREWORK_ROCKET_TWINKLE : null);
                        }
                    });
                }
                return 115;
            }
            default -> {
                dash(l, f, b, t, 13, 3.6);
                if (f.overdrive) later(l, f, 36, () -> {
                    List<ServerPlayer> now = players(l, f);
                    if (!now.isEmpty()) dash(l, f, b, now.get(l.random.nextInt(now.size())), 13, 3.6);
                });
                return f.overdrive ? 100 : 65;
            }
        }
    }

    // ------------------------------------------------------------------ Grand Horologist

    private static int horologist(ServerLevel l, Fight f, Mob b, List<ServerPlayer> ps, ServerPlayer t) {
        switch (f.step % 6) {
            case 0 -> {   // The Hours: sectors light up one after the other and go off in the same order
                act(l, f, b, Move.CAST, 40, 90);
                List<Integer> hours = new ArrayList<>();
                for (int i = 0; i < 12; i++) hours.add(i);
                java.util.Collections.shuffle(hours, new java.util.Random(l.random.nextLong()));
                int n = f.overdrive ? 9 : 7;
                for (int i = 0; i < n; i++) {
                    int h = hours.get(i), k = i;
                    later(l, f, 1 + i * 7, () -> {
                        cast(l, f, b, Shape.CONE, f.mid, RADIUS + 0.5, 15, h * 30, 46, 12, null, () -> {
                            Vec3 d = Vec3.directionFromRotation(0, h * 30f);
                            Fx.shot(l, Fx.Shape.BEAM, f.mid.add(0, 0.5, 0), f.mid.add(d.scale(22)).add(0, 0.5, 0), 1.8f, f.trial.color, 10);
                        });
                        sound(l, f.mid, SoundEvents.NOTE_BLOCK_CHIME.value(), 2f, 0.6f + k * 0.1f);
                    });
                }
                return 135;
            }
            case 1 -> {   // Rewind: in four seconds you are back where you stand now; run out of what falls there first (3.4: it used to fall after the jump back)
                act(l, f, b, Move.SPIN, 30, 40);
                f.rewind.clear();
                tell(l, f, "REWIND: REMEMBER THIS SPOT", 0xD8B0FF);
                for (ServerPlayer p : ps) {
                    Vec3 at = p.position();
                    f.rewind.put(p.getUUID(), at);
                    Omen.cast(l, f, null, Shape.CIRCLE, new Vec3(at.x, f.mid.y, at.z), 1.2, 0, 0, 0xFFC58CFF, 80, null, q -> { }, null);
                }
                Vec3 danger = t.position();
                later(l, f, 30, () -> circle(l, f, b, danger, 7, 42, 15, ParticleTypes.REVERSE_PORTAL, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value()));
                later(l, f, 80, () -> {
                    for (ServerPlayer p : players(l, f)) {
                        Vec3 at = f.rewind.remove(p.getUUID());
                        if (at == null) continue;
                        Fx.at(l, Fx.Shape.IMPLODE, p.position().add(0, 0.2, 0), 3, f.trial.color, 10);
                        p.teleportTo(at.x, at.y, at.z);
                        p.setDeltaMovement(Vec3.ZERO);
                        p.hurtMarked = true;
                        sound(l, at, SoundEvents.ENDERMAN_TELEPORT, 1f, 1.5f);
                    }
                });
                return 130;
            }
            case 2 -> {   // Pendulum: a broad blade swings over the floor and back
                act(l, f, b, Move.SWEEP, 30, 84);
                double y = yaw(f.mid, t.position()) + 90;
                Vec3 along = Vec3.directionFromRotation(0, (float) y), side = Vec3.directionFromRotation(0, (float) y + 90);
                for (int i = 0; i < 7; i++) {
                    int k = i < 4 ? i : 6 - i;
                    boolean back = i >= 4;
                    later(l, f, 1 + i * 9, () -> {
                        Vec3 from = f.mid.add(side.scale((k - 1.5) * 11)).subtract(along.scale(23));
                        cast(l, f, b, Shape.LINE, from, 46, back ? 9 : 10.5, y, 30, 13, p -> push(p, p.position().subtract(back ? side.scale(-1) : side), 0.8, 0.35), () -> {
                            Fx.shot(l, Fx.Shape.BEAM, from.add(0, 2, 0), from.add(along.scale(46)).add(0, 2, 0), 2.2f, 0xFFFFD27A, 8);
                            sound(l, from.add(along.scale(23)), SoundEvents.PLAYER_ATTACK_SWEEP, 2f, 0.5f);
                        });
                    });
                }
                return 135;
            }
            case 3 -> {   // Echoes: it cuts through the arena from four sides, one after the other
                act(l, f, b, Move.LEAP, 26, 92);
                double y0 = l.random.nextDouble() * 360;
                for (int i = 0; i < 4; i++) {
                    double y = y0 + i * 100;
                    later(l, f, 1 + i * 12, () -> {
                        List<ServerPlayer> now = players(l, f);
                        Vec3 aim = now.isEmpty() ? f.mid : now.get(l.random.nextInt(now.size())).position();
                        Vec3 d = Vec3.directionFromRotation(0, (float) y), from = new Vec3(aim.x, f.mid.y, aim.z).subtract(d.scale(18));
                        l.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.2, from.z, 40, 0.3, 0.9, 0.3, 0.05);
                        cast(l, f, b, Shape.LINE, from, 36, 3, y, 34, 12, null, () -> {
                            Fx.shot(l, Fx.Shape.BEAM, from.add(0, 1.2, 0), from.add(d.scale(36)).add(0, 1.2, 0), 1.2f, f.trial.color, 10);
                            sound(l, aim, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.7f);
                        });
                    });
                }
                return 125;
            }
            case 4 -> {   // Second hand: in, out, in
                act(l, f, b, Move.SLAM, 30, 88);
                Vec3 c = b.position();
                boolean first = l.random.nextBoolean();
                for (int i = 0; i < 3; i++) {
                    boolean in = i % 2 == 0 == first;
                    later(l, f, 1 + i * 24, () -> cast(l, f, b, in ? Shape.CIRCLE : Shape.DONUT, c, in ? 8 : 7, 26, 0, 30, 13, null, () -> {
                        Fx.at(l, Fx.Shape.RING, c, in ? 8 : 24, f.trial.color, 12);
                        sound(l, c, SoundEvents.BELL_BLOCK, 2f, in ? 0.7f : 1f);
                    }));
                }
                return 125;
            }
            default -> {
                dash(l, f, b, t, 13, 3.6);
                return 70;
            }
        }
    }

    // ------------------------------------------------------------------ the great attack at half health

    private static void ultimate(ServerLevel l, Fight f, Mob b, List<ServerPlayer> ps) {
        jumpTo(l, b, f.mid);
        f.busy = true;
        Omen.cancel(f);
        f.bar.setColor(BossEvent.BossBarColor.RED);
        long now = l.getGameTime();
        int wait;
        Omen.play(b, Move.ROAR, 60);
        Fx.at(l, Fx.Shape.SHIELD, f.mid.add(0, 1.4, 0), 3.4f, f.trial.color, 90);
        sound(l, f.mid, SoundEvents.WITHER_SPAWN, 1f, 1.5f);
        switch (f.trial) {
            case OBSERVATORY -> {
                tell(l, f, "SUPERNOVA: RUN TO THE RIM", 0xBFD8FF);
                cast(l, f, b, Shape.CIRCLE, f.mid, 17, 0, 0, 90, 24, null, () -> {
                    Fx.at(l, Fx.Shape.SPHERE, f.mid.add(0, 1, 0), 17, f.trial.color, 20);
                    sound(l, f.mid, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.6f);
                });
                for (int i = 0; i < 12; i++) {   // and stars that chase you along it
                    double a = i * Math.PI / 6;
                    later(l, f, 100 + i * 4, () -> star(l, f, b, f.mid.add(Math.cos(a) * 19.5, 0, Math.sin(a) * 19.5), 4, 26, 10));
                }
                wait = 175;
            }
            case BASTION -> {
                tell(l, f, "DELUGE: STAND BETWEEN THE CURRENTS", 0x7FFFF0);
                double y = l.random.nextInt(2) * 90;
                Vec3 along = Vec3.directionFromRotation(0, (float) y), side = Vec3.directionFromRotation(0, (float) y + 90);
                for (int turn = 0; turn < 3; turn++) {
                    int n = turn;
                    later(l, f, 1 + turn * 40, () -> {
                        for (int k = -4; k <= 4; k++) if ((k & 1) == (n & 1)) {
                            Vec3 from = f.mid.add(side.scale(k * 5.2)).subtract(along.scale(23));
                            cast(l, f, b, Shape.LINE, from, 46, 5.2, y, n == 0 ? 70 : 40, 14, p -> push(p, p.position().subtract(along), 0.9, 0.3), () -> splash(l, f, from.add(along.scale(23)), 6));
                        }
                    });
                }
                later(l, f, 125, () -> wave(l, f, b, f.mid, 26, 9));
                wait = 190;
            }
            case ORRERY -> {
                Vec3 safe = spot(l, f, 14);
                tell(l, f, "TOTALITY: HIDE IN THE MOON'S SHADOW", 0xB080FF);
                Omen.cast(l, f, b, Shape.CIRCLE, new Vec3(safe.x, f.mid.y, safe.z), 4, 0, 0, Omen.SAFE, 100, null, p -> { }, null);
                cast(l, f, b, Shape.DONUT, safe, 4, 40, 0, 100, 26, p -> p.igniteForSeconds(5), () -> {
                    l.sendParticles(ParticleTypes.FLAME, f.mid.x, f.mid.y + 1, f.mid.z, 400, 11, 1, 11, 0.08);
                    sound(l, f.mid, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.5f);
                });
                wait = 120;
            }
            case SPIRE -> {
                tell(l, f, "OVERLOAD: STAND NEXT TO A LIT LENS", 0x9FF0FF);
                for (int i = 0; i < 4; i++) {
                    f.ready[i] = now;
                    lit(l, f, i, true);
                    Omen.cast(l, f, b, Shape.CIRCLE, Vec3.atBottomCenterOf(f.seals.get(i)), 4, 0, 0, Omen.SAFE, 110, null, p -> { }, null);
                }
                later(l, f, 110, () -> {
                    for (ServerPlayer p : players(l, f)) {
                        boolean safe = false;
                        for (BlockPos s : f.seals) if (p.position().distanceToSqr(Vec3.atBottomCenterOf(s)) < 4.6 * 4.6) safe = true;
                        if (!safe) Omen.strike(b, p, f.hit(30));
                    }
                    for (int i = 0; i < 4; i++) {
                        f.ready[i] = l.getGameTime() + 300;
                        lit(l, f, i, false);
                        Vec3 s = Vec3.atBottomCenterOf(f.seals.get(i));
                        Fx.shot(l, Fx.Shape.BOLT, s.add(0, 26, 0), s, 1.4f, f.trial.color, 22);
                    }
                    Fx.at(l, Fx.Shape.RING, f.mid, 24, f.trial.color, 20);
                    sound(l, f.mid, SoundEvents.LIGHTNING_BOLT_THUNDER, 3f, 0.9f);
                });
                wait = 130;
            }
            default -> {
                tell(l, f, "MIDNIGHT: FOLLOW THE CLOCK", 0xD8B0FF);
                for (int i = 0; i < 12; i++) {   // twelve strokes: only the opposite side is safe, and it moves on
                    int n = i;
                    later(l, f, 10 + i * 16, () -> {
                        cast(l, f, b, Shape.CONE, f.mid, RADIUS + 0.5, 125, n * 30, 34, 11, null, null);
                        sound(l, f.mid, SoundEvents.BELL_BLOCK, 3f, 0.5f);
                    });
                }
                wait = 240;
            }
        }
        Omen.play(b, Move.CAST, Math.min(120, wait));
        f.next = now + wait + 20;
        later(l, f, wait, () -> {
            f.busy = false;
            tell(l, f, "OVERDRIVE", 0xFF7A5A);
        });
    }

    private static void passive(ServerLevel l, Fight f, Mob b, List<ServerPlayer> ps, long now) {
        if (now % 4 != 0) return;
        double h = b.getBbHeight();
        switch (f.trial) {
            case OBSERVATORY -> l.sendParticles(ParticleTypes.END_ROD, b.getX(), b.getY() + h * 0.7, b.getZ(), 1, 0.7, 0.7, 0.7, 0.01);
            case BASTION -> {
                if (now < f.shellOff) l.sendParticles(ParticleTypes.FALLING_WATER, b.getX(), b.getY() + h * 0.6, b.getZ(), 4, 0.5, 0.6, 0.5, 0);
                else if (now % 12 == 0) l.sendParticles(ParticleTypes.BUBBLE_POP, b.getX(), b.getY() + h * 0.5, b.getZ(), 8, 0.8, 0.9, 0.8, 0.02);
            }
            case ORRERY -> l.sendParticles(now % 8 == 0 ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME, b.getX(), b.getY() + h, b.getZ(), 1, 0.4, 0.3, 0.4, 0.01);
            case SPIRE -> l.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.getX(), b.getY() + h * 0.7, b.getZ(), 4, 0.8, 0.9, 0.8, 0.2);
            default -> l.sendParticles(ParticleTypes.REVERSE_PORTAL, b.getX(), b.getY() + h * 0.6, b.getZ(), 2, 0.5, 0.8, 0.5, 0.02);
        }
    }

    // ------------------------------------------------------------------ damage rules, death, end

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        if (!event.getEntity().getTags().contains(BOSS) || !(event.getEntity().level() instanceof ServerLevel l)) return;
        Fight f = fightOf(event.getEntity());
        if (f == null) return;
        long now = l.getGameTime();
        if (event.getSource().getEntity() == null && !event.getSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) {
            event.setCanceled(true);   // no fall, fire or drowning
            return;
        }
        float k = now < f.weak ? 1.35f : 1;
        if (f.trial == Trial.BASTION && now >= f.shellOff) k *= 0.6f;
        if (f.busy && f.next - now > 120) k *= 0.5f;   // gathering itself for the great attack
        event.setAmount(event.getAmount() * k / f.soak);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (!event.getEntity().getTags().contains(BOSS) || !(event.getEntity().level() instanceof ServerLevel l)) return;
        Fight f = fightOf(event.getEntity());
        if (f == null) return;
        Vec3 at = event.getEntity().position();
        Fx.at(l, Fx.Shape.SPHERE, at.add(0, 1, 0), 8, f.trial.color, 26);
        Fx.at(l, Fx.Shape.PILLAR, at, 3, f.trial.color, 40);
        l.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.2, at.z, 120, 0.4, 0.6, 0.4, 0.4);
        sound(l, at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 2f, 1f);
        Object party = new Object();   // the fight's own marks are taken back in end()
        for (int i = 0; i < 9; i++) {
            int n = i;
            Omen.later(l, party, 6 + i * 7, () -> {
                double a = n * Math.PI * 2 * 0.382;
                Vec3 s = f.mid.add(Math.cos(a) * (6 + n), 0, Math.sin(a) * (6 + n));
                Fx.shot(l, Fx.Shape.BEAM, s, s.add(0, 14 + n, 0), 0.5f, f.trial.color, 14);
                Fx.at(l, Fx.Shape.SPHERE, s.add(0, 14 + n, 0), 5, n % 2 == 0 ? f.trial.color : 0xFFFFE08A, 20);
                l.sendParticles(ParticleTypes.FIREWORK, s.x, s.y + 14 + n, s.z, 60, 0.3, 0.3, 0.3, 0.3);
                sound(l, s, n % 2 == 0 ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_TWINKLE, 3f, 0.8f + n * 0.05f);
            });
        }
        for (ServerPlayer p : players(l, f)) {
            Momentum.burst(p, null, "VICTORY", 0xFFD27A, 2);
            p.sendSystemMessage(Component.translatable("ctccore.sky.arena.won", f.trial.boss).withStyle(ChatFormatting.GREEN));
            SkyRewards.rewardHigh(l, p, f.trial, f.overclock);
        }
        end(l, f, true);
    }

    static void end(ServerLevel l, Fight f, boolean won) {
        Omen.cancel(f);
        if (!won) for (ServerPlayer p : players(l, f)) p.sendSystemMessage(Component.translatable("ctccore.sky.arena.reset"));
        if (f.bar != null) f.bar.removeAllPlayers();
        for (UUID id : f.minions) if (l.getEntity(id) instanceof Entity m) m.discard();
        if (!won && f.boss != null && l.getEntity(f.boss) instanceof Entity b) b.discard();
        for (BlockPos s : f.seals) l.setBlock(s, Blocks.AIR.defaultBlockState(), 3);
        FIGHTS[f.trial.ordinal()] = null;
    }

    private static Fight fightOf(LivingEntity e) {
        for (Fight f : FIGHTS) if (f != null && e.getUUID().equals(f.boss)) return f;
        return null;
    }

    @SubscribeEvent
    public static void stale(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (event.getLevel().isClientSide() || !(e.getTags().contains(BOSS) || e.getTags().contains(MINION))) return;
        for (Fight f : FIGHTS) if (f != null && (e.getUUID().equals(f.boss) || f.minions.contains(e.getUUID()))) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void drops(BlockDropsEvent event) {
        for (Fight f : FIGHTS) if (f != null && f.seals.contains(event.getPos())) event.getDrops().clear();
    }

    @SubscribeEvent
    public static void lensBreak(BlockEvent.BreakEvent event) {
        for (Fight f : FIGHTS) if (f != null && f.phase == 2 && f.seals.contains(event.getPos())) event.setCanceled(true);
    }

    /** A seal that has to be broken right now. */
    static boolean node(BlockPos pos) {
        for (Fight f : FIGHTS) if (f != null && f.phase == 1 && f.seals.contains(pos)) return true;
        return false;
    }

    // ------------------------------------------------------------------ small things

    private static Mob boss(ServerLevel l, Fight f) {
        return f.boss != null && l.getEntity(f.boss) instanceof Mob m ? m : null;
    }

    private static List<ServerPlayer> players(ServerLevel l, Fight f) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(f.mid) <= 40 * 40) out.add(p);
        return out;
    }

    private static void tell(ServerLevel l, Fight f, String text, int color) {
        for (ServerPlayer p : players(l, f)) Momentum.burst(p, null, text, color, 1);
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float volume, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
    }

    private static ParticleOptions dust(int c, float size) {
        return new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), size);
    }

    /** CI: places every arena, looks at its floor and lets each boss go through all of its attacks. */
    public static String selfTest(ServerLevel l, ServerPlayer dummy) {
        String duo = GadgetDuo.selfTest(l, dummy);
        if (duo != null) return "gadgets: " + duo;
        for (Trial t : Trial.values()) {
            SkySites.ensure(l, t.site);
            BlockPos c = t.centre();
            if (!l.getBlockState(c).is(Blocks.LODESTONE)) return t + ": no lodestone at " + c + " but " + l.getBlockState(c);
            for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) {
                if (x * x + z * z > 400) continue;
                if (l.getBlockState(c.offset(x, 0, z)).isAir()) return t + ": hole in the floor at " + x + " " + z;
                for (int y = 1; y <= 4; y++) if (!l.getBlockState(c.offset(x, y, z)).isAir() && x * x + z * z < 19 * 19) return t + ": " + l.getBlockState(c.offset(x, y, z)) + " in the way at " + x + " " + y + " " + z;
            }
            Fight f = start(l, t, true);
            for (BlockPos s : f.seals) l.removeBlock(s, false);
            tick(l, f, l.getGameTime());
            Mob b = boss(l, f);
            if (f.phase != 2 || b == null) return t + ": no boss";
            for (long now = l.getGameTime(); f.landing > 0; now++) descend(l, f, b, now);
            if (b.isInvulnerable() || b.position().distanceTo(f.mid) > 0.1) return t + ": he did not land";
            if (dummy != null) {
                dummy.moveTo(f.mid.x + 5, f.mid.y, f.mid.z);
                List<ServerPlayer> ps = List.of(dummy);
                for (int i = 0; i < 12; i++) {
                    f.overdrive = i >= 6;
                    switch (t) {
                        case OBSERVATORY -> cartographer(l, f, b, ps, dummy);
                        case BASTION -> marshal(l, f, b, ps, dummy);
                        case ORRERY -> regent(l, f, b, ps, dummy);
                        case SPIRE -> tempest(l, f, b, ps, dummy);
                        case CATHEDRAL -> horologist(l, f, b, ps, dummy);
                    }
                    f.step++;
                }
                if (Omen.running(f) == 0) return t + " paints nothing";
                ultimate(l, f, b, ps);
                for (int i = 0; i < 4; i++) lens(l, f, i, dummy);
            }
            end(l, f, false);
            if (Omen.running(f) != 0) return t + ": marks stay after the fight";
        }
        return null;
    }
}
