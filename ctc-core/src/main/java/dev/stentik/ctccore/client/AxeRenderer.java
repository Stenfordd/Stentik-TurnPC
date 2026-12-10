package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.ThrownAxe;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 2.8 Phase 3: Gemini's Voidsteel Battle Axe in flight, turned along its path (the model spins on its own). */
public class AxeRenderer extends GeoEntityRenderer<ThrownAxe> {
    public AxeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<ThrownAxe>() {
            @Override
            public ResourceLocation getModelResource(ThrownAxe a) {
                return CtcCore.id("geo/item/voidsteel_battle_axe.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(ThrownAxe a) {
                return CtcCore.id("textures/item/voidsteel_battle_axe.png");
            }

            @Override
            public ResourceLocation getAnimationResource(ThrownAxe a) {
                return CtcCore.id("animations/item/voidsteel_battle_axe.animation.json");
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(ThrownAxe axe, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, axe.yRotO, axe.getYRot()) - 90));
        pose.translate(0, -0.4, 0);
        super.render(axe, 0, partial, pose, buffers, light);
        pose.popPose();
    }
}
