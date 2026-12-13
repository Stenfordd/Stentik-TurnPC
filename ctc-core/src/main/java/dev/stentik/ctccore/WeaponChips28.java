package dev.stentik.ctccore;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 2.8 weapon chip mechanics for players (chip = a mechanic, the flat stats moved to Weapon Mastery).
 * Extra hits use an "echo" damage source: it still counts as the player's kill, but has no direct entity,
 * so it doesn't trigger the weapon chips again.
 */
final class WeaponChips28 {
    private WeaponChips28() {
    }

    static DamageSource echo(LivingEntity attacker) {
        return typed(attacker, attacker instanceof Player ? DamageTypes.PLAYER_ATTACK : DamageTypes.MOB_ATTACK);
    }

    static DamageSource typed(LivingEntity attacker, net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> key) {
        var type = attacker.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(key);
        return new DamageSource(type, null, attacker);
    }

    private static void strike(LivingEntity attacker, LivingEntity m, float dmg) {
        m.invulnerableTime = 0;
        m.hurt(echo(attacker), dmg);
    }

    private static void line(ServerLevel s, Vec3 a, Vec3 b, net.minecraft.core.particles.ParticleOptions p, int steps) {
        for (int i = 0; i <= steps; i++) {
            Vec3 v = a.lerp(b, i / (double) steps);
            s.sendParticles(p, v.x, v.y, v.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    private static Vec3 mid(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() / 2, 0);
    }

    /** Copper: the shock jumps to up to `count` more enemies around the target. */
    static void chain(LivingEntity attacker, LivingEntity target, float dmg, int count) {
        if (!(target.level() instanceof ServerLevel s)) return;
        var list = Combos.enemies(target, 6, attacker);
        list.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(target)));
        LivingEntity from = target;
        for (int i = 0; i < Math.min(count, list.size()); i++) {
            LivingEntity m = list.get(i);
            line(s, mid(from), mid(m), ParticleTypes.ELECTRIC_SPARK, 8);
            Fx.shot(s, Fx.Shape.BOLT, mid(from), mid(m), 1f, 0xFFF5D040, 6);
            strike(attacker, m, dmg);
            ChipEvents.effect(m, net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 20, 6);
            from = m;
        }
    }

    /** Iron: a raised shield breaks. */
    static void breakShield(LivingEntity attacker, LivingEntity target) {
        if (!target.isBlocking()) return;
        if (target instanceof Player p) p.getCooldowns().addCooldown(net.minecraft.world.item.Items.SHIELD, 100);
        target.stopUsingItem();
        target.level().playSound(null, target.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.8f, 0.9f);
    }

    /** Ember: every 6th hit a fire nova around the target (bigger with Ember + Martian). */
    static void fireNova(Player p, LivingEntity target, boolean big) {
        double r = big ? 5 : 3;
        float dmg = big ? 6 : 4;
        for (LivingEntity m : Combos.enemies(target, r, p)) {
            strike(p, m, dmg);
            m.igniteForSeconds(4);
        }
        if (p.level() instanceof ServerLevel s) {
            Fx.at(s, Fx.Shape.RING, target.position(), (float) r, 0xFFFF7A2A, 12);
            Fx.at(s, Fx.Shape.SPHERE, target.position().add(0, 0.5, 0), (float) r * 0.7f, 0xC0FF5A1A, 10);
            for (int i = 0; i < 36; i++) {
                double a = i * Math.PI * 2 / 36;
                s.sendParticles(ParticleTypes.FLAME, target.getX() + Math.cos(a) * r * 0.8, target.getY() + 0.2, target.getZ() + Math.sin(a) * r * 0.8,
                        1, 0, 0.05, 0, 0.02);
            }
            s.sendParticles(ParticleTypes.LAVA, target.getX(), target.getY() + 0.5, target.getZ(), 8, 0.4, 0.2, 0.4, 0);
        }
        p.level().playSound(null, target.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9f, 0.8f);
        Momentum.burst(p, ChipType.EMBER, big ? "Inferno Nova!" : "Fire Nova!", 0xFF6A2A, big ? 6 : 3);
    }

    /** Martian: thermite also burns fire-immune mobs (1 + 0.5/level every second for 4 s) and takes 2 armor for 4 s. */
    static void thermite(LivingEntity attacker, LivingEntity target, int n) {
        Combos.debuff(target, Attributes.ARMOR, CtcCore.id("martian_thermite"), -2, AttributeModifier.Operation.ADD_VALUE, 80);
        if (!target.fireImmune() || target.level().getServer() == null) return;
        int now = target.level().getServer().getTickCount();
        float dmg = 1 + 0.5f * n;
        for (int i = 1; i <= 4; i++) {
            Combos.later(now + 20 * i, () -> {
                if (!target.isAlive()) return;
                target.invulnerableTime = 0;
                target.hurt(typed(attacker, DamageTypes.MAGIC), dmg);
                if (target.level() instanceof ServerLevel s) {
                    s.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
                    Fx.at(s, Fx.Shape.SPHERE, mid(target), target.getBbWidth() + 0.4f, 0xA03AE0FF, 10);
                }
            });
        }
    }

    /** Mercury: 10 % crit (x1.5), 25 % chance of an instant second strike for half. */
    static float quicksilver(LivingEntity attacker, LivingEntity target, float amount, int n) {
        var r = attacker.getRandom();
        if (r.nextFloat() < 0.10f) {
            amount *= 1.5f;
            if (target.level() instanceof ServerLevel s)
                s.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.7, target.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
        }
        if (r.nextFloat() < 0.25f && target.level().getServer() != null) {
            final float second = amount * 0.5f;
            Combos.later(target.level().getServer().getTickCount() + 3, () -> {
                if (!target.isAlive()) return;
                strike(attacker, target, second);
                if (target.level() instanceof ServerLevel s)
                    s.sendParticles(new DustParticleOptions(new Vector3f(0.85f, 0.88f, 0.95f), 1.2f), target.getX(), target.getY() + target.getBbHeight() / 2,
                            target.getZ(), 14, 0.35, 0.4, 0.35, 0);
                target.level().playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6f, 1.6f);
                if (target.level() instanceof ServerLevel s) Fx.shot(s, Fx.Shape.ARC, mid(target).add(attacker.getLookAngle().scale(-1)), attacker.getLookAngle(), 1.4f, 0xFFD8E0F0, 7);
                if (attacker instanceof Player p) Momentum.burst(p, ChipType.MERCURY, "Double Strike!", 0xD8E0F0, 1);
            });
        }
        return amount;
    }

    /** Void: the bonus damage goes through armor (scaled up so it survives the armor reduction). */
    static float trueDamage(LivingEntity target, float extra) {
        float armor = target.getArmorValue();
        if (armor <= 0) return extra;
        float tough = (float) target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        float kept = CombatRules.getDamageAfterAbsorb(target, 10f, target.damageSources().generic(), armor, tough) / 10f;
        return extra / Math.max(0.2f, kept);
    }

    /** Acid: Corrosion, -15 % armor per stack (max 3), 5 s from the last hit. */
    static void corrode(LivingEntity target) {
        var d = target.getPersistentData();
        long now = target.level().getGameTime();
        int st = now - d.getLong("ctcCorrodeAt") <= 100 ? Math.min(3, d.getInt("ctcCorrode") + 1) : 1;
        d.putInt("ctcCorrode", st);
        d.putLong("ctcCorrodeAt", now);
        Combos.debuff(target, Attributes.ARMOR, CtcCore.id("acid_corrode"), -0.15 * st, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, 100);
    }

    /** Guardian: every 6th hit fires a beam 12 blocks along your view through every enemy (6 + 2/level). */
    static void guardianBeam(LivingEntity attacker, LivingEntity target, int n) {
        var d = attacker.getPersistentData();
        int c = d.getInt("ctcGuardHits") + 1;
        if (c < 6) {
            d.putInt("ctcGuardHits", c);
            if (attacker instanceof Player p) Momentum.show(p, "Beam", c, 0x5FE0C8);
            return;
        }
        d.putInt("ctcGuardHits", 0);
        Vec3 from = attacker.getEyePosition();
        Vec3 to = from.add(attacker.getLookAngle().scale(12));
        float dmg = 6 + 2 * n;
        for (LivingEntity m : attacker.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.5),
                e -> Combos.enemy(e, attacker))) {
            if (m.getBoundingBox().inflate(0.8).clip(from, to).isPresent()) strike(attacker, m, dmg);
        }
        if (attacker.level() instanceof ServerLevel s) {
            line(s, from.add(0, -0.3, 0), to, new DustParticleOptions(new Vector3f(0.35f, 0.9f, 0.8f), 1.6f), 40);
            line(s, from.add(0, -0.3, 0), to, ParticleTypes.END_ROD, 12);
            Fx.shot(s, Fx.Shape.BEAM, from.add(0, -0.3, 0), to, 0.7f, 0xFF5FE0C8, 10);
        }
        attacker.level().playSound(null, attacker.blockPosition(), SoundEvents.GUARDIAN_ATTACK, SoundSource.PLAYERS, 1f, 1.2f);
        if (attacker instanceof Player p) Momentum.burst(p, ChipType.GUARDIAN, "Guardian Beam!", 0x5FE0C8, 4);
    }

    /** Dust (Mars): a sandstorm - the target and enemies within 3 blocks are blinded, slowed and deal 25 % less (4 s). */
    static void sandstorm(LivingEntity attacker, LivingEntity target, int n) {
        java.util.List<LivingEntity> hit = new java.util.ArrayList<>(Combos.enemies(target, 2 + n, attacker));
        hit.add(target);
        for (LivingEntity m : hit) {
            ChipEvents.effect(m, net.minecraft.world.effect.MobEffects.BLINDNESS, 60, 0);
            ChipEvents.effect(m, net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 0);
            Combos.debuff(m, Attributes.ATTACK_DAMAGE, CtcCore.id("dust_sandstorm"), -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, 80);
        }
        if (target.level() instanceof ServerLevel s) {
            var sand = new DustParticleOptions(new Vector3f(0.82f, 0.45f, 0.25f), 2.0f);
            s.sendParticles(sand, target.getX(), target.getY() + 0.8, target.getZ(), 40, 1.5 + n * 0.5, 0.6, 1.5 + n * 0.5, 0.05);
            Fx.at(s, Fx.Shape.VORTEX, target.position(), 2f + n, 0xC0D27840, 40);
        }
        if (attacker instanceof Player p && p.level().getGameTime() - p.getPersistentData().getLong("ctcSandAt") > 40) {
            p.getPersistentData().putLong("ctcSandAt", p.level().getGameTime());
            Momentum.burst(p, ChipType.DUST, "Sandstorm: blinded and weakened", 0xD27840, 0);
        }
    }

    /** Dust chestplate: when hit, a dust cloud - you are invisible for 2 s and attackers around are blinded (18 s cooldown). */
    static void dustCloud(LivingEntity target) {
        var d = target.getPersistentData();
        long now = target.level().getGameTime();
        if (now - d.getLong("ctcDustCloud") < 360) return;
        d.putLong("ctcDustCloud", now);
        ChipEvents.effect(target, net.minecraft.world.effect.MobEffects.INVISIBILITY, 40, 0);
        for (LivingEntity m : Combos.enemies(target, 4, target)) {
            ChipEvents.effect(m, net.minecraft.world.effect.MobEffects.BLINDNESS, 60, 0);
            if (m instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == target) mob.setTarget(null);
        }
        if (target.level() instanceof ServerLevel s)
            s.sendParticles(new DustParticleOptions(new Vector3f(0.82f, 0.45f, 0.25f), 2.5f), target.getX(), target.getY() + 1, target.getZ(), 60, 1.2, 0.8, 1.2, 0.05);
        target.level().playSound(null, target.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
        if (target.level() instanceof ServerLevel s) Fx.at(s, Fx.Shape.SPHERE, target.position().add(0, 1, 0), 3f, 0xB0D27840, 16);
        if (target instanceof Player p) Momentum.burst(p, ChipType.DUST, "Dust Cloud: you vanish", 0xD27840, 0);
    }
}
