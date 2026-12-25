package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.stentik.ctccore.RiftTrophy;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * 2.9 (Gemini): the Rift Trophy on the shelf: the base stands still, the crystal floats and turns slowly, the two shards
 * circle it the other way, all in the colours of the place it was won.
 */
public class TrophyRenderer implements BlockEntityRenderer<RiftTrophy.BE> {
    public TrophyRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(RiftTrophy.BE be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        String p = be.place == null ? "wilds" : be.place;
        if (!java.util.List.of(Parts.PLACES).contains(p)) p = "wilds";
        float t = (be.getLevel() == null ? 0 : be.getLevel().getGameTime() % 72000) + partial;
        Parts.draw("rift_trophy_" + p + "_base", pose, buffers, light, overlay);
        if (p.equals("throne")) {   // 3.5: his mask looks at you, the broken ring turns behind it
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot()));
            pose.translate(-0.5, 0, -0.5);
            Parts.draw("rift_trophy_throne_crystal", pose, buffers, 0xF000F0, overlay);
            pose.translate(0.5, 0.625, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(t * 0.6f));
            pose.translate(-0.5, -0.625, 0);
            Parts.draw("rift_trophy_throne_shards", pose, buffers, 0xF000F0, overlay);
            pose.popPose();
            return;
        }
        pose.pushPose();
        pose.translate(0.5, Math.sin(t * 0.08) * 0.045, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(t * 1.2f));
        pose.translate(-0.5, 0, -0.5);
        Parts.draw("rift_trophy_" + p + "_crystal", pose, buffers, 0xF000F0, overlay);
        pose.popPose();
        pose.pushPose();
        pose.translate(0.5, Math.sin(t * 0.11 + 1.5) * 0.035, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-t * 2.4f));
        pose.translate(-0.5, 0, -0.5);
        Parts.draw("rift_trophy_" + p + "_shards", pose, buffers, 0xF000F0, overlay);
        pose.popPose();
    }
}
