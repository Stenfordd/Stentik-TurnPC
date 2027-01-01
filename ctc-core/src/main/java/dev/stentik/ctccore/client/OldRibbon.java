package dev.stentik.ctccore.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Test branch only. */
public final class OldRibbon {
    public static void boxes(net.minecraft.client.renderer.MultiBufferSource.BufferSource bf, org.joml.Matrix4f m, java.util.List<BlockPos> ores, Vec3 cam) {
        var v = bf.getBuffer(GuideLines.Ribbon.TYPE);
        for (BlockPos pos : ores) {
            AABB b = new AABB(pos).inflate(0.01).move(-cam.x, -cam.y, -cam.z);
            double[] xs = { b.minX, b.maxX }, ys = { b.minY, b.maxY }, zs = { b.minZ, b.maxZ };
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
                GuideLines.ribbon(v, m, new Vec3(b.minX, ys[i], zs[j]), new Vec3(b.maxX, ys[i], zs[j]), 0.05f, 0x5FE8E0, 0.95f);
                GuideLines.ribbon(v, m, new Vec3(xs[i], b.minY, zs[j]), new Vec3(xs[i], b.maxY, zs[j]), 0.05f, 0x5FE8E0, 0.95f);
                GuideLines.ribbon(v, m, new Vec3(xs[i], ys[j], b.minZ), new Vec3(xs[i], ys[j], b.maxZ), 0.05f, 0x5FE8E0, 0.95f);
            }
        }
    }
}
