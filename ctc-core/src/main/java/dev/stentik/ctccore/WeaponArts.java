package dev.stentik.ctccore;

import java.util.List;

import org.joml.Vector3f;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 2.9 (Gemini, approved by David): every CtC weapon gets its own art (the KubeJS weapons keep their hit effects).
 * <ul>
 * <li>Steel Saber: Riposte Parry. Right-click with an empty off hand: 0.4 s to parry. A parried hit does 20 %, and your
 * next hit within 2 s is a 1.6x Riposte that also cuts up to 3 mobs in front of you (5 s cooldown, 2.5 s on a miss).</li>
 * <li>Titanium Blade (100k FE): every 3rd critical hit throws an arc (1 500 FE) through up to 4 mobs within 6 blocks for 65 %
 * and stuns them a moment. Sneak + right-click: Overclock Surge (5 000 FE, 18 s): 5 s of +25 % attack speed, every hit
 * arcs to 2 more mobs.</li>
 * <li>Witherite Cleaver: right-click, Wither Shockwave (10 s): a 5 block wave in front throws mobs back, Wither II.</li>
 * <li>Martian Glaive: +1 block reach in hand. Right-click, Flame Whirlwind (8 s): everything within 3.5 blocks takes 120 %,
 * is thrown back and burns 5 s.</li>
 * <li>Tungsten Hammer: hits now and then (15 %) call red lightning (+40 % as magic damage, no fire, no block damage).
 * Right-click, Seismic Slam (10 s): a 4.5 block shockwave throws mobs up (Slowness II) and red lightning strikes the
 * 3 nearest.</li>
 * <li>Voidsteel Sword: every hit leaves a Void Mark (up to 3, 5 s); the third bursts (+6 magic damage). Right-click,
 * Abyssal Crescent (8 s): a 7 block crescent in front for 115 %, bursting every mark, and a short speed burst.</li>
 * </ul>
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class WeaponArts {
    private static final String SABER = "ctc:steel_saber", BLADE = "ctc:titanium_blade", CLEAVER = "ctc:witherite_cleaver",
            GLAIVE = "ctc:martian_glaive", HAMMER = "ctc:tungsten_hammer", SWORD = "ctc:voidsteel_sword";
    private static final ResourceLocation REACH = CtcCore.id("glaive_reach"), SURGE = CtcCore.id("overclock_surge");
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1f, 0.16f, 0.16f), 1.6f),
            WITHER = new DustParticleOptions(new Vector3f(0.45f, 0.05f, 0.1f), 1.8f);

    private WeaponArts() {
    }

    private static String held(Player p) {
        return Energy.id(p.getMainHandItem());
    }

    private static float attack(Player p) {
        return (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    private static boolean cooling(Player p) {
        return p.getCooldowns().isOnCooldown(p.getMainHandItem().getItem());
    }

    private static void cooldown(Player p, int ticks) {
        p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), ticks);
    }

    private static List<LivingEntity> mobs(Player p, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                e -> e != p && e.isAlive() && !(e instanceof Player) && (e instanceof Enemy || e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p));
    }

    /** Mobs in front of the player within r blocks (in a cone). */
    private static List<LivingEntity> ahead(Player p, double r, double cone) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        return mobs(p, r).stream().filter(e -> {
            Vec3 to = e.position().subtract(p.position()).multiply(1, 0, 1);
            return to.length() <= r && (to.lengthSqr() < 1 || to.normalize().dot(look) >= cone);
        }).toList();
    }

    private static void sound(Player p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, volume, pitch);
    }

    private static void line(ServerLevel l, ParticleOptions part, Vec3 a, Vec3 b, int n) {
        Vec3 d = b.subtract(a);
        for (int i = 0; i <= n; i++) {
            Vec3 q = a.add(d.scale(i / (double) n));
            l.sendParticles(part, q.x, q.y, q.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    // ================= right-click arts =================

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        String id = held(p);
        if (!List.of(SABER, BLADE, CLEAVER, GLAIVE, HAMMER, SWORD).contains(id)) return;
        if (id.equals(BLADE) && !p.isShiftKeyDown()) return;
        if (id.equals(SABER) && !p.getOffhandItem().isEmpty()) return;   // never fights the shield
        event.setCanceled(true);
        if (cooling(p)) return;
        ServerLevel l = p.serverLevel();
        switch (id) {
            case SABER -> {
                p.getPersistentData().putLong("ctcParry", l.getGameTime() + 8);
                Vfx.one(l, Vfx.PARRY, p.getX() + p.getLookAngle().x * 0.8, p.getY() + 1.2, p.getZ() + p.getLookAngle().z * 0.8, 0, 0, 0);
                Fx.at(l, Fx.Shape.SHIELD, p.position().add(p.getLookAngle().scale(0.6)).add(0, 1.2, 0), 0.8f, 0x90F0D27A, 8);
                cooldown(p, 50);
                sound(p, SoundEvents.SHIELD_BLOCK, 0.6f, 1.6f);
                PlayerMoves.play(p, PlayerMoves.Move.GUARD);
            }
            case BLADE -> {
                ItemStack s = p.getMainHandItem();
                if (Energy.stored(s) < 5000) {
                    p.displayClientMessage(Component.literal("Overclock Surge needs 5 000 FE.").withStyle(ChatFormatting.RED), true);
                    return;
                }
                Energy.use(s, 5000);
                var speed = p.getAttribute(Attributes.ATTACK_SPEED);
                if (speed != null) {
                    speed.removeModifier(SURGE);
                    speed.addTransientModifier(new AttributeModifier(SURGE, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                p.getPersistentData().putLong("ctcSurge", l.getGameTime() + 100);
                cooldown(p, 360);
                sound(p, SoundEvents.BEACON_POWER_SELECT, 1f, 1.8f);
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 0.8, 0.5, 0.2);
                Vfx.swirl(l, Vfx.OVERCLOCK, p.position(), 1.2, 16, 2);
                Fx.at(l, Fx.Shape.SPHERE, p.position().add(0, 1, 0), 4f, 0xC06FC8FF, 14);
                Fx.at(l, Fx.Shape.RING, p.position(), 6f, 0xFF6FC8FF, 14);
                Momentum.burst(p, null, "Overclock Surge!", 0x6FC8FF, 6);
            }
            case CLEAVER -> {
                cooldown(p, 200);
                sound(p, SoundEvents.WITHER_SHOOT, 1f, 0.6f);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
                Vfx.ring(l, Vfx.CLEAVER, p.position().add(look.scale(1.5)).add(0, 0.2, 0), 0.5, 18, 0.35);
                Fx.at(l, Fx.Shape.RING, p.position().add(look.scale(1.5)), 6f, 0xFF4A6A3A, 16);
                Fx.shot(l, Fx.Shape.ARC, p.position().add(0, 0.6, 0), look, 3f, 0xFF2A2A2A, 10);
                Momentum.burst(p, null, "Wither Shockwave!", 0x7A9A5A, 5);
                for (int i = 1; i <= 5; i++)
                    l.sendParticles(WITHER, p.getX() + look.x * i, p.getY() + 0.3, p.getZ() + look.z * i, 8, 0.4 + i * 0.1, 0.1, 0.4 + i * 0.1, 0);
                for (LivingEntity e : ahead(p, 5, 0.45)) {
                    e.hurt(p.damageSources().playerAttack(p), attack(p) * 0.5f);
                    e.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
                    e.knockback(1.2, -look.x, -look.z);
                }
                p.swing(InteractionHand.MAIN_HAND, true);
            }
            case GLAIVE -> {
                cooldown(p, 160);
                sound(p, SoundEvents.BLAZE_SHOOT, 1f, 0.7f);
                Vfx.swirl(l, Vfx.GLAIVE, p.position().add(0, 0.4, 0), 3.2, 24, 1.6);
                Fx.at(l, Fx.Shape.VORTEX, p.position(), 3.4f, 0xE0FF7A2A, 24);
                Fx.at(l, Fx.Shape.RING, p.position(), 3.6f, 0xFFFF9A3A, 14);
                Momentum.burst(p, null, "Flame Whirlwind!", 0xFF8A3A, 3);
                for (int a = 0; a < 24; a++) {
                    double ang = a * Math.PI / 12;
                    l.sendParticles(ParticleTypes.FLAME, p.getX() + Math.cos(ang) * 3.5, p.getY() + 0.8, p.getZ() + Math.sin(ang) * 3.5, 2, 0.1, 0.2, 0.1, 0.02);
                }
                for (LivingEntity e : mobs(p, 3.5)) {
                    if (e.distanceTo(p) > 3.8) continue;
                    e.hurt(p.damageSources().playerAttack(p), attack(p) * 1.2f);
                    e.igniteForSeconds(5);
                    Vec3 d = e.position().subtract(p.position()).normalize();
                    e.knockback(0.9, -d.x, -d.z);
                }
                p.swing(InteractionHand.MAIN_HAND, true);
            }
            case HAMMER -> {
                cooldown(p, 200);
                sound(p, SoundEvents.ANVIL_LAND, 1f, 0.5f);
                sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.2f);
                l.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.2, p.getZ(), 4, 1.5, 0.1, 1.5, 0);
                Vfx.ring(l, Vfx.SLAM, p.position().add(0, 0.15, 0), 0.6, 20, 0.45);
                Fx.at(l, Fx.Shape.RING, p.position(), 7f, 0xFFE05A3A, 18);
                Fx.at(l, Fx.Shape.SPHERE, p.position(), 3f, 0xA0E05A3A, 10);
                Momentum.burst(p, null, "Seismic Slam!", 0xE05A3A, 9);
                List<LivingEntity> hit = mobs(p, 4.5).stream().filter(e -> e.distanceTo(p) <= 4.8).toList();
                for (LivingEntity e : hit) {
                    e.push(0, 0.7, 0);
                    e.hurtMarked = true;
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                }
                hit.stream().sorted((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p))).limit(3).forEach(e -> redLightning(p, e, attack(p) * 0.6f));
                p.swing(InteractionHand.MAIN_HAND, true);
            }
            case SWORD -> {
                cooldown(p, 160);
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.5f);
                sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 0.6f);
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize(), side = new Vec3(-look.z, 0, look.x);
                for (double r = 2; r <= 6; r += 2) Vfx.arc(l, Vfx.CRESCENT, p.getEyePosition(), p.getLookAngle(), r, 7 + (int) r);
                Fx.shot(l, Fx.Shape.ARC, p.getEyePosition().add(0, -0.4, 0), p.getLookAngle(), 3.5f, 0xFFB04DFF, 14);
                Fx.shot(l, Fx.Shape.ARC, p.getEyePosition().add(0, -0.2, 0), p.getLookAngle(), 2.5f, 0xC0FFFFFF, 10);
                Momentum.burst(p, null, "Abyssal Crescent!", 0xB04DFF, 5);
                for (int i = 2; i <= 7; i++)
                    for (int k = -3; k <= 3; k++) {
                        Vec3 q = p.position().add(look.scale(i - Math.abs(k) * 0.3)).add(side.scale(k * (0.4 + i * 0.12)));
                        l.sendParticles(ParticleTypes.REVERSE_PORTAL, q.x, p.getY() + 1, q.z, 2, 0.05, 0.2, 0.05, 0);
                    }
                for (LivingEntity e : ahead(p, 7, 0.5)) {
                    int marks = marks(e, l.getGameTime());
                    e.hurt(p.damageSources().playerAttack(p), attack(p) * 1.15f);
                    if (marks > 0) burst(l, p, e, 2f * marks);
                }
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0));
                p.swing(InteractionHand.MAIN_HAND, true);
            }
            default -> {
            }
        }
    }

    // ================= hits =================

    @SubscribeEvent
    public static void crit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !event.isCriticalHit() || !held(p).equals(BLADE)) return;
        int n = p.getPersistentData().getInt("ctcArcCrits") + 1;
        if (n < 3) {
            p.getPersistentData().putInt("ctcArcCrits", n);
            return;
        }
        p.getPersistentData().putInt("ctcArcCrits", 0);
        ItemStack s = p.getMainHandItem();
        if (Energy.stored(s) < 1500 || !(event.getTarget() instanceof LivingEntity t)) return;
        Energy.use(s, 1500);
        arc(p, t, 4, attack(p) * 0.65f, true);
    }

    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel l)) return;
        long now = l.getGameTime();
        // the Saber's parry, when the one holding it is hit
        if (target instanceof ServerPlayer d && held(d).equals(SABER) && d.getPersistentData().getLong("ctcParry") >= now
                && event.getSource().getEntity() instanceof LivingEntity) {
            d.getPersistentData().putLong("ctcParry", 0);
            d.getPersistentData().putLong("ctcRiposte", now + 40);
            event.setAmount(event.getAmount() * 0.2f);
            d.getCooldowns().addCooldown(d.getMainHandItem().getItem(), 100);
            l.playSound(null, d.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.6f, 1.8f);
            l.sendParticles(ParticleTypes.CRIT, d.getX(), d.getY() + 1.2, d.getZ(), 16, 0.4, 0.4, 0.4, 0.3);
            Vfx.ring(l, Vfx.PARRY, d.position().add(0, 1, 0), 0.4, 6, 0.12);
            d.displayClientMessage(Component.literal("Parried! Riposte ready.").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getSource().getDirectEntity() != p) return;
        String id = held(p);
        switch (id) {
            case SABER -> {
                if (p.getPersistentData().getLong("ctcRiposte") < now) return;
                p.getPersistentData().putLong("ctcRiposte", 0);
                event.setAmount(event.getAmount() * 1.6f);
                float dmg = event.getAmount();
                l.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 1, target.getZ(), 3, 0.5, 0.2, 0.5, 0);
                Vfx.arc(l, Vfx.RIPOSTE, p.getEyePosition(), p.getLookAngle(), 2.2, 9);
                Fx.shot(l, Fx.Shape.ARC, p.getEyePosition().add(0, -0.4, 0), p.getLookAngle(), 2f, 0xFFF0D27A, 8);
                Momentum.burst(p, null, "Riposte!", 0xF0D27A, 3);
                ahead(p, 4, 0.4).stream().filter(e -> e != target).limit(3).forEach(e -> {
                    e.invulnerableTime = 0;
                    e.hurt(p.damageSources().playerAttack(p), dmg * 0.6f);
                });
                l.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 0.8f);
            }
            case BLADE -> {
                if (p.getPersistentData().getLong("ctcSurge") >= now) arc(p, target, 2, event.getAmount() * 0.65f, false);
            }
            case HAMMER -> {
                if (p.getRandom().nextFloat() < 0.15f) redLightning(p, target, event.getAmount() * 0.4f);
            }
            case SWORD -> {
                int marks = marks(target, now) + 1;
                if (marks >= 3) {
                    target.getPersistentData().remove("ctcVoidMarks");
                    burst(l, p, target, 6);
                } else {
                    target.getPersistentData().putInt("ctcVoidMarks", marks);
                    target.getPersistentData().putLong("ctcVoidMarkUntil", now + 100);
                    l.sendParticles(ParticleTypes.PORTAL, target.getX(), target.getY() + 1, target.getZ(), 6 * marks, 0.3, 0.5, 0.3, 0.2);
                    Vfx.one(l, Vfx.VOID_MARK, target.getX(), target.getY() + target.getBbHeight() + 0.5, target.getZ(), 0, 0, 0);
                }
            }
            default -> {
            }
        }
    }

    // ================= helpers for the arts =================

    /** Void Marks on a mob (0 when they ran out). */
    private static int marks(LivingEntity e, long now) {
        if (e.getPersistentData().getLong("ctcVoidMarkUntil") < now) return 0;
        return e.getPersistentData().getInt("ctcVoidMarks");
    }

    private static void burst(ServerLevel l, Player p, LivingEntity e, float dmg) {
        e.getPersistentData().remove("ctcVoidMarks");
        e.invulnerableTime = 0;
        e.hurt(p.damageSources().indirectMagic(p, p), dmg);
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1, e.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
        l.sendParticles(ParticleTypes.DRAGON_BREATH, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        l.playSound(null, e.blockPosition(), SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, 1f, 0.7f);
    }

    /** A blue arc jumping from mob to mob. */
    private static void arc(Player p, LivingEntity from, int jumps, float dmg, boolean stun) {
        ServerLevel l = (ServerLevel) p.level();
        java.util.Set<Entity> done = new java.util.HashSet<>(List.of(from));
        LivingEntity at = from;
        for (int i = 0; i < jumps; i++) {
            LivingEntity cur = at;
            LivingEntity next = l.getEntitiesOfClass(LivingEntity.class, new AABB(cur.blockPosition()).inflate(6),
                    e -> e != p && e.isAlive() && !done.contains(e) && e instanceof Enemy).stream()
                    .min((a, b) -> Double.compare(a.distanceToSqr(cur), b.distanceToSqr(cur))).orElse(null);
            if (next == null) break;
            done.add(next);
            line(l, Vfx.TI_ARC.get(), cur.position().add(0, cur.getBbHeight() * 0.6, 0), next.position().add(0, next.getBbHeight() * 0.6, 0), 6);
            Fx.shot(l, Fx.Shape.BOLT, cur.position().add(0, cur.getBbHeight() * 0.6, 0), next.position().add(0, next.getBbHeight() * 0.6, 0), 0.8f, 0xFF6FC8FF, 6);
            line(l, ParticleTypes.ELECTRIC_SPARK, cur.position().add(0, cur.getBbHeight() * 0.6, 0), next.position().add(0, next.getBbHeight() * 0.6, 0), 10);
            next.invulnerableTime = 0;
            next.hurt(p.damageSources().indirectMagic(p, p), dmg);
            if (stun) next.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 9));
            at = next;
        }
        l.playSound(null, from.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4f, 2f);
    }

    /** Red lightning (#FF2A2A): only particles and a sound, no fire, no broken blocks, no burnt loot. */
    private static void redLightning(Player p, LivingEntity e, float dmg) {
        ServerLevel l = (ServerLevel) p.level();
        double x = e.getX(), z = e.getZ();
        double y = e.getY();
        for (int i = 0; i < 24; i++)
            l.sendParticles(RED, x + (p.getRandom().nextDouble() - 0.5) * 0.4 * (i % 3), y + i * 0.5, z + (p.getRandom().nextDouble() - 0.5) * 0.4 * (i % 3), 2, 0.05, 0.1, 0.05, 0);
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 0.5, z, 12, 0.4, 0.4, 0.4, 0.2);
        Vfx.column(l, Vfx.RED_LIGHTNING, e.position(), 10, 14);
        Fx.at(l, Fx.Shape.PILLAR, e.position(), 1.2f, 0xFFFF3A3A, 8);
        Fx.at(l, Fx.Shape.RING, e.position(), 2.5f, 0xFFFF3A3A, 10);
        l.playSound(null, e.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.6f, 1.6f);
        e.invulnerableTime = 0;
        e.hurt(p.damageSources().indirectMagic(p, p), dmg);
    }

    // ================= held effects =================

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        // Martian Glaive: +1 block of reach while held
        var reach = p.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach != null) {
            boolean glaive = held(p).equals(GLAIVE);
            if (glaive && reach.getModifier(REACH) == null) reach.addTransientModifier(new AttributeModifier(REACH, 1.0, AttributeModifier.Operation.ADD_VALUE));
            else if (!glaive && reach.getModifier(REACH) != null) reach.removeModifier(REACH);
        }
        // Overclock Surge ends
        var speed = p.getAttribute(Attributes.ATTACK_SPEED);
        if (speed != null && speed.getModifier(SURGE) != null && (p.getPersistentData().getLong("ctcSurge") < p.level().getGameTime() || !held(p).equals(BLADE)))
            speed.removeModifier(SURGE);
    }
}
