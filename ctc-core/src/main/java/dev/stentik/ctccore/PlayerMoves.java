package dev.stentik.ctccore;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 3.3: the moves players make with their chips and weapon arts. The words that pop up for an ability ({@link Fx#burst}) say
 * which move it is, so every ability has one. Only a look (client/PlayerPoses): it never moves a player or changes a hit.
 */
public final class PlayerMoves {
    public enum Move {
        SLAM(16), SPIN(16), THRUST(12), UPPER(13), CAST(22), SWEEP(13), GUARD(16), STOMP(14), BURST(18), POINT(14), FLIP(13), DOUBLE(12), DIG(16), SHIVER(20), THROW(12);

        public final int ticks;

        Move(int ticks) {
            this.ticks = ticks;
        }
    }

    public record Go(int entity, int move) implements CustomPacketPayload {
        public static final Type<Go> TYPE = new Type<>(CtcCore.id("player_move"));
        public static final StreamCodec<ByteBuf, Go> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Go::entity, ByteBufCodecs.VAR_INT, Go::move, Go::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private PlayerMoves() {
    }

    public static void handle(Go g, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.PlayerPoses.start(g));
    }

    public static void play(ServerPlayer p, Move m) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Go(p.getId(), m.ordinal()));
    }

    /** The move for an ability's words, or null (waves, victories and other words that are not something a player does). */
    static Move of(String words) {
        String w = words.toLowerCase();
        for (Object[] o : TABLE) if (w.startsWith((String) o[0])) return (Move) o[1];
        return null;
    }

    private static final Object[][] TABLE = {
            { "seismic slam", Move.SLAM }, { "plunge strike", Move.SLAM }, { "wither shockwave", Move.STOMP }, { "flame whirlwind", Move.SPIN }, { "abyssal crescent", Move.SWEEP },
            { "overclock surge", Move.BURST }, { "overclock!", Move.BURST }, { "riposte", Move.THRUST }, { "shoulder bash", Move.THRUST }, { "double strike", Move.DOUBLE },
            { "quicksilver mirror", Move.GUARD }, { "gravity well", Move.CAST }, { "overgrowth", Move.STOMP }, { "guardian beam", Move.POINT }, { "chain lightning", Move.POINT },
            { "inferno nova", Move.BURST }, { "fire nova", Move.BURST }, { "ember blast", Move.UPPER }, { "berserk finisher", Move.FLIP }, { "dust cloud", Move.SPIN },
            { "sandstorm", Move.CAST }, { "excavator", Move.DIG }, { "ore rip", Move.DIG }, { "overheated", Move.SHIVER } };
}
