package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Guide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** 3.1: draws the {@link Guide} lines as flat ribbons turned to the camera, through walls. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class GuideLines {
    private record Live(Guide.Lines l, long until, long born) {
    }

    private static final List<Live> LIVE = new ArrayList<>();

    private GuideLines() {
    }

    /** New lines of the same thickness take the place of the old ones (a new scan, a new outline). */
    public static void show(Guide.Lines l) {
        long now = System.currentTimeMillis();
        LIVE.removeIf(x -> x.l.width() == l.width());
        if (l.ticks() > 0) LIVE.add(new Live(l, now + l.ticks() * 50L, now));
    }

    static final class Ribbon extends RenderType {
        static final RenderType TYPE = create("ctccore_guide", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, true,
                CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                        .setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private Ribbon(String n, VertexFormat f, VertexFormat.Mode m, int b, boolean c, boolean d, Runnable a, Runnable e) {
            super(n, f, m, b, c, d, a, e);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LIVE.isEmpty()) return;
        long now = System.currentTimeMillis();
        var mc = Minecraft.getInstance();
        if (mc.level == null) LIVE.clear();
        LIVE.removeIf(l -> now > l.until);
        if (LIVE.isEmpty()) return;
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        VertexConsumer v = buf.getBuffer(Ribbon.TYPE);
        Matrix4f m = pose.last().pose();
        for (Live l : LIVE) {
            float fade = Math.min(1, Math.min((now - l.born) / 250f, (l.until - now) / 1500f));
            float pulse = 0.75f + 0.2f * (float) Math.sin(now / 180.0);
            List<Float> p = l.l.points();
            for (int i = 0; i + 5 < p.size(); i += 6) {
                Vec3 a = new Vec3(p.get(i), p.get(i + 1), p.get(i + 2)).subtract(cam), b = new Vec3(p.get(i + 3), p.get(i + 4), p.get(i + 5)).subtract(cam);
                ribbon(v, m, a, b, l.l.width() * 1.7f, l.l.color(), 0.35f * fade);
                ribbon(v, m, a, b, l.l.width(), l.l.color(), pulse * fade);
            }
        }
        buf.endBatch(Ribbon.TYPE);
    }

    private static void ribbon(VertexConsumer v, Matrix4f m, Vec3 a, Vec3 b, float width, int color, float alpha) {
        Vec3 mid = a.add(b).scale(0.5), side = b.subtract(a).cross(mid);
        if (side.lengthSqr() < 1e-8) return;
        // never thinner than a few pixels, however far away it is
        side = side.normalize().scale(Math.max(width, mid.length() * 0.004) / 2);
        int al = (int) (Math.max(0, Math.min(1, alpha)) * 255), r = color >> 16 & 255, g = color >> 8 & 255, bl = color & 255;
        for (Vec3 p : new Vec3[] { a.subtract(side), a.add(side), b.add(side), b.subtract(side) })
            v.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, bl, al);
    }
}
