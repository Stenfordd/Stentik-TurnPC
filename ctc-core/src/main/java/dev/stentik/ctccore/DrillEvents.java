package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 3.2: every place makes the drill's defence different. The Wilds stay as they were; meteors on the Moon, a sandstorm on
 * Mars that Drill Breakers walk out of, acid geysers on Venus, solar flares on Mercury (hide behind a block), and in the
 * End mobs jump to the drill while rifts pull players in. The champion has one more attack in the style of the place.
 * Everything is announced on the ground first and never breaks a block. Nothing here is saved: a restart only skips it.
 */
public final class DrillEvents {
    enum Kind { METEOR, GEYSER, SPIKE, ROOTS, POOL, RIFT }

    private static final class Hazard {
        final Kind kind;
        final Vec3 at;
        final double radius;
        final int warn, live;
        final LivingEntity owner;
        int t;

        Hazard(Kind kind, Vec3 at, double radius, int warn, int live, LivingEntity owner) {
            this.kind = kind;
            this.at = at;
            this.radius = radius;
            this.warn = warn;
            this.live = live;
            this.owner = owner;
        }
    }

    private static final int ACID = 0xFFB4F03C, MOON = 0xFF9ADCFF, DUST = 0xFFD08050, SUN = 0xFFFFC040, VOID = 0xFFB04DFF, ROOT = 0xFF6FA040;

    private final List<Hazard> hazards = new ArrayList<>();
    private int storm, flareWarn, flare, strike = 160, blink = -1;
    private Vec3 sun = new Vec3(0.8, 0.6, 0);
    int made;   // for the self test

    void clear() {
        hazards.clear();
        storm = flareWarn = flare = 0;
        strike = 160;
        blink = -1;
    }

    /** The most urgent danger right now, for the line in the panel, or null. */
    String alert() {
        if (flareWarn > 0) return "Solar flare! Hide behind a block  " + (flareWarn / 20 + 1);
        if (flare > 0) return "Stay in the shade!";
        for (Hazard h : hazards) if (h.t <= h.warn + h.live) switch (h.kind) {
            case METEOR -> { return "Meteors! Step out of the circles"; }
            case GEYSER -> { return "Geysers! Step off the bubbling ground"; }
            case SPIKE -> { return "Spikes! Step aside"; }
            case ROOTS -> { return "Roots! Step out of the circle"; }
            case POOL -> { return "Acid! Keep out of the puddles"; }
            case RIFT -> { return "A rift pulls you in! Sneak to hold on"; }
        }
        return storm > 0 ? "Dust storm! Drill Breakers are coming" : null;
    }

    int alertColor() {
        if (flareWarn > 0 || flare > 0) return SUN & 0xFFFFFF;
        return hazards.isEmpty() ? 0xF0A070 : color(hazards.get(0).kind) & 0xFFFFFF;
    }

    /** What to look out for; said once when a run starts. */
    static String warning(String place) {
        return switch (place == null ? "" : place) {
            case "moon" -> "Watch the ground: meteors fall on the marked spots.";
            case "mars" -> "Dust storms blow over this rift, and Drill Breakers walk out of the dust.";
            case "venus" -> "The ground bubbles before an acid geyser erupts. Step aside.";
            case "mercury" -> "Solar flares: you get 5 seconds to hide from the sun behind a block.";
            case "end" -> "Mobs jump straight to the drill here, and small rifts pull you in.";
            default -> null;
        };
    }

    /**
     * One tick of a running defence.
     * @param t the run's clock, breakers spawns that many Drill Breakers close to the drill
     */
    void tick(ServerLevel l, BlockPos drill, String place, int t, List<Mob> mobs, Mob champion, IntConsumer breakers) {
        Vec3 c = Vec3.atBottomCenterOf(drill);
        List<ServerPlayer> ps = l.getPlayers(p -> alive(p) && p.distanceToSqr(c) < 40 * 40);
        RandomSource r = l.random;
        switch (place == null ? "" : place) {
            case "moon" -> {
                if (t > 200 && t % 200 == 0) {
                    for (ServerPlayer p : ps) meteor(l, around(l, p.position(), 0, 4, r));
                    for (int i = 0; i < 3; i++) meteor(l, around(l, c, 5, 16, r));
                }
            }
            case "mars" -> {
                if (t > 300 && t % 700 == 0) {
                    storm = 180;
                    made++;
                    tell(l, c, "DUST STORM", DUST);
                    sound(l, c, SoundEvents.ELYTRA_FLYING, 1.2f, 0.6f);
                    breakers.accept(1 + ps.size() / 2);
                }
                if (storm > 0) storm(l, c, ps);
            }
            case "venus" -> {
                if (t > 200 && t % 160 == 0) {
                    for (ServerPlayer p : ps) if (r.nextInt(3) > 0) geyser(l, around(l, p.position(), 0, 3, r));
                    for (int i = 0; i < 4; i++) geyser(l, around(l, c, 4, 15, r));
                }
            }
            case "mercury" -> {
                if (t > 300 && t % 800 == 0) {
                    flareWarn = 100;
                    made++;
                    double a = r.nextDouble() * Math.PI * 2;
                    sun = new Vec3(Math.cos(a) * 0.86, 0.5, Math.sin(a) * 0.86);
                    tell(l, c, "SOLAR FLARE - HIDE BEHIND A BLOCK", SUN);
                    sound(l, c, SoundEvents.BEACON_ACTIVATE, 2f, 1.7f);
                }
                if (flareWarn > 0 || flare > 0) flare(l, c, ps);
            }
            case "end" -> {
                if (t > 200 && t % 120 == 0) jump(l, c, mobs, r);
                if (t > 300 && t % 440 == 0) {
                    Vec3 near = ps.isEmpty() ? c : ps.get(r.nextInt(ps.size())).position();
                    add(l, new Hazard(Kind.RIFT, around(l, near, 4, 7, r), 8, 30, 80, null));
                }
            }
            default -> { }
        }
        if (champion != null && champion.isAlive()) championTick(l, c, place == null ? "" : place, champion);
        for (Hazard h : List.copyOf(hazards)) hazard(l, h);
        hazards.removeIf(h -> h.t > h.warn + h.live);
    }

    // ---------- the places ----------

    private void meteor(ServerLevel l, Vec3 at) {
        add(l, new Hazard(Kind.METEOR, at, 3, 40, 1, null));
    }

    private void geyser(ServerLevel l, Vec3 at) {
        add(l, new Hazard(Kind.GEYSER, at, 1.6, 30, 50, null));
    }

    private void storm(ServerLevel l, Vec3 c, List<ServerPlayer> ps) {
        storm--;
        for (ServerPlayer p : ps) {
            if (storm % 40 == 0) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0, true, false));
            l.sendParticles(p, new DustParticleOptions(new Vector3f(0.78f, 0.47f, 0.28f), 3f), false, p.getX(), p.getY() + 1.5, p.getZ(), 26, 5, 1.8, 5, 0);
            if (storm % 3 == 0) l.sendParticles(p, ParticleTypes.WHITE_SMOKE, false, p.getX() - 6, p.getY() + 1.5, p.getZ(), 0, 1, 0.02, 0.15, 0.7);
        }
        if (storm % 60 == 0) sound(l, c, SoundEvents.SAND_BREAK, 2f, 0.5f);
    }

    /** Five seconds of warning with light streaks from the sun's side, then three seconds that burn everybody the sun can see. */
    private void flare(ServerLevel l, Vec3 c, List<ServerPlayer> ps) {
        boolean live = flareWarn <= 0;
        if (live) flare--;
        else if (--flareWarn == 0) {
            flare = 60;
            sound(l, c, SoundEvents.BLAZE_SHOOT, 3f, 0.5f);
        } else if (flareWarn % 20 == 0) sound(l, c, SoundEvents.NOTE_BLOCK_BELL.value(), 2f, 1f + (100 - flareWarn) / 100f);
        for (ServerPlayer p : ps) {
            Vec3 eye = p.getEyePosition(), from = eye.add(sun.scale(live ? 9 : 6));
            boolean safe = covered(l, p, sun);
            for (int i = 0; i < (live ? 5 : 1); i++) {
                Vec3 s = from.add((l.random.nextDouble() - 0.5) * 7, (l.random.nextDouble() - 0.5) * 4, (l.random.nextDouble() - 0.5) * 7);
                l.sendParticles(p, live ? ParticleTypes.FLAME : ParticleTypes.END_ROD, true, s.x, s.y, s.z, 0, -sun.x, -sun.y, -sun.z, live ? 0.9 : 0.3);
            }
            if ((live ? flare : flareWarn) % 10 == 0)
                p.displayClientMessage(net.minecraft.network.chat.Component.literal(safe ? "In the shade" : live ? "Too hot! Find shade" : "The sun can see you!  " + (flareWarn / 20 + 1))
                        .withStyle(safe ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED), true);
            if (live && !safe && flare % 20 == 0) {
                p.hurt(l.damageSources().onFire(), 5);
                p.igniteForSeconds(3);
            }
        }
    }

    static boolean covered(ServerLevel l, Entity p, Vec3 sun) {
        for (double y : new double[] { 0.4, p.getEyeHeight() }) {
            Vec3 a = p.position().add(0, y, 0);
            if (l.clip(new ClipContext(a, a.add(sun.scale(24)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.BLOCK) return false;
        }
        return true;
    }

    /** End: a mob that is still far away jumps next to the drill. */
    private void jump(ServerLevel l, Vec3 c, List<Mob> mobs, RandomSource r) {
        made++;
        int n = 0;
        for (Mob m : mobs) {
            double d = m.distanceToSqr(c);
            if (d < 9 * 9 || n >= 2 || m.getTags().contains(Seismic.CHAMPION)) continue;
            Vec3 to = around(l, c, 3, 6, r);
            puff(l, ParticleTypes.PORTAL, m.position().add(0, 1, 0), 30, 0.4, 0.8);
            m.teleportTo(to.x, to.y, to.z);
            puff(l, ParticleTypes.REVERSE_PORTAL, to.add(0, 1, 0), 30, 0.4, 0.1);
            sound(l, to, SoundEvents.ENDERMAN_TELEPORT, 1f, 0.8f);
            n++;
        }
    }

    // ---------- the champion ----------

    private void championTick(ServerLevel l, Vec3 c, String place, Mob champ) {
        List<ServerPlayer> near = l.getPlayers(p -> alive(p) && p.distanceToSqr(champ) < 16 * 16);
        if (blink >= 0 && blink-- == 0) behind(l, champ);
        if (--strike > 0) return;
        if (near.isEmpty()) {
            strike = 20;
            return;
        }
        strike = 240;
        champion(l, place, champ, near);
    }

    /** The attack in the style of the place. */
    void champion(ServerLevel l, String place, Mob champ, List<ServerPlayer> near) {
        Vec3 at = champ.position();
        if (champ instanceof CtcGeoMob g) g.playSpecial();
        switch (place) {
            case "wilds" -> {   // roots hold whoever stays on the marked spot
                sound(l, at, SoundEvents.ROOTS_BREAK, 2f, 0.5f);
                for (ServerPlayer p : near) add(l, new Hazard(Kind.ROOTS, ground(l, p.position()), 2.2, 25, 40, champ));
            }
            case "moon" -> {   // a leap of low gravity, with a meteor on the way down
                sound(l, at, SoundEvents.BEACON_POWER_SELECT, 2f, 0.6f);
                Fx.at(l, Fx.Shape.RING, at, 9f, MOON, 20);
                for (ServerPlayer p : near) if (p.distanceToSqr(champ) < 81) {
                    p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 2, false, false));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 70, 0, false, false));
                }
                for (ServerPlayer p : near) meteor(l, ground(l, p.position()));
            }
            case "mars" -> {   // rubrium spikes run along the ground to every player
                sound(l, at, SoundEvents.ANVIL_LAND, 1.5f, 0.5f);
                for (ServerPlayer p : near) {
                    Vec3 d = p.position().subtract(at).multiply(1, 0, 1);
                    d = d.lengthSqr() < 0.01 ? champ.getLookAngle() : d.normalize();
                    for (int i = 1; i <= 8; i++) add(l, new Hazard(Kind.SPIKE, ground(l, at.add(d.scale(i * 1.9))), 1.3, 10 + i * 3, 1, champ));
                }
            }
            case "venus" -> {   // acid pools that stay
                sound(l, at, SoundEvents.SLIME_BLOCK_BREAK, 2f, 0.5f);
                for (ServerPlayer p : near) add(l, new Hazard(Kind.POOL, ground(l, p.position()), 2.6, 25, 120, champ));
            }
            case "mercury" -> {   // a small flare of its own: from the champion's side
                Vec3 d = near.isEmpty() ? champ.getLookAngle() : near.get(0).position().subtract(at).normalize();
                if (flareWarn <= 0 && flare <= 0) {
                    sun = new Vec3(-d.x, 0.25, -d.z).normalize();
                    flareWarn = 40;
                    tell(l, at, "THE CHAMPION FLARES UP", SUN);
                }
            }
            case "end" -> {   // vanishes and stands behind its target a second later
                sound(l, at, SoundEvents.ENDERMAN_STARE, 1.5f, 0.6f);
                puff(l, ParticleTypes.PORTAL, at.add(0, 1.5, 0), 80, 0.8, 1);
                blink = 20;
            }
            default -> { }
        }
    }

    private void behind(ServerLevel l, Mob champ) {
        LivingEntity t = champ.getTarget();
        if (t == null || !t.isAlive() || t.distanceToSqr(champ) > 24 * 24) return;
        Vec3 look = t.getLookAngle().multiply(1, 0, 1);
        Vec3 to = t.position().subtract((look.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : look.normalize()).scale(2.6));
        if (!champ.randomTeleport(to.x, to.y, to.z, true)) return;
        sound(l, to, SoundEvents.ENDERMAN_TELEPORT, 2f, 0.6f);
        Fx.at(l, Fx.Shape.RING, to, 4f, VOID, 14);
        if (t instanceof ServerPlayer p && alive(p) && p.distanceToSqr(champ) < 16) {
            p.hurt(l.damageSources().mobAttack(champ), 10);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
        }
    }

    // ---------- marked spots ----------

    private void add(ServerLevel l, Hazard h) {
        made++;
        if (hazards.size() >= 60) return;
        hazards.add(h);
        if (h.kind == Kind.SPIKE) return;
        Fx.at(l, Fx.Shape.RING, h.at.add(0, 0.1, 0), (float) h.radius, color(h.kind), Math.max(12, h.warn));
        if (h.kind == Kind.GEYSER) sound(l, h.at, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1f, 0.6f);
    }

    private static int color(Kind k) {
        return switch (k) {
            case METEOR -> MOON;
            case GEYSER, POOL -> ACID;
            case SPIKE -> DUST;
            case ROOTS -> ROOT;
            case RIFT -> VOID;
        };
    }

    private void hazard(ServerLevel l, Hazard h) {
        h.t++;
        boolean live = h.t > h.warn, hit = h.t == h.warn + 1;
        int col = color(h.kind);
        if (!live && h.t % 4 == 0 || h.kind == Kind.POOL && h.t % 5 == 0 || h.kind == Kind.ROOTS && h.t % 6 == 0)   // the edge of the marked spot
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                l.sendParticles(dust(col, 1.1f), h.at.x + Math.cos(a) * h.radius, h.at.y + 0.15, h.at.z + Math.sin(a) * h.radius, 1, 0, 0, 0, 0);
            }
        switch (h.kind) {
            case METEOR -> {
                if (!live && h.t > h.warn - 14) {
                    double y = (h.warn - h.t) * 1.6;
                    puff(l, ParticleTypes.FLAME, h.at.add(y * 0.35, y, 0), 10, 0.35, 0.02);
                    puff(l, ParticleTypes.LARGE_SMOKE, h.at.add(y * 0.35 + 0.6, y + 1.4, 0), 6, 0.3, 0.01);
                }
                if (hit) {
                    l.sendParticles(ParticleTypes.EXPLOSION, h.at.x, h.at.y + 0.6, h.at.z, 4, 0.9, 0.3, 0.9, 0);
                    l.sendParticles(ParticleTypes.END_ROD, h.at.x, h.at.y + 0.4, h.at.z, 24, 0.6, 0.3, 0.6, 0.18);
                    sound(l, h.at, SoundEvents.GENERIC_EXPLODE.value(), 1.3f, 1.1f);
                    for (ServerPlayer p : in(l, h)) {
                        p.hurt(l.damageSources().explosion(null, h.owner), 11);
                        push(p, h.at, 0.7, 0.5);
                    }
                }
            }
            case GEYSER -> {
                if (!live) puff(l, ParticleTypes.ITEM_SLIME, h.at.add(0, 0.2, 0), 2, h.radius * 0.4, 0.02);
                else {
                    if (hit) sound(l, h.at, SoundEvents.LAVA_EXTINGUISH, 1.2f, 0.6f);
                    for (int i = 0; i < 5; i++) l.sendParticles(dust(ACID, 2.2f), h.at.x, h.at.y + i * 1.1 + 0.4, h.at.z, 3, 0.35, 0.4, 0.35, 0);
                    l.sendParticles(ParticleTypes.SNEEZE, h.at.x, h.at.y + 5, h.at.z, 3, 0.8, 0.3, 0.8, 0.03);
                    if (h.t % 10 == 1) for (ServerPlayer p : in(l, h)) {
                        p.hurt(l.damageSources().magic(), 4);
                        p.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
                        p.setDeltaMovement(p.getDeltaMovement().x, 0.75, p.getDeltaMovement().z);
                        p.hurtMarked = true;
                    }
                }
            }
            case SPIKE -> {
                if (hit) {
                    for (int i = 0; i < 6; i++) l.sendParticles(dust(0xFFE0603C, 2f - i * 0.2f), h.at.x, h.at.y + 0.2 + i * 0.35, h.at.z, 3, 0.35 - i * 0.05, 0.1, 0.35 - i * 0.05, 0);
                    puff(l, ParticleTypes.LAVA, h.at, 2, 0.2, 0);
                    sound(l, h.at, SoundEvents.BASALT_BREAK, 1f, 0.6f);
                    for (ServerPlayer p : in(l, h)) {
                        p.hurt(l.damageSources().mobAttack(h.owner), 9);
                        push(p, h.at, 0.2, 0.55);
                    }
                }
            }
            case ROOTS -> {
                if (hit) sound(l, h.at, SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.5f);
                if (live) {
                    puff(l, ParticleTypes.COMPOSTER, h.at.add(0, 0.4, 0), 4, h.radius * 0.5, 0);
                    if (h.t % 10 == 1) for (ServerPlayer p : in(l, h)) {
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 5, false, false));
                        if (h.t % 20 == 6 || hit) p.hurt(l.damageSources().mobAttack(h.owner), 5);
                    }
                }
            }
            case POOL -> {
                if (live) {
                    l.sendParticles(dust(ACID, 1.8f), h.at.x, h.at.y + 0.1, h.at.z, 6, h.radius * 0.5, 0.02, h.radius * 0.5, 0);
                    if (h.t % 15 == 0) for (ServerPlayer p : in(l, h)) {
                        p.hurt(l.damageSources().magic(), 3);
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
                    }
                }
            }
            case RIFT -> {
                Vec3 mid = h.at.add(0, 1.2, 0);
                puff(l, ParticleTypes.PORTAL, mid, live ? 14 : 5, live ? 1.4 : 0.5, 0.8);
                if (hit) {
                    Fx.at(l, Fx.Shape.VORTEX, mid, 4f, VOID, h.live);
                    sound(l, h.at, SoundEvents.PORTAL_TRIGGER, 0.7f, 1.5f);
                }
                if (live) for (ServerPlayer p : in(l, h)) {
                    Vec3 d = mid.subtract(p.position().add(0, 0.8, 0));
                    if (d.length() < 1.8) {
                        if (h.t % 10 == 0) p.hurt(l.damageSources().magic(), 4);
                    } else {
                        Vec3 v = d.normalize().scale(p.isShiftKeyDown() ? 0.04 : 0.09);   // sneaking holds you better
                        p.push(v.x, v.y * 0.3, v.z);
                        p.hurtMarked = true;
                    }
                }
            }
        }
    }

    // ---------- small things ----------

    private static boolean alive(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    private static List<ServerPlayer> in(ServerLevel l, Hazard h) {
        return l.getPlayers(p -> alive(p) && Math.hypot(p.getX() - h.at.x, p.getZ() - h.at.z) <= h.radius && Math.abs(p.getY() - h.at.y) < 4.5);
    }

    private static void push(ServerPlayer p, Vec3 from, double side, double up) {
        Vec3 d = p.position().subtract(from).multiply(1, 0, 1);
        d = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(side);
        p.push(d.x, up, d.z);
        p.hurtMarked = true;
    }

    private static ParticleOptions dust(int color, float size) {
        return new DustParticleOptions(new Vector3f((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f), size);
    }

    private static void puff(ServerLevel l, ParticleOptions o, Vec3 at, int n, double spread, double speed) {
        l.sendParticles(o, at.x, at.y, at.z, n, spread, spread * 0.6, spread, speed);
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float volume, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
    }

    private static void tell(ServerLevel l, Vec3 c, String text, int color) {
        for (ServerPlayer p : l.players()) if (p.distanceToSqr(c) < 64 * 64) Momentum.burst(p, null, text, color & 0xFFFFFF, 2);
    }

    /** A spot on the ground min..max blocks around a point, on about the same height. */
    private static Vec3 around(ServerLevel l, Vec3 c, double min, double max, RandomSource r) {
        double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
        return ground(l, c.add(Math.cos(a) * d, 0, Math.sin(a) * d));
    }

    private static Vec3 ground(ServerLevel l, Vec3 at) {
        BlockPos b = BlockPos.containing(at.x, at.y + 3, at.z);
        for (int i = 0; i < 10; i++) if (!l.getBlockState(b.below(i)).getCollisionShape(l, b.below(i)).isEmpty() && l.getBlockState(b.below(i - 1)).getCollisionShape(l, b.below(i - 1)).isEmpty())
            return new Vec3(at.x, b.getY() - i + 1, at.z);
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ());
        return new Vec3(at.x, Math.abs(y - at.y) <= 8 ? y : at.y, at.z);
    }

    /** Runs every place for a while without players and lets the champion use every attack once. */
    static String selfTest(ServerLevel l, BlockPos at) {
        if (!(GeoMobs.TYPES.get(CtcGeoMob.Kind.SIEGE_WARDEN).get().create(l) instanceof Mob champ)) return "no champion";
        champ.moveTo(at.getX() + 3, at.getY(), at.getZ(), 0, 0);
        for (String place : new String[] { "wilds", "moon", "mars", "venus", "mercury", "end" }) {
            DrillEvents e = new DrillEvents();
            int[] breakers = { 0 };
            for (int t = 1; t <= 1700; t++) {
                e.tick(l, at, place, t, List.of(champ), null, n -> breakers[0] += n);
                if (t % 300 == 0) e.champion(l, place, champ, List.of());
            }
            if (e.made == 0 != place.equals("wilds")) return place + ": " + e.made + " events";
            if (place.equals("mars") && breakers[0] == 0) return "no breakers out of the dust";
            if (!place.equals("wilds") && warning(place) == null) return place + " has no warning";
        }
        for (Kind k : Kind.values()) {
            DrillEvents e = new DrillEvents();
            e.add(l, new Hazard(k, Vec3.atBottomCenterOf(at), 2, 10, 20, champ));
            if (e.alert() == null) return k + " says nothing";
            for (int t = 0; t < 40; t++) e.tick(l, at, "wilds", t, List.of(), null, n -> { });
            if (!e.hazards.isEmpty()) return k + " never ends";
        }
        champ.discard();
        return null;
    }
}
