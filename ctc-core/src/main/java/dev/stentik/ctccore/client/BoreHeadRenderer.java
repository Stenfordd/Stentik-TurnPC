package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stentik.ctccore.BoreHead;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.GeoBone;

/** 3.3: the Tunnel Bore's cutting head, stretched from 13 x 8 to the size of its tunnel; the two big wheels turn against each other. */
public class BoreHeadRenderer extends EntityRenderer<BoreHead> {
    private static final ResourceLocation TEX = CtcCore.id("textures/entity/bore_head.png"), GLOW = CtcCore.id("textures/entity/bore_head_glowmask.png"),
            PIPE = CtcCore.id("textures/entity/bore_pipe.png"), PIPE_GLOW = CtcCore.id("textures/entity/bore_pipe_glow.png");

    public BoreHeadRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(BoreHead e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var model = GeckoLibCache.getBakedModels().get(CtcCore.id("geo/entity/bore_head.geo.json"));
        if (model == null) return;
        float a = Mth.lerp(partial, e.lastAngle, e.angle) * Mth.DEG_TO_RAD;
        model.getBone("rotor_a").ifPresent(b -> b.setRotZ(a));
        model.getBone("rotor_b").ifPresent(b -> b.setRotZ(-a));
        for (int i = 0; i < 6; i++) {
            float s = (i % 2 == 0 ? 3 : -3) * a;
            model.getBone("small_" + i).ifPresent(b -> b.setRotZ(s));
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - e.getYRot()));
        pose.scale(e.wide() / 13f, e.high() / 8f, 1);
        // light from behind the head: in front of it is rock
        for (GeoBone b : model.topLevelBones()) {
            ChipImplants.bone(pose, b, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            ChipImplants.bone(pose, b, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - e.getYRot()));
        lines(e, partial, pose, buffers);
        pose.popPose();
    }

    /** Two pipes under the ceiling from the head back to where the machine started, with light running towards the head. */
    private static void lines(BoreHead e, float partial, PoseStack pose, MultiBufferSource buffers) {
        int len = Math.min(128, e.line());
        if (len < 2) return;
        var back = net.minecraft.core.Direction.fromYRot(e.getYRot()).getOpposite();
        float x = Math.min(1.7f, e.wide() / 2f - 1.6f), y = Math.max(1.4f, e.high() - 1.75f), run = (e.angle + (e.angle - e.lastAngle) * partial) * 0.012f;
        for (int side = -1; side <= 1; side += 2) {
            if (x < 0.3f && side > 0) break;
            var vc = buffers.getBuffer(RenderType.entitySolid(PIPE));
            for (int z = 1; z < len; z++) {
                var at = net.minecraft.core.BlockPos.containing(e.getX() + back.getStepX() * (z + 0.5), e.getY() + y, e.getZ() + back.getStepZ() * (z + 0.5));
                int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(e.level(), at);
                box(pose, vc, side * x, y, z, z + 1, 0.14f, light, 0, 8);
                if (z % 4 == 2) box(pose, vc, side * x, y, z + 0.3f, z + 0.7f, 0.2f, light, 8, 16);
            }
            var glow = buffers.getBuffer(RenderType.eyes(PIPE_GLOW));
            for (float z = len - (run * 4) % 6; z > 1.5f; z -= 6) if (z < len - 0.6f) box(pose, glow, side * x, y, z, z + 0.55f, 0.155f, 0xF000F0, 0, 16);
        }
    }

    private static void box(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, float cx, float cy, float z0, float z1, float r, int light, int v0, int v1) {
        var m = pose.last();
        float a = v0 / 16f, b = v1 / 16f;
        for (int i = 0; i < 4; i++) {   // the four long sides
            double t = Math.PI / 2 * i;
            float nx = (float) Math.cos(t), ny = (float) Math.sin(t), sx = -ny, sy = nx;
            float[][] q = { { nx * r - sx * r, ny * r - sy * r, z0, 0, a }, { nx * r + sx * r, ny * r + sy * r, z0, 0, b }, { nx * r + sx * r, ny * r + sy * r, z1, 1, b }, { nx * r - sx * r, ny * r - sy * r, z1, 1, a } };
            for (float[] p : q) vc.addVertex(m, cx + p[0], cy + p[1], p[2]).setColor(0xFFFFFFFF).setUv(p[3], p[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, nx, ny, 0);
        }
        for (float z : new float[] { z0, z1 }) {
            float n = z == z0 ? -1 : 1;
            float[][] q = { { -r, -r }, { r, -r }, { r, r }, { -r, r } };
            for (int i = 0; i < 4; i++) {
                float[] p = q[n > 0 ? i : 3 - i];
                vc.addVertex(m, cx + p[0], cy + p[1], z).setColor(0xFFFFFFFF).setUv(p[0] > 0 ? 1 : 0, p[1] > 0 ? b : a).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, 0, 0, n);
            }
        }
    }

    /** The light of the tunnel behind the head, a little brighter so that the wheels can be seen. */
    @Override
    protected int getBlockLightLevel(BoreHead e, net.minecraft.core.BlockPos pos) {
        var back = net.minecraft.core.Direction.fromYRot(e.getYRot()).getOpposite();
        int l = 9;
        for (int i = 1; i <= 4; i++) l = Math.max(l, super.getBlockLightLevel(e, pos.relative(back, i).above(Math.min(3, e.high() / 2))));
        return l;
    }

    @Override
    public ResourceLocation getTextureLocation(BoreHead e) {
        return TEX;
    }
}
