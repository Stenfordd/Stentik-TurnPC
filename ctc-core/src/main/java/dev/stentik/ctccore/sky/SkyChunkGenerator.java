package dev.stentik.ctccore.sky;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * 3.0 Sky dimension terrain: void below, a walkable cloud sea (Y 40-68) and floating islands (Y 85-130).
 * Pure function of X/Z (fixed noise), so chunks always match their neighbours. Structures come later from {@link SkySites}.
 */
public class SkyChunkGenerator extends ChunkGenerator {
    public static final MapCodec<SkyChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, SkyChunkGenerator::new));

    private static final SimplexNoise ISLAND = new SimplexNoise(new LegacyRandomSource(0x5C1A11L));
    private static final SimplexNoise HEIGHT = new SimplexNoise(new LegacyRandomSource(0x5C1A12L));
    private static final SimplexNoise CLOUD = new SimplexNoise(new LegacyRandomSource(0x5C1A13L));
    private static final SimplexNoise DETAIL = new SimplexNoise(new LegacyRandomSource(0x5C1A14L));
    private static final SimplexNoise ROCK = new SimplexNoise(new LegacyRandomSource(0x5C1A15L));

    public SkyChunkGenerator(BiomeSource biomes) {
        super(biomes);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    // ------------------------------------------------------------------ the shape

    /** One column: island top/bottom (top < bottom = no island) and cloud layer bottom/top. */
    record Column(int islandTop, int islandBottom, int cloudBottom, int cloudTop, float island) {
        boolean hasIsland() {
            return islandTop >= islandBottom;
        }

        boolean hasCloud() {
            return cloudTop >= cloudBottom;
        }
    }

    static Column column(int x, int z) {
        // islands: big blobs plus a little edge noise, none within 24 blocks of the arrival hub (it brings its own)
        double n = ISLAND.getValue(x / 110.0, z / 110.0) * 0.8 + DETAIL.getValue(x / 26.0, z / 26.0) * 0.2;
        double r2 = (double) x * x + (double) z * z;
        if (r2 < 24 * 24) n = -1;
        float m = (float) Math.max(0, (n - 0.42) / 0.58);
        int top, bottom;
        if (m > 0) {
            double h = HEIGHT.getValue(x / 160.0, z / 160.0);
            top = (int) Math.round(104 + h * 16 + m * 8);
            int thick = (int) Math.round(3 + 21 * Math.pow(m, 0.6) + DETAIL.getValue(x / 9.0, z / 9.0) * 2);
            bottom = top - Math.max(2, thick);
            return cloud(x, z, top, bottom, m);
        }
        return cloud(x, z, Integer.MIN_VALUE, Integer.MAX_VALUE, 0);
    }

    private static Column cloud(int x, int z, int top, int bottom, float m) {
        double c = CLOUD.getValue(x / 48.0, z / 48.0) * 0.7 + CLOUD.getValue(x / 17.0 + 300, z / 17.0 - 300) * 0.3;
        if (c < -0.25) return new Column(top, bottom, 1, 0, m);
        int mid = (int) Math.round(54 + HEIGHT.getValue(x / 130.0 + 500, z / 130.0) * 6);
        int half = (int) Math.round(Math.min(7, 1 + (c + 0.25) * 7));
        return new Column(top, bottom, mid - half, mid + half / 2, m);
    }

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    static BlockState block(int x, int y, int z, Column col) {
        if (col.hasIsland() && y <= col.islandTop && y >= col.islandBottom) {
            int depth = col.islandTop - y, fromBottom = y - col.islandBottom;
            if (depth == 0) {
                double s = DETAIL.getValue(x / 14.0 + 77, z / 14.0);
                if (s > 0.55) return Blocks.MOSS_BLOCK.defaultBlockState();
                if (s < -0.6) return Blocks.COARSE_DIRT.defaultBlockState();
                return Blocks.GRASS_BLOCK.defaultBlockState();
            }
            if (depth <= 3) return Blocks.DIRT.defaultBlockState();
            if (fromBottom <= 1) return ((x ^ z ^ y) & 3) == 0 ? Blocks.TUFF.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
            long h = hash(x, y, z);
            if ((h & 1023) < 14) return Blocks.COPPER_ORE.defaultBlockState();
            if ((h & 1023) < 24) return ZINC_ORE;
            if ((h & 1023) < 30) return Blocks.COAL_ORE.defaultBlockState();
            double r = ROCK.getValue(x / 11.0, y / 7.0, z / 11.0);
            if (r > 0.45) return Blocks.ANDESITE.defaultBlockState();
            if (r < -0.5) return Blocks.TUFF.defaultBlockState();
            return Blocks.STONE.defaultBlockState();
        }
        if (col.hasCloud() && y >= col.cloudBottom && y <= col.cloudTop) {
            if (y == col.cloudBottom) return Blocks.CALCITE.defaultBlockState();
            if (y == col.cloudTop && (hash(x, y, z) & 7) == 0) return Blocks.WHITE_STAINED_GLASS.defaultBlockState();
            return Blocks.WHITE_WOOL.defaultBlockState();
        }
        return AIR;
    }

    private static final BlockState ZINC_ORE = zinc();

    private static BlockState zinc() {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "zinc_ore"));
        return b == Blocks.AIR ? Blocks.IRON_ORE.defaultBlockState() : b.defaultBlockState();
    }

    static long hash(int x, int y, int z) {
        long h = x * 3129871L ^ z * 116129781L ^ y;
        h = h * h * 42317861L + h * 11L;
        return h >> 16;
    }

    static int topY(Column c) {
        int t = Integer.MIN_VALUE;
        if (c.hasCloud()) t = c.cloudTop;
        if (c.hasIsland()) t = Math.max(t, c.islandTop);
        return t;
    }

    // ------------------------------------------------------------------ ChunkGenerator

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx, z = z0 + dz;
                Column col = column(x, z);
                int lo = Math.min(col.hasCloud() ? col.cloudBottom : Integer.MAX_VALUE, col.hasIsland() ? col.islandBottom : Integer.MAX_VALUE);
                int hi = topY(col);
                if (hi == Integer.MIN_VALUE) continue;
                for (int y = lo; y <= hi; y++) {
                    BlockState s = block(x, y, z, col);
                    if (s.isAir()) continue;
                    chunk.setBlockState(p.set(x, y, z), s, false);
                    ocean.update(dx, y, dz, s);
                    surface.update(dx, y, dz, s);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures,
                             ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return 384;
    }

    @Override
    public int getSeaLevel() {
        return -64;
    }

    @Override
    public int getMinY() {
        return -64;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        int t = topY(column(x, z));
        return t == Integer.MIN_VALUE ? level.getMinBuildHeight() : t + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        Column col = column(x, z);
        BlockState[] states = new BlockState[level.getHeight()];
        for (int i = 0; i < states.length; i++) states[i] = block(x, level.getMinBuildHeight() + i, z, col);
        return new NoiseColumn(level.getMinBuildHeight(), states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        Column c = column(pos.getX(), pos.getZ());
        info.add("CtC Sky: island " + (c.hasIsland() ? c.islandBottom + ".." + c.islandTop : "-") + " cloud "
                + (c.hasCloud() ? c.cloudBottom + ".." + c.cloudTop : "-"));
    }
}
