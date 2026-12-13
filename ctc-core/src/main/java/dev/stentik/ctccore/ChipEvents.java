package dev.stentik.ctccore;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What the chips actually do. Weapon chips act on hit, armor chips when hurt and while worn, tool chips while held. */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public class ChipEvents {
    private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

    /** Bosses drop their chip on every kill. */
    private static final Map<String, ChipType> BOSS_CHIPS = Map.of(
            "cataclysm:the_harbinger", ChipType.HARBINGER,
            "cataclysm:ignis", ChipType.IGNIS,
            "cataclysm:the_leviathan", ChipType.LEVIATHAN,
            "cataclysm:ancient_remnant", ChipType.REMNANT,
            "cataclysm:maledictus", ChipType.MALEDICTUS,
            "cataclysm:ender_guardian", ChipType.GUARDIAN);

    /** Chips in all worn armor pieces (any level). */
    static Set<ChipType> armorChips(LivingEntity entity) {
        Set<ChipType> out = EnumSet.noneOf(ChipType.class);
        for (EquipmentSlot slot : ARMOR) out.addAll(ChipType.active(Chips.piece(entity, slot)));
        return out;
    }

    static void effect(LivingEntity entity, Holder<MobEffect> effect, int ticks, int amplifier) {
        entity.addEffect(new MobEffectInstance(effect, ticks, amplifier, true, false, true));
    }

    static void freeze(LivingEntity entity) {
        entity.setTicksFrozen(Math.max(entity.getTicksFrozen(), 300));
        effect(entity, MobEffects.MOVEMENT_SLOWDOWN, 50, 3);
    }

    /** What weapon chips do on a hit; also used for elite mobs and bosses. Returns the new damage. */
    public static float hit(java.util.Map<ChipType, Integer> counts, LivingEntity attacker, LivingEntity target, float amount) {
        boolean player = attacker instanceof Player;
        for (var e : counts.entrySet()) {
            int n = e.getValue();
            switch (e.getKey()) {
                case LUNAR -> {
                    if (player && !target.onGround()) amount *= 1.25f;   // 2.8: a target already in the air takes +25 %
                    effect(target, MobEffects.LEVITATION, 30 * n, 1); Combos.lunar(attacker, target, n);
                }
                case MARTIAN -> {
                    target.igniteForSeconds(5);
                    if (player) WeaponChips28.thermite(attacker, target, n);   // 2.8: thermite burns fire-immune mobs too, -2 armor
                    else amount *= 1 + 0.10f * n;
                }
                case MERCURY -> {
                    if (player) amount = WeaponChips28.quicksilver(attacker, target, amount, n);   // 2.8: double strike + crit chance
                    else amount *= 1 + 0.20f * n;
                }
                case VOID -> amount += player ? WeaponChips28.trueDamage(target, 3.0f * n) : 3.0f * n;   // 2.8: players' void damage ignores armor
                case HARBINGER -> effect(target, MobEffects.WITHER, 100, n);
                case IGNIS -> {
                    target.igniteForSeconds(8);
                    amount *= 1 + 0.15f * n;
                    if (player) for (LivingEntity m : target.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3),
                            x -> x != target && x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) m.igniteForSeconds(4);
                }
                case LEVIATHAN -> { effect(target, MobEffects.MOVEMENT_SLOWDOWN, 60, 1 + n); effect(target, MobEffects.WEAKNESS, 60, n - 1); }
                case REMNANT -> attacker.heal(player ? Math.min(4f, amount * 0.15f * n) : amount * 0.15f * n);   // 2.8: max 4 HP a hit for players
                case MALEDICTUS -> {
                    if (target.getTicksFrozen() > 0) amount *= 1.3f;   // shatter: already frozen
                    freeze(target);
                }
                case GUARDIAN -> {
                    if (player) WeaponChips28.guardianBeam(attacker, target, n);   // 2.8: every 6th hit fires a guardian beam
                    else amount *= 1 + 0.35f * n;
                }
                case EMBER -> {   // 2.8 players: +45 % and burning; every 6th hit a fire nova (Chips22), no backlash on you any more
                    if (player) { amount *= 1.45f; target.igniteForSeconds(4); } else target.igniteForSeconds(3 * n);
                }
                case TERRA -> {
                    if (player) effect(target, MobEffects.MOVEMENT_SLOWDOWN, Combos.rootTicks(attacker, 20 + 10 * n), 6);   // roots: can't walk away
                    else amount += 1.5f * n;
                }
                case COPPER -> {
                    if (!player) amount += 1.0f * n;   // 2.8: players get no flat damage (Weapon Mastery has it)
                    if (player) {
                        var data = attacker.getPersistentData();
                        int c = data.getInt("ctcCopperHits") + 1;
                        if (c >= 4) {   // 2.8: every 4th hit a shock that chains to 3 more enemies
                            c = 0;
                            amount += 2;
                            WeaponChips28.chain(attacker, target, amount * 0.6f, 3);
                            effect(target, MobEffects.MOVEMENT_SLOWDOWN, 20, 6);
                            if (target.level() instanceof net.minecraft.server.level.ServerLevel sl)
                                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 16, 0.3, 0.4, 0.3, 0.1);
                            target.level().playSound(null, target.blockPosition(), net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.25f, 2f);
                            Combos.shock(attacker, target);
                            if (attacker instanceof net.minecraft.world.entity.player.Player pp) Momentum.burst(pp, ChipType.COPPER, "Chain Lightning!", 0xF5C542, 4);
                        } else if (attacker instanceof net.minecraft.world.entity.player.Player pp) Momentum.show(pp, "Shock", c, 0xF5C542);
                        data.putInt("ctcCopperHits", c);
                    }
                }
                case IRON -> {
                    if (player) {
                        amount = pierce(target, amount, Math.min(1f, 0.2f * n));
                        WeaponChips28.breakShield(attacker, target);   // 2.8: shields break
                    }
                    else amount *= 1 + 0.10f * n;
                }
                case KINETIC -> { if (!player) target.knockback(1.2 * n, attacker.getX() - target.getX(), attacker.getZ() - target.getZ()); }   // players: combo in Chips22
                case GRAVITY -> {
                    if (player) {   // singularity: enemies around are pulled to the target
                        java.util.List<LivingEntity> pulled = new java.util.ArrayList<>();
                        for (LivingEntity m : target.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(Combos.pullRange(attacker)),
                                x -> x != target && x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) {
                            net.minecraft.world.phys.Vec3 pull = target.position().subtract(m.position());
                            if (pull.lengthSqr() < 1) continue;
                            m.setDeltaMovement(m.getDeltaMovement().add(pull.normalize().scale(0.35 + 0.1 * n).add(0, 0.15, 0)));
                            m.hurtMarked = true;
                            pulled.add(m);
                        }
                        Combos.pulled(attacker, target, pulled);
                    } else {
                        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.7 * n, 0));
                        target.hurtMarked = true;
                    }
                }
                case DUST -> {   // 2.8 players: a sandstorm around the target
                    if (player) WeaponChips28.sandstorm(attacker, target, n);
                    else effect(target, MobEffects.BLINDNESS, 50 * n, 0);
                }
                case ACID -> {
                    effect(target, MobEffects.POISON, 80, n);
                    if (player) WeaponChips28.corrode(target);   // 2.8: -15 % armor per stack, 3 stacks
                }
                case FLARE -> {
                    if (player) BossChips.mark(target);
                    else { target.igniteForSeconds(5 * n); effect(target, MobEffects.GLOWING, 100, 0); }
                }
                default -> { }
            }
        }
        return amount;
    }

    /** Iron weapon: hits as if the target had part of its armor less. */
    private static float pierce(LivingEntity target, float amount, float part) {
        float armor = target.getArmorValue(), tough = (float) target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        if (armor <= 0) return amount;
        var src = target.damageSources().generic();
        float full = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(target, amount, src, armor, tough);
        float less = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(target, amount, src, armor * (1 - part), tough);
        return full > 0 ? amount * less / full : amount;
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        float amount = event.getAmount();
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity living ? living : null;

        // weapon chips: only real melee hits
        if (attacker != null && event.getSource().getDirectEntity() == attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            if (Gear.of(weapon) == Gear.WEAPON) amount = hit(Chips.levels(weapon), attacker, target, amount);
            if (attacker instanceof Player hitter && hitter != target) ArmorChips.onPlayerHit(hitter, target);
        }
        // elite mobs and the reworked bosses carry chips too (melee, arrows, fireballs)
        if (attacker != null && attacker != target && Elites.is(attacker)) {
            amount = hit(Elites.chips(attacker), attacker, target, amount);
            Elites.onHit(attacker, target);
        }

        // a Kinetic dash cushions the landing: up to 3 hearts of fall damage are absorbed for 3 s after a dash
        if (event.getSource().is(DamageTypeTags.IS_FALL) && target instanceof Player p
                && target.level().getGameTime() - p.getPersistentData().getLong("ctcDash") < 60) {
            amount = Math.max(0, amount - 6.0f);
            if (amount <= 0) { event.setCanceled(true); return; }
        }

        // armor chips of the one being hit (per piece since 3.0)
        amount = ArmorChips.hurt(event, target, attacker, amount);
        if (event.isCanceled()) return;
        event.setAmount(amount);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || player.tickCount % 40 != 0) return;

        ArmorChips.tick40(player);
        Armors.setBonus(player);

        // boss chips in tools keep their old effects (the plain chips work through ToolChips)
        ItemStack held = player.getMainHandItem();
        if (Gear.of(held) != Gear.TOOL) return;
        // 2.5: boss chips have their own tool abilities (BossChips); Ignis keeps you safe from fire while held
        // 2.7: Ignis does nothing in tools (Heat Shield perk)
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        ChipType chip = BOSS_CHIPS.get(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        if (chip == null) chip = Outposts.chipOf(entity);
        if (chip == null) return;
        event.getDrops().add(new ItemEntity(entity.level(), entity.getX(), entity.getY() + 0.5, entity.getZ(),
                new ItemStack(CtcCore.CHIP_ITEMS.get(chip).get())));
        // the free bosses also guard a material the main line needs
        ItemStack trophy = switch (chip) {
            case LEVIATHAN -> new ItemStack(Materials.ABYSSAL_GILL.get(), 2);
            case REMNANT -> new ItemStack(Materials.DESERT_RELIC.get(), 2);
            case MALEDICTUS -> new ItemStack(Materials.CRYO_CORE.get(), 2);
            default -> ItemStack.EMPTY;
        };
        if (!trophy.isEmpty()) event.getDrops().add(new ItemEntity(entity.level(), entity.getX(), entity.getY() + 0.5, entity.getZ(), trophy));
    }
}
