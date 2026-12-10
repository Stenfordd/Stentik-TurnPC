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

/** 2.8: the soft pillar of light over an Anomaly Core that still has runs left, coloured by place. */
public class AnomalyBeamRenderer implements BlockEntityRenderer<AnomalyCore.BE> {
    public AnomalyBeamRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(AnomalyCore.BE be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null || !be.getBlockState().getValue(AnomalyCore.ACTIVE)) return;
        String place = Rifts.place(be.getLevel());
        int color = switch (place == null ? "" : place) {
            case "moon" -> 0xFFB8E4FF;
            case "mars" -> 0xFFFF5A2A;
            case "venus" -> 0xFFD6FF3A;
            case "mercury" -> 0xFFFFA62A;
            case "end" -> 0xFFC04AFF;
            default -> 0xFF3AFFD6;
        };
        // Phase 3 (Gemini): a soft, see-through pillar instead of the hard beacon beam: a thin core and a wide slowly
        // turning aura, both fading out on the way up
        float time = (be.getLevel().getGameTime() % 4000) + partial;
        VertexConsumer vc = buffers.getBuffer(RenderType.beaconBeam(BeaconRenderer.BEAM_LOCATION, true));
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        prism(pose, vc, color, 0.18f, 1, 64, 0.32f, time * 0.02f, time * -0.05f);
        prism(pose, vc, color, 0.45f, 1, 48, 0.12f, time * 0.0035f, time * -0.02f);
        pose.popPose();
    }

    /** Four sides of a turning pillar, alpha going from {@code alpha} at the bottom to nothing at the top. */
    private static void prism(PoseStack pose, VertexConsumer vc, int color, float r, float y0, float y1, float alpha, float turn, float scroll) {
        float cr = (color >> 16 & 255) / 255f, cg = (color >> 8 & 255) / 255f, cb = (color & 255) / 255f;
        PoseStack.Pose last = pose.last();
        float v0 = scroll, v1 = scroll + (y1 - y0) / 8f;
        for (int i = 0; i < 4; i++) {
            double a = turn + i * Math.PI / 2, b = a + Math.PI / 2;
            float x1 = (float) Math.cos(a) * r * 1.414f, z1 = (float) Math.sin(a) * r * 1.414f;
            float x2 = (float) Math.cos(b) * r * 1.414f, z2 = (float) Math.sin(b) * r * 1.414f;
            vc.addVertex(last, x1, y0, z1).setColor(cr, cg, cb, alpha).setUv(0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
            vc.addVertex(last, x1, y1, z1).setColor(cr, cg, cb, 0f).setUv(0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
            vc.addVertex(last, x2, y1, z2).setColor(cr, cg, cb, 0f).setUv(1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
            vc.addVertex(last, x2, y0, z2).setColor(cr, cg, cb, alpha).setUv(1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(AnomalyCore.BE be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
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
