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
 * 3.3: G held with two gadgets in Curios: both at once, and then what the pair does together, for a few seconds and in more
 * than one step. The order of the two slots does not matter: ten pairs, ten combos.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = dev.stentik.ctccore.CtcCore.MODID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.GAME)
public enum GadgetDuo {
    MOONWELL("star_astrolabe", "tide_conch", 0xFF6FD0FF, 130),
    DARK_STAR("star_astrolabe", "eclipse_locket", 0xFF7050E0, 90),
    CONSTELLATION("star_astrolabe", "storm_capacitor", 0xFFB0E0FF, 90),
    SHOOTING_STAR("star_astrolabe", "chrono_key", 0xFFFFD890, 70),
    UNDERTOW("tide_conch", "eclipse_locket", 0xFF4070C0, 80),
    THUNDER_SEA("tide_conch", "storm_capacitor", 0xFF50E0D8, 110),
    EBB_AND_FLOW("tide_conch", "chrono_key", 0xFF8FE0B0, 110),
    BLACK_STORM("eclipse_locket", "storm_capacitor", 0xFF9060FF, 130),
    TWIN_SHADOW("eclipse_locket", "chrono_key", 0xFFD080FF, 100),
    TIME_STOP("storm_capacitor", "chrono_key", 0xFFE8F4FF, 90);

    public final String a, b;
    /** ticks = how long it works; no other gadget starts before that. */
    final int color, ticks;

    GadgetDuo(String a, String b, int color, int ticks) {
        this.ticks = ticks;
        this.a = a;
        this.b = b;
        this.color = color;
    }

    static GadgetDuo of(String x, String y) {
        for (GadgetDuo d : values()) if (d.a.equals(x) && d.b.equals(y) || d.a.equals(y) && d.b.equals(x)) return d;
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
        HighGadget.lock(p, duo.a, duo.ticks);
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
        e.hurt(p.damageSources().playerAttack(p), dmg * (boss(e) ? 3f : 1.8f));   // 3.4: next to a good sword the combos did almost nothing
    }

    private static List<ServerPlayer> friends(ServerLevel l, Vec3 at, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer q : l.players()) if (q.isAlive() && !q.isSpectator() && q.position().distanceTo(at) < r) out.add(q);
        return out;
    }

    private static boolean boss(LivingEntity e) {
        return e.getMaxHealth() >= 150;
    }

    private static List<LivingEntity> nearest(ServerLevel l, Vec3 at, double r, int max) {
        List<LivingEntity> f = new ArrayList<>(HighGadget.foes(l, at, r));
        f.sort(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(at)));
        return f.size() > max ? new ArrayList<>(f.subList(0, max)) : f;
    }

    /** Something in a few ticks, unless the player is gone. */
    private static void later(ServerLevel l, ServerPlayer p, int ticks, Runnable what) {
        Omen.later(l, p, ticks, () -> {
            if (!p.isRemoved()) what.run();
        });
    }

    void run(ServerLevel l, ServerPlayer p, Vec3 from, Vec3 aim) {
        switch (this) {
            case MOONWELL -> {   // a well where you look: heals who stands in it, stars keep falling into it and throw the monsters out
                for (int i = 0; i < 12; i++) {
                    int k = i;
                    later(l, p, 10 + i * 10, () -> {
                        if (k % 2 == 0) Fx.at(l, Fx.Shape.RING, aim.add(0, 0.1, 0), 5, color, 22);
                        l.sendParticles(ParticleTypes.SPLASH, aim.x, aim.y + 0.3, aim.z, 50, 2.4, 0.1, 2.4, 0.1);
                        l.sendParticles(ParticleTypes.GLOW, aim.x, aim.y + 0.6, aim.z, 8, 2.2, 0.3, 2.2, 0);
                        for (ServerPlayer q : friends(l, aim, 5.5)) q.heal(1);
                        List<LivingEntity> f = HighGadget.foes(l, aim, 6.5);
                        Vec3 s = f.isEmpty() ? aim.add(l.random.nextGaussian() * 2, 0, l.random.nextGaussian() * 2) : f.get(l.random.nextInt(f.size())).position();
                        star(l, p, s, 2.6, 8);
                        for (LivingEntity e : HighGadget.foes(l, s, 2.6)) if (!boss(e)) {
                            e.push(0, 0.65, 0);
                            e.hurtMarked = true;
                        }
                    });
                }
            }
            case DARK_STAR -> {   // gathers them for three seconds, bursts, and its splinters look for the rest
                for (int i = 0; i < 7; i++) later(l, p, 8 + i * 9, () -> {
                    Fx.at(l, Fx.Shape.IMPLODE, aim.add(0, 1, 0), 9, color, 9);
                    Fx.at(l, Fx.Shape.SPHERE, aim.add(0, 1.6, 0), 0.9f, 0xFF100818, 9);
                    l.sendParticles(ParticleTypes.REVERSE_PORTAL, aim.x, aim.y + 1.6, aim.z, 40, 0.3, 0.3, 0.3, 0.3);
                    pull(l, aim, 11, 0.5);
                });
                later(l, p, 72, () -> {
                    Fx.at(l, Fx.Shape.SPHERE, aim.add(0, 1, 0), 6, color, 16);
                    l.playSound(null, aim.x, aim.y, aim.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4f, 0.7f);
                    star(l, p, aim, 6, 18);
                    int i = 0;
                    for (LivingEntity e : nearest(l, aim, 16, 5)) {
                        later(l, p, 5 + i++ * 3, () -> {
                            if (!e.isAlive()) return;
                            Fx.shot(l, Fx.Shape.BEAM, aim.add(0, 2, 0), e.position().add(0, e.getBbHeight() * 0.6, 0), 0.4f, color, 8);
                            hurt(p, e, 12);
                        });
                    }
                });
            }
            case CONSTELLATION -> {   // a star over each monster, lightning joins them; the more there are, the harder it strikes
                List<LivingEntity> f = nearest(l, from, 20, 8);
                for (int i = 0; i < f.size(); i++) {
                    LivingEntity e = f.get(i);
                    int n = i;
                    later(l, p, 6 + i * 3, () -> {
                        Vec3 s = e.position().add(0, e.getBbHeight() + 1.6, 0);
                        l.sendParticles(ParticleTypes.END_ROD, s.x, s.y, s.z, 14, 0.12, 0.12, 0.12, 0.02);
                        l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 0.7f + n * 0.12f);
                    });
                }
                for (int k = 0; k < 3; k++) later(l, p, 36 + k * 20, () -> {
                    f.removeIf(e -> !e.isAlive());
                    if (f.isEmpty()) return;
                    l.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.2f, 1.5f);
                    float dmg = 4 + 1.6f * f.size();
                    for (int i = 0; i < f.size(); i++) {
                        LivingEntity e = f.get(i), next = f.get((i + 1) % f.size());
                        Vec3 s = e.position().add(0, e.getBbHeight() + 1.6, 0);
                        l.sendParticles(ParticleTypes.END_ROD, s.x, s.y, s.z, 6, 0.1, 0.1, 0.1, 0.01);
                        if (next != e) Fx.shot(l, Fx.Shape.BOLT, s, next.position().add(0, next.getBbHeight() + 1.6, 0), 0.4f, color, 14);
                        Fx.shot(l, Fx.Shape.BEAM, s, e.position(), 0.35f, color, 8);
                        hurt(p, e, dmg);
                    }
                });
            }
            case SHOOTING_STAR -> {   // you go back as a comet, its tail comes down along the whole way
                Vec3 to = p.position(), d = to.subtract(from);
                int n = Math.max(3, Math.min(14, (int) (d.length() / 2.5)));
                for (int i = 0; i <= n; i++) {
                    Vec3 s = from.add(d.scale(i / (double) n));
                    int k = i;
                    later(l, p, 6 + i * 3, () -> {
                        l.sendParticles(ParticleTypes.FIREWORK, s.x, s.y + 1.2, s.z, 20, 0.3, 0.4, 0.3, 0.05);
                        star(l, p, s, 3.2, k == n ? 18 : 11);
                    });
                }
                Fx.shot(l, Fx.Shape.BEAM, from.add(0, 1, 0), to.add(0, 1, 0), 0.8f, color, 20);
            }
            case UNDERTOW -> {   // dark water that hides you and your friends, drags them in and closes
                l.playSound(null, from.x, from.y, from.z, SoundEvents.CONDUIT_DEACTIVATE, SoundSource.PLAYERS, 1.5f, 0.6f);
                for (int i = 0; i < 6; i++) later(l, p, 4 + i * 10, () -> {
                    Fx.at(l, Fx.Shape.VORTEX, from, 10, color, 14);
                    Fx.at(l, Fx.Shape.IMPLODE, from.add(0, 0.2, 0), 13, color, 12);
                    l.sendParticles(ParticleTypes.SQUID_INK, from.x, from.y + 0.3, from.z, 40, 4, 0.1, 4, 0.02);
                    pull(l, from, 14, 0.5);
                    for (ServerPlayer q : friends(l, from, 13)) q.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false));
                    for (LivingEntity e : HighGadget.foes(l, from, 16)) if (e instanceof Mob m && !boss(e)) m.setTarget(null);
                });
                later(l, p, 66, () -> {
                    Fx.at(l, Fx.Shape.SPHERE, from.add(0, 1, 0), 7, color, 14);
                    l.sendParticles(ParticleTypes.SPLASH, from.x, from.y + 0.5, from.z, 240, 3, 1, 3, 0.4);
                    l.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 1.5f, 0.6f);
                    for (LivingEntity e : HighGadget.foes(l, from, 8)) {
                        hurt(p, e, 22);
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4, false, false));
                    }
                });
            }
            case THUNDER_SEA -> {   // a sea around you for five seconds: lightning into it, geysers out of it
                for (int i = 0; i < 5; i++) later(l, p, 12 + i * 20, () -> {
                    Vec3 at = p.position();
                    Fx.at(l, Fx.Shape.RING, at.add(0, 0.1, 0), 12, color, 20);
                    l.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.3, at.z, 220, 6, 0.1, 6, 0.1);
                    l.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.2f, 1.2f);
                    List<LivingEntity> f = HighGadget.foes(l, at, 12);
                    for (LivingEntity e : f) {
                        Fx.shot(l, Fx.Shape.BOLT, at.add(0, 0.4, 0), e.position().add(0, 0.4, 0), 0.4f, color, 10);
                        hurt(p, e, 7);
                    }
                    if (f.isEmpty()) return;
                    LivingEntity up = f.get(l.random.nextInt(f.size()));
                    Fx.at(l, Fx.Shape.PILLAR, up.position(), 1.6f, color, 14);
                    l.sendParticles(ParticleTypes.SPLASH, up.getX(), up.getY() + 0.5, up.getZ(), 90, 0.3, 1.6, 0.3, 0.3);
                    hurt(p, up, 12);
                    if (!boss(up)) up.push(0, 1.05, 0);
                });
            }
            case EBB_AND_FLOW -> {   // remembers how everybody was; five seconds later the tide brings it back
                java.util.Map<ServerPlayer, Float> was = new java.util.LinkedHashMap<>();
                for (ServerPlayer q : friends(l, from, 16)) was.put(q, q.getHealth());
                was.put(p, p.getHealth());
                for (int i = 0; i < 5; i++) later(l, p, i * 20, () -> {
                    for (ServerPlayer q : was.keySet()) if (q.level() == l && q.isAlive()) Fx.at(l, Fx.Shape.RING, q.position().add(0, 0.1, 0), 1.6f, color, 18);
                });
                later(l, p, 100, () -> was.forEach((q, h) -> {
                    if (q.level() != l || !q.isAlive()) return;
                    for (MobEffectInstance i : new ArrayList<>(q.getActiveEffects())) if (i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) q.removeEffect(i.getEffect());
                    q.clearFire();
                    if (q.getHealth() < h) q.setHealth(Math.min(q.getMaxHealth(), h));
                    l.sendParticles(ParticleTypes.HEART, q.getX(), q.getY() + 1.6, q.getZ(), 6, 0.4, 0.3, 0.4, 0.05);
                    wave(l, p, q.position());
                }));
            }
            case BLACK_STORM -> {   // six seconds of night: they are blind, you are not to be seen, and it strikes out of the dark
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 130, 0, false, false));
                for (int i = 0; i < 6; i++) later(l, p, 10 + i * 20, () -> {
                    Vec3 at = p.position();
                    Fx.at(l, Fx.Shape.VORTEX, at, 12, color, 24);
                    l.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 2, at.z, 120, 7, 1.4, 7, 0.02);
                    List<LivingEntity> f = HighGadget.foes(l, at, 16);
                    for (LivingEntity e : f) {
                        e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
                        if (e instanceof Mob m && !boss(e)) m.setTarget(null);
                    }
                    if (f.isEmpty()) return;
                    LivingEntity e = f.get(l.random.nextInt(f.size()));
                    Fx.shot(l, Fx.Shape.BOLT, e.position().add(1, 18, -1), e.position(), 1f, 0xFFD8C0FF, 12);
                    Fx.at(l, Fx.Shape.RING, e.position(), 3, color, 12);
                    l.playSound(null, e.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.2f, 0.9f);
                    for (LivingEntity x : HighGadget.foes(l, e.position(), 3)) hurt(p, x, x == e ? 18 : 9);
                });
            }
            case TWIN_SHADOW -> {   // your shadow stays behind and calls them; the more come, the bigger the bang
                for (int i = 0; i < 9; i++) later(l, p, i * 10, () -> {
                    l.sendParticles(ParticleTypes.SQUID_INK, from.x, from.y + 1, from.z, 14, 0.2, 0.6, 0.2, 0.01);
                    l.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1, from.z, 30, 0.3, 0.7, 0.3, 0.1);
                    for (LivingEntity e : HighGadget.foes(l, from, 20)) if (e instanceof Mob m && !boss(e)) {
                        m.setTarget(null);
                        m.getNavigation().moveTo(from.x, from.y, from.z, 1.25);
                    }
                });
                later(l, p, 90, () -> {
                    List<LivingEntity> f = HighGadget.foes(l, from, 6);
                    Fx.at(l, Fx.Shape.SPHERE, from.add(0, 1, 0), 6, color, 16);
                    l.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1, from.z, 160, 0.6, 1, 0.6, 0.6);
                    l.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4f, 1.3f);
                    float dmg = Math.min(34, 10 + 3 * f.size());
                    for (LivingEntity e : f) hurt(p, e, dmg);
                });
            }
            case TIME_STOP -> {   // they stand still; what you do to them meanwhile comes back at the end, half as strong
                l.playSound(null, from.x, from.y, from.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2f, 0.6f);
                Fx.at(l, Fx.Shape.SPHERE, from.add(0, 1, 0), 14, color, 24);
                List<LivingEntity> f = HighGadget.foes(l, from, 14);
                for (LivingEntity e : f) {
                    int stop = boss(e) ? 25 : 80;
                    STOPPED.put(e.getUUID(), new Stop(l.getGameTime() + stop, l.getGameTime() + 80));
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
                    if (boss(e)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, stop, 9, false, false));
                }
                later(l, p, 80, () -> {
                    l.playSound(null, from.x, from.y, from.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2f, 0.5f);
                    for (LivingEntity e : f) {
                        Stop s = STOPPED.remove(e.getUUID());
                        if (s == null || !e.isAlive() || s.damage <= 0) continue;
                        Fx.at(l, Fx.Shape.SPHERE, e.position().add(0, e.getBbHeight() / 2, 0), 2, color, 12);
                        l.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 30, 0.4, 0.5, 0.4, 0.4);
                        hurt(p, e, s.damage * 0.5f);
                    }
                });
            }
        }
    }

    // ---------- Time Stop: only in memory, so nothing can stay frozen after a restart ----------

    private static final class Stop {
        final long until, count;
        float damage;

        Stop(long until, long count) {
            this.until = until;
            this.count = count;
        }
    }

    private static final java.util.Map<java.util.UUID, Stop> STOPPED = new java.util.HashMap<>();

    @net.neoforged.bus.api.SubscribeEvent
    public static void still(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (STOPPED.isEmpty() || !(event.getEntity() instanceof LivingEntity e) || e.level().isClientSide) return;
        Stop s = STOPPED.get(e.getUUID());
        if (s == null) return;
        long now = e.level().getGameTime();
        if (now > s.count + 5) STOPPED.remove(e.getUUID());
        if (now >= s.until || !e.isAlive() || boss(e)) return;
        if (e.invulnerableTime > 0) e.invulnerableTime--;
        if (e.hurtTime > 0) e.hurtTime--;
        event.setCanceled(true);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void counted(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        Stop s = STOPPED.isEmpty() ? null : STOPPED.get(event.getEntity().getUUID());
        if (s != null && event.getEntity().level().getGameTime() < s.count && event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player) s.damage += event.getNewDamage();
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
            if (d.lengthSqr() < 1.5 || boss(e)) continue;
            d = d.normalize().scale(force);
            e.push(d.x, 0.08, d.z);
            e.hurtMarked = true;
        }
    }

    private void wave(ServerLevel l, ServerPlayer p, Vec3 at) {
        Fx.at(l, Fx.Shape.RING, at, 8, color, 18);
        l.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.4, at.z, 140, 3, 0.4, 3, 0.2);
        l.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RIPTIDE_2.value(), SoundSource.PLAYERS, 1.2f, 0.9f);
        for (LivingEntity e : HighGadget.foes(l, at, 8)) {
            hurt(p, e, 9);
            Vec3 d = e.position().subtract(at).multiply(1, 0, 1).normalize();
            e.push(d.x * 0.9, 0.5, d.z * 0.9);
        }
    }

    /** For pictures: the combo alone, without gadgets. */
    public void show(ServerPlayer p, Vec3 from, Vec3 aim) {
        link(p.serverLevel(), p, from);
        run(p.serverLevel(), p, from, aim);
    }

    /** CI: every pair of gadgets has one combo, whatever the order, and all of them run. */
    static String selfTest(ServerLevel l, ServerPlayer p) {
        String[] g = { "star_astrolabe", "tide_conch", "eclipse_locket", "storm_capacitor", "chrono_key" };
        java.util.Set<GadgetDuo> seen = new java.util.HashSet<>();
        for (int i = 0; i < 5; i++) for (int k = i + 1; k < 5; k++) if (of(g[i], g[k]) == null || of(g[i], g[k]) != of(g[k], g[i]) || !seen.add(of(g[i], g[k]))) return "no combo for " + g[i] + " and " + g[k];
        for (GadgetDuo d : values()) {
            d.link(l, p, p.position());
            d.run(l, p, p.position(), p.position());
        }
        Omen.cancel(p);
        return null;
    }
}
