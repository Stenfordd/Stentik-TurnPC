package dev.stentik.ctccore;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/**
 * 2.3 Electric Hopper: a hopper (same GUI, same block entity) that moves whole stacks every 8 ticks while it has power
 * (20 FE per stack, 20,000 FE buffer, fed by any FE cable on any side). Without power it works like a normal hopper.
 */
public class ElectricHopper extends HopperBlock {
    public static final MapCodec<ElectricHopper> CODEC = simpleCodec(ElectricHopper::new);
    public static final int CAPACITY = 20_000, PER_STACK = 20;
    private static final String KEY = "ctcFE";

    public ElectricHopper(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends HopperBlock> codec() {
        return CODEC;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != BlockEntityType.HOPPER) return null;
        return (l, pos, st, be) -> tick(l, pos, st, (HopperBlockEntity) be);
    }

    static int energy(BlockEntity be) {
        return be.getPersistentData().getInt(KEY);
    }

    static void setEnergy(BlockEntity be, int v) {
        be.getPersistentData().putInt(KEY, v);
        be.setChanged();
    }

    public static IEnergyStorage storage(BlockEntity be) {
        return new IEnergyStorage() {
            public int receiveEnergy(int max, boolean sim) {
                int e = energy(be), n = Math.min(Math.min(max, 1000), CAPACITY - e);
                if (!sim && n > 0) setEnergy(be, e + n);
                return Math.max(0, n);
            }
            public int extractEnergy(int max, boolean sim) { return 0; }
            public int getEnergyStored() { return energy(be); }
            public int getMaxEnergyStored() { return CAPACITY; }
            public boolean canExtract() { return false; }
            public boolean canReceive() { return true; }
        };
    }

    private static void tick(Level level, BlockPos pos, BlockState state, HopperBlockEntity be) {
        if (energy(be) < PER_STACK) {
            HopperBlockEntity.pushItemsTick(level, pos, state, be);
            return;
        }
        if (!state.getValue(ENABLED) || (level.getGameTime() + pos.asLong()) % 8 != 0) return;
        IItemHandler own = new InvWrapper(be);
        int moved = 0;
        // push one whole stack out
        Direction face = state.getValue(FACING);
        IItemHandler out = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(face), face.getOpposite());
        if (out != null) {
            for (int i = 0; i < own.getSlots(); i++) {
                ItemStack s = own.extractItem(i, 64, true);
                if (s.isEmpty()) continue;
                ItemStack rest = ItemHandlerHelper.insertItem(out, s, false);
                int n = s.getCount() - rest.getCount();
                if (n > 0) { own.extractItem(i, n, false); moved++; break; }
            }
        }
        // pull one whole stack in from above
        IItemHandler in = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.above(), Direction.DOWN);
        if (in != null) {
            for (int i = 0; i < in.getSlots(); i++) {
                ItemStack s = in.extractItem(i, 64, true);
                if (s.isEmpty()) continue;
                ItemStack rest = ItemHandlerHelper.insertItem(own, s, true);
                int n = s.getCount() - rest.getCount();
                if (n <= 0) continue;
                ItemHandlerHelper.insertItem(own, in.extractItem(i, n, false), false);
                moved++;
                break;
            }
        } else {
            HopperBlockEntity.suckInItems(level, be);   // items lying on top
        }
        if (moved > 0) setEnergy(be, energy(be) - PER_STACK * moved);
    }
}
