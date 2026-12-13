package dev.stentik.ctccore.client;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtil;

/**
 * 2.8 preview of the 3.0 mob style (Gemini): a vanilla mob wearing a GeckoLib overlay. For now only the showcase mobs
 * (/ctcshowcase) wear one; they are recognised by their name.
 */
public class OverlayMobs<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    static final Map<String, String> BY_NAME = Map.of(
            "Drill Breaker (new)", "drill_breaker_overlay", "Rift Disruptor (new)", "rift_disruptor_overlay", "Siege Warden (new)", "siege_warden_overlay",
            "Boiler Stoker", "sky_t1_boiler_stoker_overlay", "Steam Foreman", "sky_t1_steam_foreman_overlay",
            "Sail Skirmisher", "sky_t1_sail_skirmisher_overlay", "Gale Captain", "sky_t1_gale_captain_overlay",
            "Cog Crawler", "sky_t1_cog_crawler_overlay", "Gear Warden", "sky_t1_gear_warden_overlay");

    public OverlayMobs(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limb, float limbAmount, float partial, float age,
            float headYaw, float headPitch) {
        if (!e.hasCustomName() || e.isInvisible()) return;
        String id = BY_NAME.get(e.getCustomName().getString());
        if (id == null) return;
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(ChipImplants.geo(id));
        if (model == null) return;
        if (getParentModel() instanceof HeadedModel h) model.getBone("head").ifPresent(b -> RenderUtil.matchModelPartRot(h.getHead(), b));
        if (getParentModel() instanceof HumanoidModel<?> h) model.getBone("body").ifPresent(b -> RenderUtil.matchModelPartRot(h.body, b));
        pose.pushPose();
        pose.translate(0, 1.501f, 0);
        pose.scale(-1, -1, 1);
        int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
        var base = buffers.getBuffer(RenderType.entityCutoutNoCull(ChipImplants.tex(id)));
        for (GeoBone b : model.topLevelBones()) ChipImplants.bone(pose, b, base, light, overlay, 0xFFFFFFFF);
        var glow = buffers.getBuffer(RenderType.eyes(ChipImplants.tex(id + "_glowmask")));
        for (GeoBone b : model.topLevelBones()) ChipImplants.bone(pose, b, glow, 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose();
    }
}
