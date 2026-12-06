package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.stentik.ctccore.AnomalyCore;
import dev.stentik.ctccore.Rifts;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 2.8: the beam of light over an Anomaly Core that still has runs left, coloured by place. */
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
        BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, partial, 1.0f, be.getLevel().getGameTime(), 2, 320, color, 0.2f, 0.25f);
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
