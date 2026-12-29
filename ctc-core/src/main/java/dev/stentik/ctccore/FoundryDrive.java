package dev.stentik.ctccore;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

/** 3.6: the two Foundry Casings in the middle of the left and the right side turn into this while the Foundry stands: a shaft goes in here. */
public class FoundryDrive extends KineticBlock implements IBE<FoundryDrive.BE> {
    public FoundryDrive(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b.add(BlockStateProperties.HORIZONTAL_FACING));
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
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) {
        return true;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState s) {
        return new ItemStack(Foundry.CASING.get());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return Foundry.use(level, pos, player, hit);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(s, level, pos, now, moved);
        if (!s.is(now.getBlock())) Foundry.broken(level, pos);
    }

    @Override
    public Class<BE> getBlockEntityClass() {
        return BE.class;
    }

    @Override
    public BlockEntityType<? extends BE> getBlockEntityType() {
        return CreateMachines.FOUNDRY_DRIVE_BE.get();
    }

    static BlockState state(Direction out) {
        return CreateMachines.FOUNDRY_DRIVE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out);
    }

    static float speed(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BE be ? be.getSpeed() : 0;
    }

    static void stress() {
        com.simibubi.create.api.stress.BlockStressValues.IMPACTS.register(CreateMachines.FOUNDRY_DRIVE.get(), () -> 4.0);
    }

    public static class BE extends KineticBlockEntity {
        public BE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }
    }
}
