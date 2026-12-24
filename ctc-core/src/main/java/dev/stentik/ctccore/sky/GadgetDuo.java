package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.List;

import dev.stentik.ctccore.Fx;
import dev.stentik.ctccore.Omen;
import dev.stentik.ctccore.PlayerMoves;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * 3.3: G held with two gadgets in Curios: both at once, and what the pair does together on top. The one in the first slot
 * leads, so the order matters: five gadgets, twenty combos.
 */
public enum GadgetDuo {
    FALLING_TIDE("star_astrolabe", "tide_conch", 0xFF5FC8FF),
    NIGHT_SKY("star_astrolabe", "eclipse_locket", 0xFF8A7BFF),
    METEOR_STORM("star_astrolabe", "storm_capacitor", 0xFF8FE8FF),
    SECOND_DAWN("star_astrolabe", "chrono_key", 0xFFFFD890),
    STAR_FOUNTAIN("tide_conch", "star_astrolabe", 0xFF7FD8FF),
    MOONLIT_TIDE("tide_conch", "eclipse_locket", 0xFF7FB0E8),
    THUNDER_SEA("tide_conch", "storm_capacitor", 0xFF50E0D8),
    EBB("tide_conch", "chrono_key", 0xFF8FE0B0),
    DARK_STAR("eclipse_locket", "star_astrolabe", 0xFF7050E0),
    UNDERTOW("eclipse_locket", "tide_conch", 0xFF4070C0),
    BLACK_STORM("eclipse_locket", "storm_capacitor", 0xFF9060FF),
    AFTERIMAGE("eclipse_locket", "chrono_key", 0xFFD080FF),
    STAR_CHAIN("storm_capacitor", "star_astrolabe", 0xFFB0E0FF),
    GEYSERS("storm_capacitor", "tide_conch", 0xFF60F0E0),
    BLACKOUT("storm_capacitor", "eclipse_locket", 0xFFA080FF),
    TIME_STOP("storm_capacitor", "chrono_key", 0xFFE8F4FF),
    COMET("chrono_key", "star_astrolabe", 0xFFFFC8A0),
    HIGH_TIDE("chrono_key", "tide_conch", 0xFF90E0D0),
    DECOY("chrono_key", "eclipse_locket", 0xFFC090FF),
    REWIND("chrono_key", "storm_capacitor", 0xFFD8C8FF);

    public final String a, b;
    final int color;

    GadgetDuo(String a, String b, int color) {
        this.a = a;
        this.b = b;
        this.color = color;
    }

    static GadgetDuo of(String x, String y) {
        for (GadgetDuo d : values()) if (d.a.equals(x) && d.b.equals(y)) return d;
        return null;
    }

    private static void say(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("ctccore.sky.gadget." + key).withStyle(ChatFormatting.GRAY), true);
    }

    public static void use(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return;
        if (!(HighGadget.worn(p, 0).getItem() instanceof HighGadget x) || !(HighGadget.worn(p, 1).getItem() instanceof HighGadget y)) {
            say(p, "need_two");
            return;
        }
        GadgetDuo duo = of(x.key, y.key);
        if (duo == null) {
            say(p, "same");
            return;
        }
        if (p.getCooldowns().isOnCooldown(x) || p.getCooldowns().isOnCooldown(y)) {
            say(p, "both_ready");
            return;
        }
        if (HighGadget.busy(p)) return;
        ServerLevel l = p.serverLevel();
        Vec3 from = p.position(), eye = p.getEyePosition();   // the Chrono Key moves you, the combo starts where you stood
        Vec3 aim = l.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(32)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        boolean chronoFirst = x.key.equals("chrono_key");   // whatever goes with it has to happen before the jump back
        boolean one = (chronoFirst ? y : x).fire(p), two = (chronoFirst ? x : y).fire(p);
        if (!one && !two) return;   // nothing to aim at: nothing used
        HighGadget.lock(p, duo.a, 100);
        duo.link(l, p, from);
        duo.run(l, p, from, aim);
        dev.stentik.ctccore.Momentum.burst(p, null, Component.translatable("ctccore.sky.duo." + duo.name().toLowerCase(java.util.Locale.ROOT) + ".name").getString() + "!", duo.color & 0xFFFFFF, 6);
    }

    /** Two lights that circle each other over the player and meet. */
    private void link(ServerLevel l, ServerPlayer p, Vec3 from) {
        PlayerMoves.play(p, PlayerMoves.Move.BURST);
        l.playSound(null, from.x, from.y, from.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 1.5f);
        for (int i = 0; i < 6; i++) {
            int k = i;
            Omen.later(l, p, i * 2, () -> {
                double t = k * 0.9, r = 1.8 - k * 0.3;
                Vec3 m = from.add(0, 1.2 + k * 0.25, 0), o = new Vec3(Math.cos(t) * r, 0, Math.sin(t) * r);
                Fx.shot(l, Fx.Shape.BOLT, m.add(o), m.subtract(o), 0.35f, color, 6);
                l.sendParticles(ParticleTypes.END_ROD, m.x + o.x, m.y, m.z + o.z, 2, 0.05, 0.05, 0.05, 0.01);
                l.sendParticles(ParticleTypes.END_ROD, m.x - o.x, m.y, m.z - o.z, 2, 0.05, 0.05, 0.05, 0.01);
            });
        }
        Omen.later(l, p, 12, () -> Fx.at(l, Fx.Shape.RING, from.add(0, 0.1, 0), 7, color, 16));
    }

    private static void hurt(ServerPlayer p, LivingEntity e, float dmg) {
        e.invulnerableTime = 0;
        e.hurt(p.damageSources().playerAttack(p), dmg);
    }

    private static List<ServerPlayer> friends(ServerLevel l, Vec3 at, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer q : l.players()) if (q.isAlive() && !q.isSpectator() && q.position().distanceTo(at) < r) out.add(q);
        return out;
    }

    void run(ServerLevel l, ServerPlayer p, Vec3 from, Vec3 aim) {
        switch (this) {
            case FALLING_TIDE -> Omen.later(l, p, 40, () -> {
                Fx.at(l, Fx.Shape.RING, aim, 9, color, 20);
                l.sendParticles(ParticleTypes.SPLASH, aim.x, aim.y + 0.4, aim.z, 200, 3.5, 0.5, 3.5, 0.3);
                l.playSound(null, aim.x, aim.y, aim.z, SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.5f, 0.8f);
                for (LivingEntity e : HighGadget.foes(l, aim, 8)) {
                    hurt(p, e, 10);
                    Vec3 d = e.position().subtract(aim).multiply(1, 0, 1).normalize();
                    e.push(d.x, 0.7, d.z);
                }
            });
            case NIGHT_SKY -> {
                List<LivingEntity> f = HighGadget.foes(l, from, 24);
                f.sort(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(from)));
                for (int i = 0; i < Math.min(5, f.size()); i++) {
                    LivingEntity e = f.get(i);
                    Omen.later(l, p, 14 + i * 5, () -> {
                        if (!e.isAlive()) return;
                        Fx.shot(l, Fx.Shape.BEAM, e.position().add(1, 16, 1), e.position(), 0.7f, color, 10);
                        l.playSound(null, e.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1f, 1.2f);
                        hurt(p, e, 12);
                    });
                }
            }
            case METEOR_STORM -> Omen.later(l, p, 38, () -> {
                Fx.shot(l, Fx.Shape.BEAM, aim.add(6, 30, 3), aim, 2.4f, color, 14);
                Fx.at(l, Fx.Shape.SPHERE, aim, 6, color, 16);
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, aim.x, aim.y + 0.5, aim.z, 1, 0, 0, 0, 0);
                l.playSound(null, aim.x, aim.y, aim.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.5f, 1.2f);
                for (LivingEntity e : HighGadget.foes(l, aim, 6)) hurt(p, e, 20);
            });
            case SECOND_DAWN -> Omen.later(l, p, 60, () -> HighGadget.starsAt(l, p, aim));
            case MOONLIT_TIDE -> {
                for (ServerPlayer q : friends(l, from, 12)) {
                    q.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 100, 0));
                    q.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
                    q.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1));
                }
                for (LivingEntity e : HighGadget.foes(l, from, 24)) if (e instanceof Mob m) m.setTarget(null);
            }
            case THUNDER_SEA -> Omen.later(l, p, 14, () -> {
                l.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.2f, 1.1f);
                for (LivingEntity e : HighGadget.foes(l, from, 12)) {
                    Fx.shot(l, Fx.Shape.BOLT, from.add(0, 0.5, 0), e.position().add(0, 0.4, 0), 0.5f, color, 12);
                    hurt(p, e, 12);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
                }
            });
            case EBB -> {
                for (ServerPlayer q : friends(l, from, 12)) ebb(l, q);
                if (p.position().distanceTo(from) >= 12) ebb(l, p);
            }
            case BLACK_STORM -> Omen.later(l, p, 10, () -> {
                Fx.at(l, Fx.Shape.VORTEX, from, 10, color, 40);
                for (LivingEntity e : HighGadget.foes(l, from, 12)) {
                    hurt(p, e, 10);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                    if (e instanceof Mob m && e.getMaxHealth() < 150) m.setTarget(null);
                }
            });
            case AFTERIMAGE -> Omen.later(l, p, 26, () -> {   // a shadow stays where you stood and bursts
                Fx.at(l, Fx.Shape.IMPLODE, from.add(0, 1, 0), 6, color, 8);
                Fx.at(l, Fx.Shape.SPHERE, from.add(0, 1, 0), 6, color, 16);
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1, from.z, 120, 0.6, 1, 0.6, 0.5);
                l.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.5f);
                for (LivingEntity e : HighGadget.foes(l, from, 6)) hurt(p, e, 20);
            });
            case STAR_FOUNTAIN -> {   // a ring of stars around you, right behind the water
                for (int i = 0; i < 8; i++) {
                    double t = i * Math.PI / 4;
                    Vec3 s = from.add(Math.cos(t) * 6, 0, Math.sin(t) * 6);
                    Omen.later(l, p, 16 + i * 3, () -> star(l, p, s, 3.5, 10));
                }
            }
            case DARK_STAR -> {   // hangs in the air, gathers them, bursts
                for (int i = 0; i < 6; i++) Omen.later(l, p, 8 + i * 9, () -> {
                    Fx.at(l, Fx.Shape.IMPLODE, aim.add(0, 1, 0), 9, color, 9);
                    l.sendParticles(ParticleTypes.REVERSE_PORTAL, aim.x, aim.y + 2, aim.z, 40, 0.3, 0.3, 0.3, 0.3);
                    pull(l, aim, 10, 0.45);
                });
                Omen.later(l, p, 64, () -> star(l, p, aim, 6, 18));
            }
            case UNDERTOW -> {
                l.playSound(null, from.x, from.y, from.z, SoundEvents.CONDUIT_DEACTIVATE, SoundSource.PLAYERS, 1.5f, 0.6f);
                for (int i = 0; i < 4; i++) Omen.later(l, p, 10 + i * 6, () -> {
                    Fx.at(l, Fx.Shape.IMPLODE, from.add(0, 0.2, 0), 12, color, 10);
                    pull(l, from, 13, 0.5);
                });
                Omen.later(l, p, 34, () -> {
                    for (LivingEntity e : HighGadget.foes(l, from, 9)) {
                        hurt(p, e, 8);
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, false, false));
                    }
                });
            }
            case STAR_CHAIN -> {
                List<LivingEntity> f = HighGadget.foes(l, from, 16);
                f.sort(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(from)));
                Vec3 last = from.add(0, 1, 0);
                for (int i = 0; i < Math.min(8, f.size()); i++) {
                    LivingEntity e = f.get(i);
                    Vec3 a = last, b = e.position().add(0, e.getBbHeight() * 0.6, 0);
                    last = b;
                    Omen.later(l, p, 10 + i * 4, () -> {
                        Fx.shot(l, Fx.Shape.BOLT, a, b, 0.5f, color, 14);
                        if (e.isAlive()) star(l, p, e.position(), 1.8, 11);
                    });
                }
            }
            case GEYSERS -> {
                List<LivingEntity> f = HighGadget.foes(l, from, 14);
                for (int i = 0; i < Math.min(8, f.size()); i++) {
                    LivingEntity e = f.get(i);
                    Omen.later(l, p, 12 + i * 2, () -> {
                        if (!e.isAlive()) return;
                        Fx.at(l, Fx.Shape.PILLAR, e.position(), 1.4f, color, 14);
                        l.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 0.5, e.getZ(), 60, 0.3, 1.4, 0.3, 0.3);
                        l.playSound(null, e.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1f, 0.7f);
                        hurt(p, e, 11);
                        if (e.getMaxHealth() < 150) e.push(0, 1.0, 0);
                    });
                }
            }
            case BLACKOUT -> {
                Fx.at(l, Fx.Shape.SPHERE, from.add(0, 1, 0), 16, color, 20);
                l.playSound(null, from.x, from.y, from.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5f, 0.6f);
                for (LivingEntity e : HighGadget.foes(l, from, 20)) {
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1, false, false));
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0, false, false));
                }
            }
            case COMET -> Omen.later(l, p, 8, () -> HighGadget.starsAt(l, p, from));
            case HIGH_TIDE -> {
                wave(l, p, from);
                Omen.later(l, p, 8, () -> wave(l, p, p.position()));
            }
            case DECOY -> {   // whoever looked for you runs to where you were
                for (int i = 0; i < 9; i++) Omen.later(l, p, i * 10, () -> {
                    l.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1, from.z, 30, 0.3, 0.7, 0.3, 0.1);
                    l.sendParticles(ParticleTypes.SQUID_INK, from.x, from.y + 1, from.z, 8, 0.2, 0.6, 0.2, 0.01);
                    for (LivingEntity e : HighGadget.foes(l, from, 20)) if (e instanceof Mob m && e.getMaxHealth() < 150) {
                        m.setTarget(null);
                        m.getNavigation().moveTo(from.x, from.y, from.z, 1.2);
                    }
                });
                Omen.later(l, p, 92, () -> star(l, p, from, 4, 14));
            }
            case REWIND -> Omen.later(l, p, 6, () -> {
                Vec3 to = p.position(), d = to.subtract(from);
                Fx.shot(l, Fx.Shape.BOLT, from.add(0, 1, 0), to.add(0, 1, 0), 1f, color, 16);
                l.playSound(null, to.x, to.y, to.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.2f, 1.4f);
                double len = Math.max(0.01, d.length());
                for (LivingEntity e : HighGadget.foes(l, from.add(d.scale(0.5)), len / 2 + 4)) {
                    double k = Math.max(0, Math.min(1, e.position().subtract(from).dot(d) / (len * len)));
                    if (e.position().distanceTo(from.add(d.scale(k))) > 3.5) continue;
                    hurt(p, e, 18);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4, false, false));
                }
            });
            case TIME_STOP -> {
                l.playSound(null, from.x, from.y, from.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2f, 0.6f);
                Fx.at(l, Fx.Shape.SPHERE, from.add(0, 1, 0), 14, color, 24);
                for (LivingEntity e : HighGadget.foes(l, from, 14)) {
                    int ticks = e.getMaxHealth() >= 150 ? 25 : 80;   // bosses only for a moment
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 9, false, false));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 4, false, false));
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
                    e.setDeltaMovement(Vec3.ZERO);
                    if (e instanceof Mob m) m.getNavigation().stop();
                }
            }
        }
    }

    private void star(ServerLevel l, ServerPlayer p, Vec3 s, double r, float dmg) {
        Fx.shot(l, Fx.Shape.BEAM, s.add(1.5, 18, 1), s, 0.8f, color, 10);
        Fx.at(l, Fx.Shape.RING, s, (float) r, color, 12);
        l.sendParticles(ParticleTypes.END_ROD, s.x, s.y + 0.5, s.z, 24, r * 0.2, 0.4, r * 0.2, 0.12);
        l.playSound(null, s.x, s.y, s.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1f, 0.9f);
        for (LivingEntity e : HighGadget.foes(l, s, r)) hurt(p, e, dmg);
    }

    private static void pull(ServerLevel l, Vec3 to, double r, double force) {
        for (LivingEntity e : HighGadget.foes(l, to, r)) {
            Vec3 d = to.subtract(e.position()).multiply(1, 0, 1);
            if (d.lengthSqr() < 1.5 || e.getMaxHealth() >= 150) continue;
            d = d.normalize().scale(force);
            e.push(d.x, 0.08, d.z);
            e.hurtMarked = true;
        }
    }

    private void wave(ServerLevel l, ServerPlayer p, Vec3 at) {
        Fx.at(l, Fx.Shape.RING, at, 8, color, 18);
        l.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.4, at.z, 140, 3, 0.4, 3, 0.2);
        l.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.2f, 0.9f);
        for (ServerPlayer q : friends(l, at, 8)) q.heal(4);
        for (LivingEntity e : HighGadget.foes(l, at, 8)) {
            hurt(p, e, 9);
            Vec3 d = e.position().subtract(at).multiply(1, 0, 1).normalize();
            e.push(d.x * 0.9, 0.5, d.z * 0.9);
        }
    }

    /** All that is wrong with a player goes out with the tide. */
    private static void ebb(ServerLevel l, ServerPlayer q) {
        for (MobEffectInstance i : new ArrayList<>(q.getActiveEffects())) if (i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) q.removeEffect(i.getEffect());
        q.heal(10);
        q.clearFire();
        l.sendParticles(ParticleTypes.HEART, q.getX(), q.getY() + 1.6, q.getZ(), 6, 0.4, 0.3, 0.4, 0.05);
    }

    /** CI: every pair of gadgets has a combo in either order, and all of them run. */
    static String selfTest(ServerLevel l, ServerPlayer p) {
        String[] g = { "star_astrolabe", "tide_conch", "eclipse_locket", "storm_capacitor", "chrono_key" };
        java.util.Set<GadgetDuo> seen = new java.util.HashSet<>();
        for (int i = 0; i < 5; i++) for (int k = 0; k < 5; k++) if (i != k && (of(g[i], g[k]) == null || !seen.add(of(g[i], g[k])))) return "no combo for " + g[i] + " and " + g[k];
        for (GadgetDuo d : values()) {
            d.link(l, p, p.position());
            d.run(l, p, p.position(), p.position());
        }
        Omen.cancel(p);
        return null;
    }
}
