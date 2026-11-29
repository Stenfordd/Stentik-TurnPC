package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Item finder: hover an item (inventory or JEI) and press the key; every chest, barrel, vault, hopper... within 32 blocks
 * that holds it lights up through walls for 10 s.
 */
public final class ItemFinder {
    public static final int RADIUS = 32;

    private ItemFinder() {
    }

    public record Find(ItemStack item) implements CustomPacketPayload {
        public static final Type<Find> TYPE = new Type<>(CtcCore.id("find_item"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Find> CODEC = ItemStack.STREAM_CODEC.map(Find::new, Find::item);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Found(List<BlockPos> where, int total) implements CustomPacketPayload {
        public static final Type<Found> TYPE = new Type<>(CtcCore.id("found_item"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Found> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(256)), Found::where, ByteBufCodecs.VAR_INT, Found::total, Found::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handleFind(Find msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p) || msg.item().isEmpty()) return;
            ServerLevel level = p.serverLevel();
            List<BlockPos> where = new ArrayList<>();
            int total = 0;
            ChunkPos c = p.chunkPosition();
            int r = RADIUS / 16 + 1;
            for (int cx = c.x - r; cx <= c.x + r; cx++)
                for (int cz = c.z - r; cz <= c.z + r; cz++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) continue;
                    for (BlockPos pos : new ArrayList<>(chunk.getBlockEntities().keySet())) {
                        if (pos.distSqr(p.blockPosition()) > RADIUS * RADIUS) continue;
                        var h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
                        if (h == null) continue;
                        int n = 0;
                        for (int i = 0; i < h.getSlots(); i++) {
                            ItemStack s = h.getStackInSlot(i);
                            if (ItemStack.isSameItem(s, msg.item())) n += s.getCount();
                        }
                        if (n > 0 && where.size() < 256) { where.add(pos.immutable()); total += n; }
                    }
                }
            PacketDistributor.sendToPlayer(p, new Found(where, total));
        });
    }

    public static void handleFound(Found msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ItemFinderClient.show(msg.where(), msg.total()));
    }
}
