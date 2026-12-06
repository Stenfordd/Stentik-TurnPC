package dev.stentik.ctccore;

import java.util.ArrayList;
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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 2.8 The Wall: an unbreakable wall (3 thick, from bedrock to Y 245, Create style: dark foundation, grey plates, brass
 * and copper bands, a walkway with a lit parapet on top, towers every ~250 blocks) along {@link Wall#POINTS}.
 * Five gates (each moved up to 200 blocks along the wall to dry, flat ground) with a tunnel below; they start closed
 * and open with their Gate Winch (hand crank, Create rotation or right-clicks). Once open, a right-click on the winch
 * closes / opens it. No blocks, scaffolding or buckets within 8 blocks of the wall (except at the gates).
 * The wall is built once in the background with /ctcwall build (operators; best with nobody online).
 * Coming within 70 blocks of it the first time shows THE WALL and gives the hidden advancement.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class WallWorks extends SavedData {
    public static final int TOP = 245, NO_BUILD = 8, TOWER_EVERY = 250, GATE_HALF = 3, GATE_HEIGHT = 7;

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
    public final List<Gate> gates = new ArrayList<>();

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
    private static final int[][] GATE_SPOTS = { { 1275, -3050 }, { 500, 3000 }, { 2000, 0 }, { -1000, 2150 }, { 550, -1500 } };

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
                level.getChunk(x >> 4, z >> 4);
                int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
                boolean wet = false;
                for (int a = -GATE_HALF - 2; a <= GATE_HALF + 2; a++)
                    for (int p = -3; p <= 3; p += 3) {
                        int xx = alongX ? x + a : x + p, zz = alongX ? z + p : z + a;
                        level.getChunk(xx >> 4, zz >> 4);
                        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xx, zz) - 1;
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
                    best.ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                }
            }
            if (best != null) gates.add(best);
        }
        setDirty();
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

    /** Opens (air) or closes (gate blocks) a gate's openings: the big one at ground level and the tunnel below. */
    static void setGate(ServerLevel level, Gate g, boolean open) {
        BlockState fill = open ? Blocks.AIR.defaultBlockState() : GATE.get().defaultBlockState();
        for (int a = -GATE_HALF; a <= GATE_HALF; a++)
            for (int p = -1; p <= 1; p++) {
                for (int y = g.ground + 1; y <= g.ground + GATE_HEIGHT; y++) level.setBlock(at(g, a, p, y), fill, Block.UPDATE_ALL);
                if (Math.abs(a) <= 1 && tunnelY(level, g) != Integer.MIN_VALUE)
                    for (int y = tunnelY(level, g); y < tunnelY(level, g) + 3; y++) level.setBlock(at(g, a, p, y), fill, Block.UPDATE_ALL);
            }
        g.open = open;
        if (open) g.everOpened = true;
        get(level.getServer()).setDirty();
        level.playSound(null, g.centre().above(3), open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 3f, 0.5f);
        if (open) for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(g.centre(), 24)) Seismic.advancement(p, "gate_opened");
    }

    static int tunnelY(ServerLevel level, Gate g) {
        int y = g.ground - 20;
        return y > level.getMinBuildHeight() + 6 ? y : Integer.MIN_VALUE;
    }

    /** a = along the wall, p = across it. */
    static BlockPos at(Gate g, int a, int p, int y) {
        return g.alongX ? new BlockPos(g.x + a, y, g.z + p) : new BlockPos(g.x + p, y, g.z + a);
    }

    // ---------- building ----------

    @SubscribeEvent
    public static void build(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        WallWorks w = get(server);
        if (!w.started || w.built) return;
        ServerLevel level = server.overworld();
        if (w.gates.isEmpty()) w.planGates(level);
        long until = System.nanoTime() + 35_000_000L;   // 35 ms of every tick
        while (System.nanoTime() < until && !w.built) w.step(level);
        w.setDirty();
    }

    private void step(ServerLevel level) {
        if (segment >= Wall.POINTS.length) {
            finish(level);
            return;
        }
        int[] a = Wall.POINTS[segment], b = Wall.POINTS[(segment + 1) % Wall.POINTS.length];
        int len = Math.abs(b[0] - a[0]) + Math.abs(b[1] - a[1]);
        if (offset > len) {
            segment++;
            offset = 0;
            return;
        }
        int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
        int x = a[0] + dx * offset, z = a[1] + dz * offset;
        boolean alongX = dx != 0;
        long along = 0;
        for (int i = 0; i < segment; i++) {
            int[] p = Wall.POINTS[i], q = Wall.POINTS[(i + 1) % Wall.POINTS.length];
            along += Math.abs(q[0] - p[0]) + Math.abs(q[1] - p[1]);
        }
        along += offset;
        boolean tower = along % TOWER_EVERY < 7 && offset > 3 && offset < len - 3;
        for (int p = tower ? -3 : -1; p <= (tower ? 3 : 1); p++) {
            int cx = alongX ? x : x + p, cz = alongX ? z + p : z;
            column(level, cx, cz, p, tower, along);
        }
        offset++;
    }

    private void column(ServerLevel level, int x, int z, int across, boolean tower, long along) {
        level.getChunk(x >> 4, z >> 4);   // loads (or generates) the chunk
        int min = level.getMinBuildHeight() + 1;
        int top = tower ? TOP + 7 : TOP;
        Gate g = gateNear(x, z, GATE_HALF + 0.5);
        boolean edge = Math.abs(across) == (tower ? 3 : 1);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int y = min; y <= top; y++) {
            BlockState s;
            if (y < 72) s = FOUNDATION.get().defaultBlockState();
            else if (y == top || (y - 72) % 24 == 0) s = BRASS.get().defaultBlockState();
            else if ((y - 72) % 24 == 12) s = COPPER.get().defaultBlockState();
            else s = PLATE.get().defaultBlockState();
            if (tower && y >= top - 1 && edge && along % 3 == 0) s = LAMP.get().defaultBlockState();
            if (g != null && Math.abs(across) <= 1) {
                // the gate: closed doors in the opening and in the tunnel below
                int tunnel = tunnelY(level, g);
                boolean inGate = y > g.ground && y <= g.ground + GATE_HEIGHT;
                boolean inTunnel = tunnel != Integer.MIN_VALUE && y >= tunnel && y < tunnel + 3 && Math.abs(along(g, x, z)) <= 1;
                if (inGate || inTunnel) s = g.open ? Blocks.AIR.defaultBlockState() : GATE.get().defaultBlockState();
            }
            level.setBlock(new BlockPos(x, y, z), s, flags);
        }
        // parapet with lamps on both edges of the walkway
        if (edge) {
            level.setBlock(new BlockPos(x, top + 1, z), along % 16 == 0 ? LAMP.get().defaultBlockState() : PLATE.get().defaultBlockState(), flags);
        }
        for (int y = top + (edge ? 2 : 1); y <= top + 6; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), flags);
    }

    private static int along(Gate g, int x, int z) {
        return g.alongX ? x - g.x : z - g.z;
    }

    private void finish(ServerLevel level) {
        // a winch on both sides of every gate, next to the opening
        for (Gate g : gates) {
            if (!Seismic.CREATE) break;
            for (int side : new int[] { -2, 2 }) {
                BlockPos p = at(g, GATE_HALF + 2, side, g.ground + 1);
                level.setBlock(p.below(), PLATE.get().defaultBlockState(), Block.UPDATE_ALL);
                CreateMachines.placeWinch(level, p, gates.indexOf(g));
            }
        }
        built = true;
        setDirty();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
            if (p.hasPermissions(2)) p.sendSystemMessage(Component.literal("The Wall is finished (" + gates.size() + " gates).").withStyle(ChatFormatting.GOLD));
    }

    // ---------- rules near the wall ----------

    /** No building within 8 blocks of the wall, except around the gates. */
    public static boolean protectedSpot(Level level, BlockPos pos) {
        if (level.isClientSide || level.dimension() != Level.OVERWORLD || level.getServer() == null || !active(level.getServer())) return false;
        double d = Wall.distance(pos.getX() + 0.5, pos.getZ() + 0.5);
        if (d > NO_BUILD + 1.5) return false;
        return get(level.getServer()).gateNear(pos.getX(), pos.getZ(), GATE_HALF + 6) == null;
    }

    @SubscribeEvent
    public static void place(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        if (event.getEntity() instanceof ServerPlayer p && p.isCreative()) return;
        if (Seismic.CREATE && CreateMachines.isWinch(event.getPlacedBlock())) return;
        if (protectedSpot(level, event.getPos())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer p)
                p.displayClientMessage(Component.literal("Nothing can be built this close to the Wall.").withStyle(ChatFormatting.RED), true);
        }
    }

    @SubscribeEvent
    public static void bucket(PlayerInteractEvent.RightClickBlock event) {
        ItemStack s = event.getItemStack();
        if (!(s.getItem() instanceof BucketItem) || event.getEntity().isCreative()) return;
        if (protectedSpot(event.getLevel(), event.getPos().relative(event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace()))) {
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
                    if (w.built) return reply(c, "The Wall is already built.");
                    w.started = true;
                    w.setDirty();
                    return reply(c, "Building the Wall in the background. Best with nobody online; it takes a few minutes.");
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
