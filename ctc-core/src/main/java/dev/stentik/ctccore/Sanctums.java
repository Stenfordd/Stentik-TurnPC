package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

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
 * 2.8 Phase 3B (David + Gemini): the Void Herald Sanctums. Only three in the whole End, far out on the outer islands
 * (3 500 - 6 000 blocks from the centre, fixed by the world seed), Gemini's arena in two kinds. The Void Sigil works only
 * inside a sanctum. Around each one hangs a "Saturn ring" of floating obsidian, crying obsidian and amethyst shards that
 * gets denser towards the arena, and from far away (up to 2 500 blocks) the player sees rift particles thickening in the
 * sanctum's direction (drawn on the player's own computer, client/SanctumTrail). A sanctum is built the first time a
 * player comes within 220 blocks.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Sanctums extends SavedData {
    public static final int COUNT = 3, MIN_R = 3500, MAX_R = 6000, BUILD_AT = 220, SIGIL_RANGE = 30;

    public static final class Sanctum {
        public int x, z, y;
        public boolean built, spire;
    }

    public final List<Sanctum> list = new ArrayList<>();

    private static final Factory<Sanctums> FACTORY = new Factory<>(Sanctums::new, Sanctums::load, null);

    public static Sanctums get(ServerLevel end) {
        Sanctums s = end.getDataStorage().computeIfAbsent(FACTORY, "ctccore_sanctums");
        if (s.list.isEmpty()) s.plan(end.getSeed());
        return s;
    }

    /** Three spots far apart on the outer islands, the same for the same world seed. */
    private void plan(long seed) {
        RandomSource r = RandomSource.create(seed ^ 0x5A9C7D3E1F2BL);
        double start = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < COUNT; i++) {
            double a = start + i * Math.PI * 2 / COUNT + (r.nextDouble() - 0.5) * 0.8;
            double d = MIN_R + r.nextDouble() * (MAX_R - MIN_R);
            Sanctum s = new Sanctum();
            s.x = (int) Math.round(Math.cos(a) * d);
            s.z = (int) Math.round(Math.sin(a) * d);
            s.spire = r.nextBoolean();
            list.add(s);
        }
        setDirty();
    }

    private static Sanctums load(CompoundTag tag, HolderLookup.Provider lookup) {
        Sanctums s = new Sanctums();
        for (Tag t : tag.getList("list", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Sanctum x = new Sanctum();
            x.x = c.getInt("x");
            x.z = c.getInt("z");
            x.y = c.getInt("y");
            x.built = c.getBoolean("built");
            x.spire = c.getBoolean("spire");
            s.list.add(x);
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag l = new ListTag();
        for (Sanctum s : list) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", s.x);
            c.putInt("z", s.z);
            c.putInt("y", s.y);
            c.putBoolean("built", s.built);
            c.putBoolean("spire", s.spire);
            l.add(c);
        }
        tag.put("list", l);
        return tag;
    }

    public Sanctum nearest(double x, double z) {
        Sanctum best = null;
        for (Sanctum s : list) if (best == null || dist(s, x, z) < dist(best, x, z)) best = s;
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
        data.setDirty();
    }

    static void build(ServerLevel end, Sanctum s) {
        StructureTemplate t = end.getStructureManager().get(CtcCore.id(s.spire ? "sanctum/b" : "sanctum/a")).orElse(null);
        if (t == null) return;
        int ground = end.getHeight(Heightmap.Types.WORLD_SURFACE, s.x, s.z);
        int base = ground > end.getMinBuildHeight() + 5 ? ground - 4 : 58;   // over the void it floats at about y 60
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
        int[] bands = { 40, 58, 80, 110 };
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
            StringBuilder sb = new StringBuilder("Void Herald Sanctums (End):");
            for (Sanctum s : get(end).list)
                sb.append("\n").append(s.x).append(" ").append(s.z).append(s.spire ? " (spire)" : "").append(s.built ? " built" : " not built yet");
            c.getSource().sendSuccess(() -> Component.literal(sb.toString()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
            return 1;
        }));
    }

    private Sanctums() {
    }
}
