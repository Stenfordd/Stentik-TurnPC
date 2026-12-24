package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 3.4: how the four champions of the sealed sites and the small mobs around them fight. The Null Strider (Moon) stomps with
 * its legs and jumps over the arena, the Dune Devourer (Mars) dives and comes up under you, the Caustic Brewer (Venus) leaves
 * puddles and heals itself unless you hit it, the Helios Engine (Mercury) burns everybody who does not stand in the shade.
 * Everything is painted on the ground first ({@link Omen}); after its great attack each one stands open for a moment.
 */
public final class PlanetMobs {
    static final int OPEN = 80;
    static final int ACID = 0xFF9CE030;

    private PlanetMobs() {
    }

    /** What such a mob remembers. */
    public static final class Mind {
        /** Ticks until the attack that runs is over / until the next one / that it stands open. */
        int busy, wait = 50, open;
        /** Under the ground or high up: cannot be hit. */
        int away;
        int step, brew;
        float brewHurt;
        /** The middle of its arena (where it was first seen when it has none). */
        Vec3 home;
        boolean rage;
        /** Ticks until the flare; whoever has no block between himself and the sun then burns. */
        public int flare;
        final List<Pool> pools = new ArrayList<>();
    }

    record Pool(Vec3 at, double r, long until) {}

    // ------------------------------------------------------------------ small things

    private static boolean hittable(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    private static List<ServerPlayer> near(CtcGeoMob m, ServerLevel l, double r) {
        return l.getPlayers(p -> hittable(p) && p.distanceToSqr(m) < r * r);
    }

    private static double yaw(Vec3 from, Vec3 to) {
        return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static Vec3 dir(double yaw) {
        return Vec3.directionFromRotation(0, (float) yaw);
    }

    private static void sound(CtcGeoMob m, SoundEvent s, float volume, float pitch) {
        m.level().playSound(null, m.getX(), m.getY(), m.getZ(), s, SoundSource.HOSTILE, volume, pitch);
    }

    private static void puff(ServerLevel l, ParticleOptions o, Vec3 at, int n, double spread, double speed) {
        l.sendParticles(o, at.x, at.y, at.z, n, spread, spread * 0.4, spread, speed);
    }

    private static ParticleOptions dust(int c, float size) {
        return new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), size);
    }

    static int color(CtcGeoMob.Kind k) {
        return switch (k) {
            case NULL_STRIDER, MOON_HOPPER -> 0xFFA4ECFC;
            case DUNE_DEVOURER, DUST_BURROWER -> 0xFFFF8038;
            case CAUSTIC_BREWER, ACID_SPITTER -> 0xFFC8EE34;
            default -> 0xFFFFC83C;
        };
    }

    private static void hit(CtcGeoMob m, ServerPlayer p, double k, Vec3 from, double side, double up) {
        p.hurt(m.damageSources().mobAttack(m), (float) (m.getAttributeValue(Attributes.ATTACK_DAMAGE) * k));
        Vec3 d = p.position().subtract(from).multiply(1, 0, 1);
        d = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(side);
        p.push(d.x, up, d.z);
        p.hurtMarked = true;
    }

    private static Vec3 floor(CtcGeoMob m, Vec3 at) {
        return new Vec3(at.x, m.mind.home == null ? m.getY() : m.mind.home.y, at.z);
    }

    /** The mob stands still and does nothing else until then. */
    private static void act(CtcGeoMob m, int anim, int ticks, int pause) {
        m.mind.busy = ticks;
        m.mind.wait = ticks + (m.mind.rage ? pause * 2 / 3 : pause);
        m.playSpecial(anim);
        m.getNavigation().stop();
    }

    private static void circle(CtcGeoMob m, ServerLevel l, Vec3 at, double r, int warn, double k, ParticleOptions burst, SoundEvent snd) {
        Vec3 f = floor(m, at);
        Omen.cast(l, m, m, Omen.Shape.CIRCLE, f, r, 0, 0, Omen.DANGER, warn, null, p -> hit(m, p, k, f, 0.4, 0.35), () -> {
            puff(l, burst, f.add(0, 0.4, 0), (int) (12 + r * 7), r * 0.4, 0.08);
            Fx.at(l, Fx.Shape.RING, f, (float) r, color(m.kind), 10);
            if (snd != null) l.playSound(null, f.x, f.y, f.z, snd, SoundSource.HOSTILE, 1f, 0.8f + l.random.nextFloat() * 0.3f);
        });
    }

    private static void line(CtcGeoMob m, ServerLevel l, Vec3 from, double yaw, double len, double width, int warn, double k, int burn, int color) {
        Vec3 f = floor(m, from), e = f.add(dir(yaw).scale(len));
        Omen.cast(l, m, m, Omen.Shape.LINE, f, len, width, yaw, Omen.DANGER, warn, null, p -> {
            hit(m, p, k, f, 0.4, 0.3);
            if (burn > 0) p.igniteForSeconds(burn);
        }, () -> Fx.shot(l, Fx.Shape.BEAM, f.add(0, 0.7, 0), e.add(0, 0.7, 0), (float) Math.max(0.5, width * 0.4), color, 10));
    }

    private static void tell(CtcGeoMob m, ServerLevel l, String text, int color) {
        for (ServerPlayer p : l.getPlayers(p -> p.distanceToSqr(m) < 34 * 34)) Momentum.burst(p, null, text, color & 0xFFFFFF, 1);
    }

    private static void open(CtcGeoMob m, ServerLevel l) {
        if (!m.isAlive()) return;
        m.mind.open = OPEN;
        m.mind.busy = Math.max(m.mind.busy, 50);
        m.mind.wait = Math.max(m.mind.wait, OPEN - 10);
        sound(m, SoundEvents.BEACON_DEACTIVATE, 2f, 1.4f);
        tell(m, l, "IT STANDS OPEN", 0xFFE08A);
    }

    // ------------------------------------------------------------------ every tick

    static void tick(CtcGeoMob m, ServerLevel l, LivingEntity t) {
        Mind d = m.mind;
        boolean near = t != null && t.isAlive();
        if (d.wait > 0) d.wait--;
        if (d.away > 0) d.away--;
        if (d.open > 0) {
            d.open--;
            if (m.tickCount % 3 == 0) puff(l, ParticleTypes.CRIT, m.position().add(0, m.getBbHeight() * 0.6, 0), 4, 0.7, 0.2);
        }
        if (d.busy > 0) {
            d.busy--;
            m.go(null, 0);
            if (d.away <= 0 && m.kind.champion()) m.setDeltaMovement(0, Math.min(0, m.getDeltaMovement().y), 0);
        }
        long now = l.getGameTime();
        if (!d.pools.isEmpty()) {
            d.pools.removeIf(p -> now >= p.until);
            if (now % 10 == 0) for (Pool p : d.pools) {
                puff(l, dust(ACID, 1.5f), p.at.add(0, 0.2, 0), 6, p.r * 0.4, 0);
                for (ServerPlayer q : l.getPlayers(PlanetMobs::hittable)) if (Math.abs(q.getY() - p.at.y) < 1.2 && q.position().subtract(p.at).horizontalDistance() < p.r) {
                    q.hurt(m.damageSources().mobAttack(m), 2);
                    q.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0));
                }
            }
        }
        if (!m.kind.champion()) {
            if (near && d.wait <= 0) small(m, l, t);
            return;
        }
        if (d.home == null) d.home = m.position();
        if (d.flare > 0) flare(m, l);
        if (d.brew > 0) brew(m, l);
        if (d.away <= 0 && m.position().subtract(d.home).horizontalDistance() > 19) m.teleportTo(d.home.x, d.home.y, d.home.z);   // carried off or lured away
        if (m.kind == CtcGeoMob.Kind.HELIOS_ENGINE && m.tickCount % 10 == 0) {   // drifts after you, but stays near the middle
            Vec3 to = !near || d.busy > 0 ? null : t.position().subtract(d.home).multiply(1, 0, 1);
            m.go(to == null ? null : d.home.add(to.length() > 5 ? to.normalize().scale(5) : to), 0.8);
        }
        if (!near || d.busy > 0 || d.wait > 0 || m.distanceTo(t) > 34) return;
        if (!d.rage && m.getHealth() < m.getMaxHealth() * 0.5f) {
            d.rage = true;
            sound(m, SoundEvents.WARDEN_ROAR, 2f, 1.1f);
            Fx.at(l, Fx.Shape.RING, m.position(), 14, 0xFFFF7A5A, 24);
            tell(m, l, "OVERDRIVE", 0xFF7A5A);
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1_000_000, 0, false, false));
        }
        m.getLookControl().setLookAt(t, 60, 30);
        m.setYRot((float) yaw(m.position(), t.position()));
        m.yBodyRot = m.yHeadRot = m.getYRot();
        switch (m.kind) {
            case NULL_STRIDER -> strider(m, l, t);
            case DUNE_DEVOURER -> devourer(m, l, t);
            case CAUSTIC_BREWER -> brewer(m, l, t);
            default -> helios(m, l, t);
        }
        d.step++;
    }

    /** Damage after what the kind does about it; 0 = nothing gets through. */
    static float hurt(CtcGeoMob m, DamageSource s, float amount) {
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        if (m.mind.away > 0) return 0;
        if (!m.kind.champion()) return s.getEntity() == null && !(m.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) ? 0 : amount;   // no air, heat or acid does it for you
        if (s.getEntity() == null) return 0;
        if (m.mind.brew > 0) m.mind.brewHurt += amount;
        return m.mind.open > 0 ? amount * 1.5f : amount;
    }

    // ------------------------------------------------------------------ Null Strider

    private static void strider(CtcGeoMob m, ServerLevel l, LivingEntity t) {
        Mind d = m.mind;
        Vec3 at = m.position();
        switch (d.step % 4) {
            case 0 -> {   // Stilts: its feet come down one after the other, the last one at you
                act(m, 2, 62, 40);
                double y = yaw(at, t.position());
                for (int i = 0; i < 4; i++) {
                    Vec3 s = at.add(dir(y + 45 + i * 90).scale(4.5));
                    int n = i;
                    Omen.later(l, m, 1 + i * 7, () -> circle(m, l, s, 3.2, 24, 1.1, n % 2 == 0 ? ParticleTypes.CLOUD : ParticleTypes.POOF, SoundEvents.ANVIL_LAND));
                }
                for (int i = 0; i < (d.rage ? 3 : 2); i++) Omen.later(l, m, 18 + i * 12, () -> {
                    for (ServerPlayer p : near(m, l, 30)) circle(m, l, p.position(), 2.8, 24, 1, ParticleTypes.CLOUD, SoundEvents.ANVIL_LAND);
                });
            }
            case 1 -> {   // Zero Gravity: whoever stands close loses the ground, then a wave rolls out under the rest
                act(m, 1, 56, 50);
                sound(m, SoundEvents.BEACON_AMBIENT, 3f, 1.7f);
                Vec3 f = floor(m, at);
                Fx.at(l, Fx.Shape.IMPLODE, f.add(0, 0.2, 0), 9, color(m.kind), 34);
                Omen.cast(l, m, m, Omen.Shape.CIRCLE, f, 8.5, 0, 0, Omen.DANGER, 36, null, p -> {
                    hit(m, p, 0.7, f, 0, 0.9);
                    p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1, false, false));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 90, 0, false, true));
                }, () -> {
                    puff(l, ParticleTypes.END_ROD, f.add(0, 0.6, 0), 80, 4.5, 0.12);
                    sound(m, SoundEvents.WARDEN_SONIC_BOOM, 1f, 1.5f);
                    for (int i = 0; i < (d.rage ? 2 : 1); i++) Omen.later(l, m, 1 + i * 20, () ->
                        Omen.cast(l, m, m, Omen.Shape.WAVE, f, 19, 34, 0, 0xFF6FE8FF, 8, null, p -> hit(m, p, 0.8, f, 0.5, 0.5), null));
                });
            }
            case 2 -> {   // Meteors all over the place
                act(m, 1, 30, 70);
                sound(m, SoundEvents.AMETHYST_BLOCK_CHIME, 3f, 0.5f);
                for (int w = 0; w < (d.rage ? 4 : 3); w++) Omen.later(l, m, 1 + w * 15, () -> {
                    for (ServerPlayer p : near(m, l, 30)) meteor(m, l, p.position());
                    for (int i = 0; i < 4; i++) {
                        double a = l.random.nextDouble() * Math.PI * 2, r = Math.sqrt(l.random.nextDouble()) * 15;
                        meteor(m, l, d.home.add(Math.cos(a) * r, 0, Math.sin(a) * r));
                    }
                });
            }
            default -> {  // Moonfall: up it goes, and comes down where you were
                act(m, 3, 74, 40);
                sound(m, SoundEvents.BREEZE_JUMP, 2f, 0.6f);
                Omen.later(l, m, 14, () -> {
                    d.away = 34;
                    m.setNoGravity(true);
                    m.setDeltaMovement(0, 1.7, 0);
                    m.hurtMarked = true;
                    puff(l, ParticleTypes.CLOUD, m.position(), 50, 1.4, 0.2);
                    List<ServerPlayer> ps = near(m, l, 34);
                    Vec3 to = floor(m, ps.isEmpty() ? d.home : ps.get(l.random.nextInt(ps.size())).position());
                    Fx.at(l, Fx.Shape.PILLAR, to, 1.4f, color(m.kind), 32);
                    Omen.cast(l, m, m, Omen.Shape.CIRCLE, to, 6, 0, 0, Omen.DANGER, 32, null, p -> hit(m, p, 1.6, to, 1, 0.7), () -> {
                        m.setNoGravity(false);
                        m.setDeltaMovement(Vec3.ZERO);
                        m.teleportTo(to.x, to.y, to.z);
                        d.away = 0;
                        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, to.x, to.y + 0.5, to.z, 1, 0, 0, 0, 0);
                        sound(m, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.6f);
                        Omen.cast(l, m, m, Omen.Shape.WAVE, to, 20, 34, 0, 0xFF6FE8FF, 4, null, p -> hit(m, p, 0.8, to, 0.4, 0.5), null);
                        open(m, l);
                    });
                });
            }
        }
    }

    private static void meteor(CtcGeoMob m, ServerLevel l, Vec3 at) {
        circle(m, l, at, 2.5, 30, 0.9, ParticleTypes.FLAME, SoundEvents.DEEPSLATE_BREAK);
        Vec3 f = floor(m, at);
        Omen.later(l, m, 22, () -> Fx.shot(l, Fx.Shape.BEAM, f.add(4, 18, 3), f, 0.8f, 0xFFFFC890, 9));
    }

    // ------------------------------------------------------------------ Dune Devourer

    private static void devourer(CtcGeoMob m, ServerLevel l, LivingEntity t) {
        Mind d = m.mind;
        Vec3 at = m.position();
        switch (d.step % 4) {
            case 0 -> {   // Burrow: it follows you under the sand, the third time it comes up
                act(m, 1, 82, 40);
                sound(m, SoundEvents.WARDEN_DIG, 2f, 0.9f);
                Omen.later(l, m, 20, () -> d.away = 40);
                for (int i = 0; i < 3; i++) {
                    int n = i;
                    Omen.later(l, m, 18 + i * 12, () -> {
                        List<ServerPlayer> ps = near(m, l, 34);
                        if (ps.isEmpty() || !m.isAlive()) return;
                        for (ServerPlayer p : n == 2 ? List.of(ps.get(l.random.nextInt(ps.size()))) : ps) {
                            Vec3 to = floor(m, p.position());
                            circle(m, l, to, n == 2 ? 4 : 2.6, n == 2 ? 26 : 22, n == 2 ? 1.5 : 0.8, dust(0xFFC0683E, 2.5f), n == 2 ? SoundEvents.WARDEN_EMERGE : SoundEvents.SAND_BREAK);
                            if (n == 2) Omen.later(l, m, 18, () -> {
                                m.teleportTo(to.x, to.y, to.z);
                                puff(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, to.add(0, 0.4, 0), 24, 1.4, 0.06);
                            });
                            if (n == 2) Omen.later(l, m, 27, () -> open(m, l));
                        }
                    });
                }
            }
            case 1 -> {   // Sandblast: three cones side by side, one after the other
                act(m, 2, 66, 40);
                sound(m, SoundEvents.HORSE_BREATHE, 3f, 0.4f);
                double y = yaw(at, t.position()), side = l.random.nextBoolean() ? 50 : -50;
                Vec3 f = floor(m, at);
                for (int i = 0; i < 3; i++) {
                    double a = y - side + i * side;
                    Omen.later(l, m, 1 + i * 14, () -> Omen.cast(l, m, m, Omen.Shape.CONE, f, 15, 26, a, Omen.DANGER, 28, null, p -> {
                        hit(m, p, 0.9, f, 1.2, 0.35);
                        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, true));
                    }, () -> {
                        for (int k = 2; k < 15; k += 2) puff(l, dust(0xFFC8A076, 3f), f.add(dir(a).scale(k)).add(0, 0.9, 0), 8, k * 0.22, 0);
                        sound(m, SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.6f);
                    }));
                }
            }
            case 2 -> {   // Fault Lines: cracks from the middle, then between them
                act(m, 1, 40, 70);
                d.busy = 40;
                double y = yaw(d.home, t.position());
                for (int w = 0; w < (d.rage ? 3 : 2); w++) {
                    int n = w;
                    Omen.later(l, m, 1 + w * 22, () -> {
                        for (int i = 0; i < 6; i++) line(m, l, d.home, y + i * 60 + (n % 2) * 30, 18, 2.4, 30, 1, 2, 0xFFFF7030);
                        sound(m, SoundEvents.DEEPSLATE_BREAK, 2f, 0.5f);
                    });
                }
            }
            default -> {  // Coil: around itself, then the ring outside
                act(m, 3, 58, 40);
                Vec3 f = floor(m, at);
                boolean out = l.random.nextBoolean();
                for (int i = 0; i < 2; i++) {
                    boolean in = i == 0 != out;
                    Omen.later(l, m, 1 + i * 24, () -> Omen.cast(l, m, m, in ? Omen.Shape.CIRCLE : Omen.Shape.DONUT, f, in ? 6.5 : 5.5, 17, 0, Omen.DANGER, 28, null, p -> hit(m, p, 1.1, f, 0.9, 0.45), () -> {
                        Fx.at(l, Fx.Shape.RING, f, in ? 6.5f : 17, color(m.kind), 12);
                        sound(m, SoundEvents.PLAYER_ATTACK_SWEEP, 2f, 0.5f);
                    }));
                }
            }
        }
    }

    // ------------------------------------------------------------------ Caustic Brewer

    static void pool(CtcGeoMob m, ServerLevel l, Vec3 at, double r, int ticks) {
        if (m.mind.pools.size() > 14) m.mind.pools.remove(0);
        Vec3 f = floor(m, at);
        m.mind.pools.add(new Pool(f, r, l.getGameTime() + ticks));
        Omen.cast(l, m, m, Omen.Shape.CIRCLE, f, r, 0, 0, ACID, ticks, null, p -> { }, null);
    }

    private static void brewer(CtcGeoMob m, ServerLevel l, LivingEntity t) {
        Mind d = m.mind;
        Vec3 at = m.position();
        switch (d.step % 4) {
            case 0 -> {   // Flasks: they burst where you stand and stay
                act(m, 1, 48, 50);
                for (int i = 0; i < (d.rage ? 4 : 3); i++) Omen.later(l, m, 8 + i * 12, () -> {
                    for (ServerPlayer p : near(m, l, 30)) {
                        Vec3 to = p.position();
                        circle(m, l, to, 3, 26, 0.9, ParticleTypes.ITEM_SLIME, SoundEvents.SPLASH_POTION_BREAK);
                        Fx.shot(l, Fx.Shape.BEAM, m.position().add(0, 3, 0), to.add(0, 0.5, 0), 0.25f, ACID, 20);
                        Omen.later(l, m, 27, () -> pool(m, l, to, 2.8, 140));
                    }
                });
            }
            case 1 -> {   // The sprayer: a jet that sweeps over the arena
                act(m, 2, 74, 40);
                double y = yaw(at, t.position()), turn = l.random.nextBoolean() ? 13 : -13;
                sound(m, SoundEvents.LAVA_EXTINGUISH, 2f, 0.5f);
                int arms = d.rage ? 2 : 1;
                for (int i = 0; i < 9; i++) {
                    int n = i;
                    Omen.later(l, m, 1 + i * 5, () -> {
                        for (int k = 0; k < arms; k++) line(m, l, at, y - turn * 3 + n * turn + k * 180, 17, 3, 26, 0.9, 0, ACID);
                    });
                }
            }
            case 2 -> {   // Burst valve: away from it, and not where the lids fly
                act(m, 3, 60, 40);
                Vec3 f = floor(m, at);
                sound(m, SoundEvents.CREEPER_PRIMED, 2f, 0.5f);
                Omen.cast(l, m, m, Omen.Shape.CIRCLE, f, 8, 0, 0, Omen.DANGER, 40, null, p -> hit(m, p, 1.4, f, 1.1, 0.5), () -> {
                    puff(l, ParticleTypes.ITEM_SLIME, f.add(0, 0.6, 0), 160, 4, 0.3);
                    Fx.at(l, Fx.Shape.SPHERE, f.add(0, 1, 0), 8, ACID, 14);
                    sound(m, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.8f);
                    for (int i = 0; i < 6; i++) {
                        double a = i * Math.PI / 3 + l.random.nextDouble();
                        Vec3 s = f.add(Math.cos(a) * 11, 0, Math.sin(a) * 11);
                        circle(m, l, s, 2.6, 26, 0.9, ParticleTypes.ITEM_SLIME, SoundEvents.SLIME_BLOCK_BREAK);
                    }
                    open(m, l);
                });
            }
            default -> {  // The Brew: it drinks. Hit it hard enough and it chokes.
                act(m, 1, 104, 30);
                d.brew = 100;
                d.brewHurt = 0;
                sound(m, SoundEvents.WITCH_DRINK, 3f, 0.5f);
                tell(m, l, "IT DRINKS: HIT IT", 0xC8EE34);
            }
        }
    }

    /** How much it takes to make the Brewer choke. */
    static float choke(CtcGeoMob m, ServerLevel l) {
        return 30 * Math.max(1, near(m, l, 30).size());
    }

    private static void brew(CtcGeoMob m, ServerLevel l) {
        Mind d = m.mind;
        d.brew--;
        if (d.brew % 10 == 0) {
            m.heal(m.getMaxHealth() * 0.012f);
            puff(l, ParticleTypes.HAPPY_VILLAGER, m.position().add(0, 2.4, 0), 6, 0.8, 0);
            puff(l, dust(ACID, 1.6f), m.position().add(0, 2.6, 0), 10, 0.7, 0);
        }
        if (d.brewHurt >= choke(m, l)) {
            d.brew = 0;
            sound(m, SoundEvents.GENERIC_EXTINGUISH_FIRE, 2f, 0.6f);
            puff(l, ParticleTypes.LARGE_SMOKE, m.position().add(0, 2.6, 0), 40, 0.6, 0.08);
            open(m, l);
        }
    }

    // ------------------------------------------------------------------ Helios Engine

    private static void helios(CtcGeoMob m, ServerLevel l, LivingEntity t) {
        Mind d = m.mind;
        Vec3 at = m.position();
        switch (d.step % 5) {
            case 0 -> {   // Corona: near, far, near
                act(m, 2, 78, 40);
                Vec3 f = floor(m, at);
                boolean first = l.random.nextBoolean();
                for (int i = 0; i < 3; i++) {
                    boolean in = i % 2 == 0 == first;
                    Omen.later(l, m, 1 + i * 22, () -> Omen.cast(l, m, m, in ? Omen.Shape.CIRCLE : Omen.Shape.DONUT, f, in ? 7 : 6, 18, 0, Omen.DANGER, 28, null, p -> {
                        hit(m, p, 0.9, f, 0.5, 0.3);
                        p.igniteForSeconds(2);
                    }, () -> Fx.at(l, Fx.Shape.RING, f, in ? 7 : 18, color(m.kind), 12)));
                }
            }
            case 1 -> {   // Mirrors: beams from the rim, each through where you stand
                act(m, 1, 60, 50);
                double y0 = l.random.nextDouble() * 360;
                for (int i = 0; i < (d.rage ? 6 : 4); i++) {
                    double y = y0 + i * 100;
                    Omen.later(l, m, 1 + i * 11, () -> {
                        for (ServerPlayer p : near(m, l, 30)) line(m, l, p.position().subtract(dir(y).scale(17)), y, 34, 2.4, 30, 0.9, 3, 0xFFFFE080);
                        sound(m, SoundEvents.AMETHYST_CLUSTER_HIT, 2f, 0.7f);
                    });
                }
            }
            case 2 -> {   // Sundial: rays that turn around the middle, walk with them
                act(m, 2, 118, 40);
                m.teleportTo(d.home.x, m.getY(), d.home.z);
                double y0 = yaw(d.home, t.position()) + 45, turn = l.random.nextBoolean() ? 6 : -6;
                int arms = d.rage ? 4 : 3;
                for (int i = 0; i < 22; i++) {
                    int n = i;
                    Omen.later(l, m, 1 + i * 4, () -> {
                        for (int k = 0; k < arms; k++) line(m, l, d.home, y0 + n * turn + k * 360.0 / arms, 18, 1.6, 20, 0.6, 2, 0xFFFFC040);
                        if (n % 3 == 0) sound(m, SoundEvents.BEACON_AMBIENT, 2f, 1.6f);
                    });
                }
            }
            case 3 -> {   // Sparks that follow you
                act(m, 1, 20, 80);
                for (int i = 0; i < (d.rage ? 6 : 4); i++) Omen.later(l, m, 1 + i * 9, () -> {
                    for (ServerPlayer p : near(m, l, 30)) circle(m, l, p.position(), 2.6, 24, 0.8, ParticleTypes.FLAME, SoundEvents.FIRECHARGE_USE);
                });
            }
            default -> {  // High Noon: into the shade
                act(m, 3, 104, 40);
                d.flare = 100;
                sound(m, SoundEvents.BEACON_ACTIVATE, 3f, 0.5f);
                Fx.at(l, Fx.Shape.IMPLODE, m.position().add(0, 1.4, 0), 18, 0xFFFFC83C, 100);
                tell(m, l, "HIGH NOON: HIDE BEHIND A WALL", 0xFFE080);
            }
        }
    }

    /** Is there a block between the sun and this player's chest? */
    public static boolean shade(ServerLevel l, CtcGeoMob m, Vec3 feet) {
        Vec3 sun = m.position().add(0, m.getBbHeight() * 0.55, 0), to = feet.add(0, 1.1, 0);
        return l.clip(new ClipContext(sun, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, m)).getType() == HitResult.Type.BLOCK;
    }

    private static void flare(CtcGeoMob m, ServerLevel l) {
        Mind d = m.mind;
        d.flare--;
        List<ServerPlayer> ps = near(m, l, 34);
        if (d.flare > 0) {
            if (d.flare % 10 == 0) for (ServerPlayer p : ps) {
                boolean good = shade(l, m, p.position());
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("High Noon  " + (d.flare / 20 + 1) + (good ? "  You are in the shade" : "  The sun sees you!"))
                        .withStyle(good ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED), true);
            }
            if (d.flare % 4 == 0) puff(l, ParticleTypes.FLAME, m.position().add(0, 1.6, 0), 14, 1.4, 0.05);
            return;
        }
        Fx.at(l, Fx.Shape.SPHERE, m.position().add(0, 1.6, 0), 20, 0xFFFFE080, 16);
        l.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY() + 1.6, m.getZ(), 300, 8, 1.4, 8, 0.1);
        sound(m, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.5f);
        for (ServerPlayer p : ps) if (!shade(l, m, p.position())) {
            Omen.strike(m, p, (float) (m.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.9));
            p.igniteForSeconds(6);
        }
        open(m, l);
    }

    // ------------------------------------------------------------------ the small ones

    private static void small(CtcGeoMob m, ServerLevel l, LivingEntity t) {
        Mind d = m.mind;
        double far = m.distanceTo(t);
        Vec3 at = m.position();
        d.home = new Vec3(at.x, t.onGround() ? t.getY() : at.y, at.z);
        switch (m.kind) {
            case MOON_HOPPER -> {
                if (far < 3.5 || far > 14 || !m.onGround()) return;
                act(m, 1, 26, 60 + m.getRandom().nextInt(40));
                Vec3 to = t.position();
                circle(m, l, to, 2.2, 26, 1.1, ParticleTypes.CLOUD, SoundEvents.SLIME_JUMP);
                Omen.later(l, m, 6, () -> {
                    if (!m.isAlive()) return;
                    double g = Math.max(0.01, m.getGravity()), ticks = 20;
                    Vec3 v = to.subtract(m.position());
                    m.setDeltaMovement(v.x / ticks * 1.25, Math.min(1.1, g * ticks / 2), v.z / ticks * 1.25);
                    m.hurtMarked = true;
                    sound(m, SoundEvents.BREEZE_JUMP, 0.8f, 1.5f);
                });
            }
            case DUST_BURROWER -> {
                if (far > 14) return;
                act(m, 1, 40, 70 + m.getRandom().nextInt(50));
                sound(m, SoundEvents.SAND_BREAK, 1.4f, 0.6f);
                Omen.later(l, m, 9, () -> {
                    if (!m.isAlive() || !t.isAlive()) return;
                    d.away = 22;
                    Vec3 to = t.position();
                    circle(m, l, to, 2, 24, 1.1, dust(0xFFC0683E, 2f), SoundEvents.SAND_BREAK);
                    Omen.later(l, m, 21, () -> {
                        if (l.noCollision(m, m.getType().getSpawnAABB(to.x, to.y + 0.05, to.z))) m.teleportTo(to.x, to.y + 0.05, to.z);
                    });
                });
            }
            case ACID_SPITTER -> {
                if (far > 20 || !m.hasLineOfSight(t)) return;
                act(m, 1, 18, 60 + m.getRandom().nextInt(30));
                m.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
                Vec3 to = t.position().add(t.getDeltaMovement().multiply(8, 0, 8));
                Omen.later(l, m, 10, () -> {
                    if (!m.isAlive()) return;
                    sound(m, SoundEvents.LLAMA_SPIT, 1.2f, 0.7f);
                    Fx.shot(l, Fx.Shape.BEAM, m.getEyePosition(), to.add(0, 0.3, 0), 0.2f, ACID, 16);
                    circle(m, l, to, 2, 22, 0.8, ParticleTypes.ITEM_SLIME, SoundEvents.SLIME_BLOCK_BREAK);
                    Omen.later(l, m, 23, () -> pool(m, l, to, 1.8, 80));
                });
            }
            default -> {
                if (far > 20 || !m.hasLineOfSight(t)) return;
                act(m, 1, 28, 60 + m.getRandom().nextInt(40));
                double y = yaw(at, t.position());
                m.setYRot((float) y);
                m.yBodyRot = m.yHeadRot = m.getYRot();
                sound(m, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.8f);
                line(m, l, at, y, 18, 1.2, 26, 1, 3, 0xFFFFE080);
            }
        }
    }

    /** Which small mob and which champion belong to a planet. */
    static CtcGeoMob.Kind small(String place) {
        return switch (place) {
            case "moon" -> CtcGeoMob.Kind.MOON_HOPPER;
            case "mars" -> CtcGeoMob.Kind.DUST_BURROWER;
            case "venus" -> CtcGeoMob.Kind.ACID_SPITTER;
            default -> CtcGeoMob.Kind.GLARE_DRONE;
        };
    }

    static CtcGeoMob.Kind champion(String place) {
        return switch (place) {
            case "moon" -> CtcGeoMob.Kind.NULL_STRIDER;
            case "mars" -> CtcGeoMob.Kind.DUNE_DEVOURER;
            case "venus" -> CtcGeoMob.Kind.CAUSTIC_BREWER;
            default -> CtcGeoMob.Kind.HELIOS_ENGINE;
        };
    }

    /** CI: every kind goes through all of its attacks once. */
    static String selfTest(ServerLevel l, BlockPos at, ServerPlayer dummy) {
        dummy.moveTo(at.getX() + 5, at.getY(), at.getZ());
        for (CtcGeoMob.Kind k : CtcGeoMob.Kind.values()) {
            if (!k.planet()) continue;
            CtcGeoMob m = GeoMobs.create(k, l);
            if (m == null) return "no " + k;
            m.moveTo(at.getX(), at.getY(), at.getZ(), 0, 0);
            m.setOnGround(true);
            for (int i = 0; i < 12; i++) {
                m.mind.wait = m.mind.busy = m.mind.away = 0;
                m.mind.rage = i > 5;
                tick(m, l, dummy);
            }
            if (k.champion() && m.mind.step != 12) return k + " made " + m.mind.step + " attacks";
            if (Omen.planned(m) == 0) return k + " paints nothing";
            if (k.champion()) {
                m.mind.away = 5;
                if (hurt(m, l.damageSources().playerAttack(dummy), 10) != 0) return k + " can be hit while it is away";
                m.mind.away = 0;
                if (hurt(m, l.damageSources().playerAttack(dummy), 10) <= 0) return k + " cannot be hit";
                if (hurt(m, l.damageSources().drown(), 10) != 0) return k + " drowns";
            }
            Omen.cancel(m);
            m.discard();
        }
        return null;
    }
}
