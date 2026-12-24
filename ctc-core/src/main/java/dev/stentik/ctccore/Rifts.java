package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 2.8 Seismic anomalies (rifts): a long tectonic crack in a stony basin with basalt / blackstone ridges and crystals,
 * a crack lined with layered coloured glass, a 3x3 platform with the Anomaly Core for the Seismic Drill and a beam.
 * They are found with the Seismic Scanner: the nearest one in the dimension, or a new one 350-800 blocks away
 * (in the Overworld only outside the Wall, in the End only out on the outer islands). The rift is built in the world
 * when a player comes near, fitted to the ground there. Each one lasts 3 drill runs (3.1), then its deposit is open: the
 * drill stays there as a Deep Drill and digs that ore on diesel or gasoline.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Rifts extends SavedData {
    public static final class Rift {
        public int x, y = Integer.MIN_VALUE, z, runs;
        public boolean built, northSouth;
        /** 3.1: the ore under it (colour of the beam, what the Deep Drill digs). */
        public Deposit ore = Deposit.IRON;
        /** 3.3: what the place looks like and does. */
        public RiftKind kind = RiftKind.RIFT;
        /** 3.1: a fuelled Deep Drill stands here, keep its chunk loaded while someone is online. */
        public boolean pumping;

        public BlockPos core() {
            return new BlockPos(x, y, z);
        }
    }

    public final List<Rift> list = new ArrayList<>();
    /** The first successful run in this dimension unlocks something (Resonant Core, navigation data ...). */
    public boolean firstDone;

    private static final Factory<Rifts> FACTORY = new Factory<>(Rifts::new, Rifts::load, null);

    public static Rifts get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "ctccore_rifts");
    }

    private static Rifts load(CompoundTag tag, HolderLookup.Provider lookup) {
        Rifts r = new Rifts();
        for (Tag t : tag.getList("rifts", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Rift rift = new Rift();
            rift.x = c.getInt("x");
            rift.y = c.getInt("y");
            rift.z = c.getInt("z");
            rift.runs = c.getInt("runs");
            rift.built = c.getBoolean("built");
            rift.northSouth = c.getBoolean("ns");
            rift.ore = Deposit.byName(c.getString("ore"));   // null in worlds from before 3.1: picked in tick()
            rift.pumping = c.getBoolean("pumping");
            rift.kind = RiftKind.byName(c.getString("kind"));
            r.list.add(rift);
        }
        r.firstDone = tag.getBoolean("firstDone");
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag l = new ListTag();
        for (Rift rift : list) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", rift.x);
            c.putInt("y", rift.y);
            c.putInt("z", rift.z);
            c.putInt("runs", rift.runs);
            c.putBoolean("built", rift.built);
            c.putBoolean("ns", rift.northSouth);
            if (rift.ore != null) c.putString("ore", rift.ore.name());
            c.putBoolean("pumping", rift.pumping);
            c.putString("kind", rift.kind.name());
            l.add(c);
        }
        tag.put("rifts", l);
        tag.putBoolean("firstDone", firstDone);
        return tag;
    }

    // ---------- where ----------

    /** "wilds", "moon", "mars", "venus", "mercury", "end", or null where there are no rifts. */
    public static String place(Level level) {
        if (level.dimension() == Level.OVERWORLD) return "wilds";
        if (level.dimension() == Level.END) return "end";
        String d = level.dimension().location().getPath();
        if (d.contains("orbit")) return null;   // 3.4: mars_orbit and the others are empty space, not the planet
        for (String p : new String[] { "moon", "mars", "venus", "mercury" }) if (d.contains(p)) return p;
        return null;
    }

    /** 1 Wilds, 2 Moon, 3 Mars, 4 Venus / Mercury, 5 End; 0 = no rifts here. */
    public static int tier(Level level) {
        String p = place(level);
        if (p == null) return 0;
        return switch (p) {
            case "wilds" -> 1;
            case "moon" -> 2;
            case "mars" -> 3;
            case "end" -> 5;
            default -> 4;
        };
    }

    /** The rift whose core is at this position. */
    public static Rift at(ServerLevel level, BlockPos core) {
        Rifts data = get(level);
        for (Rift r : data.list) {
            if (!r.built || r.x != core.getX() || r.y != core.getY() || r.z != core.getZ()) continue;
            if (r.ore == null) data.fillOres(level);
            return r;
        }
        return null;
    }

    private static boolean allowed(String place, double x, double z) {
        if (place.equals("wilds")) return !Wall.inside(x, z) && Wall.distance(x, z) > 64;
        if (place.equals("end")) return Math.hypot(x, z) > 1100;   // the outer islands, not the dragon's island
        return true;
    }

    /** The number of runs an anomaly lasts. */
    public static final int RUNS = 3;

    /**
     * The nearest rift with runs left, or a new one when there is none within 2500 blocks. With a filter only rifts over
     * that ore count, and a new one is further away (1000-2000 blocks instead of 350-800).
     */
    public static Rift nearest(ServerLevel level, BlockPos from, Deposit filter) {
        String place = place(level);
        if (place == null) return null;
        Rifts data = get(level);
        data.fillOres(level);
        if (filter != null && !Deposit.of(place).contains(filter)) filter = null;
        Rift best = null;
        double bd = Double.MAX_VALUE;
        for (Rift r : data.list) {
            if (r.runs <= 0 || filter != null && r.ore != filter) continue;
            double d = Math.hypot(r.x - from.getX(), r.z - from.getZ());
            if (d < bd) {
                bd = d;
                best = r;
            }
        }
        if (best != null && bd <= 2500) return best;
        RandomSource rnd = level.getRandom();
        for (int i = 0; i < 60; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = filter == null ? 350 + rnd.nextDouble() * 450 : 1000 + rnd.nextDouble() * 1000;
            int x = (int) (from.getX() + Math.cos(a) * d), z = (int) (from.getZ() + Math.sin(a) * d);
            if (!allowed(place, x, z)) continue;
            if (PlanetSites.close(level, x, z, 90)) continue;   // never into a sealed site
            Rift r = new Rift();
            r.x = x;
            r.z = z;
            r.runs = RUNS;
            r.ore = filter != null ? filter : Deposit.random(place, rnd);
            r.northSouth = rnd.nextBoolean();
            r.kind = RiftKind.values()[rnd.nextInt(RiftKind.values().length)];
            data.list.add(r);
            data.setDirty();
            return r;
        }
        return best;
    }

    /** Worlds from before 3.1: rifts without an ore get one. */
    private void fillOres(ServerLevel level) {
        for (Rift r : list) {
            if (r.ore != null) continue;
            r.ore = Deposit.random(place(level), RandomSource.create(BlockPos.asLong(r.x, 0, r.z)));
            setDirty();
        }
    }

    // ---------- building ----------

    /** Keeps the chunk of a fuelled Deep Drill loaded (5 s at a time, renewed every 2 s). */
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> DEEP_DRILL =
            net.minecraft.server.level.TicketType.create("ctccore_deep_drill", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 100);

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 != 0) return;
        boolean online = event.getServer().getPlayerCount() > 0;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (place(level) == null) continue;
            Rifts data = get(level);
            if (data.list.isEmpty()) continue;
            data.fillOres(level);
            for (Rift r : data.list) {
                if (!r.built || r.y == Integer.MIN_VALUE) continue;
                if (r.pumping && online) {
                    var c = new net.minecraft.world.level.ChunkPos(r.core());
                    level.getChunkSource().addRegionTicket(DEEP_DRILL, c, 2, c);
                    level.resetEmptyTime();   // a dimension without players stops its machines after 15 s otherwise
                }
                // the core tells the clients which colour its beam has
                if (level.getChunkSource().hasChunk(r.x >> 4, r.z >> 4) && level.getBlockEntity(r.core()) instanceof AnomalyCore.BE be) be.setOre(r.ore);
            }
            if (level.players().isEmpty()) continue;
            for (Rift r : new ArrayList<>(data.list)) {
                if (r.built) continue;
                boolean near = false;
                for (ServerPlayer p : level.players()) if (Math.hypot(p.getX() - r.x, p.getZ() - r.z) < 96) near = true;
                if (!near || !loaded(level, r.x, r.z, 24)) continue;
                build(level, data, r);
            }
        }
    }

    private static boolean loaded(ServerLevel level, int x, int z, int radius) {
        for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++)
            for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++)
                if (!level.getChunkSource().hasChunk(cx, cz)) return false;
        return true;
    }

    /**
     * Phase 3 fix: a 3 wide bridge over the crack to the platform with one-block steps down to the basin floor on both
     * sides, so the drill's mobs (and players) can walk up to the drill. Also laid on old rifts when a run starts.
     */
    public static void walkway(ServerLevel level, Rift r) {
        walkway(level, r, true);
    }

    /** With clear = false (when a run starts) it only fills holes and never removes anything (shafts, machines...). */
    public static void walkway(ServerLevel level, Rift r, boolean clear) {
        if (r.y == Integer.MIN_VALUE) return;
        String[] pal = palette(place(level));
        BlockState platform = st(pal[7]), floor = st(pal[0]);
        int y = r.y, flags = Block.UPDATE_CLIENTS;
        for (int u = -1; u <= 1; u++)
            for (int v = -9; v <= 9; v++) {
                int av = Math.abs(v);
                if (av <= 1 && Math.abs(u) <= 1) continue;   // the platform itself
                BlockPos c = r.northSouth ? new BlockPos(r.x + v, 0, r.z + u) : new BlockPos(r.x + u, 0, r.z + v);
                int wy = av <= 4 ? y : av <= 6 ? y - 1 : y - 2;
                int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()) - 1;
                if (av >= 7 && ground >= wy) continue;   // the basin floor is already high enough
                for (int yy = wy; yy >= Math.min(wy - 3, ground); yy--) {
                    BlockState old = level.getBlockState(c.atY(yy));
                    if ((yy == wy && clear) || old.isAir() || !old.getFluidState().isEmpty() || old.canBeReplaced())
                        level.setBlock(c.atY(yy), av <= 4 ? platform : floor, flags);
                }
                if (clear) for (int yy = wy + 1; yy <= wy + 3; yy++) if (!level.getBlockState(c.atY(yy)).isAir()) level.setBlock(c.atY(yy), Blocks.AIR.defaultBlockState(), flags);
            }
    }

    /** Block palette per place: floor, ridge A, ridge B, glass A, glass B, crystal, crack bottom, platform. */
    private static String[] palette(String place) {
        return switch (place) {
            case "moon" -> new String[] { "minecraft:smooth_basalt", "minecraft:basalt", "minecraft:calcite", "minecraft:light_blue_stained_glass",
                    "minecraft:white_stained_glass", "minecraft:amethyst_cluster", "minecraft:sea_lantern", "minecraft:polished_deepslate" };
            case "mars" -> new String[] { "minecraft:smooth_basalt", "minecraft:blackstone", "minecraft:basalt", "minecraft:red_stained_glass",
                    "minecraft:orange_stained_glass", "minecraft:amethyst_cluster", "minecraft:magma_block", "minecraft:polished_blackstone" };
            case "venus" -> new String[] { "minecraft:smooth_basalt", "minecraft:blackstone", "minecraft:basalt", "minecraft:yellow_stained_glass",
                    "minecraft:lime_stained_glass", "minecraft:amethyst_cluster", "minecraft:shroomlight", "minecraft:polished_blackstone" };
            case "mercury" -> new String[] { "minecraft:smooth_basalt", "minecraft:blackstone", "minecraft:basalt", "minecraft:orange_stained_glass",
                    "minecraft:yellow_stained_glass", "minecraft:amethyst_cluster", "minecraft:magma_block", "minecraft:polished_blackstone" };
            case "end" -> new String[] { "minecraft:obsidian", "minecraft:blackstone", "minecraft:crying_obsidian", "minecraft:purple_stained_glass",
                    "minecraft:magenta_stained_glass", "minecraft:amethyst_cluster", "minecraft:end_rod", "minecraft:polished_blackstone" };
            default -> new String[] { "minecraft:tuff", "minecraft:basalt", "minecraft:blackstone", "minecraft:cyan_stained_glass",
                    "minecraft:light_blue_stained_glass", "minecraft:amethyst_cluster", "minecraft:magma_block", "minecraft:polished_blackstone" };
        };
    }

    private static BlockState st(String id) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        return b == null ? Blocks.STONE.defaultBlockState() : b.defaultBlockState();
    }

    public static void build(ServerLevel level, Rifts data, Rift r) {
        int min = level.getMinBuildHeight();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, r.x, r.z) - 1;
        if (y < min + 8) {
            // nothing to stand on (an End void): look for ground nearby, else let the rift go
            boolean found = false;
            for (int d = 16; d <= 160 && !found; d += 16)
                for (int k = 0; k < 8 && !found; k++) {
                    int x = r.x + (int) (Math.cos(k * Math.PI / 4) * d), z = r.z + (int) (Math.sin(k * Math.PI / 4) * d);
                    if (!loaded(level, x, z, 24)) continue;
                    int yy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                    if (yy >= min + 8) {
                        r.x = x;
                        r.z = z;
                        y = yy;
                        found = true;
                    }
                }
            if (!found) {
                data.list.remove(r);
                data.setDirty();
                return;
            }
        }
        RandomSource rnd = level.getRandom();
        String place = place(level);
        String[] pal = palette(place);
        BlockState floor = st(pal[0]), ridgeA = st(pal[1]), ridgeB = st(pal[2]), glassA = st(pal[3]), glassB = st(pal[4]);
        BlockState crystal = st(pal[5]), bottom = st(pal[6]), platform = st(pal[7]), air = Blocks.AIR.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS;
        // u runs along the crack, v across it
        java.util.function.BiFunction<Integer, Integer, BlockPos> at = (u, v) -> r.northSouth ? new BlockPos(r.x + v, 0, r.z + u) : new BlockPos(r.x + u, 0, r.z + v);
        // the basin: a slight bowl, cleared above and filled below
        for (int u = -17; u <= 17; u++)
            for (int v = -12; v <= 12; v++) {
                double e = (u / 17.0) * (u / 17.0) + (v / 12.0) * (v / 12.0);
                if (e > 1) continue;
                BlockPos c = at.apply(u, v);
                int h = y - (int) Math.round(2 * (1 - e));
                for (int yy = h + 1; yy <= y + 12; yy++) level.setBlock(c.atY(yy), air, flags);
                for (int yy = h - 3; yy <= h; yy++) {
                    BlockState old = level.getBlockState(c.atY(yy));
                    if (yy == h || old.isAir() || !old.getFluidState().isEmpty()) level.setBlock(c.atY(yy), floor, flags);
                }
            }
        // the crack: deepest in the middle, lined with layered glass, glowing at the bottom
        for (int u = -15; u <= 15; u++) {
            double f = 1 - Math.abs(u) / 16.0;
            int w = (int) Math.round(2 * (1 - (u / 16.0) * (u / 16.0)));
            int depth = 6 + (int) Math.round(9 * f);
            int top = y - 2;
            for (int v = -w - 1; v <= w + 1; v++) {
                BlockPos c = at.apply(u, v);
                boolean wall = Math.abs(v) == w + 1;
                for (int yy = top; yy >= top - depth; yy--) {
                    BlockState s = wall ? (((top - yy) / 2) % 2 == 0 ? glassA : glassB) : air;
                    level.setBlock(c.atY(yy), s, flags);
                }
                level.setBlock(c.atY(top - depth - 1), wall ? glassB : bottom, flags);
                if (!wall) for (int yy = top + 1; yy <= y; yy++) level.setBlock(c.atY(yy), air, flags);
            }
            // the ridges thrown up on both sides, with crystals on top
            if (Math.abs(u) <= 13 && r.kind != RiftKind.GEODE)
                for (int side : new int[] { -1, 1 })
                    for (int k = 2; k <= 3; k++) {
                        BlockPos c = at.apply(u, side * (w + k));
                        int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
                        int hgt = 1 + rnd.nextInt(k == 2 ? 3 : 2) + (int) Math.round(2 * f);
                        for (int yy = base; yy < base + hgt; yy++) level.setBlock(c.atY(yy), rnd.nextInt(3) == 0 ? ridgeB : ridgeA, flags);
                        if (rnd.nextInt(4) == 0) level.setBlock(c.atY(base + hgt), crystal, flags);
                    }
        }
        // the platform for the drill across the middle of the crack, the core in its centre
        for (int u = -1; u <= 1; u++)
            for (int v = -1; v <= 1; v++) {
                BlockPos c = at.apply(u, v);
                level.setBlock(c.atY(y), platform, flags);
                for (int yy = y + 1; yy <= y + 4; yy++) level.setBlock(c.atY(yy), air, flags);
            }
        r.y = y;
        r.kind.decorate(level, r, ridgeA, ridgeB, glassA, glassB, crystal, rnd);
        walkway(level, r);
        level.setBlock(r.core(), Seismic.CORE.get().defaultBlockState().setValue(AnomalyCore.ACTIVE, r.runs > 0), Block.UPDATE_ALL);
        r.built = true;
        data.setDirty();
        level.playSound(null, r.core(), net.minecraft.sounds.SoundEvents.WARDEN_EMERGE, net.minecraft.sounds.SoundSource.AMBIENT, 2f, 0.6f);
    }

    /** One drill run used up; the core goes dark when none are left (its deposit is open then). */
    public static void used(ServerLevel level, Rift r) {
        r.runs = Math.max(0, r.runs - 1);
        get(level).setDirty();
        if (r.runs == 0 && level.getBlockState(r.core()).is(Seismic.CORE.get()))
            level.setBlock(r.core(), level.getBlockState(r.core()).setValue(AnomalyCore.ACTIVE, false), Block.UPDATE_ALL);
    }

    /** "523 blocks north-east" */
    public static String direction(BlockPos from, int x, int z) {
        double dx = x - from.getX(), dz = z - from.getZ();
        int dist = (int) Math.round(Math.hypot(dx, dz));
        String[] names = { "east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east" };
        double ang = Math.toDegrees(Math.atan2(dz, dx));
        int i = (int) Math.round(((ang % 360) + 360) % 360 / 45.0) % 8;
        return dist + " blocks " + names[i];
    }

    /** CI: one anomaly of every kind is built, the bridge to the drill stays free, and it survives saving. */
    static String selfTest(ServerLevel l, BlockPos near) {
        Rifts data = get(l);
        for (RiftKind k : RiftKind.values()) {
            Rift r = new Rift();
            r.x = near.getX() + 400 + k.ordinal() * 64;
            r.z = near.getZ() + 400;
            r.runs = RUNS;
            r.kind = k;
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.getChunk((r.x >> 4) + x, (r.z >> 4) + z);
            for (BlockPos p : BlockPos.betweenClosed(r.x - 24, -44, r.z - 24, r.x + 24, -40, r.z + 24)) l.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);   // the test world is empty
            data.list.add(r);
            build(l, data, r);
            if (!r.built) return k + " was not built";
            if (!l.getBlockState(r.core()).is(Seismic.CORE.get())) return k + " has no core";
            for (int v = 2; v <= 9; v++) for (int yy = 1; yy <= 2; yy++) for (int side = -1; side <= 1; side += 2) {
                BlockPos p = r.northSouth ? r.core().offset(side * v, yy, 0) : r.core().offset(0, yy, side * v);
                if (!l.getBlockState(p).getCollisionShape(l, p).isEmpty()) return k + ": " + l.getBlockState(p) + " on the bridge at " + v;
            }
            if (load(data.save(new CompoundTag(), l.registryAccess()), l.registryAccess()).list.get(data.list.size() - 1).kind != k) return k + " is not saved";
            data.list.remove(r);
        }
        return null;
    }
}
