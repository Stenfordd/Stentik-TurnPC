package dev.stentik.ctccore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * 2.3 Power Chip: right-click a Furnace, Smoker or Blast Furnace with it and the furnace runs on FE (any side) instead
 * of fuel. Amplifiers on a powered furnace make it cook faster: Brass x2, Titanium x3, Voidsteel x4 (each one level,
 * like on gear). Breaking the furnace gives the chip and the Amplifiers back.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class PoweredFurnace {
    public static final int COST = 10;   // FE per tick per speed level
    private static final String POWER = "ctcPower", AMPS = "ctcPowerAmps";

    private PoweredFurnace() {
    }

    public static boolean furnace(Block b) {
        return b == Blocks.FURNACE || b == Blocks.SMOKER || b == Blocks.BLAST_FURNACE;
    }

    public static int level(BlockEntity be) {
        return be == null ? 0 : be.getPersistentData().getInt(POWER);
    }

    /** Client copy of the level (PowerLook), only for how the furnace looks. */
    static void look(BlockEntity be, int level) {
        if (level > 0) be.getPersistentData().putInt(POWER, level);
        else be.getPersistentData().remove(POWER);
    }

    private static RecipeType<?> type(Block b) {
        return b == Blocks.SMOKER ? RecipeType.SMOKING : b == Blocks.BLAST_FURNACE ? RecipeType.BLASTING : RecipeType.SMELTING;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static void tick(Level level, BlockState state, AbstractFurnaceBlockEntity be) {
        int lvl = level(be);
        if (lvl <= 0) return;
        PowerLook.tick(level, be, lvl);
        ItemStack input = be.getItem(0);
        int cost = COST * lvl;
        if (input.isEmpty() || ElectricHopper.energy(be) < cost) return;
        if (level.getGameTime() % 10 == 0
                && level.getRecipeManager().getRecipeFor((RecipeType) type(state.getBlock()), new SingleRecipeInput(input), level).isEmpty()) return;
        var acc = (dev.stentik.ctccore.mixin.FurnaceAccessor) be;
        if (acc.ctc$litTime() < 2) {
            acc.ctc$setLitTime(2);
            acc.ctc$setLitDuration(2);
        }
        if (lvl > 1 && acc.ctc$total() > 0)
            acc.ctc$setProgress(Math.min(acc.ctc$total() - 1, acc.ctc$progress() + lvl - 1));
        ElectricHopper.setEnergy(be, ElectricHopper.energy(be) - cost);
    }

    /**
     * 3.1: the block has to show that it burns. The furnace only looks for a change during its own tick, and ours is lit
     * before that, so on FE it never turned on (no light, no blue coil, no Mastery speed).
     */
    public static void light(Level level, BlockPos pos, AbstractFurnaceBlockEntity be) {
        if (level(be) <= 0) return;
        BlockState s = level.getBlockState(pos);
        boolean burns = ((dev.stentik.ctccore.mixin.FurnaceAccessor) be).ctc$litTime() > 0;
        var lit = net.minecraft.world.level.block.AbstractFurnaceBlock.LIT;
        if (s.hasProperty(lit) && s.getValue(lit) != burns) level.setBlock(pos, s.setValue(lit, burns), 3);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!furnace(level.getBlockState(pos).getBlock())) return;
        ItemStack held = event.getItemStack();
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return;
        int lvl = level(be);
        boolean chip = held.is(CtcCore.POWER_CHIP.get());
        boolean amp = held.getItem() instanceof AmplifierItem;
        if (!chip && !amp) return;
        event.setCanceled(true);
        if (level.isClientSide) return;
        var p = event.getEntity();
        if (chip) {
            if (lvl > 0) { p.displayClientMessage(Component.literal("This furnace is powered already.").withStyle(ChatFormatting.GRAY), true); return; }
            be.getPersistentData().putInt(POWER, 1);
        } else {
            int tier = ((AmplifierItem) held.getItem()).tier;
            if (lvl <= 0) { p.displayClientMessage(Component.literal("Put a Power Chip in first.").withStyle(ChatFormatting.GRAY), true); return; }
            if (lvl >= 4 || lvl + 1 > tier + 1) {
                p.displayClientMessage(Component.literal(lvl >= 4 ? "Already at full speed (x4)." : "This Amplifier is too weak for the next level.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            be.getPersistentData().putInt(POWER, lvl + 1);
            ListTag amps = be.getPersistentData().getList(AMPS, 8);
            amps.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(held.getItem()).toString()));
            be.getPersistentData().put(AMPS, amps);
        }
        if (!p.isCreative()) held.shrink(1);
        be.setChanged();
        level.invalidateCapabilities(pos);
        int now = level(be);
        if (level instanceof ServerLevel sl) PowerLook.send(sl, pos, now);
        p.displayClientMessage(Component.literal("Powered furnace: runs on FE" + (now > 1 ? ", cooks x" + now : "") + ". Connect a cable on any side.")
                .withStyle(ChatFormatting.YELLOW), true);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5f, 1.6f);
        if (level instanceof ServerLevel s)
            s.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 20, 0.4, 0.3, 0.4, 0.05);
    }

    @SubscribeEvent
    public static void drops(BlockDropsEvent event) {
        BlockEntity be = event.getBlockEntity();
        if (be == null || !furnace(event.getState().getBlock()) || level(be) <= 0) return;
        ServerLevel level = event.getLevel();
        BlockPos pos = event.getPos();
        PowerLook.send(level, pos, 0);
        event.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(CtcCore.POWER_CHIP.get())));
        for (var t : be.getPersistentData().getList(AMPS, 8)) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(t.getAsString()));
            event.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(item)));
        }
    }
}
