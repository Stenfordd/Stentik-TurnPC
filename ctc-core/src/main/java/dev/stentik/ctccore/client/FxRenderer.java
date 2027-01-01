package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Fx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** 2.8: draws the Fx shapes as glowing additive geometry (rings, domes, vortexes, beams, bolts, crescents). */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class FxRenderer {
    private static final List<Live> LIVE = new ArrayList<>();

    private record Live(Fx.Shot s, long born) {
    }

    private FxRenderer() {
    }

    public static void add(Fx.Shot s) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || LIVE.size() > 256) return;
        LIVE.add(new Live(s, mc.level.getGameTime()));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) {
            LIVE.clear();
            return;
        }
        long now = mc.level.getGameTime();
        LIVE.removeIf(l -> now - l.born > l.s.ticks() || now < l.born);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LIVE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer v = buf.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        long now = mc.level.getGameTime();
        for (Live l : LIVE) {
            float age = now - l.born + partial, t = Math.min(1f, age / Math.max(1, l.s.ticks()));
            draw(v, m, l.s, t, age, cam);
        }
        buf.endBatch(RenderType.lightning());
        pose.popPose();
    }

    // ------------------------------------------------------------------ shapes

    private static void draw(VertexConsumer v, Matrix4f m, Fx.Shot s, float t, float age, Vec3 cam) {
        int c = s.color();
        float fade = (1 - t) * (1 - t);
        Vector3f a = new Vector3f(s.ax(), s.ay(), s.az()), b = new Vector3f(s.bx(), s.by(), s.bz());
        float size = s.size();
        switch (Fx.Shape.values()[Math.min(Fx.Shape.values().length - 1, s.shape())]) {
            case RING -> ring(v, m, a, size * easeOut(t), Math.max(0.15f, size * 0.28f * (1 - t)), c, fade);
            case IMPLODE -> ring(v, m, a, size * (1 - easeOut(t)) + 0.2f, Math.max(0.15f, size * 0.2f), c, fade * 0.9f + 0.1f * t);
            case SPHERE -> sphere(v, m, a, size * easeOut(t), c, 0.35f * fade);
            case SHIELD -> sphere(v, m, a, size * (0.9f + 0.1f * easeOut(t)), c, 0.45f * fade);
            case VORTEX -> vortex(v, m, a, size, age, c, Math.min(1, (1 - t) * 3) * Math.min(1, t * 6));
            case BEAM -> {
                ribbon(v, m, a, b, size * (1 - t * 0.6f), c, fade, cam);
                ribbon(v, m, a, b, size * 0.35f * (1 - t * 0.6f), 0xFFFFFFFF, fade, cam);
            }
            case BOLT, PILLAR -> {
                Vector3f from = s.shape() == Fx.Shape.PILLAR.ordinal() ? new Vector3f(a).add(0, size * 12, 0) : a;
                bolt(v, m, from, a == from ? b : a, size, c, fade, s.seed() + (int) (age / 2), cam);
            }
            case ARC -> arc(v, m, a, b, size, t, c, fade);
        }
    }

    private static float easeOut(float t) {
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    private static void vert(VertexConsumer v, Matrix4f m, float x, float y, float z, int c, float alpha) {
        int al = Math.max(0, Math.min(255, (int) (((c >>> 24) & 0xFF) * alpha)));
        v.addVertex(m, x, y, z).setColor((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, al);
    }

    /** Both windings so it shows from both sides. */
    private static void quad(VertexConsumer v, Matrix4f m, Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, int c, float a0, float a1) {
        vert(v, m, p0.x, p0.y, p0.z, c, a0);
        vert(v, m, p1.x, p1.y, p1.z, c, a0);
        vert(v, m, p2.x, p2.y, p2.z, c, a1);
        vert(v, m, p3.x, p3.y, p3.z, c, a1);
        vert(v, m, p3.x, p3.y, p3.z, c, a1);
        vert(v, m, p2.x, p2.y, p2.z, c, a1);
        vert(v, m, p1.x, p1.y, p1.z, c, a0);
        vert(v, m, p0.x, p0.y, p0.z, c, a0);
    }

    /** A flat glowing ring on the ground: bright in the middle of its width, soft at both edges. */
    private static void ring(VertexConsumer v, Matrix4f m, Vector3f c0, float r, float w, int c, float alpha) {
        int n = 56;
        float y = c0.y + 0.06f;
        for (int i = 0; i < n; i++) {
            double a1 = i * Math.PI * 2 / n, a2 = (i + 1) * Math.PI * 2 / n;
            float[] rs = { Math.max(0, r - w), r, r + w * 0.5f };
            for (int k = 0; k < 2; k++) {
                float ri = rs[k], ro = rs[k + 1];
                Vector3f p0 = new Vector3f(c0.x + (float) Math.cos(a1) * ri, y, c0.z + (float) Math.sin(a1) * ri);
                Vector3f p1 = new Vector3f(c0.x + (float) Math.cos(a2) * ri, y, c0.z + (float) Math.sin(a2) * ri);
                Vector3f p2 = new Vector3f(c0.x + (float) Math.cos(a2) * ro, y, c0.z + (float) Math.sin(a2) * ro);
                Vector3f p3 = new Vector3f(c0.x + (float) Math.cos(a1) * ro, y, c0.z + (float) Math.sin(a1) * ro);
                quad(v, m, p0, p1, p2, p3, c, k == 0 ? 0 : alpha, k == 0 ? alpha : 0);
            }
        }
    }

    private static void sphere(VertexConsumer v, Matrix4f m, Vector3f c0, float r, int c, float alpha) {
        int lat = 10, lon = 18;
        for (int i = 0; i < lat; i++)
            for (int j = 0; j < lon; j++) {
                Vector3f[] p = new Vector3f[4];
                int[][] ij = { { i, j }, { i, j + 1 }, { i + 1, j + 1 }, { i + 1, j } };
                for (int k = 0; k < 4; k++) {
                    double th = Math.PI * ij[k][0] / lat, ph = Math.PI * 2 * ij[k][1] / lon;
                    p[k] = new Vector3f(c0.x + (float) (Math.sin(th) * Math.cos(ph) * r), c0.y + (float) (Math.cos(th) * r),
                            c0.z + (float) (Math.sin(th) * Math.sin(ph) * r));
                }
                float band = (i % 2 == 0 ? 1f : 0.6f) * alpha;
                quad(v, m, p[0], p[1], p[2], p[3], c, band, band);
            }
    }

    /** Spiral ribbons rising and turning around a point (whirlwinds, sandstorms, gravity wells). */
    private static void vortex(VertexConsumer v, Matrix4f m, Vector3f c0, float r, float age, int c, float alpha) {
        int arms = 4, seg = 20;
        float h = r * 1.3f;
        for (int a = 0; a < arms; a++)
            for (int i = 0; i < seg; i++) {
                float f0 = i / (float) seg, f1 = (i + 1) / (float) seg;
                double ang0 = age * 0.45 + a * Math.PI * 2 / arms + f0 * Math.PI * 2.2, ang1 = age * 0.45 + a * Math.PI * 2 / arms + f1 * Math.PI * 2.2;
                float r0 = r * (0.35f + 0.65f * f0), r1 = r * (0.35f + 0.65f * f1), w = 0.25f + 0.3f * f0;
                Vector3f p0 = new Vector3f(c0.x + (float) Math.cos(ang0) * r0, c0.y + h * f0, c0.z + (float) Math.sin(ang0) * r0);
                Vector3f p1 = new Vector3f(c0.x + (float) Math.cos(ang1) * r1, c0.y + h * f1, c0.z + (float) Math.sin(ang1) * r1);
                Vector3f p2 = new Vector3f(p1).add(0, w, 0), p3 = new Vector3f(p0).add(0, w, 0);
                float al = alpha * (0.35f + 0.65f * (float) Math.sin(f0 * Math.PI));
                quad(v, m, p0, p1, p2, p3, c, al, al * 0.3f);
            }
    }

    /** A camera-facing strip from a to b. */
    private static void ribbon(VertexConsumer v, Matrix4f m, Vector3f a, Vector3f b, float w, int c, float alpha, Vec3 cam) {
        Vector3f d = new Vector3f(b).sub(a);
        Vector3f toCam = new Vector3f((float) cam.x, (float) cam.y, (float) cam.z).sub(a);
        Vector3f side = new Vector3f(d).cross(toCam);
        if (side.lengthSquared() < 1e-6) side.set(0, 1, 0);
        side.normalize(w / 2);
        quad(v, m, new Vector3f(a).add(side), new Vector3f(b).add(side), new Vector3f(b).sub(side), new Vector3f(a).sub(side), c, alpha, alpha);
    }

    private static void bolt(VertexConsumer v, Matrix4f m, Vector3f a, Vector3f b, float size, int c, float alpha, int seed, Vec3 cam) {
        Random r = new Random(seed);
        int n = Math.max(4, (int) (a.distance(b) * 1.6f));
        Vector3f prev = new Vector3f(a);
        float jit = 0.35f * size;
        for (int i = 1; i <= n; i++) {
            Vector3f p = new Vector3f(a).lerp(b, i / (float) n);
            if (i < n) p.add((r.nextFloat() - 0.5f) * jit * 2, (r.nextFloat() - 0.5f) * jit * 2, (r.nextFloat() - 0.5f) * jit * 2);
            ribbon(v, m, prev, p, 0.5f * size, c, alpha * 0.5f, cam);
            ribbon(v, m, prev, p, 0.12f * size, 0xFFFFFFFF, alpha, cam);
            prev = p;
        }
    }

    /** A crescent slash flying forward from a along direction b. */
    private static void arc(VertexConsumer v, Matrix4f m, Vector3f a, Vector3f dir, float r, float t, int c, float alpha) {
        Vector3f f = new Vector3f(dir.x, 0, dir.z);
        if (f.lengthSquared() < 1e-6) f.set(0, 0, 1);
        f.normalize();
        Vector3f side = new Vector3f(-f.z, 0, f.x);
        Vector3f center = new Vector3f(a).add(new Vector3f(f).mul(r * 1.5f * t));
        int n = 24;
        for (int i = 0; i < n; i++) {
            float u0 = -1 + 2f * i / n, u1 = -1 + 2f * (i + 1) / n;
            double a0 = u0 * 1.2, a1 = u1 * 1.2;
            float w0 = 0.45f * r * (1 - u0 * u0) + 0.02f, w1 = 0.45f * r * (1 - u1 * u1) + 0.02f;
            Vector3f o0 = new Vector3f(center).add(new Vector3f(f).mul((float) Math.cos(a0) * r)).add(new Vector3f(side).mul((float) Math.sin(a0) * r));
            Vector3f o1 = new Vector3f(center).add(new Vector3f(f).mul((float) Math.cos(a1) * r)).add(new Vector3f(side).mul((float) Math.sin(a1) * r));
            Vector3f i0 = new Vector3f(o0).sub(new Vector3f(f).mul(w0)), i1 = new Vector3f(o1).sub(new Vector3f(f).mul(w1));
            quad(v, m, i0, i1, o1, o0, c, alpha * 0.15f, alpha);
        }
    }
}
