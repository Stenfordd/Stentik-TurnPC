package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 2.8 Phase 3B (Gemini): land that generates out in the Wilds (outside the Wall, well away from it) gets an occasional
 * "corrupted" pocket: deepslate and blackstone veins in the ground, faded grass, now and then a burnt tree stump.
 * Only in newly generated chunks, so it costs nothing on a running server; the world seed stays the same.
 */
public class WildsScar extends Feature<NoneFeatureConfiguration> {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, CtcCore.MODID);
    public static final java.util.function.Supplier<WildsScar> WILDS_SCAR = FEATURES.register("wilds_scar", WildsScar::new);

    public WildsScar() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource r = ctx.random();
        if (level.getLevel().dimension() != net.minecraft.world.level.Level.OVERWORLD) return false;
        double x = origin.getX() + 8, z = origin.getZ() + 8;
        if (Wall.inside(x, z) || Wall.distance(x, z) < 70 || r.nextInt(5) != 0) return false;
        int cx = origin.getX() + 3 + r.nextInt(10), cz = origin.getZ() + 3 + r.nextInt(10);
        int radius = 2 + r.nextInt(3);
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius + r.nextInt(3)) continue;
                int px = cx + dx, pz = cz + dz;
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, px, pz) - 1;
                BlockPos p = new BlockPos(px, y, pz);
                BlockState s = level.getBlockState(p);
                if (!s.getFluidState().isEmpty()) continue;
                BlockState to = null;
                if (s.is(Blocks.GRASS_BLOCK)) to = r.nextInt(3) == 0 ? Blocks.BLACKSTONE.defaultBlockState()
                        : r.nextBoolean() ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.PODZOL.defaultBlockState();
                else if (s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD))
                    to = r.nextBoolean() ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
                if (to == null) continue;
                level.setBlock(p, to, Block.UPDATE_CLIENTS);
                if (r.nextInt(3) == 0) level.setBlock(p.below(), Blocks.DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                BlockState above = level.getBlockState(p.above());
                if (above.canBeReplaced() && !above.isAir() && above.getFluidState().isEmpty()) level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        // now and then a burnt stump
        if (r.nextInt(3) == 0) {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx, cz);
            BlockPos p = new BlockPos(cx, y, cz);
            if (level.getBlockState(p.below()).isSolid() && level.getFluidState(p).isEmpty()) {
                int h = 2 + r.nextInt(3);
                for (int i = 0; i < h; i++) level.setBlock(p.above(i), (i == h - 1 && r.nextBoolean() ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }
}
