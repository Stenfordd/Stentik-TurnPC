package dev.stentik.ctccore;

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
 * Sent when a chunk is shown, on every change and every 5 s.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class PowerLook {
    private static final int EVERY = 100;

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

    // ---------- client: kept in the furnace's own block entity ----------

    /**
     * 3.6: the level is written into the client's block entity, so it lives exactly as long as the furnace is loaded there.
     * Before, it ran out after 13 s without news, and a furnace too far away to tick sends none: it lost its look.
     */
    public static void handle(Look l, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            BlockEntity be = ctx.player().level().getBlockEntity(l.pos());
            if (be instanceof AbstractFurnaceBlockEntity) PoweredFurnace.look(be, l.level());
        });
    }

    /** Client: 0 = a normal furnace, 1 = Power Chip, 2-4 = with Amplifiers. */
    public static int power(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity be ? PoweredFurnace.level(be) : 0;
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
