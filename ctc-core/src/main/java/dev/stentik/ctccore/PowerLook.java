package dev.stentik.ctccore;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 3.0.1: clients learn which furnaces run on FE (Power Chip) and how fast, so they can look like it (PowerFurnaceRenderer).
 * Sent when a chunk is shown, on every change and every 5 s; an entry that is not repeated runs out by itself.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class PowerLook {
    private static final int EVERY = 100, KEEP = 260;

    private PowerLook() {
    }

    public record Look(BlockPos pos, int level) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(CtcCore.id("power_look"));
        public static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Look::pos, ByteBufCodecs.VAR_INT, Look::level, Look::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    // ---------- client memory: level and when it was last heard (game time) ----------

    private record Seen(Level level, int power, long time) {
    }

    private static final Map<BlockPos, Seen> SEEN = new ConcurrentHashMap<>();

    public static void handle(Look l, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Level level = ctx.player().level();
            if (l.level() <= 0) SEEN.remove(l.pos());
            else SEEN.put(l.pos(), new Seen(level, l.level(), level.getGameTime()));
            if (SEEN.size() > 256) SEEN.values().removeIf(s -> s.level() != level || level.getGameTime() - s.time() > KEEP);
        });
    }

    /** Client: 0 = a normal furnace, 1 = Power Chip, 2-4 = with Amplifiers. */
    public static int power(Level level, BlockPos pos) {
        Seen s = SEEN.isEmpty() ? null : SEEN.get(pos);
        return s == null || s.level() != level || level.getGameTime() - s.time() > KEEP ? 0 : s.power();
    }

    // ---------- server ----------

    static void send(ServerLevel level, BlockPos pos, int power) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos), new Look(pos.immutable(), power));
    }

    static void tick(Level level, BlockEntity be, int power) {
        if (level instanceof ServerLevel s && (level.getGameTime() + be.getBlockPos().hashCode()) % EVERY == 0) send(s, be.getBlockPos(), power);
    }

    @SubscribeEvent
    public static void watch(ChunkWatchEvent.Sent event) {
        for (BlockEntity be : event.getChunk().getBlockEntities().values())
            if (be instanceof AbstractFurnaceBlockEntity && PoweredFurnace.level(be) > 0)
                PacketDistributor.sendToPlayer(event.getPlayer(), new Look(be.getBlockPos(), PoweredFurnace.level(be)));
    }
}
