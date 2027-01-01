package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 3.1: guide lines for one player, seen through everything: the way to an anomaly (Seismic Scanner) and the outline of a
 * tunnel (Wall Breacher). Drawn by client/GuideLines.
 */
public final class Guide {
    /** Lines as x1 y1 z1 x2 y2 z2 ..., their thickness in blocks, colour (RGB) and life in ticks. */
    public record Lines(List<Float> points, float width, int color, int ticks) implements CustomPacketPayload {
        public static final Type<Lines> TYPE = new Type<>(CtcCore.id("guide_lines"));
        public static final StreamCodec<ByteBuf, Lines> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(1200)), Lines::points,
                ByteBufCodecs.FLOAT, Lines::width, ByteBufCodecs.INT, Lines::color, ByteBufCodecs.VAR_INT, Lines::ticks, Lines::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private Guide() {
    }

    public static void handle(Lines l, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.GuideLines.show(l));
    }

    private static void line(List<Float> out, double x1, double y1, double z1, double x2, double y2, double z2) {
        for (double d : new double[] { x1, y1, z1, x2, y2, z2 }) out.add((float) d);
    }

    static void beam(ServerPlayer p, Vec3 a, Vec3 b, int color, int ticks) {
        List<Float> pts = new ArrayList<>();
        // in pieces, so a long line stays smooth where it passes the camera
        for (int i = 0; i < 8; i++) {
            Vec3 u = a.lerp(b, i / 8.0), v = a.lerp(b, (i + 1) / 8.0);
            line(pts, u.x, u.y, u.z, v.x, v.y, v.z);
        }
        PacketDistributor.sendToPlayer(p, new Lines(pts, 0.14f, color, ticks));
    }

    public static void boxes(ServerPlayer p, List<AABB> boxes, int color, int ticks) {
        List<Float> o = new ArrayList<>();
        for (AABB b : boxes) {
            for (double y : new double[] { b.minY, b.maxY }) {
                line(o, b.minX, y, b.minZ, b.maxX, y, b.minZ);
                line(o, b.minX, y, b.maxZ, b.maxX, y, b.maxZ);
                line(o, b.minX, y, b.minZ, b.minX, y, b.maxZ);
                line(o, b.maxX, y, b.minZ, b.maxX, y, b.maxZ);
            }
            for (double x : new double[] { b.minX, b.maxX }) for (double z : new double[] { b.minZ, b.maxZ }) line(o, x, b.minY, z, x, b.maxY, z);
        }
        PacketDistributor.sendToPlayer(p, new Lines(o, 0.12f, color, ticks));
    }
}
