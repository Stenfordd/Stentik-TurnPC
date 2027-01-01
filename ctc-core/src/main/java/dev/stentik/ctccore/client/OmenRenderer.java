package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Omen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** 3.3: the marks of {@link Omen} on the ground: a soft fill, a second one that grows until the hit, and a bright edge. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class OmenRenderer {
    private record Live(Omen.Mark m, long born) {}

    private static final List<Live> LIVE = new ArrayList<>();

    private OmenRenderer() {
    }

    public static void add(Omen.Mark m) {
        var mc = Minecraft.getInstance();
        if (mc.level != null && LIVE.size() < 200) LIVE.add(new Live(m, mc.level.getGameTime()));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) LIVE.clear();
        else LIVE.removeIf(l -> mc.level.getGameTime() - l.born > l.m.life() + 3 || mc.level.getGameTime() < l.born);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != Through.stage() || LIVE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        MultiBufferSource.BufferSource buf = Through.buffers();
        Matrix4f m = pose.last().pose();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (int pass = 0; pass < 2; pass++) {   // fills first, then the edges glow over them
            RenderType type = pass == 0 ? RenderType.debugQuads() : RenderType.lightning();
            VertexConsumer v = buf.getBuffer(type);
            float y = 0.03f;
            for (Live l : LIVE) {
                float age = mc.level.getGameTime() - l.born + partial;
                Entity f = l.m.follow() < 0 ? null : mc.level.getEntity(l.m.follow());
                Vec3 at = f == null ? new Vec3(l.m.x(), l.m.y(), l.m.z()) : new Vec3(Mth.lerp(partial, f.xo, f.getX()), l.m.y(), Mth.lerp(partial, f.zo, f.getZ()));
                draw(v, m, l.m, at.add(0, y + pass * 0.02f, 0), age, pass);   // the edge a little higher, or the two tear
                y += 0.004f;
                if (y > 0.12f) y = 0.03f;
            }
            buf.endBatch(type);
        }
        pose.popPose();
    }

    private static void draw(VertexConsumer v, Matrix4f m, Omen.Mark k, Vec3 o, float age, int pass) {
        float t = Mth.clamp(age / Math.max(1, k.warn()), 0, 1), in = Mth.clamp(age / 4, 0, 1), after = Mth.clamp((age - k.life()) / 3, 0, 1);
        int c = k.color() & 0xFFFFFF;
        float edge = (0.75f + 0.25f * Mth.sin(age * 0.6f)) * in * (1 - after), fill = 0.17f * in * (1 - after), grow = 0.27f * (1 - after);
        if (t >= 1) grow = 0.6f * (1 - after);
        float yaw = k.yaw() * Mth.DEG_TO_RAD;
        switch (k.kind()) {
            case CIRCLE -> {
                if (pass == 0) {
                    ring(v, m, o, 0, k.a(), 0, Mth.TWO_PI, c, fill);
                    ring(v, m, o, 0, k.a() * t, 0, Mth.TWO_PI, c, grow);
                } else ring(v, m, o, k.a() - 0.16f, k.a(), 0, Mth.TWO_PI, c, edge);
            }
            case DONUT -> {
                if (pass == 0) {
                    ring(v, m, o, k.a(), k.b(), 0, Mth.TWO_PI, c, fill);
                    ring(v, m, o, k.b() - (k.b() - k.a()) * t, k.b(), 0, Mth.TWO_PI, c, grow);
                    ring(v, m, o, k.a() * 0.86f, k.a() * 0.96f, 0, Mth.TWO_PI, Omen.SAFE & 0xFFFFFF, 0.5f * in * (1 - after));
                } else {
                    ring(v, m, o, k.a(), k.a() + 0.18f, 0, Mth.TWO_PI, c, edge);
                    ring(v, m, o, k.b() - 0.16f, k.b(), 0, Mth.TWO_PI, c, edge);
                }
            }
            case CONE -> {
                float h = k.b() * Mth.DEG_TO_RAD, a0 = yaw + Mth.HALF_PI - h, a1 = yaw + Mth.HALF_PI + h;
                if (pass == 0) {
                    ring(v, m, o, 0, k.a(), a0, a1, c, fill);
                    ring(v, m, o, 0, k.a() * t, a0, a1, c, grow);
                } else {
                    ring(v, m, o, k.a() - 0.16f, k.a(), a0, a1, c, edge);
                    if (k.b() < 179) for (float a : new float[] { a0, a1 }) strip(v, m, o, a, 0, k.a(), 0.16f, c, edge);
                }
            }
            case LINE -> {
                float a = yaw + Mth.HALF_PI;
                if (pass == 0) {
                    strip(v, m, o, a, 0, k.a(), k.b(), c, fill);
                    strip(v, m, o, a, 0, k.a(), k.b() * t, c, grow);
                } else for (int s = -1; s <= 1; s += 2) {
                    Vec3 side = o.add(-Mth.sin(a) * k.b() / 2 * s, 0, Mth.cos(a) * k.b() / 2 * s);
                    strip(v, m, side, a, 0, k.a(), 0.16f, c, edge);
                }
            }
            case WAVE -> {
                float r = k.front(age - k.warn());
                if (age < k.warn()) {
                    if (pass == 1) for (int i = 1; i <= 3; i++) ring(v, m, o, i * 1.6f * t, i * 1.6f * t + 0.12f, 0, Mth.TWO_PI, c, edge / i);
                    return;
                }
                if (pass == 0) {
                    ring(v, m, o, Math.max(0, r - 1.6f), r, 0, Mth.TWO_PI, c, 0.45f * (1 - after));
                    wall(v, m, o, r, 0.75f, c, 0.7f * (1 - after));
                } else {
                    ring(v, m, o, r - 0.15f, r + 0.15f, 0, Mth.TWO_PI, c, 1 - after);
                    wall(v, m, o, r, 0.9f, c, 0.8f * (1 - after));
                }
            }
        }
    }

    private static void vert(VertexConsumer v, Matrix4f m, double x, double y, double z, int c, float a) {
        v.addVertex(m, (float) x, (float) y, (float) z).setColor(c >> 16 & 255, c >> 8 & 255, c & 255, Mth.clamp((int) (a * 255), 0, 255));
    }

    /** Both windings: the lightning type hides back faces. */
    private static void quad(VertexConsumer v, Matrix4f m, double[] p, int c, float a0, float a1) {
        for (int i : new int[] { 0, 1, 2, 3, 3, 2, 1, 0 }) vert(v, m, p[i * 3], p[i * 3 + 1], p[i * 3 + 2], c, i < 2 ? a0 : a1);
    }

    private static void ring(VertexConsumer v, Matrix4f m, Vec3 o, float r0, float r1, float a0, float a1, int c, float alpha) {
        if (r1 <= r0 || alpha <= 0.004f) return;
        int n = Math.max(6, (int) ((a1 - a0) * Math.max(4, Math.min(12, r1))));
        for (int i = 0; i < n; i++) {
            float p = a0 + (a1 - a0) * i / n, q = a0 + (a1 - a0) * (i + 1) / n;
            quad(v, m, new double[] { o.x + Mth.cos(p) * r0, o.y, o.z + Mth.sin(p) * r0, o.x + Mth.cos(q) * r0, o.y, o.z + Mth.sin(q) * r0,
                    o.x + Mth.cos(q) * r1, o.y, o.z + Mth.sin(q) * r1, o.x + Mth.cos(p) * r1, o.y, o.z + Mth.sin(p) * r1 }, c, alpha, alpha);
        }
    }

    private static void strip(VertexConsumer v, Matrix4f m, Vec3 o, float a, float from, float to, float w, int c, float alpha) {
        double dx = Mth.cos(a), dz = Mth.sin(a), sx = -dz * w / 2, sz = dx * w / 2;
        quad(v, m, new double[] { o.x + dx * from + sx, o.y, o.z + dz * from + sz, o.x + dx * from - sx, o.y, o.z + dz * from - sz,
                o.x + dx * to - sx, o.y, o.z + dz * to - sz, o.x + dx * to + sx, o.y, o.z + dz * to + sz }, c, alpha, alpha);
    }

    private static void wall(VertexConsumer v, Matrix4f m, Vec3 o, float r, float h, int c, float alpha) {
        int n = Math.max(24, (int) (r * 5));
        for (int i = 0; i < n; i++) {
            float p = Mth.TWO_PI * i / n, q = Mth.TWO_PI * (i + 1) / n, lift = h * (0.8f + 0.2f * Mth.sin(i * 1.7f));
            quad(v, m, new double[] { o.x + Mth.cos(p) * r, o.y, o.z + Mth.sin(p) * r, o.x + Mth.cos(q) * r, o.y, o.z + Mth.sin(q) * r,
                    o.x + Mth.cos(q) * r, o.y + lift, o.z + Mth.sin(q) * r, o.x + Mth.cos(p) * r, o.y + lift, o.z + Mth.sin(p) * r }, c, alpha, 0);
        }
    }
}
