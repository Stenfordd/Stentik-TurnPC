package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * 3.3: how the new mobs of the drill's defence fight. Rift Skitters leap, Rift Bulwarks hide everything behind a door
 * (hit them from the side), Rift Menders heal the others. Three minibosses come with the third wave: the Twin Borer rushes
 * along a marked line (and hurts the drill when the line crosses it), the Rift Caller paints circles and calls Skitters,
 * the Core Colossus slams and stands open for a moment afterwards. All their attacks are painted on the ground first.
 */
final class DrillMobs {
    static final int OPEN = 70;   // how long the Colossus' core stays open

    private DrillMobs() {
    }

    private static boolean hittable(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    private static float dmg(CtcGeoMob m, double k) {
        return (float) (m.getAttributeValue(Attributes.ATTACK_DAMAGE) * k);
    }

    private static double yaw(Vec3 from, Vec3 to) {
        return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static void sound(CtcGeoMob m, SoundEvent s, float volume, float pitch) {
        m.level().playSound(null, m.getX(), m.getY(), m.getZ(), s, SoundSource.HOSTILE, volume, pitch);
    }

    private static void puff(ServerLevel l, ParticleOptions o, Vec3 at, int n, double spread, double speed) {
        l.sendParticles(o, at.x, at.y, at.z, n, spread, spread * 0.5, spread, speed);
    }

    private static void hit(CtcGeoMob m, ServerPlayer p, double k, double side, double up) {
        p.hurt(m.damageSources().mobAttack(m), dmg(m, k));
        Vec3 d = p.position().subtract(m.position()).multiply(1, 0, 1);
        d = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(side);
        p.push(d.x, up, d.z);
        p.hurtMarked = true;
    }

    /** The drill this mob belongs to, or null. */
    private static SeismicHook drill(CtcGeoMob m, ServerLevel l) {
        if (!m.getPersistentData().contains("ctcRiftDrill")) return null;
        BlockPos at = BlockPos.of(m.getPersistentData().getLong("ctcRiftDrill"));
        return l.isLoaded(at) && l.getBlockEntity(at) instanceof SeismicHook h ? h : null;
    }

    /** What the mobs may ask of the drill (an interface, so nothing here needs Create). */
    interface SeismicHook {
        void damageDrill(int amount);

        void adopt(Mob mob);

        BlockPos where();
    }

    static void tick(CtcGeoMob m, ServerLevel l, LivingEntity t) {
        int age = m.tickCount;
        boolean near = t != null && t.isAlive();
        if (m.drillWait > 0) m.drillWait--;
        if (m.kind.mini && m.placeWait > 0) m.placeWait--;
        if (m.kind.mini && near && m.placeWait <= 0 && m.drillDash <= 0 && m.distanceTo(t) < 26) {
            m.placeWait = 220;
            m.drillWait = Math.max(m.drillWait, 45);
            ofPlace(m, l, t, Rifts.place(l));
        }
        if (m.kind.mini && age % 40 == 7 && m.drillDash <= 0) {   // 3.4: it belongs to the drill, nobody has to look for it in the woods
            SeismicHook h = drill(m, l);
            if (h != null && m.position().distanceTo(Vec3.atBottomCenterOf(h.where())) > 24) m.getNavigation().moveTo(h.where().getX(), h.where().getY(), h.where().getZ(), 1.3);
        }
        switch (m.kind) {
            case RIFT_SKITTER -> {
                double d = near ? m.distanceTo(t) : 99;
                if (d > 2.5 && d < 7.5 && m.onGround() && m.drillWait <= 0) {
                    m.drillWait = 50 + m.getRandom().nextInt(30);
                    Vec3 v = t.position().subtract(m.position());
                    m.setDeltaMovement(v.x * 0.16, 0.42, v.z * 0.16);
                    m.playSpecial();
                    sound(m, SoundEvents.SPIDER_STEP, 0.8f, 1.6f);
                }
            }
            case RIFT_BULWARK -> {
                if (near && m.distanceTo(t) < 4.5 && m.drillWait <= 0) {
                    m.drillWait = 130;
                    double y = yaw(m.position(), t.position());
                    m.playSpecial();
                    m.getNavigation().stop();
                    Omen.cast(l, m, m, Omen.Shape.CONE, m.position(), 5, 40, y, Omen.DANGER, 14, null, p -> hit(m, p, 1.2, 1.3, 0.35), () -> sound(m, SoundEvents.SHIELD_BLOCK, 1.4f, 0.6f));
                }
            }
            case RIFT_MENDER -> {
                if (age % 60 == 30) mend(m, l);
            }
            case TWIN_BORER -> borer(m, l, t, near);
            case RIFT_CALLER -> caller(m, l, t, near);
            case CORE_COLOSSUS -> colossus(m, l, t, near);
            default -> { }
        }
    }

    // ---------- the Mender ----------

    private static void mend(CtcGeoMob m, ServerLevel l) {
        List<Mob> hurt = l.getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(9), e -> e != m && e.isAlive() && e.getTags().contains(Seismic.RIFT_MOB)
                && e.getHealth() < e.getMaxHealth() && !(e instanceof CtcGeoMob g && g.kind == CtcGeoMob.Kind.RIFT_MENDER));
        if (hurt.isEmpty()) return;
        m.playSpecial();
        sound(m, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.4f);
        int n = 0;
        for (Mob e : hurt) {
            if (++n > 3) break;
            boolean big = e.getMaxHealth() > 150;
            e.heal(big ? e.getMaxHealth() * 0.02f : Math.min(12, e.getMaxHealth() * 0.2f));
            Vec3 a = m.position().add(0, 1, 0), d = e.position().add(0, e.getBbHeight() * 0.6, 0).subtract(a);
            for (int i = 0; i <= 10; i++) puff(l, ParticleTypes.HAPPY_VILLAGER, a.add(d.scale(i / 10.0)), 1, 0.03, 0);
        }
    }

    // ---------- the minibosses ----------

    /** Every eleven seconds the place helps its miniboss: the same mob fights differently on the Moon and on Venus. */
    static void ofPlace(CtcGeoMob m, ServerLevel l, LivingEntity t, String place) {
        List<ServerPlayer> ps = l.getPlayers(p -> hittable(p) && p.distanceToSqr(m) < 26 * 26);
        Vec3 at = m.position();
        m.playSpecial();
        String name;
        switch (place == null ? "wilds" : place) {
            case "moon" -> {   // the ground lets go: whoever stands close flies up
                name = "Low Gravity";
                sound(m, SoundEvents.BEACON_AMBIENT, 2f, 1.8f);
                Omen.cast(l, m, m, Omen.Shape.CIRCLE, at, 8, 0, 0, Omen.DANGER, 36, null, p -> {
                    hit(m, p, 0.4, 0, 0.9);
                    p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25, 1, false, false));
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, true));
                }, () -> puff(l, ParticleTypes.END_ROD, at.add(0, 0.5, 0), 60, 4, 0.15));
            }
            case "mars" -> {   // two walls of dust, one after the other
                name = "Dust Storm";
                sound(m, SoundEvents.HORSE_BREATHE, 2f, 0.5f);
                double y = yaw(at, t.position());
                for (int i = 0; i < 2; i++) {
                    double a = y + (i == 0 ? -28 : 28);
                    Omen.later(l, m, i * 18, () -> Omen.cast(l, m, m, Omen.Shape.CONE, at, 14, 28, a, Omen.DANGER, 30, null, p -> {
                        hit(m, p, 0.7, 1.1, 0.3);
                        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, true));
                    }, () -> {
                        double r = Math.toRadians(a);
                        for (int k = 2; k < 14; k += 2) puff(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(-Math.sin(r) * k, 0.8, Math.cos(r) * k), 5, k * 0.2, 0.03);
                    }));
                }
            }
            case "venus" -> {   // acid rain in three places at everybody
                name = "Acid Rain";
                sound(m, SoundEvents.LAVA_EXTINGUISH, 1.6f, 0.6f);
                for (ServerPlayer p : ps) for (int i = 0; i < 3; i++) {
                    Vec3 s = i == 0 ? p.position() : p.position().add(l.random.nextGaussian() * 4, 0, l.random.nextGaussian() * 4);
                    Omen.cast(l, m, m, Omen.Shape.CIRCLE, s, 2.8, 0, 0, Omen.DANGER, 28 + i * 8, null, q -> {
                        hit(m, q, 0.6, 0, 0.1);
                        q.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
                    }, () -> puff(l, ParticleTypes.ITEM_SLIME, s.add(0, 0.4, 0), 30, 1.2, 0.1));
                }
            }
            case "mercury" -> {   // rays of the sun around it, turned a little the second time
                name = "Solar Flare";
                sound(m, SoundEvents.FIRECHARGE_USE, 2f, 0.6f);
                double y = yaw(at, t.position());
                for (int w = 0; w < 2; w++) for (int i = 0; i < 6; i++) {
                    double a = y + i * 60 + w * 30;
                    Omen.later(l, m, w * 24, () -> Omen.cast(l, m, m, Omen.Shape.LINE, at, 15, 2, a, Omen.DANGER, 26, null, p -> {
                        hit(m, p, 0.7, 0.2, 0.3);
                        p.igniteForSeconds(4);
                    }, () -> {
                        double r = Math.toRadians(a);
                        for (int k = 2; k < 15; k += 2) puff(l, ParticleTypes.FLAME, at.add(-Math.sin(r) * k, 0.3, Math.cos(r) * k), 5, 0.4, 0.04);
                    }));
                }
            }
            case "end" -> {   // the void pulls you in, then it bursts
                name = "Void Pull";
                sound(m, SoundEvents.ENDERMAN_STARE, 1.6f, 0.7f);
                for (int i = 0; i < 6; i++) Omen.later(l, m, 6 + i * 4, () -> {
                    for (ServerPlayer p : ps) if (hittable(p) && m.isAlive() && p.distanceTo(m) > 3) {
                        Vec3 d = m.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.28);
                        p.push(d.x, 0, d.z);
                        p.hurtMarked = true;
                    }
                });
                Omen.cast(l, m, m, Omen.Shape.CIRCLE, at, 6, 0, 0, Omen.DANGER, 46, null, p -> hit(m, p, 1.2, 1.2, 0.5), () -> puff(l, ParticleTypes.REVERSE_PORTAL, at.add(0, 1, 0), 120, 2.5, 0.3));
            }
            default -> {   // rocks from above
                name = "Rockfall";
                sound(m, SoundEvents.DEEPSLATE_BREAK, 2f, 0.5f);
                for (ServerPlayer p : ps) for (int i = 0; i < 4; i++) {
                    Vec3 s = i == 0 ? p.position() : p.position().add(l.random.nextGaussian() * 3.5, 0, l.random.nextGaussian() * 3.5);
                    int wait = 24 + i * 7;
                    Omen.cast(l, m, m, Omen.Shape.CIRCLE, s, 2.2, 0, 0, Omen.DANGER, wait, null, q -> hit(m, q, 0.7, 0.1, 0.2), () -> {
                        puff(l, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE.defaultBlockState()), s.add(0, 0.4, 0), 40, 1, 0.2);
                        l.playSound(null, s.x, s.y, s.z, SoundEvents.DEEPSLATE_PLACE, SoundSource.HOSTILE, 1.4f, 0.6f);
                    });
                }
            }
        }
        for (ServerPlayer p : ps) Momentum.text(p, name + "!", 0xD070FF);
    }

    private static void borer(CtcGeoMob m, ServerLevel l, LivingEntity t, boolean near) {
        if (m.drillDash > 0) {   // the rush itself, along the line it has painted
            m.drillDash--;
            m.getNavigation().stop();
            m.setDeltaMovement(m.drillDir.x * 1.25, Math.min(0, m.getDeltaMovement().y), m.drillDir.z * 1.25);
            m.setYRot((float) yaw(Vec3.ZERO, m.drillDir));
            m.yBodyRot = m.yHeadRot = m.getYRot();
            puff(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, m.position().add(0, 0.3, 0), 3, 0.7, 0.02);
            puff(l, ParticleTypes.CRIT, m.position().add(m.drillDir.scale(2)).add(0, 1.2, 0), 6, 0.5, 0.3);
            SeismicHook h = drill(m, l);
            if (h != null && m.position().distanceTo(Vec3.atBottomCenterOf(h.where())) < 3.6) {
                h.damageDrill(12);
                sound(m, SoundEvents.ANVIL_LAND, 2f, 0.5f);
                m.drillDash = 0;
            }
            return;
        }
        if (!near || m.drillWait > 0 || m.distanceTo(t) > 22) return;
        if (m.drillStep++ % 3 < 2) {
            m.drillWait = 120;
            double y = yaw(m.position(), t.position());
            Vec3 dir = t.position().subtract(m.position()).multiply(1, 0, 1).normalize();
            m.playSpecial();
            sound(m, SoundEvents.PISTON_EXTEND, 2f, 0.5f);
            m.getNavigation().stop();
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 26, 6, false, false));
            Omen.cast(l, m, m, Omen.Shape.LINE, m.position(), 17, 3.4, y, Omen.DANGER, 26, null, p -> hit(m, p, 1.2, 0.9, 0.5), null);
            Omen.later(l, m, 26, () -> {
                if (!m.isAlive()) return;
                m.drillDir = dir;
                m.drillDash = 12;
                sound(m, SoundEvents.RAVAGER_ROAR, 1.4f, 0.7f);
            });
        } else {   // both drills into the ground: a circle, then a cross of cracks
            m.drillWait = 140;
            m.playSpecial();
            Vec3 at = m.position();
            double y = yaw(at, t.position());
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 6, false, false));
            Omen.cast(l, m, m, Omen.Shape.CIRCLE, at, 5, 0, 0, Omen.DANGER, 24, null, p -> hit(m, p, 1.1, 0.6, 0.6), () -> {
                puff(l, ParticleTypes.EXPLOSION, at.add(0, 0.5, 0), 4, 1.5, 0);
                sound(m, SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.7f);
                for (int i = 0; i < 4; i++) Omen.cast(l, m, m, Omen.Shape.LINE, at, 14, 2, y + 45 + i * 90, Omen.DANGER, 20, null, p -> hit(m, p, 0.9, 0.2, 0.6), null);
            });
        }
    }

    private static void caller(CtcGeoMob m, ServerLevel l, LivingEntity t, boolean near) {
        if (m.tickCount % 5 == 0) puff(l, ParticleTypes.ENCHANT, m.position().add(0, 1.5, 0), 4, 0.8, 0.4);
        if (!near || m.drillWait > 0 || m.distanceTo(t) > 26) return;
        m.playSpecial();
        List<ServerPlayer> ps = l.getPlayers(p -> hittable(p) && p.distanceToSqr(m) < 26 * 26);
        switch (m.drillStep++ % 3) {
            case 0 -> {   // three circles after one another under everybody's feet
                m.drillWait = 130;
                sound(m, SoundEvents.EVOKER_PREPARE_ATTACK, 2f, 0.8f);
                for (int i = 0; i < 3; i++) Omen.later(l, m, 6 + i * 16, () -> {
                    for (ServerPlayer p : ps) if (hittable(p) && m.isAlive())
                        Omen.cast(l, m, m, Omen.Shape.CIRCLE, p.position(), 2.6, 0, 0, Omen.DANGER, 22, null, q -> hit(m, q, 1.1, 0.2, 0.5), null);
                });
            }
            case 1 -> {   // helpers
                m.drillWait = 150;
                sound(m, SoundEvents.EVOKER_PREPARE_SUMMON, 2f, 0.9f);
                SeismicHook h = drill(m, l);
                int n = Math.min(6, 2 + ps.size());
                for (int i = 0; i < n; i++) {
                    double a = i * Math.PI * 2 / n;
                    Vec3 at = m.position().add(Math.cos(a) * 3, 0, Math.sin(a) * 3);
                    puff(l, ParticleTypes.REVERSE_PORTAL, at.add(0, 0.5, 0), 14, 0.4, 0.05);
                    skitter(l, at, h, t);
                }
            }
            default -> {   // stay close to it: the ring outside burns
                m.drillWait = 140;
                sound(m, SoundEvents.BEACON_POWER_SELECT, 2f, 0.6f);
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 6, false, false));
                Omen.cast(l, m, m, Omen.Shape.CIRCLE, m.position(), 4, 0, 0, Omen.SAFE, 40, null, p -> { }, null);
                Omen.cast(l, m, m, Omen.Shape.DONUT, m.position(), 4, 13, 0, Omen.DANGER, 40, null, p -> hit(m, p, 1.4, 0.3, 0.4), () -> sound(m, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 1.3f));
            }
        }
    }

    /** One Skitter that belongs to a drill's defence (or to nobody). */
    static CtcGeoMob skitter(ServerLevel l, Vec3 at, SeismicHook h, LivingEntity target) {
        CtcGeoMob s = GeoMobs.create(CtcGeoMob.Kind.RIFT_SKITTER, l);
        if (s == null) return null;
        s.moveTo(at.x, at.y + 0.2, at.z, l.random.nextFloat() * 360, 0);
        s.finalizeSpawn(l, l.getCurrentDifficultyAt(s.blockPosition()), MobSpawnType.EVENT, null);
        s.addTag(Seismic.RIFT_MOB);
        if (h != null) h.adopt(s);
        l.addFreshEntity(s);
        if (target != null) s.setTarget(target);
        return s;
    }

    private static void colossus(CtcGeoMob m, ServerLevel l, LivingEntity t, boolean near) {
        if (m.drillOpen > 0) {
            m.drillOpen--;
            if (m.tickCount % 3 == 0) puff(l, ParticleTypes.ELECTRIC_SPARK, m.position().add(0, 2, 0), 5, 0.6, 0.2);
        }
        if (!near || m.drillWait > 0 || m.distanceTo(t) > 18) return;
        m.playSpecial();
        double y = yaw(m.position(), t.position());
        Vec3 at = m.position();
        if (m.drillStep++ % 2 == 0) {   // both fists forward
            m.drillWait = 120;
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6, false, false));
            Omen.cast(l, m, m, Omen.Shape.CONE, at, 9, 42, y, Omen.DANGER, 26, null, p -> hit(m, p, 1.1, 0.9, 0.5), () -> open(m, l));
        } else {   // the core flares up: get away, then jump over the wave
            m.drillWait = 170;
            sound(m, SoundEvents.WARDEN_SONIC_CHARGE, 2f, 0.7f);
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, false, false));
            Omen.cast(l, m, m, Omen.Shape.CIRCLE, at, 6, 0, 0, Omen.DANGER, 38, null, p -> hit(m, p, 1.3, 1, 0.5), () -> {
                sound(m, SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.6f);
                puff(l, ParticleTypes.EXPLOSION, at.add(0, 0.6, 0), 6, 2, 0);
                Omen.cast(l, m, m, Omen.Shape.WAVE, at, 16, 26, 0, Omen.DANGER, 8, null, p -> hit(m, p, 0.8, 0.3, 0.5), null);
                open(m, l);
            });
        }
    }

    private static void open(CtcGeoMob m, ServerLevel l) {
        m.drillOpen = OPEN;
        sound(m, SoundEvents.BEACON_DEACTIVATE, 2f, 1.4f);
        for (ServerPlayer p : l.getPlayers(p -> p.distanceToSqr(m) < 20 * 20)) p.displayClientMessage(net.minecraft.network.chat.Component.literal("Its core is open! Hit it now")
                .withStyle(net.minecraft.ChatFormatting.GOLD), true);
    }

    /** Damage after what the kind does about it. */
    static float hurt(CtcGeoMob m, DamageSource s, float amount) {
        if (m.kind == CtcGeoMob.Kind.RIFT_BULWARK && s.getSourcePosition() != null) {
            Vec3 to = s.getSourcePosition().subtract(m.position()).multiply(1, 0, 1);
            double yr = Math.toRadians(m.yBodyRot);
            if (to.lengthSqr() > 0.01 && to.normalize().dot(new Vec3(-Math.sin(yr), 0, Math.cos(yr))) > 0.35) {
                if (m.level() instanceof ServerLevel l) puff(l, ParticleTypes.CRIT, m.position().add(to.normalize()).add(0, 1.2, 0), 6, 0.4, 0.2);
                m.playSound(SoundEvents.SHIELD_BLOCK, 0.9f, 0.8f + m.getRandom().nextFloat() * 0.2f);
                return amount * 0.2f;
            }
        }
        if (m.kind == CtcGeoMob.Kind.CORE_COLOSSUS) return m.drillOpen > 0 ? amount * 1.6f : amount * 0.8f;
        return amount;
    }

    /** CI: every new kind makes all of its attacks once, with a dummy to aim at. */
    static String selfTest(ServerLevel l, BlockPos at) {
        Mob dummy = net.minecraft.world.entity.EntityType.PIG.create(l);
        dummy.moveTo(at.getX() + 4, at.getY(), at.getZ(), 0, 0);
        for (CtcGeoMob.Kind k : CtcGeoMob.Kind.values()) {
            if (!k.deep()) continue;
            CtcGeoMob m = GeoMobs.create(k, l);
            if (m == null) return "no " + k;
            m.moveTo(at.getX(), at.getY(), at.getZ(), 0, 0);
            for (int i = 0; i < 4; i++) {
                m.drillWait = 0;
                m.setOnGround(true);
                m.tickCount = 30;
                tick(m, l, dummy);
            }
            if (k.mini && m.drillStep == 0) return k + " never attacked";
            if (k.mini) for (String place : new String[] { "wilds", "moon", "mars", "venus", "mercury", "end" }) ofPlace(m, l, dummy, place);
            if (k == CtcGeoMob.Kind.RIFT_BULWARK) {
                m.yBodyRot = 0;   // looks south
                if (Math.abs(hurt(m, l.damageSources().explosion(null, null), 10) - 10) > 0.01) return "bulwark blocks what comes from nowhere";
                dummy.moveTo(at.getX(), at.getY(), at.getZ() + 3, 0, 0);
                if (hurt(m, l.damageSources().mobAttack(dummy), 10) > 3) return "bulwark does not block";
                dummy.moveTo(at.getX(), at.getY(), at.getZ() - 3, 0, 0);
                if (hurt(m, l.damageSources().mobAttack(dummy), 10) < 10) return "bulwark blocks from behind";
            }
            Omen.cancel(m);
            m.discard();
        }
        for (Mob s : l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(at).inflate(8), e -> e instanceof CtcGeoMob)) s.discard();
        return null;
    }
}
