package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/**
 * 3.2 Spout Flask (like Mekanism's Gauge Dropper): takes any amount up to a bucket out of a Spout, tank or basin and
 * pours it back. Empty: right-click takes. With fluid: right-click pours out. Sneaking always takes more of the same.
 */
public class SpoutFlask extends Item {
    public static final int CAPACITY = 1000;

    public SpoutFlask(Properties props) {
        super(props);
    }

    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new FluidHandlerItemStack(CtcCore.FLASK_FLUID, stack, CAPACITY), Materials.SPOUT_FLASK.get());
    }

    public static FluidStack fluid(ItemStack stack) {
        var c = stack.get(CtcCore.FLASK_FLUID.get());
        return c == null ? FluidStack.EMPTY : c.copy();
    }

    /** The clicked side first; a Spout has nothing on its underside, so then any side. */
    private static IFluidHandler tank(Level level, BlockPos pos, Direction side) {
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (h == null) h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        return h != null ? h : level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
    }

    /** Moves the fluid; the amount is positive when the flask took it, negative when it poured it out, 0 for nothing. */
    public static int use(ItemStack flask, Level level, BlockPos pos, Direction side, boolean take) {
        IFluidHandler block = tank(level, pos, side), item = flask.getCapability(Capabilities.FluidHandler.ITEM);
        if (block == null || item == null) return 0;
        if (!take && !fluid(flask).isEmpty()) return -FluidUtil.tryFluidTransfer(block, item, CAPACITY, true).getAmount();
        return FluidUtil.tryFluidTransfer(item, block, CAPACITY, true).getAmount();
    }

    /** Before the block's own click, so a Spout or a tank does not swallow it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (tank(level, pos, ctx.getClickedFace()) == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        var p = ctx.getPlayer();
        int n = use(stack, level, pos, ctx.getClickedFace(), p != null && p.isSecondaryUseActive());
        if (n != 0) level.playSound(null, pos, n > 0 ? SoundEvents.BOTTLE_FILL : SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8f, 1);
        if (p != null) {
            FluidStack f = fluid(stack);
            p.displayClientMessage(n == 0 ? Component.translatable("item.ctccore.spout_flask.nothing").withStyle(ChatFormatting.RED)
                    : f.isEmpty() ? Component.translatable("item.ctccore.spout_flask.empty").withStyle(ChatFormatting.GRAY) : amount(f), true);
        }
        return InteractionResult.CONSUME;
    }

    private static Component amount(FluidStack f) {
        return Component.empty().append(f.getHoverName()).append(": " + f.getAmount() + " / " + CAPACITY + " mB").withStyle(s -> s.withColor(0x8FD8E8));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        FluidStack f = fluid(stack);
        lines.add(f.isEmpty() ? Component.translatable("item.ctccore.spout_flask.empty").withStyle(ChatFormatting.DARK_GRAY) : amount(f));
        lines.add(Component.translatable("item.ctccore.spout_flask.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.ctccore.spout_flask.desc2").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        int n = fluid(stack).getAmount();
        return n > 0 && n < CAPACITY;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.max(1, Math.round(13f * fluid(stack).getAmount() / CAPACITY));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x5FC8E0;
    }
}
