package dev.stentik.ctccore;

import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Pack 2.5: the boss chips got their own tool abilities instead of Haste, and some weapon / armor chips do something
 * of their own instead of more damage.
 * Tools: Harbinger Overclock (right-click), Ignis cools lava, Leviathan drains water, Maledictus switchable Silk Touch,
 * Guardian +4 reach, Remnant repairs in the inventory, Void deletes filtered drops (Chip menu, {@link ChipToolMenu}).
 * Weapons (players): Mercury attack speed, Flare marks the target. Armor: Harbinger shield, Leviathan night vision.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class BossChips {
    public static final int OVERCLOCK_TICKS = 300, OVERHEAT_TICKS = 100, OVERCLOCK_COOLDOWN = OVERCLOCK_TICKS + OVERHEAT_TICKS + 1200;
    public static final int SHIELD_TICKS = 600, MARK_TICKS = 100;

    private BossChips() {
    }

    /** The two Overclock effects only show their icon and timer; the mining changes live in {@link #speed}. */
    public static final class Fx extends MobEffect {
        public Fx(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    private static Map<ChipType, Integer> tool(ItemStack s) {
        return Gear.of(s) == Gear.TOOL ? Chips.levels(s) : Map.of();
    }

    // ================================================================== Harbinger: Overclock

    @SubscribeEvent
    public static void overclock(PlayerInteractEvent.RightClickItem event) {
        Player p = event.getEntity();
        ItemStack held = event.getItemStack();
        if (p.isShiftKeyDown() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !tool(held).containsKey(ChipType.HARBINGER)) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (p.level().isClientSide) return;
        if (p.getCooldowns().isOnCooldown(held.getItem()) || p.hasEffect(CtcCore.OVERCLOCK) || p.hasEffect(CtcCore.OVERHEATED)) return;
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(CtcCore.OVERCLOCK, OVERCLOCK_TICKS, 0, false, false, true));
        p.getPersistentData().putLong("ctcOverclockEnd", p.level().getGameTime() + OVERCLOCK_TICKS);
        p.getCooldowns().addCooldown(held.getItem(), OVERCLOCK_COOLDOWN);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, 1.6f);
        Momentum.text(p, "Overclock!", 0xFF8A2A);
    }

    /** When the Overclock runs out the tool overheats for 5 s. */
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide) return;
        var data = p.getPersistentData();
        long end = data.getLong("ctcOverclockEnd");
        if (end > 0 && p.level().getGameTime() >= end) {
            data.remove("ctcOverclockEnd");
            p.removeEffect(CtcCore.OVERCLOCK);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(CtcCore.OVERHEATED, OVERHEAT_TICKS, 0, false, false, true));
            p.level().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 1.2f);
            Momentum.text(p, "Overheated", 0xC8352A);
        }
        if (p.tickCount % 40 != 0) return;
        // Leviathan armor: night vision under water
        if (Chips.anyArmor(p, ChipType.LEVIATHAN) && p.isEyeInFluid(FluidTags.WATER))
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, true));
        // Remnant tools repair themselves anywhere in the inventory
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isDamaged() && tool(s).containsKey(ChipType.REMNANT)) s.setDamageValue(Math.max(0, s.getDamageValue() - 1));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void speed(PlayerEvent.BreakSpeed event) {
        Player p = event.getEntity();
        if (p.hasEffect(CtcCore.OVERHEATED)) {
            event.setCanceled(true);
            return;
        }
        if (p.hasEffect(CtcCore.OVERCLOCK) && tool(p.getMainHandItem()).containsKey(ChipType.HARBINGER)) event.setNewSpeed(event.getNewSpeed() * 2);
    }

    // ================================================================== Ignis / Leviathan: liquids around mined blocks

    @SubscribeEvent
    public static void liquids(BlockEvent.BreakEvent event) {
        Player p = event.getPlayer();
        Map<ChipType, Integer> c = tool(p.getMainHandItem());
        boolean lava = c.containsKey(ChipType.IGNIS), water = c.containsKey(ChipType.LEVIATHAN);
        if ((!lava && !water) || !(p.level() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        int changed = 0;
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
            if (q.equals(pos)) continue;
            BlockState s = level.getBlockState(q);
            if (lava && s.getBlock() instanceof LiquidBlock && s.getFluidState().is(FluidTags.LAVA)) {
                level.setBlockAndUpdate(q, s.getFluidState().isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                changed++;
            } else if (water && s.getBlock() instanceof LiquidBlock && s.getFluidState().is(FluidTags.WATER)) {
                level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
                changed++;
            } else if (water && s.hasProperty(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.WATERLOGGED)) {
                level.setBlockAndUpdate(q, s.setValue(BlockStateProperties.WATERLOGGED, false));
                changed++;
            }
        }
        if (changed > 0) {
            level.playSound(null, pos, lava ? SoundEvents.LAVA_EXTINGUISH : SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.6f, 1.2f);
            level.sendParticles(lava ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 1, 1, 1, 0.02);
        }
    }

    // ================================================================== Maledictus: Silk Touch you can switch

    public static boolean silk(ItemStack tool) {
        return Boolean.TRUE.equals(tool.get(CtcCore.SILK_MODE.get())) && tool(tool).containsKey(ChipType.MALEDICTUS);
    }

    /** Before the other tool chips change the drops (Ember smelts, Void collects). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void silkDrops(BlockDropsEvent event) {
        ItemStack tool = event.getTool();
        if (!silk(tool) || event.getBreaker() == null) return;
        ServerLevel level = event.getLevel();
        ItemStack silky = tool.copy();
        var silkTouch = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        silky.enchant(silkTouch, 1);
        BlockPos pos = event.getPos();
        List<ItemStack> drops = Block.getDrops(event.getState(), level, pos, event.getBlockEntity(), event.getBreaker(), silky);
        event.getDrops().clear();
        for (ItemStack d : drops) {
            if (d.isEmpty()) continue;
            ItemEntity e = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, d);
            e.setDefaultPickUpDelay();
            event.getDrops().add(e);
        }
        event.setDroppedExperience(0);
    }

    // ================================================================== attributes: Guardian reach, Mercury attack speed

    @SubscribeEvent
    public static void attributes(ItemAttributeModifierEvent event) {
        ItemStack s = event.getItemStack();
        Gear g = Gear.of(s);
        if (g == Gear.TOOL && ChipType.has(s, ChipType.GUARDIAN))
            event.addModifier(Attributes.BLOCK_INTERACTION_RANGE, new AttributeModifier(CtcCore.id("guardian_reach"), 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        int n;
        if (g == Gear.WEAPON && (n = Chips.level(s, ChipType.MERCURY)) > 0)
            event.addModifier(Attributes.ATTACK_SPEED, new AttributeModifier(CtcCore.id("mercury_speed"), 0.15 * n, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.MAINHAND);
    }

    // ================================================================== Flare mark, Harbinger shield

    static void mark(LivingEntity target) {
        target.getPersistentData().putLong("ctcMarked", target.level().getGameTime() + MARK_TICKS);
        ChipEvents.effect(target, MobEffects.GLOWING, MARK_TICKS, 0);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        long now = target.level().getGameTime();
        // Harbinger armor: one hit every 30 s does nothing at all
        if (target instanceof Player p && Chips.anyArmor(p, ChipType.HARBINGER) && event.getAmount() > 0
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && event.getSource().getEntity() != null) {
            var data = p.getPersistentData();
            if (now - data.getLong("ctcShield") >= SHIELD_TICKS) {
                data.putLong("ctcShield", now);
                p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1f, 0.8f);
                if (p.level() instanceof ServerLevel s)
                    s.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 20, 0.5, 0.6, 0.5, 0.1);
                Momentum.text(p, "Shield", 0xC0303A);
                event.setCanceled(true);
                return;
            }
        }
        // Flare mark: +15 % damage from every player while it lasts
        if (event.getSource().getEntity() instanceof Player && now < target.getPersistentData().getLong("ctcMarked"))
            event.setAmount(event.getAmount() * 1.15f);
    }
}
