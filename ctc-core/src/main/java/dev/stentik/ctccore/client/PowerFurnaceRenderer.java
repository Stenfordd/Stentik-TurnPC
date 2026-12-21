package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.PowerLook;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 3.0.1: a Furnace, Smoker or Blast Furnace with a Power Chip wears a brass band and copper coils over its normal block:
 * blue glow while it cooks, one light per Amplifier. The block itself stays vanilla.
 */
public class PowerFurnaceRenderer<T extends AbstractFurnaceBlockEntity> implements BlockEntityRenderer<T> {
    private static final ResourceLocation SIDE = tex("side"), TOP = tex("top"), GLOW = tex("glow");
    private static final ResourceLocation[] FRONT = { tex("front_0"), tex("front_1"), tex("front_2"), tex("front_3") };
    private static final float OUT = 0.004f;

    public PowerFurnaceRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    private static ResourceLocation tex(String name) {
        return CtcCore.id("textures/block/power_furnace_" + name + ".png");
    }

    @Override
    public void render(T be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        int power = PowerLook.power(be.getLevel(), be.getBlockPos());
        BlockState state = be.getBlockState();
        if (power <= 0 || !state.hasProperty(AbstractFurnaceBlock.FACING)) return;
        Direction front = state.getValue(AbstractFurnaceBlock.FACING);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (hidden(be, d)) continue;
            face(pose, buffers, d == front ? FRONT[Math.min(3, power - 1)] : SIDE, d, OUT, light(be, d));
            if (d == front && state.getValue(AbstractFurnaceBlock.LIT)) face(pose, buffers, GLOW, d, OUT * 2, LightTexture.FULL_BRIGHT);
        }
        if (!hidden(be, Direction.UP)) face(pose, buffers, TOP, Direction.UP, OUT, light(be, Direction.UP));
    }

    private static boolean hidden(AbstractFurnaceBlockEntity be, Direction d) {
        var p = be.getBlockPos().relative(d);
        return be.getLevel().getBlockState(p).isSolidRender(be.getLevel(), p);
    }

    /** The furnace is a full block (dark inside), so each side takes the light in front of it. */
    private static int light(AbstractFurnaceBlockEntity be, Direction d) {
        return LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(d));
    }

    private static void face(PoseStack pose, MultiBufferSource buffers, ResourceLocation tex, Direction d, float out, int light) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (d == Direction.UP) pose.mulPose(Axis.XP.rotationDegrees(-90));
        else pose.mulPose(Axis.YP.rotationDegrees(-d.toYRot()));   // the quad below looks south
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        float z = 0.5f + out;
        vertex(v, pose, -0.5f, -0.5f, z, 0, 1, light);
        vertex(v, pose, 0.5f, -0.5f, z, 1, 1, light);
        vertex(v, pose, 0.5f, 0.5f, z, 1, 0, light);
        vertex(v, pose, -0.5f, 0.5f, z, 0, 0, light);
        pose.popPose();
    }

    private static void vertex(VertexConsumer v, PoseStack pose, float x, float y, float z, float u, float w, int light) {
        v.addVertex(pose.last(), x, y, z).setColor(255, 255, 255, 255).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0, 0, 1);
    }
}
