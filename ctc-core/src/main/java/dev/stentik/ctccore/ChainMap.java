package dev.stentik.ctccore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Bits 'n' Bobs cogwheel chains for the BlueMap web map. BlueMap can't render the chains (they are drawn by the mod
 * in game), so the server remembers each chain's path (BnB's own geometry, read by reflection) and BlueMapChains
 * shows it as a line marker. Chains are picked up when their chunk loads and around players every minute.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class ChainMap {
    private ChainMap() {
    }

    // --- BnB through reflection (no compile dependency) ---
    private static boolean ready, broken;
    private static Object TYPE;
    private static Method getBehaviour, isController, getChain, getNodes, getPosition;

    private static boolean init() {
        if (ready || broken) return ready;
        try {
            if (!ModList.get().isLoaded("bits_n_bobs") && !ModList.get().isLoaded("bnb")) throw new IllegalStateException("no BnB");
            Class<?> beh = Class.forName("com.kipti.bnb.content.kinetics.cogwheel_chain.behaviour.CogwheelChainBehaviour");
            Field t = beh.getField("TYPE");
            TYPE = t.get(null);
            Class<?> smart = Class.forName("com.simibubi.create.foundation.blockEntity.SmartBlockEntity");
            Class<?> btype = Class.forName("com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType");
            getBehaviour = smart.getMethod("getBehaviour", btype);
            isController = beh.getMethod("isController");
            getChain = beh.getMethod("getControlledChain");
            Class<?> chain = Class.forName("com.kipti.bnb.content.kinetics.cogwheel_chain.graph.CogwheelChain");
            getNodes = chain.getMethod("getChainPathNodes");
            getPosition = Class.forName("com.kipti.bnb.content.kinetics.cogwheel_chain.graph.RenderedChainPathNode").getMethod("getPosition");
            ready = true;
        } catch (Throwable e) {
            broken = true;
        }
        return ready;
    }

    /** The chain path in world coordinates when this block entity controls a chain, else null. */
    static List<Vec3> path(BlockEntity be) {
        try {
            Object b = getBehaviour.invoke(be, TYPE);
            if (b == null || !(Boolean) isController.invoke(b)) return null;
            Object chain = getChain.invoke(b);
            if (chain == null) return null;
            List<Vec3> out = new ArrayList<>();
            Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
            for (Object n : (List<?>) getNodes.invoke(chain)) out.add(origin.add((Vec3) getPosition.invoke(n)));
            if (out.size() > 1) out.add(out.get(0));   // chains are loops
            return out.size() > 1 ? out : null;
        } catch (Throwable e) {
            return null;
        }
    }

    // --- remembered chains, per dimension ---
    public static final class Data extends SavedData {
        public final Map<Long, List<Vec3>> chains = new HashMap<>();

        static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Data::new, Data::load, null), "ctc_bluemap_chains");
        }

        static Data load(CompoundTag tag, HolderLookup.Provider reg) {
            Data d = new Data();
            for (Tag t : tag.getList("chains", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                List<Vec3> pts = new ArrayList<>();
                ListTag l = c.getList("p", Tag.TAG_DOUBLE);
                for (int i = 0; i + 2 < l.size(); i += 3) pts.add(new Vec3(l.getDouble(i), l.getDouble(i + 1), l.getDouble(i + 2)));
                d.chains.put(c.getLong("pos"), pts);
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
            ListTag list = new ListTag();
            chains.forEach((pos, pts) -> {
                CompoundTag c = new CompoundTag();
                c.putLong("pos", pos);
                ListTag l = new ListTag();
                for (Vec3 v : pts) {
                    l.add(net.minecraft.nbt.DoubleTag.valueOf(v.x));
                    l.add(net.minecraft.nbt.DoubleTag.valueOf(v.y));
                    l.add(net.minecraft.nbt.DoubleTag.valueOf(v.z));
                }
                c.put("p", l);
                list.add(c);
            });
            tag.put("chains", list);
            return tag;
        }
    }

    /** Re-reads the chains of one chunk; true when something changed. */
    static boolean scan(ServerLevel level, LevelChunk chunk) {
        Data d = Data.get(level);
        ChunkPos cp = chunk.getPos();
        boolean changed = d.chains.keySet().removeIf(k -> {
            BlockPos p = BlockPos.of(k);
            return (p.getX() >> 4) == cp.x && (p.getZ() >> 4) == cp.z && path(chunk.getBlockEntity(p)) == null;
        });
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            List<Vec3> pts = path(be);
            if (pts == null) continue;
            List<Vec3> old = d.chains.put(be.getBlockPos().asLong(), pts);
            if (!pts.equals(old)) changed = true;
        }
        if (changed) d.setDirty();
        return changed;
    }

    private static final List<Runnable> later = new ArrayList<>();

    @SubscribeEvent
    public static void chunk(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk) || !init()) return;
        synchronized (later) {   // behaviours are set up a moment after the chunk loads
            later.add(() -> { if (scan(level, chunk)) BlueMapHook.changed(level); });
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        List<Runnable> now;
        synchronized (later) {
            if (later.isEmpty() && event.getServer().getTickCount() % 1200 != 0) return;
            now = new ArrayList<>(later);
            later.clear();
        }
        if (!init()) return;
        now.forEach(Runnable::run);
        if (event.getServer().getTickCount() % 1200 != 0) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            ServerLevel level = p.serverLevel();
            ChunkPos c = p.chunkPosition();
            boolean changed = false;
            for (int x = -6; x <= 6; x++)
                for (int z = -6; z <= 6; z++)
                    if (level.getChunkSource().getChunkNow(c.x + x, c.z + z) instanceof LevelChunk ch) changed |= scan(level, ch);
            if (changed) BlueMapHook.changed(level);
        }
    }

    /** Keeps BlueMap classes away from clients and servers without BlueMap. */
    static final class BlueMapHook {
        static void changed(ServerLevel level) {
            if (ModList.get().isLoaded("bluemap")) BlueMapChains.update(level);
        }
    }
}
