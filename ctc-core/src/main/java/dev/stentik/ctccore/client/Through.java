package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * For everything drawn into the world after the particles. With a shader pack on, Iris swaps the game's buffers for its own
 * and ignores endBatch(type), so what was put there came out a frame later, in the dark part of the picture, or never.
 * These buffers are ours and are drawn the moment endBatch is called.
 */
public final class Through {
    public static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 16));

    private Through() {
    }

    /** A box of ribbons, seen through walls. The box is relative to the camera. */
    public static void box(Matrix4f m, AABB b, float width, int rgb, float alpha) {
        VertexConsumer v = BUFFERS.getBuffer(GuideLines.Ribbon.TYPE);
        double[] xs = { b.minX, b.maxX }, ys = { b.minY, b.maxY }, zs = { b.minZ, b.maxZ };
        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
            GuideLines.ribbon(v, m, new Vec3(b.minX, ys[i], zs[j]), new Vec3(b.maxX, ys[i], zs[j]), width, rgb, alpha);
            GuideLines.ribbon(v, m, new Vec3(xs[i], b.minY, zs[j]), new Vec3(xs[i], b.maxY, zs[j]), width, rgb, alpha);
            GuideLines.ribbon(v, m, new Vec3(xs[i], ys[j], b.minZ), new Vec3(xs[i], ys[j], b.maxZ), width, rgb, alpha);
        }
    }

    public static void draw() {
        BUFFERS.endBatch();
    }
}
