package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import dev.stentik.ctccore.Omen;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 3.0 Sky T1 arenas (Brass Foundry, Windmill Bastion, Clockwork Dock). Right-click the lodestone cross in the middle to
 * start (sneak = Overclock: +25 % HP, harder hits, faster cadence, better rewards).
 * Phase 1: break the 4 glowing copper nodes while the escorts attack. Phase 2/3: the champion, Overdrive below 50 %.
 * Each champion has a counter on 4 blocks around the arena: steam valves, updraft fans, chrono pylons.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SkyArena {
    private SkyArena() {}

    static final String BOSS_TAG = "ctc_sky_boss", MINION_TAG = "ctc_sky_minion";
    private static final int FOUNDRY = 0, WINDMILL = 1, DOCK = 2;
    /** Where the lodestone cross sits inside each 65x46x65 arena (centre block, y = floor). */
    private static final int[][] LODESTONE = {{32, 12, 34}, {33, 12, 34}, {32, 12, 35}};
    private static final String[] NAMES = {"Steam Foreman", "Gale Captain", "Gear Warden"};
    private static final String[] KEYS = {"steam_foreman", "gale_captain", "gear_warden"};
    private static final String[] MINION = {"Boiler Stoker", "Sail Skirmisher", "Cog Crawler"};
    private static final double[] HP = {480, 440, 460}, ARMOR = {10, 6, 8}, DMG = {8, 7, 7};

    private static final Fight[] FIGHTS = new Fight[3];

    static final class Fight {
        final int arena;
        final BlockPos centre;
        boolean overclock;
        int phase;                 // 1 nodes, 2 champion
        long started, lastPlayerSeen;
        final List<BlockPos> spots = new ArrayList<>();   // nodes in phase 1, counters in phase 2
        final long[] charged = new long[4];               // game time a counter is ready again
        UUID boss;
        final List<UUID> minions = new ArrayList<>();
        ServerBossEvent bar;
        // timers (game time of the next use), and running effects
        long nextA, nextB, nextC, summonAt;
        long telegraphA, telegraphB;      // when a telegraphed attack lands (0 = none)
        long sweepUntil, vortexUntil, guardUntil, shieldOffUntil, stunUntil, chronoUntil, overwindUntil;
        BlockPos chronoAt;
        Vec3 lungeDir;
        long lungeUntil;
        final List<UUID> hitByLunge = new ArrayList<>();
        final List<Long> volleys = new ArrayList<>();
        final List<Vec3> volleyAt = new ArrayList<>();

        Fight(int arena, BlockPos centre) {
            this.arena = arena;
            this.centre = centre;
        }

        double scale() {
            return overclock ? 1.22 : 1.0;
        }

        int cadence(int ticks) {
            return overclock ? ticks * 4 / 5 : ticks;
        }
    }

    // ------------------------------------------------------------------ where the arenas are

    static BlockPos centre(int arena) {
        for (SkySites.Site s : SkySites.near(0, 0, 600)) {
            if (!s.key().equals("t1_" + arena)) continue;
            int[] l = LODESTONE[arena];
            return new BlockPos(s.x() - 32 + l[0], s.y() + l[1], s.z() - 32 + l[2]);
        }
        return null;
    }

    private static int arenaAt(BlockPos pos) {
        for (int i = 0; i < 3; i++) {
            BlockPos c = centre(i);
            if (c != null && Math.abs(c.getX() - pos.getX()) <= 1 && Math.abs(c.getZ() - pos.getZ()) <= 1 && Math.abs(c.getY() - pos.getY()) <= 1)
                return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ start, counters

    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != SkyWorld.DIM) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        BlockPos pos = event.getPos();
        BlockState st = level.getBlockState(pos);
        if (st.is(Blocks.LODESTONE)) {
            int a = arenaAt(pos);
            if (a < 0) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
            if (FIGHTS[a] != null) {
                p.displayClientMessage(Component.translatable("ctccore.sky.arena.busy"), true);
                return;
            }
            start(level, a, p.isShiftKeyDown());
            return;
        }
        for (Fight f : FIGHTS) {
            if (f == null || f.phase != 2) continue;
            int i = f.spots.indexOf(pos);
            if (i < 0) continue;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
            counter(level, f, i, p);
            return;
        }
    }

    private static void start(ServerLevel level, int a, boolean overclock) {
        BlockPos c = centre(a);
        Fight f = new Fight(a, c);
        f.overclock = overclock;
        f.phase = 1;
        f.started = f.lastPlayerSeen = level.getGameTime();
        FIGHTS[a] = f;
        int[][] at = {{8, 0}, {-8, 0}, {0, 8}, {0, -8}};
        for (int[] o : at) {
            BlockPos n = c.offset(o[0], 1, o[1]);
            f.spots.add(n);
            level.setBlock(n, Blocks.COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true), 3);
        }
        for (int i = 0; i < (overclock ? 6 : 4); i++) {
            double ang = i * Math.PI * 2 / (overclock ? 6 : 4);
            minion(level, f, c.getX() + 0.5 + Math.cos(ang) * 6, c.getY() + 1, c.getZ() + 0.5 + Math.sin(ang) * 6);
        }
        f.bar = new ServerBossEvent(Component.translatable("ctccore.sky.arena.nodes"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
        sound(level, c, SoundEvents.BELL_BLOCK, 2f, 0.6f);
        say(level, f, Component.translatable("ctccore.sky.arena.start" + (overclock ? "_oc" : ""), Component.literal(NAMES[a])).withStyle(overclock ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD));
    }

    private static void counter(ServerLevel level, Fight f, int i, ServerPlayer p) {
        long now = level.getGameTime();
        if (now < f.charged[i]) {
            p.displayClientMessage(Component.translatable("ctccore.sky.arena.recharging", (f.charged[i] - now + 19) / 20), true);
            return;
        }
        f.charged[i] = now + f.cadence(18 * 20);
        BlockPos at = f.spots.get(i);
        LivingEntity boss = boss(level, f);
        switch (f.arena) {
            case FOUNDRY -> {   // steam valve: near the Foreman = shield down and a stun
                level.setBlock(at, level.getBlockState(at).setValue(CopperBulbBlock.LIT, false), 3);
                level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 40, 0.6, 1.2, 0.6, 0.05);
                sound(level, at, SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.6f);
                if (boss != null && boss.distanceToSqr(Vec3.atCenterOf(at)) <= 36) {
                    f.shieldOffUntil = now + 120;
                    f.stunUntil = now + 30;
                    say(level, f, Component.translatable("ctccore.sky.foreman.shield_off").withStyle(ChatFormatting.AQUA));
                }
            }
            case WINDMILL -> {  // updraft fan: up you go, fall on the Captain for a plunge hit
                p.setDeltaMovement(p.getDeltaMovement().x, 1.6, p.getDeltaMovement().z);
                p.hurtMarked = true;
                p.getPersistentData().putLong("ctcPlunge", now + 100);
                level.sendParticles(ParticleTypes.GUST, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 6, 0.3, 0.6, 0.3, 0);
                sound(level, at, SoundEvents.BREEZE_JUMP, 1.5f, 0.8f);
            }
            default -> {        // chrono pylon: slow field
                f.chronoUntil = now + 120;
                f.chronoAt = at;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 60, 4, 1, 4, 0.1);
                sound(level, at, SoundEvents.BEACON_ACTIVATE, 1.5f, 1.6f);
            }
        }
    }

    // ------------------------------------------------------------------ spawning

    private static Mob minion(ServerLevel level, Fight f, double x, double y, double z) {
        EntityType<? extends Mob> type = switch (f.arena) {
            case FOUNDRY -> EntityType.HUSK;
            case WINDMILL -> EntityType.SKELETON;
            default -> EntityType.SPIDER;
        };
        Mob m = type.create(level);
        if (m == null) return null;
        m.moveTo(x, y, z, level.random.nextFloat() * 360, 0);
        m.setCustomName(Component.literal(MINION[f.arena]));
        m.setCustomNameVisible(false);
        m.addTag(MINION_TAG);
        m.setPersistenceRequired();
        if (f.arena == WINDMILL) {
            m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));   // no burning in the sun
            m.setDropChance(EquipmentSlot.HEAD, 0);
            m.setDropChance(EquipmentSlot.MAINHAND, 0);
        }
        if (f.overclock) {
            var hp = m.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(hp.getBaseValue() * 1.25);
            m.setHealth(m.getMaxHealth());
        }
        f.minions.add(m.getUUID());   // before it joins: the stale-mob check lets only known ones in
        level.addFreshEntity(m);
        return m;
    }

    private static void champion(ServerLevel level, Fight f) {
        Mob m = (f.arena == FOUNDRY ? EntityType.VINDICATOR : EntityType.VINDICATOR).create(level);
        if (m == null) return;
        BlockPos c = f.centre;
        m.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 0, 0);
        m.setCustomName(Component.literal(NAMES[f.arena]));
        m.setCustomNameVisible(false);
        m.addTag(BOSS_TAG);
        m.setPersistenceRequired();
        m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(f.arena == DOCK ? Items.IRON_AXE : Items.IRON_SWORD));
        m.setDropChance(EquipmentSlot.MAINHAND, 0);
        double hp = Math.min(1000, HP[f.arena] * (f.overclock ? 1.25 : 1) * (1 + 0.4 * Math.max(0, players(level, f).size() - 1)));   // 3.4: more for more players
        set(m, Attributes.MAX_HEALTH, hp);
        set(m, Attributes.ARMOR, ARMOR[f.arena]);
        set(m, Attributes.ATTACK_DAMAGE, DMG[f.arena] * f.scale());
        set(m, Attributes.KNOCKBACK_RESISTANCE, f.arena == FOUNDRY ? 0.4 : 0.3);
        set(m, Attributes.FOLLOW_RANGE, 40);
        if (f.arena == WINDMILL) set(m, Attributes.MOVEMENT_SPEED, 0.34);
        m.setHealth((float) hp);
        f.boss = m.getUUID();
        level.addFreshEntity(m);
        f.phase = 2;
        long now = level.getGameTime();
        f.nextA = now + 100;
        f.nextB = now + 200;
        f.nextC = now + 280;
        f.summonAt = now + 40;
        f.bar.setName(Component.translatable("ctccore.sky.champion." + KEYS[f.arena]));
        f.bar.setColor(f.overclock ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
        f.bar.setOverlay(BossEvent.BossBarOverlay.PROGRESS);
        // the counters stand where the nodes were
        for (int i = 0; i < 4; i++) {
            BlockPos s = f.spots.get(i);
            BlockState st = switch (f.arena) {
                case FOUNDRY -> Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true);
                case WINDMILL -> Blocks.WAXED_COPPER_GRATE.defaultBlockState();
                default -> Blocks.LIGHTNING_ROD.defaultBlockState();
            };
            level.setBlock(s, st, 3);
            f.charged[i] = now;
        }
        sound(level, c, SoundEvents.RAVAGER_ROAR, 2f, 0.8f);
        say(level, f, Component.translatable("ctccore.sky.arena.champion", Component.literal(NAMES[f.arena]),
                Component.translatable("ctccore.sky.counter." + KEYS[f.arena])).withStyle(ChatFormatting.RED));
    }

    private static void set(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, double v) {
        var i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    // ------------------------------------------------------------------ the fight loop

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.getLevel(SkyWorld.DIM);
        if (level == null) return;
        long now = level.getGameTime();
        for (int a = 0; a < 3; a++) {
            Fight f = FIGHTS[a];
            if (f == null) continue;
            List<ServerPlayer> players = players(level, f);
            if (!players.isEmpty()) f.lastPlayerSeen = now;
            if (now - f.lastPlayerSeen > 600) {   // everyone left (or died) for 30 s
                say(level, f, Component.translatable("ctccore.sky.arena.reset"));
                end(level, f, false);
                continue;
            }
            if (f.bar != null) {
                for (ServerPlayer p : level.players())
                    if (players.contains(p)) f.bar.addPlayer(p);
                    else f.bar.removePlayer(p);
            }
            minions(level, f);
            if (f.phase == 1) {
                int left = 0;
                for (BlockPos n : f.spots) if (level.getBlockState(n).is(Blocks.COPPER_BULB)) left++;
                f.bar.setProgress(left / 4f);
                if (now % 10 == 0)
                    for (BlockPos n : f.spots)
                        if (level.getBlockState(n).is(Blocks.COPPER_BULB))
                            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, n.getX() + 0.5, n.getY() + 1.1, n.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.02);
                if (left == 0) champion(level, f);
                continue;
            }
            LivingEntity boss = boss(level, f);
            if (boss == null || !boss.isAlive()) continue;   // death handled in the event
            f.bar.setProgress(boss.getHealth() / boss.getMaxHealth());
            boolean overdrive = boss.getHealth() < boss.getMaxHealth() * 0.5f;
            if (overdrive && !boss.getPersistentData().getBoolean("ctcOverdrive")) {
                boss.getPersistentData().putBoolean("ctcOverdrive", true);
                level.sendParticles(ParticleTypes.FLASH, boss.getX(), boss.getY() + 1, boss.getZ(), 1, 0, 0, 0, 0);
                sound(level, boss.blockPosition(), SoundEvents.WITHER_SPAWN, 1f, 1.6f);
                say(level, f, Component.translatable("ctccore.sky.arena.overdrive", Component.literal(NAMES[f.arena])).withStyle(ChatFormatting.DARK_RED));
            }
            if (boss instanceof Mob mob) mob.setNoAi(now < f.stunUntil);
            // counters show when they are ready
            if (now % 20 == 0)
                for (int i = 0; i < 4; i++) {
                    BlockPos s = f.spots.get(i);
                    boolean ready = now >= f.charged[i];
                    if (f.arena == FOUNDRY) {
                        BlockState st = level.getBlockState(s);
                        if (st.is(Blocks.WAXED_COPPER_BULB) && st.getValue(CopperBulbBlock.LIT) != ready)
                            level.setBlock(s, st.setValue(CopperBulbBlock.LIT, ready), 3);
                    } else if (ready) {
                        level.sendParticles(f.arena == WINDMILL ? ParticleTypes.CLOUD : ParticleTypes.ELECTRIC_SPARK,
                                s.getX() + 0.5, s.getY() + 1.2, s.getZ() + 0.5, 4, 0.2, 0.3, 0.2, 0.01);
                    }
                }
            switch (f.arena) {
                case FOUNDRY -> foreman(level, f, boss, players, overdrive, now);
                case WINDMILL -> captain(level, f, boss, players, overdrive, now);
                default -> warden(level, f, boss, players, overdrive, now);
            }
        }
        // the gold beam over arenas a player has not cleared yet
        if (now % 20 == 0)
            for (ServerPlayer p : level.players())
                for (int a = 0; a < 3; a++) {
                    BlockPos c = centre(a);
                    if (c == null || p.distanceToSqr(Vec3.atCenterOf(c)) > 700 * 700 || SkyRewards.hasCleared(level, p.getUUID(), a)) continue;
                    for (int y = 0; y < 80; y += 3)
                        level.sendParticles(p, BEAM, true, c.getX() + 0.5, c.getY() + 2 + y, c.getZ() + 0.5, 1, 0.05, 0.5, 0.05, 0);
                }
    }

    private static final DustParticleOptions BEAM = new DustParticleOptions(new Vector3f(0xF4 / 255f, 0xCE / 255f, 0x62 / 255f), 2.5f);

    private static void minions(ServerLevel level, Fight f) {
        f.minions.removeIf(id -> {
            Entity e = level.getEntity(id);
            return e == null || !e.isAlive();
        });
    }

    // ------------------------------------------------------------------ Steam Foreman

    private static void foreman(ServerLevel level, Fight f, LivingEntity b, List<ServerPlayer> ps, boolean od, long now) {
        Vec3 c = b.position();
        // Piston Stomp: 1.2 s ring telegraph, then 4 blocks around him
        if (f.telegraphA == 0 && now >= f.nextA) {
            f.telegraphA = now + 24;
            f.nextA = now + f.cadence(od ? 130 : 160);
            mark(level, f, b, 4, 24);
            Omen.play(b, Omen.Move.SLAM, 24);
            sound(level, b.blockPosition(), SoundEvents.PISTON_EXTEND, 1.5f, 0.5f);
        }
        if (f.telegraphA > 0) {
            if (now % 4 == 0) ring(level, c, 4, ParticleTypes.CAMPFIRE_COSY_SMOKE);
            if (now >= f.telegraphA) {
                f.telegraphA = 0;
                stomp(level, f, b, ps, 4, (od ? 11 : 9) * f.scale());
                if (od) {   // Overdrive: a second stomp
                    f.telegraphB = now + 20;
                    mark(level, f, b, 4, 20);
                    Omen.play(b, Omen.Move.SLAM, 20);
                }
            }
        }
        if (f.telegraphB > 0 && now >= f.telegraphB) {
            f.telegraphB = 0;
            stomp(level, f, b, ps, 4, 11 * f.scale());
        }
        // Flame Sweep: 3 s cone of fire in front of him
        if (f.sweepUntil == 0 && now >= f.nextB) {
            f.sweepUntil = now + 60;
            f.nextB = now + f.cadence(240);
            Omen.play(b, Omen.Move.SWEEP, 60);
            sound(level, b.blockPosition(), SoundEvents.BLAZE_SHOOT, 1.5f, 0.6f);
        }
        if (f.sweepUntil > 0) {
            double half = Math.toRadians(od ? 90 : 60);
            Vec3 look = Vec3.directionFromRotation(0, b.getYRot());
            if (now % 3 == 0)
                for (int i = 0; i < 6; i++) {
                    double ang = Math.atan2(look.z, look.x) + (level.random.nextDouble() * 2 - 1) * half;
                    double r = 1 + level.random.nextDouble() * 5;
                    level.sendParticles(ParticleTypes.FLAME, c.x + Math.cos(ang) * r, c.y + 1, c.z + Math.sin(ang) * r, 2, 0.1, 0.2, 0.1, 0.01);
                }
            if (now % 10 == 0)
                for (ServerPlayer p : ps) {
                    Vec3 to = p.position().subtract(c);
                    if (to.horizontalDistance() > 6) continue;
                    double d = Math.acos(Math.max(-1, Math.min(1, to.normalize().dot(look))));
                    if (d <= half) {
                        p.hurt(b.damageSources().mobAttack(b), (float) (4 * f.scale()));
                        p.setRemainingFireTicks(60);
                    }
                }
            if (now >= f.sweepUntil) f.sweepUntil = 0;
        }
        if (now < f.shieldOffUntil && now % 5 == 0)
            level.sendParticles(ParticleTypes.SMOKE, c.x, c.y + 1.2, c.z, 4, 0.4, 0.5, 0.4, 0.01);
        else if (now % 10 == 0)
            level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + 1.2, c.z, 6, 0.6, 0.8, 0.6, 0.01);
    }

    /** 3.3: the circle of an attack, painted on the ground around him (only the picture, the damage comes with the attack). */
    private static void mark(ServerLevel level, Fight f, LivingEntity b, double r, int ticks) {
        Omen.cast(level, f, b, Omen.Shape.CIRCLE, b.position(), r, 0, 0, Omen.DANGER, ticks, b, p -> { }, null);
    }

    private static void stomp(ServerLevel level, Fight f, LivingEntity b, List<ServerPlayer> ps, double r, double dmg) {
        Vec3 c = b.position();
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 3, r / 2, 0.1, r / 2, 0);
        ring(level, c, r, ParticleTypes.CLOUD);
        sound(level, b.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.8f);
        for (ServerPlayer p : ps)
            if (p.distanceToSqr(c) <= r * r) {
                dev.stentik.ctccore.Omen.strike(b, p, (float) dmg);
                Vec3 away = p.position().subtract(c).normalize();
                p.setDeltaMovement(away.x * 0.9, 0.6, away.z * 0.9);
                p.hurtMarked = true;
            }
    }

    // ------------------------------------------------------------------ Gale Captain

    private static void captain(ServerLevel level, Fight f, LivingEntity b, List<ServerPlayer> ps, boolean od, long now) {
        Vec3 c = b.position();
        ServerPlayer target = nearest(ps, c);
        // summons
        if (now >= f.summonAt) {
            f.summonAt = now + f.cadence(600);
            for (int i = 0; i < 2 && f.minions.size() < 4; i++) minion(level, f, c.x + (i == 0 ? 3 : -3), c.y, c.z);
        }
        // Cutlass Lunge: 0.8 s telegraph, then a 6 block dash
        if (target != null && f.telegraphA == 0 && f.lungeUntil == 0 && now >= f.nextA) {
            f.telegraphA = now + 16;
            f.nextA = now + f.cadence(120);
            Vec3 aim = target.position().subtract(c).multiply(1, 0, 1);
            f.lungeDir = aim.normalize();   // 3.3: where the painted line goes, step aside and he misses
            Omen.cast(level, f, b, Omen.Shape.LINE, c, 8, 2.4, Math.toDegrees(Math.atan2(-aim.x, aim.z)), Omen.DANGER, 16, null, p -> { }, null);
            Omen.play(b, Omen.Move.POINT, 16);
            sound(level, b.blockPosition(), SoundEvents.TRIDENT_RETURN, 1.5f, 0.7f);
        }
        if (f.telegraphA > 0) {
            level.sendParticles(ParticleTypes.CRIT, c.x, c.y + 1, c.z, 3, 0.3, 0.5, 0.3, 0.1);
            if (now >= f.telegraphA) {
                f.telegraphA = 0;
                if (target != null) {
                    f.lungeUntil = now + 8;
                    f.hitByLunge.clear();
                    sound(level, b.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.8f);
                }
            }
        }
        if (f.lungeUntil > 0) {
            b.setDeltaMovement(f.lungeDir.x * 0.9, b.getDeltaMovement().y, f.lungeDir.z * 0.9);
            b.hurtMarked = true;
            for (ServerPlayer p : ps)
                if (p.distanceToSqr(b) < 3.2 && !f.hitByLunge.contains(p.getUUID())) {
                    f.hitByLunge.add(p.getUUID());
                    dev.stentik.ctccore.Omen.strike(b, p, (float) ((od ? 10 : 8) * f.scale()));
                }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, b.getX(), b.getY() + 1, b.getZ(), 1, 0, 0, 0, 0);
            if (now >= f.lungeUntil) f.lungeUntil = 0;
        }
        // Cyclone Vortex: radius 7, pulls in and grinds
        if (f.vortexUntil == 0 && now >= f.nextB) {
            f.vortexUntil = now + 70;
            Omen.play(b, Omen.Move.SPIN, 70);
            f.nextB = now + f.cadence(280);
            sound(level, b.blockPosition(), SoundEvents.BREEZE_SHOOT, 1.5f, 0.6f);
        }
        if (f.vortexUntil > 0) {
            if (now % 3 == 0) ring(level, c, 3 + (now % 12) / 3.0, ParticleTypes.CLOUD);
            for (ServerPlayer p : ps) {
                double d2 = p.distanceToSqr(c);
                if (d2 > 49 || d2 < 1) continue;
                Vec3 in = c.subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.09);
                p.setDeltaMovement(p.getDeltaMovement().add(in));
                p.hurtMarked = true;
                if (now % 10 == 0) p.hurt(b.damageSources().mobAttack(b), (float) (3 * f.scale()));
            }
            if (now >= f.vortexUntil) f.vortexUntil = 0;
        }
        // Overdrive: Sky-Pirate Volley, three gusts on the target
        if (od && target != null && now >= f.nextC) {
            f.nextC = now + f.cadence(160);
            for (int i = 0; i < 3; i++) {
                f.volleys.add(now + 10 + i * 8);
                f.volleyAt.add(target.position().add(level.random.nextGaussian(), 0, level.random.nextGaussian()));
                Omen.cast(level, f, b, Omen.Shape.CIRCLE, f.volleyAt.get(f.volleyAt.size() - 1), 2.5, 0, 0, Omen.DANGER, 10 + i * 8, null, p -> { }, null);
            }
            sound(level, b.blockPosition(), SoundEvents.BREEZE_SHOOT, 1.5f, 0.8f);
        }
        for (int i = f.volleys.size() - 1; i >= 0; i--) {
            Vec3 at = f.volleyAt.get(i);
            if (now % 2 == 0) level.sendParticles(ParticleTypes.SMALL_GUST, at.x, at.y + 0.2, at.z, 2, 0.6, 0, 0.6, 0);
            if (now < f.volleys.get(i)) continue;
            level.sendParticles(ParticleTypes.GUST, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
            sound(level, BlockPos.containing(at), SoundEvents.WIND_CHARGE_BURST.value(), 1.2f, 1f);
            for (ServerPlayer p : ps)
                if (p.distanceToSqr(at) <= 6.25) {
                    dev.stentik.ctccore.Omen.strike(b, p, (float) (7 * f.scale()));
                    Vec3 away = p.position().subtract(at).normalize();
                    p.setDeltaMovement(away.x * 1.1, 0.7, away.z * 1.1);
                    p.hurtMarked = true;
                }
            f.volleys.remove(i);
            f.volleyAt.remove(i);
        }
    }

    // ------------------------------------------------------------------ Gear Warden

    private static void warden(ServerLevel level, Fight f, LivingEntity b, List<ServerPlayer> ps, boolean od, long now) {
        Vec3 c = b.position();
        if (now >= f.summonAt) {
            f.summonAt = now + f.cadence(600);
            for (int i = 0; i < 2 && f.minions.size() < 4; i++) minion(level, f, c.x + (i == 0 ? 2 : -2), c.y, c.z + 2);
        }
        // Cogwheel Guard (front blocked for 2.5 s), then Wrench Slam
        if (f.guardUntil == 0 && now >= f.nextA) {
            f.guardUntil = now + 50;
            mark(level, f, b, 3, 50);
            Omen.play(b, Omen.Move.SLAM, 50);
            f.nextA = now + f.cadence(200);
            sound(level, b.blockPosition(), SoundEvents.SHIELD_BLOCK, 1.5f, 0.6f);
        }
        if (f.guardUntil > 0) {
            if (now % 4 == 0) {
                Vec3 look = Vec3.directionFromRotation(0, b.getYRot());
                level.sendParticles(ParticleTypes.ENCHANTED_HIT, c.x + look.x, c.y + 1.2, c.z + look.z, 4, 0.4, 0.4, 0.4, 0);
            }
            if (now >= f.guardUntil) {
                f.guardUntil = 0;
                stomp(level, f, b, ps, 3, (od ? 11 : 10) * f.scale());
            }
        }
        // Clockwork Ricochet: 2 s telegraph, a cog that hits the target and bounces on
        ServerPlayer target = nearest(ps, c);
        if (target != null && f.telegraphB == 0 && now >= f.nextB) {
            f.telegraphB = now + 40;
            Omen.play(b, Omen.Move.CAST, 40);
            f.nextB = now + f.cadence(180);
            sound(level, b.blockPosition(), SoundEvents.CHAIN_PLACE, 1.5f, 0.6f);
        }
        if (f.telegraphB > 0) {
            if (now % 4 == 0) level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y + 2.2, c.z, 4, 0.3, 0.1, 0.3, 0);
            if (now >= f.telegraphB) {
                f.telegraphB = 0;
                List<ServerPlayer> hit = new ArrayList<>();
                Vec3 from = c.add(0, 1.2, 0);
                ServerPlayer next = target;
                for (int i = 0; i < (od ? 3 : 2) && next != null; i++) {
                    hit.add(next);
                    line(level, from, next.position().add(0, 1, 0));
                    dev.stentik.ctccore.Omen.strike(b, next, (float) (8 * f.scale()));
                    from = next.position().add(0, 1, 0);
                    ServerPlayer best = null;
                    double bd = 64;
                    for (ServerPlayer p : ps) {
                        if (hit.contains(p)) continue;
                        double d = p.distanceToSqr(next);
                        if (d < bd) { bd = d; best = p; }
                    }
                    next = best;
                }
                sound(level, b.blockPosition(), SoundEvents.ANVIL_LAND, 0.8f, 1.6f);
            }
        }
        // Overdrive: Haste Overwind
        if (od && now >= f.nextC) {
            f.nextC = now + f.cadence(280);
            f.overwindUntil = now + 80;
            b.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 1));
            set(b, Attributes.ATTACK_DAMAGE, 11 * f.scale());
            sound(level, b.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f, 2f);
        }
        if (f.overwindUntil > 0 && now >= f.overwindUntil) {
            f.overwindUntil = 0;
            set(b, Attributes.ATTACK_DAMAGE, DMG[DOCK] * f.scale());
        }
        // Chrono-Slow field from a pylon
        if (f.chronoUntil > now && f.chronoAt != null && now % 10 == 0) {
            Vec3 at = Vec3.atCenterOf(f.chronoAt);
            ring(level, at.subtract(0, 0.5, 0), 10, ParticleTypes.ELECTRIC_SPARK);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(f.chronoAt).inflate(10))) {
                if (e.distanceToSqr(at) > 100) continue;
                if (e instanceof Player) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, false, false, true));
                    e.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 30, 0, false, false, true));
                } else if (e.getTags().contains(BOSS_TAG) || e.getTags().contains(MINION_TAG)) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
                }
            }
        }
    }

    // ------------------------------------------------------------------ damage rules, death, end

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        LivingEntity e = event.getEntity();
        if (!e.getTags().contains(BOSS_TAG) || !(e.level() instanceof ServerLevel level)) return;
        Fight f = fightOf(e);
        if (f == null) return;
        long now = level.getGameTime();
        Entity src = event.getSource().getEntity();
        switch (f.arena) {
            case FOUNDRY -> {
                if (now >= f.shieldOffUntil) event.setAmount(event.getAmount() * 0.65f);   // Steam Shield
            }
            case WINDMILL -> {
                if (src instanceof Player p && p.getPersistentData().getLong("ctcPlunge") > now && p.fallDistance > 1.5f) {
                    event.setAmount(event.getAmount() * 1.5f);   // plunge from an updraft
                    f.vortexUntil = 0;
                    p.getPersistentData().remove("ctcPlunge");
                    level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + 1, e.getZ(), 20, 0.5, 0.5, 0.5, 0.3);
                }
            }
            default -> {
                if (f.guardUntil > now && src != null) {   // Cogwheel Guard: nothing gets through the front
                    Vec3 look = Vec3.directionFromRotation(0, e.getYRot());
                    Vec3 to = src.position().subtract(e.position()).multiply(1, 0, 1).normalize();
                    if (look.dot(to) > 0.35) {
                        event.setCanceled(true);
                        sound(level, e.blockPosition(), SoundEvents.SHIELD_BLOCK, 1f, 1.2f);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (!e.getTags().contains(BOSS_TAG) || !(e.level() instanceof ServerLevel level)) return;
        Fight f = fightOf(e);
        if (f == null) return;
        say(level, f, Component.translatable("ctccore.sky.arena.won", Component.literal(NAMES[f.arena])).withStyle(ChatFormatting.GREEN));
        for (ServerPlayer p : players(level, f)) SkyRewards.reward(level, p, f.arena, f.overclock);
        sound(level, f.centre, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        end(level, f, true);
    }

    private static void end(ServerLevel level, Fight f, boolean won) {
        if (f.bar != null) f.bar.removeAllPlayers();
        for (UUID id : f.minions) {
            Entity m = level.getEntity(id);
            if (m != null) m.discard();
        }
        if (!won && f.boss != null) {
            Entity b = level.getEntity(f.boss);
            if (b != null) b.discard();
        }
        for (BlockPos s : f.spots) level.setBlock(s, Blocks.AIR.defaultBlockState(), 3);
        FIGHTS[f.arena] = null;
    }

    private static Fight fightOf(LivingEntity e) {
        for (Fight f : FIGHTS) if (f != null && e.getUUID().equals(f.boss)) return f;
        return null;
    }

    // ------------------------------------------------------------------ helpers

    private static LivingEntity boss(ServerLevel level, Fight f) {
        return f.boss != null && level.getEntity(f.boss) instanceof LivingEntity l ? l : null;
    }

    private static List<ServerPlayer> players(ServerLevel level, Fight f) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players())
            if (p.isAlive() && !p.isSpectator() && p.distanceToSqr(Vec3.atCenterOf(f.centre)) <= 40 * 40) out.add(p);
        return out;
    }

    private static ServerPlayer nearest(List<ServerPlayer> ps, Vec3 c) {
        ServerPlayer best = null;
        double bd = Double.MAX_VALUE;
        for (ServerPlayer p : ps) {
            double d = p.distanceToSqr(c);
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    private static void ring(ServerLevel level, Vec3 c, double r, ParticleOptions type) {
        int n = (int) Math.max(12, r * 8);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            level.sendParticles(type, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    private static void line(ServerLevel level, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        int n = (int) Math.max(4, d.length() * 3);
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.add(d.scale(i / (double) n));
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    private static void sound(ServerLevel level, BlockPos at, SoundEvent s, float vol, float pitch) {
        level.playSound(null, at, s, SoundSource.HOSTILE, vol, pitch);
    }

    private static void say(ServerLevel level, Fight f, Component msg) {
        for (ServerPlayer p : players(level, f)) p.sendSystemMessage(msg);
    }

    /** Server stop or crash mid-fight: champions and escorts left in the world are cleaned up when they load again. */
    @SubscribeEvent
    public static void stale(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (event.getLevel().isClientSide() || !(e.getTags().contains(BOSS_TAG) || e.getTags().contains(MINION_TAG))) return;
        for (Fight f : FIGHTS) if (f != null && (e.getUUID().equals(f.boss) || f.minions.contains(e.getUUID()))) return;
        if (!(event.getLevel() instanceof ServerLevel)) return;
        event.setCanceled(true);
    }

    /** Nodes drop nothing; counters cannot be broken while the fight runs. */
    @SubscribeEvent
    public static void nodeDrops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        for (Fight f : FIGHTS) if (f != null && f.spots.contains(event.getPos())) event.getDrops().clear();
    }

    @SubscribeEvent
    public static void counterBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        for (Fight f : FIGHTS) if (f != null && f.phase == 2 && f.spots.contains(event.getPos())) event.setCanceled(true);
    }

    /** A copper node that has to be broken right now. */
    static boolean node(BlockPos pos) {
        for (Fight f : FIGHTS) if (f != null && f.phase == 1 && f.spots.contains(pos)) return true;
        return false;
    }

    static Map<Integer, Fight> active() {
        Map<Integer, Fight> m = new HashMap<>();
        for (int i = 0; i < 3; i++) if (FIGHTS[i] != null) m.put(i, FIGHTS[i]);
        return m;
    }
}
