package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.model.WitherBossModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

/**
 * 2.8 Phase 3B (Gemini): the vanilla Wither keeps its model and wears a 3D chip overlay: an Ember furnace and Acid
 * ampoules on the ribcage, crowns on the three skulls, and below half health the turning Kinetic halo of its third chip.
 */
public class WitherOverlay<M extends WitherBossModel<WitherBoss>> extends RenderLayer<WitherBoss, M> {
    private static final ResourceLocation GEO = CtcCore.id("geo/entity/wither_chip_overlay.geo.json"),
            TEX = CtcCore.id("textures/entity/wither_chip_overlay.png"), GLOW = CtcCore.id("textures/entity/wither_chip_overlay_glowmask.png");

    public WitherOverlay(RenderLayerParent<WitherBoss, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, WitherBoss w, float limb, float limbAmount, float partial, float age,
            float headYaw, float headPitch) {
        if (w.isInvisible()) return;
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(GEO);
        if (model == null) return;
        ModelPart root = getParentModel().root();
        match(model, "head_center_overlay", root, "center_head");
        match(model, "head_left_overlay", root, "left_head");
        match(model, "head_right_overlay", root, "right_head");
        match(model, "body_overlay", root, "ribcage");
        boolean phase2 = w.getHealth() <= w.getMaxHealth() * 0.5f;
        model.getBone("phase2_kinetic_overlay").ifPresent(b -> {
            b.setHidden(!phase2);
            b.setRotZ(age * 0.12f);
        });
        pose.pushPose();
        // from the vanilla model space (flipped, origin at the neck) to the feet; the overlay is made at the Wither's full size
        pose.translate(0, 1.501f, 0);
        pose.scale(-1, -1, 1);
        pose.scale(0.5f, 0.5f, 0.5f);
        int overlay = LivingEntityRenderer.getOverlayCoords(w, 0);
        for (GeoBone b : model.topLevelBones()) ChipImplants.bone(pose, b, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, 0xFFFFFFFF);
        float k = 0.85f + 0.15f * (float) Math.sin(age * 0.12f);
        int glow = ChipImplants.shade(0xFFFFFF, k);
        for (GeoBone b : model.topLevelBones()) ChipImplants.bone(pose, b, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY, glow);
        pose.popPose();
    }

    private static void match(BakedGeoModel model, String bone, ModelPart root, String part) {
        if (!root.hasChild(part)) return;
        ModelPart p = root.getChild(part);
        model.getBone(bone).ifPresent(b -> RenderUtil.matchModelPartRot(p, b));
    }
}
