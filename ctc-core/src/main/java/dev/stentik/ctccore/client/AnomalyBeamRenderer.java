package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.stentik.ctccore.AnomalyCore;
import dev.stentik.ctccore.Rifts;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 2.8: the soft pillar of light over an Anomaly Core that still has runs left, coloured by its ore. */
public class AnomalyBeamRenderer implements BlockEntityRenderer<AnomalyCore.BE> {
    public AnomalyBeamRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(AnomalyCore.BE be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null || !be.getBlockState().getValue(AnomalyCore.ACTIVE)) return;
        String place = Rifts.place(be.getLevel());
        // Phase 3B (Gemini): a soft see-through pillar from Gemini's beam textures: a narrow core and a wider aura turning the
        // other way, tinted per place, fading out towards the top
        // 3.1: the colour of the ore under it (the place's colour until the server has said which)
        int color = be.ore != null ? be.ore.color : switch (place == null ? "" : place) {
            case "moon" -> 0x9FC4FF;
            case "mars" -> 0xFF8A4C;
            case "venus" -> 0x9BE04A;
            case "mercury" -> 0xFFD84A;
            case "end" -> 0xB46BFF;
            default -> 0x6FE3FF;
        };
        float time = (be.getLevel().getGameTime() % 24000) + partial;
        float pulse = 0.30f + 0.06f * (float) Math.sin(time * 0.08f);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        prism(pose, buffers.getBuffer(RenderType.beaconBeam(CORE, true)), color, 0.24f, 1, 96, 0.78f, 0, time * -0.045f);
        prism(pose, buffers.getBuffer(RenderType.beaconBeam(AURA, true)), color, 0.58f, 1, 80, pulse, (float) Math.toRadians(-time * 1.4f), time * -0.022f);
        pose.popPose();
    }

    private static final net.minecraft.resources.ResourceLocation CORE = dev.stentik.ctccore.CtcCore.id("textures/entity/anomaly_beam_core.png"),
            AURA = dev.stentik.ctccore.CtcCore.id("textures/entity/anomaly_beam_aura.png");

    /** An 8-sided turning pillar; full {@code alpha} in the lower 60 %, then fading to nothing at the top. */
    private static void prism(PoseStack pose, VertexConsumer vc, int color, float r, float y0, float y1, float alpha, float turn, float scroll) {
        float yf = y0 + (y1 - y0) * 0.6f;
        side(pose, vc, color, r, y0, yf, alpha, alpha, turn, scroll);
        side(pose, vc, color, r, yf, y1, alpha, 0, turn, scroll + (yf - y0) / 16f);
    }

    private static void side(PoseStack pose, VertexConsumer vc, int color, float r, float y0, float y1, float a0, float a1, float turn, float scroll) {
        float cr = (color >> 16 & 255) / 255f, cg = (color >> 8 & 255) / 255f, cb = (color & 255) / 255f;
        PoseStack.Pose last = pose.last();
        float v0 = scroll, v1 = scroll + (y1 - y0) / 16f;
        for (int i = 0; i < 8; i++) {
            double a = turn + i * Math.PI / 4, b = a + Math.PI / 4;
            float x1 = (float) Math.cos(a) * r, z1 = (float) Math.sin(a) * r, x2 = (float) Math.cos(b) * r, z2 = (float) Math.sin(b) * r;
            float u0 = i / 8f, u1 = (i + 1) / 8f;
            vc.addVertex(last, x1, y0, z1).setColor(cr, cg, cb, a0).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
            vc.addVertex(last, x1, y1, z1).setColor(cr, cg, cb, a1).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
            vc.addVertex(last, x2, y1, z2).setColor(cr, cg, cb, a1).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
            vc.addVertex(last, x2, y0, z2).setColor(cr, cg, cb, a0).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(AnomalyCore.BE be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    @Override
    public boolean shouldRender(AnomalyCore.BE be, Vec3 camera) {
        return Vec3.atCenterOf(be.getBlockPos()).multiply(1, 0, 1).closerThan(camera.multiply(1, 0, 1), getViewDistance());
    }

    @Override
    public AABB getRenderBoundingBox(AnomalyCore.BE be) {
        return AABB.INFINITE;
    }
}
