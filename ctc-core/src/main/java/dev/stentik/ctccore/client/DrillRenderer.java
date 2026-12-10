package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.stentik.ctccore.SeismicDrill;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * 2.9 (Gemini): the 3 x 3 x 4 Create rig over the drill's one block: the steel body standing still and the spiral bit in
 * the middle turning with the drill's speed. (Gemini's models are made at half size, so they are drawn twice as big.)
 */
public class DrillRenderer implements BlockEntityRenderer<SeismicDrill.DrillBE> {
    public DrillRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(SeismicDrill.DrillBE be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(-1, 0, -1);
        pose.scale(2, 2, 2);
        Parts.draw("seismic_drill_body", pose, buffers, light, overlay);
        float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partial;
        float speed = Math.abs(be.getSpeed());
        pose.translate(0.75, 0, 0.75);
        pose.mulPose(Axis.YP.rotationDegrees(time * speed * 0.3f % 360));
        pose.translate(-0.75, 0, -0.75);
        Parts.draw("seismic_drill_bit", pose, buffers, light, overlay);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SeismicDrill.DrillBE be) {
        return new AABB(be.getBlockPos()).inflate(1.5, 0, 1.5).expandTowards(0, 4, 0);
    }
}
