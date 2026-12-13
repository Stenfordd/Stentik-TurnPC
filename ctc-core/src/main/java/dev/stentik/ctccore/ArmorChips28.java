package dev.stentik.ctccore;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.joml.Vector3f;

/** 2.8: the armor chip slots that used to give only a stat got a mechanic (the stats moved to Armor Mastery). */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
final class ArmorChips28 {
    private ArmorChips28() {
    }

    private static boolean ready(LivingEntity e, String key, int ticks) {
        var d = e.getPersistentData();
        long now = e.level().getGameTime();
        if (now - d.getLong(key) < ticks) return false;
        d.putLong(key, now);
        return true;
    }

    /** Mercury chest, Quicksilver Mirror: a harmful effect lasts half as long and bounces onto mobs within 5 blocks (10 s). */
    static boolean mirror(LivingEntity e, MobEffectInstance in) {
        if (in.getEffect().value().getCategory() != MobEffectCategory.HARMFUL || in.getDuration() < 20) return false;
        if (!ready(e, "ctcMirror", 200)) return false;
        for (LivingEntity m : Combos.enemies(e, 5, e))
            m.addEffect(new MobEffectInstance(in.getEffect(), in.getDuration(), in.getAmplifier(), false, true, true));
        if (e.level() instanceof ServerLevel s) {
            var silver = new DustParticleOptions(new Vector3f(0.85f, 0.88f, 0.95f), 1.5f);
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI * 2 / 32;
                s.sendParticles(silver, e.getX() + Math.cos(a) * 2.5, e.getY() + 1, e.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0);
            }
        }
        e.level().playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.4f);
        return true;
    }

    /** Gravity legs, Gravity Well: when hit, 15 % chance to pull the mobs within 5 blocks into a heap at your feet. */
    static void gravityWell(LivingEntity target) {
        if (target.getRandom().nextFloat() >= 0.15f) return;
        for (LivingEntity m : Combos.enemies(target, 5, target)) {
            Vec3 pull = target.position().subtract(m.position());
            if (pull.lengthSqr() < 2) continue;
            m.setDeltaMovement(m.getDeltaMovement().add(pull.normalize().scale(0.8).add(0, 0.2, 0)));
            m.hurtMarked = true;
        }
        if (target.level() instanceof ServerLevel s)
            s.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + 0.5, target.getZ(), 40, 2.5, 0.3, 2.5, 0.2);
        target.level().playSound(null, target.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.5f, 0.5f);
    }

    /** Iron legs, Shoulder Bash: sprinting into a mob throws it back, 2 damage, 0.5 s stun (4 s). */
    static void shoulderBash(Player p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        var box = p.getBoundingBox().move(look.scale(0.6)).inflate(0.3, 0, 0.3);
        LivingEntity hit = null;
        for (LivingEntity m : p.level().getEntitiesOfClass(LivingEntity.class, box, e -> Combos.enemy(e, p))) {
            hit = m;
            break;
        }
        if (hit == null || !ready(p, "ctcBash", 80)) return;
        hit.invulnerableTime = 0;
        hit.hurt(WeaponChips28.echo(p), 2f);
        hit.knockback(1.3, -look.x, -look.z);
        ChipEvents.effect(hit, MobEffects.MOVEMENT_SLOWDOWN, 10, 9);
        if (p.level() instanceof ServerLevel s)
            s.sendParticles(ParticleTypes.CRIT, hit.getX(), hit.getY() + hit.getBbHeight() / 2, hit.getZ(), 16, 0.3, 0.3, 0.3, 0.3);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 1.6f);
    }

    /** Terra legs, Overgrowth: a mob you kill leaves a blooming patch that heals players on it for 3 s. */
    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(event.getSource().getEntity() instanceof Player p) || !(dead.level() instanceof ServerLevel s) || s.getServer() == null) return;
        int n = Chips.worn(p, EquipmentSlot.LEGS, ChipType.TERRA);
        if (n <= 0 || !(dead instanceof net.minecraft.world.entity.monster.Enemy)) return;   // (Combos.enemy() is false for a dead mob)
        Vec3 at = dead.position();
        int now = s.getServer().getTickCount();
        float heal = 0.5f + 0.5f * n;
        for (int i = 0; i < 6; i++) {
            Combos.later(now + 10 * i, () -> {
                s.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 0.3, at.z, 10, 1.2, 0.2, 1.2, 0);
                s.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y + 1, at.z, 4, 1, 0.3, 1, 0);
                for (Player pl : s.getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.5, 1.5, 2.5)))
                    if (pl.getHealth() < pl.getMaxHealth()) pl.heal(heal);
            });
        }
    }
}
