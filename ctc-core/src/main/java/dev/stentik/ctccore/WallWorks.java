package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 2.8 The Wall: an unbreakable wall from bedrock to Y 245 along {@link Wall#POINTS}, built from Gemini's modules
 * ({@link WallModules}): 11 thick, two-faced (Create style towards the base, scarred and burnt towards the Wilds), a
 * walkway with battlements on top, a 24 x 24 tower every ~250 blocks and a bastion at every corner. In front of it on
 * the Wilds side lies the 48 blocks wide scarred belt ({@link Scar}), where nothing can be built or dug.
 * Five gates (each moved up to 200 blocks along the wall to dry, flat ground) with a tunnel below; they start closed
 * and open with their Gate Winch (hand crank, Create rotation or right-clicks). Once open, a right-click on the winch
 * closes / opens it. No blocks or buckets within 8 blocks of the wall's base side (except at the gates).
 * The wall is built once in the background with /ctcwall build (operators; best with nobody online).
 * Coming within 70 blocks of it the first time shows THE WALL and gives the hidden advancement.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class WallWorks extends SavedData {
    public static final int TOP = 245, NO_BUILD = 8, TOWER_EVERY = 250, GATE_HALF = 16, GATE_HEIGHT = 8;

    private static BlockBehaviour.Properties wallProps(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.NETHERITE_BLOCK);
    }

    public static final DeferredBlock<Block> FOUNDATION = CtcCore.BLOCKS.registerSimpleBlock("wall_foundation", wallProps(MapColor.DEEPSLATE));
    public static final DeferredBlock<Block> PLATE = CtcCore.BLOCKS.registerSimpleBlock("wall_plate", wallProps(MapColor.STONE));
    public static final DeferredBlock<Block> BRASS = CtcCore.BLOCKS.registerSimpleBlock("wall_brass_band", wallProps(MapColor.GOLD));
    public static final DeferredBlock<Block> COPPER = CtcCore.BLOCKS.registerSimpleBlock("wall_copper_band", wallProps(MapColor.COLOR_ORANGE));
    public static final DeferredBlock<Block> LAMP = CtcCore.BLOCKS.registerSimpleBlock("wall_lamp", wallProps(MapColor.COLOR_YELLOW).lightLevel(s -> 15));
    public static final DeferredBlock<Block> GATE = CtcCore.BLOCKS.registerSimpleBlock("wall_gate", wallProps(MapColor.METAL).noOcclusion());
    static final List<DeferredItem<?>> ITEMS = new ArrayList<>();

    static {
        for (DeferredBlock<?> b : List.of(FOUNDATION, PLATE, BRASS, COPPER, LAMP, GATE)) ITEMS.add(CtcCore.ITEMS.registerSimpleBlockItem(b));
    }

    static void init() {
    }

    // ---------- saved state ----------

    public static final class Gate {
        public int x, z, ground;
        public boolean alongX;      // the wall runs along X here
        public boolean open, everOpened;
        public float progress;

        BlockPos centre() {
            return new BlockPos(x, ground, z);
        }
    }

    public boolean started, built;
    public int segment, offset;    // build progress
    public boolean clearing;
    public int clearSegment, clearOffset;   // /ctcwall clearold progress
    public final List<Gate> gates = new ArrayList<>();
    /** 3.1: passages opened with a Wall Breacher. */
    final List<WallBreach.Breach> breaches = new ArrayList<>();

    private static final Factory<WallWorks> FACTORY = new Factory<>(WallWorks::new, WallWorks::load, null);

    public static WallWorks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "ctccore_wall");
    }

    private static WallWorks load(CompoundTag tag, HolderLookup.Provider lookup) {
        WallWorks w = new WallWorks();
        w.started = tag.getBoolean("started");
        w.built = tag.getBoolean("built");
        w.segment = tag.getInt("segment");
        w.offset = tag.getInt("offset");
        w.clearing = tag.getBoolean("clearing");
        w.clearSegment = tag.getInt("clearSegment");
        w.clearOffset = tag.getInt("clearOffset");
        for (long r : tag.getLongArray("redo")) w.redo.add(r);
        w.winchesPending = tag.getBoolean("winchesPending");
        for (Tag t : tag.getList("breaches", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            WallBreach.Breach b = new WallBreach.Breach();
            b.seg = c.getInt("seg");
            b.off = c.getInt("off");
            b.floor = c.getInt("floor");
            b.done = c.getInt("done");
            b.fromWilds = c.getBoolean("fromWilds");
            b.kinds = c.getIntArray("kinds");
            if (b.seg >= 0 && b.seg < Wall.POINTS.length) w.breaches.add(b);
        }
        for (Tag t : tag.getList("gates", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Gate g = new Gate();
            g.x = c.getInt("x");
            g.z = c.getInt("z");
            g.ground = c.getInt("ground");
            g.alongX = c.getBoolean("alongX");
            g.open = c.getBoolean("open");
            g.everOpened = c.getBoolean("everOpened");
            g.progress = c.getFloat("progress");
            w.gates.add(g);
        }
        return w;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.putBoolean("started", started);
        tag.putBoolean("built", built);
        tag.putInt("segment", segment);
        tag.putInt("offset", offset);
        tag.putBoolean("clearing", clearing);
        tag.putInt("clearSegment", clearSegment);
        tag.putInt("clearOffset", clearOffset);
        tag.putLongArray("redo", redo.stream().mapToLong(Long::longValue).toArray());
        tag.putBoolean("winchesPending", winchesPending);
        ListTag l = new ListTag();
        for (Gate g : gates) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", g.x);
            c.putInt("z", g.z);
            c.putInt("ground", g.ground);
            c.putBoolean("alongX", g.alongX);
            c.putBoolean("open", g.open);
            c.putBoolean("everOpened", g.everOpened);
            c.putFloat("progress", g.progress);
            l.add(c);
        }
        tag.put("gates", l);
        ListTag br = new ListTag();
        for (WallBreach.Breach b : breaches) {
            CompoundTag c = new CompoundTag();
            c.putInt("seg", b.seg);
            c.putInt("off", b.off);
            c.putInt("floor", b.floor);
            c.putInt("done", b.done);
            c.putBoolean("fromWilds", b.fromWilds);
            c.putIntArray("kinds", b.kinds);
            br.add(c);
        }
        tag.put("breaches", br);
        return tag;
    }

    /** Whether the wall exists (or is being built) on this server. */
    public static boolean active(MinecraftServer server) {
        WallWorks w = get(server);
        return w.started || w.built;
    }

    public Gate gateNear(double x, double z, double r) {
        for (Gate g : gates) if (Math.abs(g.x - x) <= r && Math.abs(g.z - z) <= r) return g;
        return null;
    }

    // ---------- gates ----------

    /** Nominal gate spots: north, south, east, west, second west. */
    /** 2.9 (David): ten gates, about one every 1 500 blocks of wall. */
    private static final int[][] GATE_SPOTS = { { 975, -3050 }, { 500, -2000 }, { 500, -800 }, { -350, 300 }, { 150, 1800 }, { 800, 2600 },
            { 1450, 1500 }, { 1450, 200 }, { 1450, -1100 }, { 1450, -2400 } };

    /** Gemini's modules: the wall is 11 thick (5 each side of its line), a gate 32 long, a tower 24 x 24. */
    static final int HALF = 5, GATE_LEN = 32, TOWER = 24, BELT = 48;

    /** Finds dry, flat ground within 200 blocks along the wall for each gate. */
    private void planGates(ServerLevel level) {
        gates.clear();
        for (int[] spot : GATE_SPOTS) {
            boolean alongX = segmentAlongX(spot[0], spot[1]);
            Gate best = null;
            int bestScore = Integer.MAX_VALUE;
            for (int d = -200; d <= 200; d += 8) {
                int x = alongX ? spot[0] + d : spot[0], z = alongX ? spot[1] : spot[1] + d;
                if (!onWall(x, z)) continue;
                int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
                boolean wet = false;
                for (int a = -GATE_HALF - 2; a <= GATE_HALF + 2; a += 2)
                    for (int p : new int[] { -14, -10, 10, 14 }) {   // beside the wall, not on it
                        int xx = alongX ? x + a : x + p, zz = alongX ? z + p : z + a;
                        level.getChunk(xx >> 4, zz >> 4);
                        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xx, zz) - 1;
                        if (h >= TOP - 20) continue;   // a wall or a tower there
                        min = Math.min(min, h);
                        max = Math.max(max, h);
                        if (!level.getFluidState(new BlockPos(xx, h, zz)).isEmpty() || !level.getFluidState(new BlockPos(xx, h + 1, zz)).isEmpty()) wet = true;
                    }
                int score = (max - min) * 10 + Math.abs(d) / 20 + (wet ? 1000 : 0);
                if (score < bestScore) {
                    bestScore = score;
                    best = new Gate();
                    best.x = x;
                    best.z = z;
                    best.alongX = alongX;
                    best.ground = groundBeside(level, x, z, alongX);
                }
            }
            if (best != null) gates.add(best);
        }
        setDirty();
    }

    /** The ground level at a gate spot, measured on both sides of the wall (the middle of the heights found there). */
    private static int groundBeside(ServerLevel level, int x, int z, boolean alongX) {
        List<Integer> hs = new ArrayList<>();
        for (int a = -12; a <= 12; a += 4)
            for (int p : new int[] { -14, -10, 10, 14 }) {
                int xx = alongX ? x + a : x + p, zz = alongX ? z + p : z + a;
                level.getChunk(xx >> 4, zz >> 4);
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xx, zz) - 1;
                if (h < TOP - 20) hs.add(h);
            }
        if (hs.isEmpty()) return level.getSeaLevel();
        hs.sort(null);
        return hs.get(hs.size() / 2);
    }

    private static boolean segmentAlongX(int x, int z) {
        for (int i = 0; i < Wall.POINTS.length; i++) {
            int[] a = Wall.POINTS[i], b = Wall.POINTS[(i + 1) % Wall.POINTS.length];
            if (a[1] == b[1] && a[1] == z && x >= Math.min(a[0], b[0]) && x <= Math.max(a[0], b[0])) return true;
        }
        return false;
    }

    private static boolean onWall(int x, int z) {
        return Wall.distance(x, z) < 0.5;
    }

    // ---------- where the modules go ----------

    /**
     * One straight stretch of the wall: start, direction, the normal pointing into the base, and the rotation that turns a
     * module (laid out along X with the Wilds side at z = 0) so its base side faces the base. (xx, xz) is the world
     * direction of the module's X axis.
     */
    record Frame(int ax, int az, int dx, int dz, int nx, int nz, int xx, int xz, Rotation rot, int len) {
        int lineX(int o) {
            return ax + dx * o;
        }

        int lineZ(int o) {
            return az + dz * o;
        }
    }

    private static final Frame[] FRAMES = new Frame[Wall.POINTS.length];

    static Frame frame(int i) {
        if (FRAMES[i] != null) return FRAMES[i];
        int[] a = Wall.POINTS[i], b = Wall.POINTS[(i + 1) % Wall.POINTS.length];
        int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
        int len = Math.abs(b[0] - a[0]) + Math.abs(b[1] - a[1]);
        int mx = (a[0] + b[0]) / 2, mz = (a[1] + b[1]) / 2;
        int nx = -dz, nz = dx;
        if (!Wall.inside(mx + nx * 12, mz + nz * 12)) {
            nx = -nx;
            nz = -nz;
        }
        Rotation rot;
        int xx, xz;
        if (nz == 1) {
            rot = Rotation.NONE;
            xx = 1;
            xz = 0;
        } else if (nx == -1) {
            rot = Rotation.CLOCKWISE_90;
            xx = 0;
            xz = 1;
        } else if (nz == -1) {
            rot = Rotation.CLOCKWISE_180;
            xx = -1;
            xz = 0;
        } else {
            rot = Rotation.COUNTERCLOCKWISE_90;
            xx = 0;
            xz = -1;
        }
        return FRAMES[i] = new Frame(a[0], a[1], dx, dz, nx, nz, xx, xz, rot, len);
    }

    /** The stretch a point on the wall line belongs to. */
    static int segmentOf(int x, int z) {
        for (int i = 0; i < Wall.POINTS.length; i++) {
            Frame f = frame(i);
            int o = (x - f.ax) * f.dx + (z - f.az) * f.dz;
            if (o >= 0 && o <= f.len && f.lineX(o) == x && f.lineZ(o) == z) return i;
        }
        return 0;
    }

    /** Tower centres on a stretch (offsets from its start), every 250 blocks, not near its ends or a gate. */
    List<Integer> towers(int seg) {
        Frame f = frame(seg);
        List<Integer> out = new ArrayList<>();
        for (int c = TOWER_EVERY / 2; c <= f.len - 40; c += TOWER_EVERY) {
            if (c < 40) continue;
            boolean nearGate = false;
            for (Gate g : gates)
                if (segmentOf(g.x, g.z) == seg && Math.abs((g.x - f.ax) * f.dx + (g.z - f.az) * f.dz - c) < 50) nearGate = true;
            if (!nearGate) out.add(c);
        }
        return out;
    }

    /** Rotation of the corner module at a corner of the wall: its Wilds faces (-X, -Z) outwards, its base faces inwards. */
    private static Rotation cornerRotation(int i) {
        int cx = Wall.POINTS[i][0], cz = Wall.POINTS[i][1];
        Rotation best = Rotation.NONE;
        int bestScore = -1;
        for (Rotation r : Rotation.values()) {
            int[] x = xdir(r), z = zdir(r);
            int score = (Wall.inside(cx - x[0] * 9, cz - x[1] * 9) ? 0 : 1) + (Wall.inside(cx - z[0] * 9, cz - z[1] * 9) ? 0 : 1)
                    + (Wall.inside(cx + x[0] * 9, cz + x[1] * 9) ? 1 : 0) + (Wall.inside(cx + z[0] * 9, cz + z[1] * 9) ? 1 : 0);
            if (score > bestScore) {
                bestScore = score;
                best = r;
            }
        }
        return best;
    }

    private static int[] xdir(Rotation r) {
        return switch (r) {
            case NONE -> new int[] { 1, 0 };
            case CLOCKWISE_90 -> new int[] { 0, 1 };
            case CLOCKWISE_180 -> new int[] { -1, 0 };
            case COUNTERCLOCKWISE_90 -> new int[] { 0, -1 };
        };
    }

    private static int[] zdir(Rotation r) {
        return switch (r) {
            case NONE -> new int[] { 0, 1 };
            case CLOCKWISE_90 -> new int[] { -1, 0 };
            case CLOCKWISE_180 -> new int[] { 0, -1 };
            case COUNTERCLOCKWISE_90 -> new int[] { 1, 0 };
        };
    }

    // ---------- gates ----------

    /** A spot of a gate given in the gate module's coordinates (x along, y with the ground at 17, z across). */
    static BlockPos gateSpot(Gate g, int mx, int my, int mz) {
        Frame f = frame(segmentOf(g.x, g.z));
        int along = mx - GATE_LEN / 2, across = mz - HALF;
        return new BlockPos(g.x + f.xx * along + f.nx * across, g.ground - 17 + my, g.z + f.xz * along + f.nz * across);
    }

    /** Opens (air) or closes (gate blocks) a gate: the big opening (Gemini's iron bars) and the tunnel below. */
    static void setGate(ServerLevel level, Gate g, boolean open) {
        BlockState fill = open ? Blocks.AIR.defaultBlockState() : GATE.get().defaultBlockState();
        WallModules.Module m = WallModules.get(level.getServer(), "wall_gate");
        for (int x = 0; x < m.sx; x++)
            for (int y = 0; y < m.sy; y++)
                for (int z = 0; z < m.sz; z++)
                    if (m.is(x, y, z, Blocks.IRON_BARS) || tunnelDoor(x, y, z)) {
                        // 3.1: tracks and whatever else players put into the opening stay, the gate closes around them
                        BlockPos p = gateSpot(g, x, y, z);
                        BlockState old = level.getBlockState(p);
                        if (open ? old.is(GATE.get()) || old.is(Blocks.IRON_BARS) : old.isAir() || !old.getFluidState().isEmpty() && old.canBeReplaced()) level.setBlock(p, fill, Block.UPDATE_ALL);
                    }
        g.open = open;
        if (open) g.everOpened = true;
        get(level.getServer()).setDirty();
        level.playSound(null, g.centre().above(3), open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 3f, 0.5f);
        if (open) for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(g.centre(), 24)) Seismic.advancement(p, "gate_opened");
    }

    /** The 3 x 3 door in the tunnel under the gate (module x 15-17, y 1-3, in the middle of the wall). */
    private static boolean tunnelDoor(int x, int y, int z) {
        return x >= 15 && x <= 17 && y >= 1 && y <= 3 && z == HALF;
    }

    /** a = along the wall, p = across it. */
    static BlockPos at(Gate g, int a, int p, int y) {
        return g.alongX ? new BlockPos(g.x + a, y, g.z + p) : new BlockPos(g.x + p, y, g.z + a);
    }

    // ---------- building ----------

    private static final TicketType<ChunkPos> TICKET = TicketType.create("ctccore_wall", Comparator.comparingLong(ChunkPos::toLong), 600);

    @SubscribeEvent
    public static void build(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        WallWorks w = get(server);
        ServerLevel level = server.overworld();
        if (w.clearing) {
            long end = System.nanoTime() + 20_000_000L;
            while (System.nanoTime() < end && w.clearing) if (!w.clearStep(level)) break;
            w.setDirty();
            return;
        }
        if (!w.redo.isEmpty() || w.winchesPending) {
            long end = System.nanoTime() + 20_000_000L;
            while (System.nanoTime() < end) if (!w.redoStep(level)) break;
            w.setDirty();
            return;
        }
        if (!w.started || w.built) return;
        if (w.gates.isEmpty()) w.planGates(level);
        long until = System.nanoTime() + 25_000_000L;   // 25 ms of every tick
        while (System.nanoTime() < until && !w.built) if (!w.step(level)) break;
        w.setDirty();
    }

    /** Whether the chunks around a spot are loaded; if not, asks for them (loaded in the background) and says no. */
    static boolean ready(ServerLevel level, int x, int z) {
        boolean ok = true;
        for (int cx = (x >> 4) - 1; cx <= (x >> 4) + 1; cx++)
            for (int cz = (z >> 4) - 1; cz <= (z >> 4) + 1; cz++)
                if (level.getChunkSource().getChunkNow(cx, cz) == null) ok = false;
        if (!ok) level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(x >> 4, z >> 4), 3, new ChunkPos(x >> 4, z >> 4));
        return ok;
    }

    /**
     * /ctcwall clearold: walks the beta 3 wall line and turns its blocks (only the old wall's own blocks) into the ground
     * around it: stone below the neighbours' surface, air above. The new wall is not touched.
     */
    private boolean clearStep(ServerLevel level) {
        int[][] pts = Wall.OLD_POINTS;
        if (clearSegment >= pts.length) {
            clearing = false;
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
                if (p.hasPermissions(2)) p.sendSystemMessage(Component.literal("The old wall is gone.").withStyle(ChatFormatting.GOLD));
            return true;
        }
        int[] a = pts[clearSegment], b = pts[(clearSegment + 1) % pts.length];
        int len = Math.abs(b[0] - a[0]) + Math.abs(b[1] - a[1]);
        if (clearOffset > len) {
            clearSegment++;
            clearOffset = 0;
            return true;
        }
        int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
        int x = a[0] + dx * clearOffset, z = a[1] + dz * clearOffset;
        if (!ready(level, x, z)) return false;
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int p = -4; p <= 4; p++) {
            int cx = x + (dz != 0 ? p : 0), cz = z + (dx != 0 ? p : 0);
            if (Wall.distance(cx, cz) < HALF + 14) continue;   // the new wall stays
            // the ground level from a little further away
            int g = Math.min(level.getHeight(Heightmap.Types.OCEAN_FLOOR, cx + (dz != 0 ? 0 : 0) + (dx == 0 ? 7 : 0), cz + (dz == 0 ? 7 : 0)),
                    level.getHeight(Heightmap.Types.OCEAN_FLOOR, cx - (dx == 0 ? 7 : 0), cz - (dz == 0 ? 7 : 0))) - 1;
            for (int y = level.getMinBuildHeight() + 1; y <= TOP + 8; y++) {
                BlockState s = level.getBlockState(pos.set(cx, y, cz));
                if (!(s.is(FOUNDATION.get()) || s.is(PLATE.get()) || s.is(BRASS.get()) || s.is(COPPER.get()) || s.is(LAMP.get()) || s.is(GATE.get()))) continue;
                level.setBlock(pos, y <= g ? (y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState() : Blocks.AIR.defaultBlockState(), flags);
            }
        }
        clearOffset++;
        return true;
    }

    /** Builds one slice across the wall (and the scarred belt in front of it). False when it has to wait for chunks. */
    private boolean step(ServerLevel level) {
        if (segment >= Wall.POINTS.length) {
            finish(level);
            return true;
        }
        Frame f = frame(segment);
        if (offset < -HALF) offset = -HALF;
        if (offset > f.len - HALF - 1) {
            segment++;
            offset = -HALF;
            return true;
        }
        if (!slice(level, segment, offset, true)) return false;
        offset++;
        return true;
    }

    /** Builds the slice across the wall at an offset of a stretch (and its belt). False when it has to wait for chunks. */
    private boolean slice(ServerLevel level, int seg, int off, boolean belt) {
        Frame f = frame(seg);
        int lx = f.lineX(off), lz = f.lineZ(off);
        // everything this slice touches must be loaded (Sable and the lighting would otherwise load it in the middle of the build)
        boolean ok = true;
        for (int t = -HALF - BELT - 8; t <= TOWER / 2 + 2; t += 12) ok &= ready(level, lx + f.nx * t, lz + f.nz * t);
        if (!ok) return false;
        // 2.8.1: whoever stands where this slice goes (villagers, animals, players) steps to the inner side first
        {
            int x0 = lx - f.nx * (HALF + 2), z0 = lz - f.nz * (HALF + 2), x1 = lx + f.nx * 13, z1 = lz + f.nz * 13;
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(Math.min(x0, x1) - 1, level.getMinBuildHeight(), Math.min(z0, z1) - 1,
                    Math.max(x0, x1) + 2, TOP + 10, Math.max(z0, z1) + 2);
            int sx = lx + f.nx * 16, sz = lz + f.nz * 16;
            for (net.minecraft.world.entity.LivingEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box)) {
                if (e.isPassenger()) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
                e.teleportTo(sx + 0.5, y, sz + 0.5);
            }
        }
        if (off % 16 == 0) {   // ask for what comes next
            int ax = f.lineX(off + 40) - f.nx * 24, az = f.lineZ(off + 40) - f.nz * 24;
            level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(ax >> 4, az >> 4), 4, new ChunkPos(ax >> 4, az >> 4));
        }
        MinecraftServer server = level.getServer();
        if (off <= HALF) {
            // the corner at the start of this stretch
            Rotation r = cornerRotation(seg);
            int[] xd = xdir(r), zd = zdir(r);
            WallModules.Module body = WallModules.get(server, "corner_body"), crown = WallModules.get(server, "corner_crown");
            for (int p = -HALF; p <= HALF; p++) {
                int x = lx + f.nx * p, z = lz + f.nz * p;
                int dx = x - f.ax, dz = z - f.az;
                int mx = HALF + dx * xd[0] + dz * xd[1], mz = HALF + dx * zd[0] + dz * zd[1];
                column(level, x, z, body, body, crown, mx, mz, r, TOP);
            }
        } else {
            Gate gate = null;
            int gateAlong = 0;
            for (Gate g : gates) {
                int rel = (lx - g.x) * f.xx + (lz - g.z) * f.xz;
                if (segmentOf(g.x, g.z) == seg && rel >= -GATE_LEN / 2 && rel < GATE_LEN / 2 && Math.abs((lx - g.x) * f.nx + (lz - g.z) * f.nz) == 0) {
                    gate = g;
                    gateAlong = rel + GATE_LEN / 2;
                }
            }
            int tower = Integer.MIN_VALUE;
            if (gate == null) for (int c : towers(seg)) {
                int rel = (lx - f.lineX(c)) * f.xx + (lz - f.lineZ(c)) * f.xz;
                if (rel >= -TOWER / 2 && rel < TOWER / 2) tower = rel + TOWER / 2;
            }
            int beltFrom = HALF + 1;
            if (gate != null) {
                for (int p = -HALF; p <= HALF; p++) gateColumn(level, lx + f.nx * p, lz + f.nz * p, gate, gateAlong, HALF + p, f.rot);
            } else if (tower != Integer.MIN_VALUE) {
                WallModules.Module body = WallModules.get(server, "tower_body"), crown = WallModules.get(server, "tower_crown");
                for (int p = -11; p <= 12; p++) column(level, lx + f.nx * p, lz + f.nz * p, body, body, crown, tower, p + 11, f.rot, TOP + 3);
                beltFrom = 12;
            } else {
                WallModules.Module found = WallModules.get(server, "wall_foundation"), body = WallModules.get(server, "wall_body"),
                        crown = WallModules.get(server, "wall_crown");
                int mx = Math.floorMod(lx * f.xx + lz * f.xz, 16);
                for (int p = -HALF; p <= HALF; p++) column(level, lx + f.nx * p, lz + f.nz * p, found, body, crown, mx, HALF + p, f.rot, TOP);
            }
            // the scarred belt on the Wilds side
            if (!belt && tower == Integer.MIN_VALUE) {
                // fixgates: a tower that stood here before (towers move away from the new gates) goes
                for (int p = -11; p <= 12; p++) {
                    if (Math.abs(p) <= HALF) continue;
                    int x = lx + f.nx * p, z = lz + f.nz * p;
                    int g0 = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x + f.nx * Integer.signum(p) * 4, z + f.nz * Integer.signum(p) * 4);
                    BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
                    for (int y = Math.max(g0, level.getMinBuildHeight() + 1); y <= TOP + 4; y++)
                        if (!level.getBlockState(mp.set(x, y, z)).isAir()) level.setBlock(mp, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            if (belt) {
                for (int d = beltFrom; d <= HALF + BELT; d++) Scar.surface(level, lx - f.nx * d, lz - f.nz * d, d - HALF - 1);
                Scar.decorate(level, lx, lz, f.nx, f.nz, HALF, seg * 100_000L + off);
                if (off % 64 == 0) Scar.flush(level);
            }
        }
        return true;
    }


    /**
     * One column of a module stack: the crown at the top (its top row at {@code top}), the body below it repeating every
     * 16 blocks down to the ground, and the foundation (repeating the same way) below the ground. Gaps in a module are
     * air above the ground and deepslate below it.
     */
    private static void column(ServerLevel level, int x, int z, WallModules.Module found, WallModules.Module body, WallModules.Module crown,
            int mx, int mz, Rotation rot, int top) {
        int min = level.getMinBuildHeight() + 1;
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        int crownFrom = top - crown.sy + 1;
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = min; y <= top; y++) {
            BlockState s;
            if (y >= crownFrom) s = crown.get(mx, y - crownFrom, mz, rot);
            else {
                int by = body.sy - 1 - Math.floorMod(crownFrom - 1 - y, body.sy);
                s = (y > ground ? body : found).get(mx, Math.min(by, (y > ground ? body : found).sy - 1), mz, rot);
            }
            if (s == null) s = y > ground ? Blocks.AIR.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
            level.setBlock(pos.set(x, y, z), s, flags);
        }
        // nothing grows or stands on the walkway
        for (int y = top + 1; y <= top + 4; y++) if (!level.getBlockState(pos.set(x, y, z)).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
    }

    /** One column of a gate: Gemini's gate (ground at its row 17), the normal wall above it, foundation below. */
    private static void gateColumn(ServerLevel level, int x, int z, Gate g, int mx, int mz, Rotation rot) {
        MinecraftServer server = level.getServer();
        WallModules.Module gate = WallModules.get(server, "wall_gate"), body = WallModules.get(server, "wall_body"),
                crown = WallModules.get(server, "wall_crown"), found = WallModules.get(server, "wall_foundation");
        int min = level.getMinBuildHeight() + 1, base = g.ground - 17, crownFrom = TOP - crown.sy + 1;
        int bx = Math.floorMod(mx, 16);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = min; y <= TOP; y++) {
            BlockState s;
            int gy = y - base;
            if (y >= crownFrom) {
                s = crown.get(bx, y - crownFrom, mz, rot);
                if (s == null) s = Blocks.AIR.defaultBlockState();   // the gaps of the battlements
            } else if (gy >= 0 && gy < gate.sy) {
                if (gate.is(mx, gy, mz, Blocks.IRON_BARS) || tunnelDoor(mx, gy, mz))
                    s = g.open ? Blocks.AIR.defaultBlockState() : GATE.get().defaultBlockState();
                else if (gate.is(mx, gy, mz, Blocks.LODESTONE)) s = Blocks.AIR.defaultBlockState();   // the winches go here
                else {
                    s = gate.get(mx, gy, mz, rot);
                    if (s == null) s = Blocks.AIR.defaultBlockState();
                }
            } else {
                int by = body.sy - 1 - Math.floorMod(crownFrom - 1 - y, body.sy);
                s = (gy >= gate.sy ? body : found).get(bx, by, mz, rot);
                if (s == null) s = gy >= gate.sy ? Blocks.AIR.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
            }
            level.setBlock(pos.set(x, y, z), s == null ? Blocks.AIR.defaultBlockState() : s, flags);
        }
    }

    /** 2.9 (David): the Gate Winch stands right in front of its gate on the base side, on the ground, next to the opening. */
    private void placeWinch(ServerLevel level, Gate g) {
        Frame f = frame(segmentOf(g.x, g.z));
        int x = g.x + f.xx * 8 + f.nx * (HALF + 3), z = g.z + f.xz * 8 + f.nz * (HALF + 3);
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos p = new BlockPos(x, y, z);
        if (Seismic.CREATE) CreateMachines.placeWinch(level, p, gates.indexOf(g));
        else level.setBlock(p, Blocks.LODESTONE.defaultBlockState(), Block.UPDATE_ALL);
    }

    // ---------- /ctcwall fixgates: new gate plan on a finished wall ----------

    /** Slices still to rebuild (stretch << 32 | offset), then the winches. */
    public final java.util.ArrayDeque<Long> redo = new java.util.ArrayDeque<>();
    public boolean winchesPending;

    private void queueGate(Gate g) {
        int seg = segmentOf(g.x, g.z);
        Frame f = frame(seg);
        int o = (g.x - f.ax) * f.dx + (g.z - f.az) * f.dz;
        for (int off = Math.max(HALF + 1, o - GATE_LEN / 2 - TOWER); off <= Math.min(f.len - HALF - 1, o + GATE_LEN / 2 + TOWER); off++) redo.add(((long) seg << 32) | (off & 0xffffffffL));
    }

    void fixGates(ServerLevel level) {
        List<Gate> old = new ArrayList<>(gates);
        planGates(level);
        for (Gate g : old) queueGate(g);   // the old gates become wall again
        for (Gate g : gates) queueGate(g);
        winchesPending = true;
        setDirty();
    }

    private boolean redoStep(ServerLevel level) {
        Long k = redo.peek();
        if (k == null) {
            if (winchesPending) {
                winchesPending = false;
                for (Gate g : gates) placeWinch(level, g);
                reopenBreaches();
                for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
                    if (p.hasPermissions(2)) p.sendSystemMessage(Component.literal("The gates are rebuilt (" + gates.size() + ").").withStyle(ChatFormatting.GOLD));
            }
            return false;
        }
        if (!slice(level, (int) (k >> 32), (int) (long) k, false)) return false;
        redo.poll();
        return true;
    }

    /** A rebuilt stretch of the Wall has no passages any more: they are cut again. */
    private void reopenBreaches() {
        for (WallBreach.Breach b : breaches) b.done = 0;
    }

    private void finish(ServerLevel level) {
        reopenBreaches();
        for (Gate g : gates) placeWinch(level, g);
        Scar.flush(level);
        built = true;
        setDirty();
        WildsAtmosphere.sendAll(level.getServer());
        if (net.neoforged.fml.ModList.get().isLoaded("bluemap") && net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer())
            BlueMapPlaces.update(level.getServer());   // 2.8.3: the finished Wall and its gates on the web map
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
            if (p.hasPermissions(2)) p.sendSystemMessage(Component.literal("The Wall is finished (" + gates.size() + " gates).").withStyle(ChatFormatting.GOLD));
    }

    // ---------- rules near the wall ----------

    /** Inside the wall itself (and its towers). */
    static boolean inWall(BlockPos pos) {
        return Wall.distance(pos.getX() + 0.5, pos.getZ() + 0.5) <= 12.5;
    }

    /**
     * 3.1: where players may place and break anything although it is in or by the Wall: inside a passage of a Wall Breacher,
     * in the free space of a gate, and in the strip (32 wide) that leads up to a gate on both sides.
     */
    static boolean passage(Level level, BlockPos pos) {
        if (WallBreach.part(level.getServer(), pos) == 1) return true;
        for (Gate g : get(level.getServer()).gates) {
            if (Math.abs(g.x - pos.getX()) > HALF + BELT + 2 || Math.abs(g.z - pos.getZ()) > HALF + BELT + 2) continue;
            Frame f = frame(segmentOf(g.x, g.z));
            int mx = (pos.getX() - g.x) * f.xx + (pos.getZ() - g.z) * f.xz + GATE_LEN / 2, t = (pos.getX() - g.x) * f.nx + (pos.getZ() - g.z) * f.nz;
            if (mx < 0 || mx >= GATE_LEN || t > HALF + NO_BUILD + 1 || t < -HALF - BELT - 2) continue;
            if (Math.abs(t) > HALF) return true;
            WallModules.Module m = WallModules.get(level.getServer(), "wall_gate");
            int my = pos.getY() - (g.ground - 17), mz = t + HALF;
            if (my < 0 || my >= m.sy) return false;
            return m.get(mx, my, mz, Rotation.NONE) == null || m.is(mx, my, mz, Blocks.IRON_BARS) || m.is(mx, my, mz, Blocks.LODESTONE) || tunnelDoor(mx, my, mz);
        }
        return false;
    }

    /**
     * No building near the wall: 8 blocks in front of its base side, and the whole scarred belt on the Wilds side
     * (except around the gates).
     */
    public static boolean protectedSpot(Level level, BlockPos pos) {
        if (level.isClientSide || level.dimension() != Level.OVERWORLD || level.getServer() == null || !active(level.getServer())) return false;
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5, d = Wall.distance(x, z);
        if (d > HALF + BELT + 1.5) return false;
        if (passage(level, pos)) return false;
        if (Wall.inside(x, z) && d > HALF + NO_BUILD + 0.5) return false;
        return get(level.getServer()).gateNear(pos.getX(), pos.getZ(), GATE_HALF + 6) == null;
    }

    /** No breaking the wall, nor mining in the scarred belt (except around the gates). */
    static boolean unbreakable(Level level, BlockPos pos) {
        if (level.isClientSide || level.dimension() != Level.OVERWORLD || level.getServer() == null || !active(level.getServer())) return false;
        if (passage(level, pos)) return level.getBlockState(pos).is(GATE.get());
        if (WallBreach.part(level.getServer(), pos) == 2) return true;   // walls, roof and asphalt of a passage
        if (inWall(pos)) return true;
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
        if (Wall.inside(x, z) || Wall.distance(x, z) > HALF + BELT + 1.5) return false;
        return get(level.getServer()).gateNear(pos.getX(), pos.getZ(), GATE_HALF + 6) == null;
    }

    /** Whether a block here is refused. 3.6.1: only in the Overworld, the Wall's line also went through the Nether, the End and the planets. */
    static boolean noBuild(Level level, BlockPos pos) {
        if (level.isClientSide || level.dimension() != Level.OVERWORLD || level.getServer() == null) return false;
        return protectedSpot(level, pos) || inWall(pos) && active(level.getServer()) && !passage(level, pos);
    }

    @SubscribeEvent
    public static void place(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        if (event.getEntity() instanceof ServerPlayer p && p.isCreative()) return;
        if (Seismic.CREATE && CreateMachines.isWinch(event.getPlacedBlock())) return;
        if (level.dimension() == Level.OVERWORLD && !level.isClientSide && active(level.getServer()) && passage(level, event.getPos())) return;
        if (noBuild(level, event.getPos())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer p)
                p.displayClientMessage(Component.literal("Nothing can be built this close to the Wall.").withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level) || event.getPlayer().isCreative()) return;
        // 3.0: a grave of someone who died by the Wall can always be opened
        if ("gravestone".equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).getNamespace())) return;
        if (unbreakable(level, event.getPos())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.literal(WallBreach.part(level.getServer(), event.getPos()) == 2 ? "The passage itself does not break, only what you built in it."
                    : inWall(event.getPos()) ? "The Wall does not break."
                    : "The scarred ground in front of the Wall cannot be dug.").withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate event) {
        if (event.getLevel().isClientSide || event.getLevel().dimension() != Level.OVERWORLD) return;
        event.getAffectedBlocks().removeIf(p -> unbreakable(event.getLevel(), p));
    }

    @SubscribeEvent
    public static void piston(PistonEvent.Pre event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide && level.dimension() == Level.OVERWORLD && level.getServer() != null && active(level.getServer())
                && Wall.distance(event.getPos().getX() + 0.5, event.getPos().getZ() + 0.5) < 15) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void bucket(PlayerInteractEvent.RightClickBlock event) {
        ItemStack s = event.getItemStack();
        if (!(s.getItem() instanceof BucketItem) || event.getEntity().isCreative()) return;
        BlockPos at = event.getPos().relative(event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace());
        if (protectedSpot(event.getLevel(), at) || protectedSpot(event.getLevel(), event.getPos())) {
            event.setCanceled(true);
            if (!event.getLevel().isClientSide)
                event.getEntity().displayClientMessage(Component.literal("Nothing can be poured this close to the Wall.").withStyle(ChatFormatting.RED), true);
        }
    }

    /** A bucket used into the air (no block aimed at) near the wall. */
    @SubscribeEvent
    public static void bucketAir(PlayerInteractEvent.RightClickItem event) {
        ItemStack s = event.getItemStack();
        if (!(s.getItem() instanceof BucketItem) || event.getEntity().isCreative()) return;
        if (protectedSpot(event.getLevel(), event.getEntity().blockPosition()) || protectedSpot(event.getLevel(), event.getEntity().blockPosition().relative(event.getEntity().getDirection(), 3))) {
            event.setCanceled(true);
            if (!event.getLevel().isClientSide)
                event.getEntity().displayClientMessage(Component.literal("Nothing can be poured this close to the Wall.").withStyle(ChatFormatting.RED), true);
        }
    }

    /** THE WALL: the first time a player comes within 70 blocks of it. */
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || p.level().dimension() != Level.OVERWORLD) return;
        if (p.getPersistentData().getBoolean("ctcSawWall") || !get(p.server).built) return;
        if (Wall.distance(p.getX(), p.getZ()) > 70) return;
        p.getPersistentData().putBoolean("ctcSawWall", true);
        p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 80, 30));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("THE WALL").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Something out there is worth walling off.").withStyle(ChatFormatting.RED)));
        p.level().playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.AMBIENT, 1f, 0.6f);
        Seismic.advancement(p, "the_wall");
    }

    // ---------- command ----------

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ctcwall").requires(s -> s.hasPermission(2))
                .then(Commands.literal("build").executes(c -> {
                    WallWorks w = get(c.getSource().getServer());
                    if (w.built) return reply(c, "The Wall is already built (/ctcwall rebuild builds it again).");
                    if (!w.started && w.segment == 0 && w.offset == 0) w.offset = -HALF;
                    w.started = true;
                    WildsAtmosphere.sendAll(c.getSource().getServer());
                    w.setDirty();
                    return reply(c, "Building the Wall in the background. Best with nobody online; it takes a long while (/ctcwall status shows how far it is).");
                }))
                .then(Commands.literal("rebuild").executes(c -> {
                    WallWorks w = get(c.getSource().getServer());
                    w.built = false;
                    w.started = true;
                    w.segment = 0;
                    w.offset = -HALF;
                    // gates that are no longer on the wall's line are planned again
                    if (w.gates.stream().anyMatch(g -> Wall.distance(g.x, g.z) > 0.5)) w.gates.clear();
                    w.setDirty();
                    return reply(c, "Rebuilding the Wall in the background. Best with nobody online; it takes a while (/ctcwall status).");
                }))
                .then(Commands.literal("fixgates").executes(c -> {
                    WallWorks w = get(c.getSource().getServer());
                    if (!w.built) return reply(c, "Only on a finished Wall (the build plans the gates itself).");
                    w.fixGates(c.getSource().getServer().overworld());
                    return reply(c, "Planning the gates again (" + w.gates.size() + ") and rebuilding them in the background.");
                }))
                .then(Commands.literal("clearold").executes(c -> {
                    WallWorks w = get(c.getSource().getServer());
                    w.clearing = true;
                    w.clearSegment = 0;
                    w.clearOffset = 0;
                    w.setDirty();
                    return reply(c, "Taking away what is left of the old (beta 3) wall in the background.");
                }))
                .then(Commands.literal("pause").executes(c -> {
                    WallWorks w = get(c.getSource().getServer());
                    w.started = false;
                    w.setDirty();
                    return reply(c, "Wall building paused.");
                }))
                .then(Commands.literal("status").executes(c -> {
                    WallWorks w = get(c.getSource().getServer());
                    StringBuilder sb = new StringBuilder(w.built ? "The Wall is built." : w.started ? "Building: side " + (w.segment + 1) + "/" + Wall.POINTS.length + ", block " + w.offset : "Not built.");
                    for (Gate g : w.gates) sb.append("\nGate at ").append(g.x).append(' ').append(g.ground + 1).append(' ').append(g.z).append(g.open ? " (open)" : " (closed)");
                    return reply(c, sb.toString());
                })));
    }

    private static int reply(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), true);
        return Command.SINGLE_SUCCESS;
    }
}
