package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 2.8 Phase 3B: the invisible body of the big Seismic Drill model (a 3 x 3 base two blocks high and the middle column up
 * to four), so players and mobs cannot walk through the drill. Clicking it is clicking the drill. It goes with the drill.
 */
public class DrillCasing extends Block {
    public DrillCasing(Properties p) {
        super(p);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    /** 3.1: the Deep Drill's body: 5 x 5 at the bottom (outlet and fuel pipe end at its edge), 3 x 3 above, up to 9 high. */
    static final int DEEP_HEIGHT = 8;

    /** The drill this casing belongs to (null if it is gone). */
    static BlockPos drill(Level level, BlockPos pos) {
        for (int dy = 0; dy >= -DEEP_HEIGHT; dy--)
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = pos.offset(dx, dy, dz);
                    if (Seismic.isDrill(level.getBlockState(p))) return p;
                }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos d = drill(level, pos);
        if (d == null) return InteractionResult.PASS;
        return level.getBlockState(d).useWithoutItem(level, player, new BlockHitResult(hit.getLocation(), hit.getDirection(), d, false));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos d = drill(level, pos);
        if (d == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return level.getBlockState(d).useItemOn(stack, level, player, hand, new BlockHitResult(hit.getLocation(), hit.getDirection(), d, false));
    }

    /**
     * Spots of the casing around a drill at {@code drill}. On the drill's own level the four sides stay open, so a Create
     * shaft can still reach the drill (and its casing never blocks it).
     */
    static java.util.List<BlockPos> spots(BlockPos drill) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                for (int dy = 0; dy <= 1; dy++) {
                    if (dy == 0 && (dx == 0 || dz == 0)) continue;   // the drill itself and its four shaft sides
                    out.add(drill.offset(dx, dy, dz));
                }
        out.add(drill.above(2));
        out.add(drill.above(3));
        return out;
    }

    static void build(Level level, BlockPos drill) {
        for (BlockPos p : spots(drill)) if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, Seismic.CASING.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    /** 3.1: the growing derrick of the second and third run (5 and 7 blocks high). */
    static void buildStage(Level level, BlockPos drill, int stage) {
        build(level, drill);
        for (int dy = 4; dy < (stage >= 3 ? 7 : stage == 2 ? 5 : 4); dy++) {
            BlockPos p = drill.above(dy);
            if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, Seismic.CASING.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    static java.util.List<BlockPos> deepSpots(BlockPos drill) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (int dy = 0; dy <= DEEP_HEIGHT; dy++) {
            int r = dy <= 1 ? 2 : 1;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) if (dx != 0 || dy != 0 || dz != 0) out.add(drill.offset(dx, dy, dz));
        }
        return out;
    }

    /** 3.1: the Deep Drill's body. Whatever stands there drops as an item (blocks that cannot be broken stay). */
    static void buildDeep(Level level, BlockPos drill) {
        for (BlockPos p : deepSpots(drill)) {
            BlockState s = level.getBlockState(p);
            if (s.is(Seismic.CASING.get()) || s.getDestroySpeed(level, p) < 0) continue;
            if (!s.canBeReplaced()) level.destroyBlock(p, true);
            level.setBlock(p, Seismic.CASING.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /**
     * 2.8.1: real Create shafts in the four open sides of the drill's level, so the shaft ports on the model (now at the
     * drill's height, poking out of the casing) take a shaft placed against them. Only into empty spots.
     */
    static void ports(Level level, BlockPos drill) {
        net.minecraft.world.level.block.Block shaft = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "shaft"));
        if (shaft == net.minecraft.world.level.block.Blocks.AIR) return;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos p = drill.relative(d);
            if (level.getBlockState(p).isAir())
                level.setBlock(p, shaft.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, d.getAxis()), Block.UPDATE_ALL);
        }
    }

    static void remove(Level level, BlockPos drill) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos p = drill.relative(d);
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock());
            if (id.getNamespace().equals("create") && id.getPath().equals("shaft")) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (BlockPos p : deepSpots(drill)) if (level.getBlockState(p).is(Seismic.CASING.get())) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}
