package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 3.0 Sky: where the built pieces stand (fixed rings from 0/0 plus scattered islets and wrecks on a jittered grid),
 * and placing them once a player comes near (all their chunks loaded by then). What was placed is saved per world.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SkySites {
    public record Site(String key, String template, int x, int y, int z) {}

    private static final List<Site> FIXED = new ArrayList<>();

    static {
        FIXED.add(new Site("hub", "sky/sky_arrival_hub", 0, 112, 0));
        String[] t1 = {"sky_t1/sky_t1_brass_foundry_active", "sky_t1/sky_t1_windmill_bastion_active", "sky_t1/sky_t1_clockwork_dock_active"};
        for (int i = 0; i < 3; i++) ring("t1_" + i, t1[i], 420, i * 120, 130);
        // 3.3: the upper Sky, in the places of the old sealed Tier 2 and 3 ruins
        FIXED.add(new Site("harbour", "sky_t2/sky_high_harbour", 0, SkyHarbour.Y, 0));
        String[] t2 = {"sky_t2/sky_t2_astral_observatory", "sky_t2/sky_t2_tidal_bastion", "sky_t2/sky_t2_eclipse_orrery"};
        for (int i = 0; i < 3; i++) ring("t2a_" + i, t2[i], 900, 60 + i * 120, 150);
        ring("t3a_0", "sky_t3/sky_t3_storm_spire", 1400, 90, 172);
        ring("t3a_1", "sky_t3/sky_t3_chrono_cathedral", 1400, 270, 172);
        for (int i = 0; i < 2; i++) ring("t4_" + i, "sky/sky_t4_ruin_locked", 1900, 30 + i * 180, 175);
        // T5: four 36x36 pieces around a point 2500 north
        for (int px = 0; px < 2; px++)
            for (int pz = 0; pz < 2; pz++)
                FIXED.add(new Site("t5_" + px + pz, "sky/sky_t5_ruin_locked_x" + px + "_z" + pz, -36 + px * 36 + 18, 195, -2500 - 36 + pz * 36 + 18));
        // cannon targets around ring 1
        for (int i = 0; i < 6; i++) ring("target_" + i, i % 2 == 0 ? "sky/sky_target_watch_balloon" : "sky/sky_target_flak_buoy", 560, 30 + i * 60, 140);
    }

    /** angle 0 = north (-Z), clockwise. */
    private static void ring(String key, String template, int r, double deg, int y) {
        double a = Math.toRadians(deg);
        FIXED.add(new Site(key, template, (int) Math.round(Math.sin(a) * r), y, (int) Math.round(-Math.cos(a) * r)));
    }

    private static final int ISLET = 220, WRECK = 450;

    static List<Site> fixed() {
        return FIXED;
    }

    /** Every site whose centre is within range of x/z. */
    public static List<Site> near(int x, int z, int range) {
        List<Site> out = new ArrayList<>();
        for (Site s : FIXED) if (Math.abs(s.x - x) <= range && Math.abs(s.z - z) <= range) out.add(s);
        grid(out, x, z, range, ISLET, 'i');
        grid(out, x, z, range, WRECK, 'w');
        return out;
    }

    private static void grid(List<Site> out, int x, int z, int range, int cell, char kind) {
        for (int gx = Math.floorDiv(x - range, cell); gx <= Math.floorDiv(x + range, cell); gx++) {
            for (int gz = Math.floorDiv(z - range, cell); gz <= Math.floorDiv(z + range, cell); gz++) {
                long h = SkyChunkGenerator.hash(gx * 31 + kind, kind, gz * 17 - kind);
                int sx = gx * cell + (int) Math.floorMod(h, cell * 6 / 10) + cell / 5;
                int sz = gz * cell + (int) Math.floorMod(h >> 12, cell * 6 / 10) + cell / 5;
                if (Math.abs(sx - x) > range || Math.abs(sz - z) > range) continue;
                if ((long) sx * sx + (long) sz * sz < 220L * 220L) continue;   // keep the arrival area clear
                boolean clash = false;
                for (Site f : FIXED) if (Math.abs(f.x - sx) < 90 && Math.abs(f.z - sz) < 90) clash = true;
                if (clash || SkyParkour.near(sx, sz, 45)) continue;   // 3.2: nor on the parkour routes
                if (kind == 'i') {
                    out.add(new Site("i" + gx + "_" + gz, "sky/sky_salvage_islet_" + (1 + Math.floorMod(h >> 24, 3)), sx, 100 + (int) Math.floorMod(h >> 30, 24), sz));
                } else {
                    if (Math.floorMod(h >> 20, 3) == 0) continue;   // not every cell has a wreck
                    out.add(new Site("w" + gx + "_" + gz, (h & 1) == 0 ? "sky/sky_wreck_sloop" : "sky/sky_wreck_frigate", sx, 110 + (int) Math.floorMod(h >> 30, 40), sz));
                }
            }
        }
    }

    // ------------------------------------------------------------------ placing

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !SkyWorld.isIn(p) || p.tickCount % 40 != 7) return;
        ServerLevel level = p.serverLevel();
        Placed placed = placed(level);
        SkyParkour.place(level, placed, p.getBlockX(), p.getBlockZ(), 112);
        for (Site s : near(p.getBlockX(), p.getBlockZ(), 112)) {
            if (s.key.matches("t[45]_.*") && p.distanceToSqr(s.x, s.y + 10, s.z) < 45 * 45)
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("ctccore.sky.sealed")
                        .withStyle(net.minecraft.ChatFormatting.GOLD), true);
            if (placed.keys.contains(s.key)) continue;
            Optional<StructureTemplate> t = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(CtcCore.MODID, s.template));
            if (t.isEmpty()) {   // missing piece: never try again
                placed.keys.add(s.key);
                placed.setDirty();
                continue;
            }
            var size = t.get().getSize();
            BlockPos at = new BlockPos(s.x - size.getX() / 2, s.y, s.z - size.getZ() / 2);
            if (!loaded(level, at, size.getX(), size.getZ())) continue;   // try again when the area is in
            clear(level, s, at, size);
            t.get().placeInWorld(level, at, at, new StructurePlaceSettings(), level.random, 2);
            placed.keys.add(s.key);
            placed.setDirty();
        }
    }

    /** Place one fixed site right now, loading its chunks (the arrival hub before the first player lands on it). */
    public static void ensure(ServerLevel level, String key) {
        Placed placed = placed(level);
        if (placed.keys.contains(key)) return;
        for (Site s : FIXED) {
            if (!s.key.equals(key)) continue;
            Optional<StructureTemplate> t = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(CtcCore.MODID, s.template));
            if (t.isEmpty()) return;
            var size = t.get().getSize();
            BlockPos at = new BlockPos(s.x - size.getX() / 2, s.y, s.z - size.getZ() / 2);
            for (int x = at.getX() >> 4; x <= (at.getX() + size.getX()) >> 4; x++)
                for (int z = at.getZ() >> 4; z <= (at.getZ() + size.getZ()) >> 4; z++)
                    level.getChunk(x, z);
            clear(level, s, at, size);
            t.get().placeInWorld(level, at, at, new StructurePlaceSettings(), level.random, 2);
            placed.keys.add(key);
            placed.setDirty();
        }
    }

    /** 3.3: the big arenas take the place of whatever stood there before (an old sealed ruin, a cloud, a tree). */
    private static void clear(ServerLevel level, Site s, BlockPos at, net.minecraft.core.Vec3i size) {
        if (!s.key.startsWith("t2a") && !s.key.startsWith("t3a") && !s.key.equals("harbour")) return;
        for (BlockPos p : BlockPos.betweenClosed(at, at.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1)))
            if (!level.getBlockState(p).isAir()) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
    }

    private static boolean loaded(ServerLevel level, BlockPos at, int sx, int sz) {
        for (int x = at.getX() >> 4; x <= (at.getX() + sx) >> 4; x++)
            for (int z = at.getZ() >> 4; z <= (at.getZ() + sz) >> 4; z++)
                if (!level.hasChunk(x, z)) return false;
        return true;
    }

    // ------------------------------------------------------------------ saved data

    static final class Placed extends SavedData {
        final Set<String> keys = new HashSet<>();

        static Placed load(CompoundTag tag, HolderLookup.Provider lookup) {
            Placed p = new Placed();
            ListTag l = tag.getList("placed", Tag.TAG_STRING);
            for (int i = 0; i < l.size(); i++) p.keys.add(l.getString(i));
            return p;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            ListTag l = new ListTag();
            for (String k : keys) l.add(StringTag.valueOf(k));
            tag.put("placed", l);
            return tag;
        }
    }

    static Placed placed(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Placed::new, Placed::load, null), "ctccore_sky_sites");
    }
}
