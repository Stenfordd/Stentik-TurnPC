package dev.stentik.ctccore;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 2.8 shaped effects: glowing rings, domes, vortexes, beams, lightning bolts, crescents and pillars drawn by the client
 * (client/FxRenderer) as real geometry instead of particles; plus the HUD bursts and charge rings (client/ChipHud) and
 * a camera shake.
 */
public final class Fx {
    public enum Shape { RING, SPHERE, VORTEX, BEAM, BOLT, ARC, SHIELD, PILLAR, IMPLODE }

    private Fx() {
    }

    /** A shape between/at a and b (b = direction or end point depending on the shape), size in blocks, ARGB colour, life in ticks. */
    public record Shot(int shape, float ax, float ay, float az, float bx, float by, float bz, float size, int color, int ticks, int seed)
            implements CustomPacketPayload {
        public static final Type<Shot> TYPE = new Type<>(CtcCore.id("fx_shot"));
        public static final StreamCodec<ByteBuf, Shot> CODEC = new StreamCodec<>() {
            @Override
            public Shot decode(ByteBuf b) {
                return new Shot(b.readByte(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
                        b.readFloat(), b.readInt(), b.readShort(), b.readInt());
            }

            @Override
            public void encode(ByteBuf b, Shot s) {
                b.writeByte(s.shape);
                b.writeFloat(s.ax).writeFloat(s.ay).writeFloat(s.az).writeFloat(s.bx).writeFloat(s.by).writeFloat(s.bz);
                b.writeFloat(s.size).writeInt(s.color).writeShort(s.ticks).writeInt(s.seed);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** HUD: a charge ring (stacks of max) or, with stacks < 0, a burst (the big pop when the thing fires). Shake in tenths. */
    public record Hud(String chip, String label, int stacks, int max, int color, int shake) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(CtcCore.id("fx_hud"));
        public static final StreamCodec<ByteBuf, Hud> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Hud::chip,
                ByteBufCodecs.STRING_UTF8, Hud::label, ByteBufCodecs.VAR_INT, Hud::stacks, ByteBufCodecs.VAR_INT, Hud::max,
                ByteBufCodecs.INT, Hud::color, ByteBufCodecs.VAR_INT, Hud::shake, Hud::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handleShot(Shot s, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.FxRenderer.add(s));
    }

    public static void handleHud(Hud h, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.ChipHud.add(h));
    }

    // ------------------------------------------------------------------ server helpers

    public static void shot(ServerLevel l, Shape shape, Vec3 a, Vec3 b, float size, int color, int ticks) {
        Shot s = new Shot(shape.ordinal(), (float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, size, color, ticks,
                l.random.nextInt());
        PacketDistributor.sendToPlayersNear(l, null, a.x, a.y, a.z, 96, s);
    }

    public static void at(ServerLevel l, Shape shape, Vec3 a, float size, int color, int ticks) {
        shot(l, shape, a, new Vec3(0, 1, 0), size, color, ticks);
    }

    public static void charge(net.minecraft.world.entity.player.Player p, ChipType chip, String label, int stacks, int max, int color) {
        if (p instanceof ServerPlayer sp) PacketDistributor.sendToPlayer(sp, new Hud(chip == null ? "" : chip.id, label, stacks, max, color, 0));
    }

    public static void burst(net.minecraft.world.entity.player.Player p, ChipType chip, String label, int color, int shake) {
        if (!(p instanceof ServerPlayer sp)) return;
        PacketDistributor.sendToPlayer(sp, new Hud(chip == null ? "" : chip.id, label, -1, 0, color, shake));
        PlayerMoves.Move move = PlayerMoves.of(label);
        if (move != null) PlayerMoves.play(sp, move);   // 3.3
    }
}
