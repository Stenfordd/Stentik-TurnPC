package dev.stentik.ctccore;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

/** 3.8 the shaft of the Grand Cog: the only part with Create in it. It takes as much SU as the Cog tells it to. */
public class CogDrive extends KineticBlock implements IBE<CogDrive.BE> {
    public CogDrive(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(Machines.FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b.add(BlockStateProperties.HORIZONTAL_FACING, Machines.FORMED));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState s) {
        return s.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState s, Direction face) {
        return face == s.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return s.getValue(Machines.FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) {
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return Machines.use(level, pos, player);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        Machines.Big be = s.is(now.getBlock()) || level.isClientSide ? null : Machines.at(level, pos);
        super.onRemove(s, level, pos, now, moved);
        if (be != null) be.recheck = true;
    }

    @Override
    public Class<BE> getBlockEntityClass() {
        return BE.class;
    }

    @Override
    public BlockEntityType<? extends BE> getBlockEntityType() {
        return CreateMachines.COG_DRIVE_BE.get();
    }

    public static class BE extends KineticBlockEntity implements CogShaft {
        private float take;

        public BE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        public float calculateStressApplied() {
            float s = Math.abs(getTheoreticalSpeed());
            lastStressApplied = s < .01f ? 0 : take / s;
            return lastStressApplied;
        }

        private float mine() {
            return hasNetwork() ? lastStressApplied * Math.abs(getTheoreticalSpeed()) : 0;
        }

        @Override
        public double made() {
            return hasNetwork() && getTheoreticalSpeed() != 0 ? capacity : 0;
        }

        @Override
        public double others() {
            return hasNetwork() ? Math.max(0, stress - mine()) : 0;
        }

        @Override
        public boolean over() {
            return hasNetwork() && isOverStressed();
        }

        @Override
        public float rpm() {
            return getSpeed();
        }

        @Override
        public void take(double su) {
            if (!hasNetwork()) {
                take = 0;
                return;
            }
            if (Math.abs(su - take) < 1 && Math.abs(mine() - take) < Math.max(2, take * .01)) return;
            take = (float) su;
            getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
        }
    }
}
