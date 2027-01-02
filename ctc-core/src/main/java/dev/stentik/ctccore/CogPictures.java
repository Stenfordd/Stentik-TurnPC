package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Pictures only (branch metro-shots): the Grand Cog. */
public final class CogPictures {
    public static final BlockPos AT = new BlockPos(8200, -60, 0);

    public static void skin(ServerPlayer p, int i) {
        ((CogBE) p.serverLevel().getBlockEntity(AT.offset(0, 0, 7))).skin(i);
    }

    public static void go(ServerPlayer p, float power, float charge, float gauge, boolean build) {
        ServerLevel l = p.serverLevel();
        BlockPos core = AT.offset(0, 0, 7);
        if (build) {
            for (BlockPos q : BlockPos.betweenClosed(AT.offset(-30, -1, -30), AT.offset(30, -1, 20))) l.setBlock(q, (Math.floorMod(q.getX(), 6) == 0 || Math.floorMod(q.getZ(), 6) == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.POLISHED_ANDESITE).defaultBlockState(), 2);
            l.setBlock(core, GrandCog.CORE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
            CogBE be = (CogBE) l.getBlockEntity(core);
            for (var s : GrandCog.SHAPE.spots()) l.setBlock(be.at(s.x(), s.y(), s.z()), s.block().defaultBlockState(), 3);
            var shaft = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:shaft")).defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
            for (int x = 8; x < 14; x++) l.setBlock(be.at(-x, 2, 0), shaft, 3);
            for (int x = 8; x < 14; x += 5) for (int y = 0; y < 2; y++) l.setBlock(be.at(-x, y, 0), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
            var v = EntityType.VILLAGER.create(l);
            v.setNoAi(true); v.setPersistenceRequired(); v.moveTo(AT.getX() + .5, AT.getY() + 1, AT.getZ() + 1.0, 0, 0); v.yBodyRot = v.yHeadRot = 0; l.addFreshEntity(v);
        }
        CogBE be = (CogBE) l.getBlockEntity(core);
        be.recheck = true;
        be.look(power, charge, gauge);
    }
}
