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
    private static final ResourceLocation SIDE = tex("side"), TOP = tex("top"), COIL_ON = tex("coil_on"), COIL_OFF = tex("coil_off");
    private static final ResourceLocation[] FRONT = { tex("front_0"), tex("front_1"), tex("front_2"), tex("front_3") };
    private static final float OUT = 0.004f;
    private static final int FRAMES = 32;   // both coil textures are strips of 32 pictures under each other

    public PowerFurnaceRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    /** 3.6: seen from as far as a chest farm is long; the usual 64 blocks made the band vanish while the furnace was still in view. */
    @Override
    public int getViewDistance() {
        return 128;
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
            if (d != front) continue;
            // the window: a still copper coil with a slow shimmer, or a turning blue one with arcs while it cooks (faster with Amplifiers)
            boolean lit = state.getValue(AbstractFurnaceBlock.LIT);
            double time = be.getLevel().getGameTime() % 96_000 + partial;
            int frame = (int) (time * (lit ? 0.75 + 0.25 * power : 0.4)) % FRAMES;
            quad(pose, buffers, lit ? COIL_ON : COIL_OFF, d, OUT * 2, lit ? LightTexture.FULL_BRIGHT : light(be, d),
                    3 / 16f, 9 / 16f, 13 / 16f, 14 / 16f, frame / (float) FRAMES, (frame + 1) / (float) FRAMES);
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
        quad(pose, buffers, tex, d, out, light, 0, 0, 1, 1, 0, 1);
    }

    /** A picture on side d, x and y from the top left corner of the side (0-1), v0-v1 = the part of the texture's height. */
    private static void quad(PoseStack pose, MultiBufferSource buffers, ResourceLocation tex, Direction d, float out, int light,
                             float x0, float y0, float x1, float y1, float v0, float v1) {
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (d == Direction.UP) pose.mulPose(Axis.XP.rotationDegrees(-90));
        else pose.mulPose(Axis.YP.rotationDegrees(-d.toYRot()));   // the quad below looks south
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        float z = 0.5f + out;
        vertex(v, pose, x0 - 0.5f, 0.5f - y1, z, 0, v1, light);
        vertex(v, pose, x1 - 0.5f, 0.5f - y1, z, 1, v1, light);
        vertex(v, pose, x1 - 0.5f, 0.5f - y0, z, 1, v0, light);
        vertex(v, pose, x0 - 0.5f, 0.5f - y0, z, 0, v0, light);
        pose.popPose();
    }

    private static void vertex(VertexConsumer v, PoseStack pose, float x, float y, float z, float u, float w, int light) {
        v.addVertex(pose.last(), x, y, z).setColor(255, 255, 255, 255).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0, 0, 1);
    }
}
