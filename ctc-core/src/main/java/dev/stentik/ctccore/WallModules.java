package dev.stentik.ctccore;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 2.8 The Wall's building blocks from Gemini (data/ctccore/structure/*.nbt): every module is laid out along X with the
 * Wilds side at z = 0 and the base side at the largest z. Read once from the mod's own files, then sampled block by
 * block while the wall is built (so the build can go slowly, column by column).
 */
final class WallModules {
    /** One module: its size and the block at every spot (null = air in the file). */
    static final class Module {
        final int sx, sy, sz;
        final BlockState[] blocks;

        Module(int sx, int sy, int sz) {
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            blocks = new BlockState[sx * sy * sz];
        }

        /** The block at a spot (rotated), null for air or outside the module. */
        BlockState get(int x, int y, int z, Rotation rot) {
            if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return null;
            BlockState s = blocks[(y * sz + z) * sx + x];
            return s == null || rot == Rotation.NONE ? s : s.rotate(rot);
        }

        boolean is(int x, int y, int z, Block b) {
            if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return false;
            BlockState s = blocks[(y * sz + z) * sx + x];
            return s != null && s.is(b);
        }
    }

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final Map<String, Module> CACHE = new HashMap<>();

    static synchronized Module get(MinecraftServer server, String name) {
        return CACHE.computeIfAbsent(name, n -> load(server, n));
    }

    private static Module load(MinecraftServer server, String name) {
        HolderGetter<Block> blocks = server.registryAccess().lookupOrThrow(Registries.BLOCK);
        String path = "/data/ctccore/structure/" + name + ".nbt";
        try (InputStream in = WallModules.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing " + path);
            CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            ListTag size = tag.getList("size", Tag.TAG_INT);
            Module m = new Module(size.getInt(0), size.getInt(1), size.getInt(2));
            ListTag pal = tag.getList("palette", Tag.TAG_COMPOUND);
            BlockState[] states = new BlockState[pal.size()];
            for (int i = 0; i < pal.size(); i++) {
                BlockState s = NbtUtils.readBlockState(blocks, pal.getCompound(i));
                // a block from a missing mod comes back as air: use deepslate bricks instead
                if (s.isAir() && !pal.getCompound(i).getString("Name").endsWith(":air")) s = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                states[i] = s.isAir() || s.is(Blocks.STRUCTURE_VOID) ? null : s;
            }
            for (Tag t : tag.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag b = (CompoundTag) t;
                ListTag pos = b.getList("pos", Tag.TAG_INT);
                int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2);
                if (x < 0 || y < 0 || z < 0 || x >= m.sx || y >= m.sy || z >= m.sz) continue;
                m.blocks[(y * m.sz + z) * m.sx + x] = states[b.getInt("state")];
            }
            return m;
        } catch (Exception e) {
            LOG.error("The Wall: could not read module {}", name, e);
            return new Module(1, 1, 1);
        }
    }

    private WallModules() {
    }
}
