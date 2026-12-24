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
    private static final ResourceLocation TEX = CtcCore.id("textures/entity/bore_head.png"), GLOW = CtcCore.id("textures/entity/bore_head_glowmask.png");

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
