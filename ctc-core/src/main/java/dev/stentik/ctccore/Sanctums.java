package dev.stentik.ctccore;


import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 2.8 Phase 3B (David + Gemini): the Void Herald Sanctums, Gemini's arena in two kinds, far out on the End islands:
 * one in every 5 000 x 5 000 block cell of the End (like Draconic Evolution's Chaos Islands), none in the centre cell. The Void Sigil works only
 * inside a sanctum. Around each one hangs a "Saturn ring" of floating obsidian, crying obsidian and amethyst shards that
 * gets denser towards the arena, and from far away (up to 2 500 blocks) the player sees rift particles thickening in the
 * sanctum's direction (drawn on the player's own computer, client/SanctumTrail). A sanctum is built the first time a
 * player comes within 220 blocks.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Sanctums extends SavedData {
    /**
     * Like Draconic Evolution's Chaos Islands: one sanctum in every cell of a 5 000 block grid over the whole End (the
     * centre cell has none), placed somewhere in the middle of its cell by the world seed. The nearest are about
     * 4 400 - 7 000 blocks out; the farther you fly, the more there are.
     */
    public static final int GRID = 5000, JITTER = 600, BUILD_AT = 220, SIGIL_RANGE = 45;

    public static final class Sanctum {
        public int gx, gz, x, z, y;
        public boolean built, spire, citadel;
    }

    /** Sanctums that were built (by grid cell). */
    public final java.util.Map<Long, Sanctum> built = new java.util.HashMap<>();
    private long seed;

    private static final Factory<Sanctums> FACTORY = new Factory<>(Sanctums::new, Sanctums::load, null);

    public static Sanctums get(ServerLevel end) {
        Sanctums s = end.getDataStorage().computeIfAbsent(FACTORY, "ctccore_sanctums");
        s.seed = end.getSeed();
        return s;
    }

    private static long key(int gx, int gz) {
        return ((long) gx << 32) ^ (gz & 0xffffffffL);
    }

    /** The sanctum of a grid cell (null for the centre cell). */
    public Sanctum at(int gx, int gz) {
        if (gx == 0 && gz == 0) return null;
        Sanctum b = built.get(key(gx, gz));
        if (b != null) return b;
        RandomSource r = RandomSource.create(seed ^ 0x5A9C7D3E1F2BL ^ key(gx, gz) * 0x9E3779B97F4A7C15L);
        Sanctum s = new Sanctum();
        s.gx = gx;
        s.gz = gz;
        s.x = gx * GRID + r.nextInt(JITTER * 2 + 1) - JITTER;
        s.z = gz * GRID + r.nextInt(JITTER * 2 + 1) - JITTER;
        s.spire = r.nextBoolean();
        return s;
    }

    private static Sanctums load(CompoundTag tag, HolderLookup.Provider lookup) {
        Sanctums s = new Sanctums();
        for (Tag t : tag.getList("built", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Sanctum x = new Sanctum();
            x.gx = c.getInt("gx");
            x.gz = c.getInt("gz");
            x.x = c.getInt("x");
            x.z = c.getInt("z");
            x.y = c.getInt("y");
            x.built = true;
            x.spire = c.getBoolean("spire");
            x.citadel = c.getBoolean("citadel");
            s.built.put(key(x.gx, x.gz), x);
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag l = new ListTag();
        for (Sanctum s : built.values()) {
            CompoundTag c = new CompoundTag();
            c.putInt("gx", s.gx);
            c.putInt("gz", s.gz);
            c.putInt("x", s.x);
            c.putInt("z", s.z);
            c.putInt("y", s.y);
            c.putBoolean("spire", s.spire);
            c.putBoolean("citadel", s.citadel);
            l.add(c);
        }
        tag.put("built", l);
        return tag;
    }

    public Sanctum nearest(double x, double z) {
        int cx = (int) Math.round(x / GRID), cz = (int) Math.round(z / GRID);
        Sanctum best = null;
        for (int gx = cx - 1; gx <= cx + 1; gx++)
            for (int gz = cz - 1; gz <= cz + 1; gz++) {
                Sanctum s = at(gx, gz);
                if (s != null && (best == null || dist(s, x, z) < dist(best, x, z))) best = s;
            }
        return best;
    }

    static double dist(Sanctum s, double x, double z) {
        return Math.hypot(s.x - x, s.z - z);
    }

    /** The Void Sigil: only inside a built sanctum. */
    public static boolean inSanctum(ServerLevel level, BlockPos at) {
        if (level.dimension() != Level.END) return false;
        Sanctum s = get(level).nearest(at.getX(), at.getZ());
        return s != null && s.built && dist(s, at.getX(), at.getZ()) <= SIGIL_RANGE;
    }

    // ---------- building ----------

    private static final TicketType<ChunkPos> TICKET = TicketType.create("ctccore_sanctum", java.util.Comparator.comparingLong(ChunkPos::toLong), 400);

    @SubscribeEvent
    public static void near(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || p.level().dimension() != Level.END) return;
        ServerLevel end = p.serverLevel();
        Sanctums data = get(end);
        Sanctum s = data.nearest(p.getX(), p.getZ());
        if (s == null) return;
        double d = dist(s, p.getX(), p.getZ());
        // the trail: tell the player's computer where the nearest sanctum is (it draws the particles)
        PacketDistributor.sendToPlayer(p, new Trail(s.x, s.z, d < 2600));
        if (s.built || d > BUILD_AT) return;
        boolean ready = true;
        for (int cx = (s.x >> 4) - 4; cx <= (s.x >> 4) + 4; cx++)
            for (int cz = (s.z >> 4) - 4; cz <= (s.z >> 4) + 4; cz++)
                if (end.getChunkSource().getChunkNow(cx, cz) == null) ready = false;
        if (!ready) {
            end.getChunkSource().addRegionTicket(TICKET, new ChunkPos(s.x >> 4, s.z >> 4), 5, new ChunkPos(s.x >> 4, s.z >> 4));
            return;
        }
        build(end, s);
        data.built.put(key(s.gx, s.gz), s);
        data.setDirty();
    }

    /** 2.9 Gemini: the Grand Void Herald Citadel, 3 x 2 x 3 pieces of 36 x 48 x 36 (108 x 96 x 108); the arena floor is at local y 30. */
    static final int CIT = 108, CIT_H = 96, CIT_FLOOR = 31;

    static boolean citadel(ServerLevel end, Sanctum s) {
        var mgr = end.getStructureManager();
        if (mgr.get(CtcCore.id("void_sanctum/void_sanctum_x1_y0_z1")).isEmpty()) return false;
        int ground = end.getMinBuildHeight();
        for (int dx = -CIT / 2; dx <= CIT / 2; dx += 6)
            for (int dz = -CIT / 2; dz <= CIT / 2; dz += 6) ground = Math.max(ground, end.getHeight(Heightmap.Types.WORLD_SURFACE, s.x + dx, s.z + dz));
        // the floor 2 blocks above the highest ground; the stone cone under it sinks into the island. Over the void: floor at y 70.
        int base = ground > end.getMinBuildHeight() + 5 ? ground + 2 - (CIT_FLOOR - 1) : 40;
        BlockPos origin = new BlockPos(s.x - CIT / 2, base, s.z - CIT / 2);
        for (int gx = 0; gx < 3; gx++)
            for (int gy = 0; gy < 2; gy++)
                for (int gz = 0; gz < 3; gz++) {
                    var t = mgr.get(CtcCore.id("void_sanctum/void_sanctum_x" + gx + "_y" + gy + "_z" + gz)).orElse(null);
                    if (t == null) continue;
                    BlockPos at = origin.offset(gx * 36, gy * 48, gz * 36);
                    t.placeInWorld(end, at, at, new StructurePlaceSettings(), end.getRandom(), Block.UPDATE_CLIENTS);
                }
        // the four reward chests on the north dais
        for (int[] c : new int[][] { { 48, 33, 18 }, { 51, 33, 17 }, { 57, 33, 17 }, { 60, 33, 18 } }) {
            if (end.getBlockEntity(origin.offset(c[0], c[1], c[2])) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity ch)
                ch.setLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, CtcCore.id("chests/void_sanctum")),
                        end.getRandom().nextLong());
        }
        s.y = base + CIT_FLOOR;
        s.citadel = true;
        return true;
    }

    /** Inside a citadel: nobody but creative players changes a block there (like the Wall). */
    public static boolean protectedAt(Level level, BlockPos p) {
        if (!(level instanceof ServerLevel end) || level.dimension() != Level.END) return false;
        Sanctum s = get(end).nearest(p.getX(), p.getZ());
        if (s == null || !s.built || !s.citadel) return false;
        return Math.abs(p.getX() - s.x) <= CIT / 2 + 1 && Math.abs(p.getZ() - s.z) <= CIT / 2 + 1
                && p.getY() >= s.y - CIT_FLOOR - 1 && p.getY() <= s.y - CIT_FLOOR + CIT_H + 1;
    }

    @SubscribeEvent
    public static void noBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) {
        if (!e.getPlayer().isCreative() && protectedAt((Level) e.getLevel(), e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void noPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof net.minecraft.world.entity.player.Player pl && pl.isCreative()) return;
        if (protectedAt((Level) e.getLevel(), e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void noBoom(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e) {
        e.getAffectedBlocks().removeIf(p -> protectedAt(e.getLevel(), p));
    }

    @SubscribeEvent
    public static void noPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre e) {
        if (protectedAt((Level) e.getLevel(), e.getFaceOffsetPos())) e.setCanceled(true);
    }

    static void build(ServerLevel end, Sanctum s) {
        if (citadel(end, s)) {
            s.built = true;
            ring(end, s);
            end.playSound(null, new BlockPos(s.x, s.y, s.z), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 3f, 0.6f);
            return;
        }
        StructureTemplate t = end.getStructureManager().get(CtcCore.id(s.spire ? "sanctum/b" : "sanctum/a")).orElse(null);
        if (t == null) return;
        // 2.9 fix: above the highest ground under the whole arena (it used to sink into the island)
        int ground = end.getMinBuildHeight();
        int hx = t.getSize().getX() / 2, hz = t.getSize().getZ() / 2;
        for (int dx = -hx; dx <= hx; dx += 4)
            for (int dz = -hz; dz <= hz; dz += 4) ground = Math.max(ground, end.getHeight(Heightmap.Types.WORLD_SURFACE, s.x + dx, s.z + dz));
        int base = ground > end.getMinBuildHeight() + 5 ? ground + 1 : 60;   // over the void it floats at about y 60
        BlockPos at = new BlockPos(s.x - t.getSize().getX() / 2, base, s.z - t.getSize().getZ() / 2);
        t.placeInWorld(end, at, at, new StructurePlaceSettings(), end.getRandom(), Block.UPDATE_CLIENTS);
        // the arena's floor level (for the sigil and the ring)
        s.y = base + (s.spire ? 5 : 2);
        s.built = true;
        ring(end, s);
        end.playSound(null, new BlockPos(s.x, s.y, s.z), SoundEvents.END_PORTAL_SPAWN, SoundSource.AMBIENT, 3f, 0.6f);
    }

    /** The Saturn ring: floating shards in bands around the arena, denser close in. */
    private static void ring(ServerLevel end, Sanctum s) {
        RandomSource r = RandomSource.create((long) s.x * 31 + s.z);
        BlockState[] shards = { Blocks.OBSIDIAN.defaultBlockState(), Blocks.CRYING_OBSIDIAN.defaultBlockState(), Blocks.AMETHYST_BLOCK.defaultBlockState(),
                Blocks.OBSIDIAN.defaultBlockState() };
        int[] bands = s.citadel ? new int[] { 70, 88, 110, 140 } : new int[] { 40, 58, 80, 110 };
        int[] counts = { 40, 30, 22, 14 };
        for (int b = 0; b < bands.length; b++)
            for (int i = 0; i < counts[b]; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = bands[b] + (r.nextDouble() - 0.5) * 8;
                int x = s.x + (int) Math.round(Math.cos(a) * d), z = s.z + (int) Math.round(Math.sin(a) * d);
                int y = s.y + 8 + (int) Math.round(Math.sin(a * 2) * 4) + r.nextInt(5);
                if (end.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
                int n = 1 + r.nextInt(b < 2 ? 5 : 3);
                for (int k = 0; k < n; k++) {
                    BlockPos p = new BlockPos(x + r.nextInt(3) - 1, y + r.nextInt(2), z + r.nextInt(3) - 1);
                    if (end.getBlockState(p).isAir()) end.setBlock(p, shards[r.nextInt(shards.length)], Block.UPDATE_CLIENTS);
                }
            }
    }

    // ---------- the trail for the client ----------

    public record Trail(int x, int z, boolean show) implements CustomPacketPayload {
        public static final Type<Trail> TYPE = new Type<>(CtcCore.id("sanctum_trail"));
        public static final StreamCodec<ByteBuf, Trail> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Trail::x, ByteBufCodecs.VAR_INT, Trail::z,
                ByteBufCodecs.BOOL, Trail::show, Trail::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client side: the nearest sanctum (or none). */
    public static volatile int trailX, trailZ;
    public static volatile boolean trailShow;

    public static void handle(Trail t, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            trailX = t.x();
            trailZ = t.z();
            trailShow = t.show();
        });
    }

    // ---------- command for testing ----------

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ctcsanctum").requires(c -> c.hasPermission(2)).executes(c -> {
            ServerLevel end = c.getSource().getServer().getLevel(Level.END);
            if (end == null) return 0;
            StringBuilder sb = new StringBuilder("Nearest Void Herald Sanctums (End, one in every 5000 x 5000 cell):");
            var pos = c.getSource().getPosition();
            Sanctums data = get(end);
            int cx = (int) Math.round(pos.x / GRID), cz = (int) Math.round(pos.z / GRID);
            for (int gx = cx - 1; gx <= cx + 1; gx++)
                for (int gz = cz - 1; gz <= cz + 1; gz++) {
                    Sanctum s = data.at(gx, gz);
                    if (s != null) sb.append("\n").append(s.x).append(" ").append(s.z).append(s.spire ? " (spire)" : "").append(s.built ? " built" : "");
                }
            c.getSource().sendSuccess(() -> Component.literal(sb.toString()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
            return 1;
        }));
    }

    private Sanctums() {
    }
}
