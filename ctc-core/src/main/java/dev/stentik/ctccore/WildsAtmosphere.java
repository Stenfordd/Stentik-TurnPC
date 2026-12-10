package dev.stentik.ctccore;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 2.8 Phase 3B (Gemini): out in the Wilds, beyond the Wall, the air is gloomier: darker, colder fog and now and then a
 * little ash. All of it happens on the player's own computer (client/WildsFog); the server only tells it whether the
 * Wall stands.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class WildsAtmosphere {
    /** Set on the client: the Wall exists on this server. */
    public static volatile boolean wallActive;

    public record State(boolean active) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(CtcCore.id("wall_state"));
        public static final StreamCodec<ByteBuf, State> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, State::active, State::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handle(State s, IPayloadContext ctx) {
        ctx.enqueueWork(() -> wallActive = s.active());
    }

    private WildsAtmosphere() {
    }

    static void sendAll(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new State(WallWorks.active(server)));
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) PacketDistributor.sendToPlayer(p, new State(WallWorks.active(p.server)));
    }
}
