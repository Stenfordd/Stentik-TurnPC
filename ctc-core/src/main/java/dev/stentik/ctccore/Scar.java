package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.Tags;

/**
 * 2.8 The scarred belt: 48 blocks in front of the Wall on the Wilds side (Gemini's palette). The first 24 are torn by
 * rift energy (tuff, basalt, deepslate, amethyst, glowing glass veins), the next 24 burnt (blackstone, basalt, sculk,
 * soul soil) and the last 8 fade into the normal land. Trees die (logs to basalt, no leaves), plants go. Small
 * decorations (crystal clusters, glass veins, fissures, dead trees, ash vents) are scattered over it.
 */
final class Scar {
    private static final int SCARRED = 24, FADE = 40;

    /** Chunks whose biomes changed and still have to be sent to the players. */
    private static final java.util.Set<net.minecraft.world.level.chunk.LevelChunk> CHANGED = new java.util.HashSet<>();

    /** Phase 3B: the belt is its own biome (dark fog and sky, grey-brown grass and water, falling ash). */
    private static void biome(ServerLevel level, int x, int z) {
        if ((x & 3) != 0 || (z & 3) != 0) return;   // one call per 4 x 4 biome cell is enough
        var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolder(
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, CtcCore.id("scarred_wilds"))).orElse(null);
        if (holder == null) return;
        net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(x >> 4, z >> 4);
        for (net.minecraft.world.level.chunk.LevelChunkSection section : chunk.getSections())
            if (section.getBiomes() instanceof net.minecraft.world.level.chunk.PalettedContainer<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> biomes)
                for (int qy = 0; qy < 4; qy++) biomes.getAndSetUnchecked((x >> 2) & 3, qy, (z >> 2) & 3, holder);
        chunk.setUnsaved(true);
        CHANGED.add(chunk);
    }

    /** Sends the changed biomes to the players (now and then while building, and at the end). */
    static void flush(ServerLevel level) {
        if (CHANGED.isEmpty()) return;
        level.getChunkSource().chunkMap.resendBiomesForChunks(new java.util.ArrayList<net.minecraft.world.level.chunk.ChunkAccess>(CHANGED));
        CHANGED.clear();
    }

    /** Turns the surface of one column; dist = blocks from the wall's face (0-47). */
    static void surface(ServerLevel level, int x, int z, int dist) {
        boolean a = dist < SCARRED;
        biome(level, x, z);
        if (dist >= FADE && hash(x, 0, z) % 8 < dist - FADE) return;   // fades out over the last 8 blocks
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        int min = level.getMinBuildHeight() + 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        // trees and plants
        for (; y > min; y--) {
            BlockState s = level.getBlockState(pos.set(x, y, z));
            if (!s.getFluidState().isEmpty()) return;   // water and lava stay
            if (s.is(BlockTags.LEAVES)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
            else if (s.is(BlockTags.LOGS)) level.setBlock(pos, a && hash(x, y, z) % 10 < 3 ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                    : Blocks.BASALT.defaultBlockState(), flags);
            else if (s.canBeReplaced() || s.getBlock() instanceof BushBlock || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
            else break;
        }
        // the ground: the top three blocks
        for (int k = 0; k < 3 && y > min; k++, y--) {
            BlockState s = level.getBlockState(pos.set(x, y, z));
            BlockState to = pick(s, a, k == 0, hash(x, y, z) % 100);
            if (to == null) continue;
            level.setBlock(pos, to, flags);
            if (to.is(Blocks.CYAN_STAINED_GLASS)) level.setBlock(pos.set(x, y - 1, z), Blocks.SEA_LANTERN.defaultBlockState(), flags);
        }
    }

    /** What a ground block turns into (null = stays). */
    private static BlockState pick(BlockState s, boolean a, boolean top, int r) {
        boolean grass = s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.MOSS_BLOCK);
        boolean dirt = !grass && s.is(BlockTags.DIRT);
        boolean sand = s.is(BlockTags.SAND) || s.is(Tags.Blocks.SANDSTONE_BLOCKS);
        boolean stone = s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Tags.Blocks.STONES) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK);
        if (a) {
            if (grass && top) return r < 45 ? b(Blocks.TUFF) : r < 75 ? b(Blocks.BASALT) : r < 90 ? b(Blocks.COBBLED_DEEPSLATE)
                    : r < 97 ? b(Blocks.AMETHYST_BLOCK) : b(Blocks.CYAN_STAINED_GLASS);
            if (grass || dirt) return r < 55 ? b(Blocks.TUFF) : r < 90 ? b(Blocks.DEEPSLATE) : b(Blocks.GRAVEL);
            if (stone) return r < 50 ? b(Blocks.DEEPSLATE) : r < 85 ? b(Blocks.BASALT) : b(Blocks.BLACKSTONE);
            if (sand) return r < 60 ? b(Blocks.GRAVEL) : b(Blocks.TUFF);
        } else {
            if (grass || dirt) return r < 45 ? b(Blocks.BLACKSTONE) : r < 70 ? b(Blocks.BASALT) : r < 85 ? b(top ? Blocks.SCULK : Blocks.BLACKSTONE)
                    : r < 95 ? b(Blocks.GRAVEL) : b(Blocks.COARSE_DIRT);
            if (stone) return r < 60 ? b(Blocks.BLACKSTONE) : b(Blocks.DEEPSLATE);
            if (sand) return r < 70 ? b(Blocks.SOUL_SOIL) : b(Blocks.GRAVEL);
        }
        return null;
    }

    private static BlockState b(Block b) {
        return b.defaultBlockState();
    }

    private static int hash(int x, int y, int z) {
        int h = x * 73428767 ^ y * 912931 ^ z * 391958771;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h & 0x7fffffff;
    }

    private static final String[] SCARRED_DECO = { "scar_crystal_cluster", "scar_glass_vein", "scar_fissure" };
    private static final String[] BURNT_DECO = { "scorch_dead_tree_a", "scorch_dead_tree_b", "scorch_ash_vent" };

    /** Now and then a small decoration somewhere in front of this slice of the wall. */
    static void decorate(ServerLevel level, int lx, int lz, int nx, int nz, int half, long seed) {
        RandomSource r = RandomSource.create(seed * 31 + 17);
        if (r.nextInt(18) != 0) return;
        int dist = 4 + r.nextInt(40);
        boolean a = dist < SCARRED;
        String id = (a ? SCARRED_DECO : BURNT_DECO)[r.nextInt(3)];
        int x = lx - nx * (half + 1 + dist), z = lz - nz * (half + 1 + dist);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (!level.getFluidState(new BlockPos(x, y, z)).isEmpty() || !level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) return;
        StructureTemplate t = level.getStructureManager().get(CtcCore.id(id)).orElse(null);
        if (t == null) return;
        Rotation rot = Rotation.values()[r.nextInt(4)];
        BlockPos at = new BlockPos(x - t.getSize().getX() / 2, y - (id.startsWith("scar_fissure") ? 2 : 1), z - t.getSize().getZ() / 2);
        t.placeInWorld(level, at, at, new StructurePlaceSettings().setRotation(rot), r, Block.UPDATE_CLIENTS);
    }

    private Scar() {
    }
}
