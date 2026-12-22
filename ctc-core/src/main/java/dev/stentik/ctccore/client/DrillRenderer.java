package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.DeepDrill;
import dev.stentik.ctccore.SeismicDrill;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * 3.1 (Gemini, reworked): the drill in its four stages (one more after every won run, the fourth is the Deep Drill). Lamps
 * and the ore in the outlet are a grey layer coloured by the ore of the deposit; the tank shows how much fuel is in it.
 */
public class DrillRenderer extends GeoBlockRenderer<SeismicDrill.DrillBE> {
    public DrillRenderer(BlockEntityRendererProvider.Context ctx) {
        super(new Model());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        addRenderLayer(new Tint(this));
    }

    private static int stage(SeismicDrill.DrillBE be) {
        return Math.max(1, Math.min(DeepDrill.STAGE, be.stage));
    }

    private static class Model extends GeoModel<SeismicDrill.DrillBE> {
        private static ResourceLocation res(SeismicDrill.DrillBE be, String dir, String end) {
            return CtcCore.id(dir + "/block/seismic_drill_stage" + stage(be) + end);
        }

        @Override
        public ResourceLocation getModelResource(SeismicDrill.DrillBE be) {
            return res(be, "geo", ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(SeismicDrill.DrillBE be) {
            return res(be, "textures", ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(SeismicDrill.DrillBE be) {
            return res(be, "animations", ".animation.json");
        }

        @Override
        public void setCustomAnimations(SeismicDrill.DrillBE be, long id, AnimationState<SeismicDrill.DrillBE> state) {
            if (stage(be) >= DeepDrill.STAGE) getBone("fuel_level").ifPresent(b -> {
                float f = be.deep.level();
                b.setScaleY(Math.max(0.001f, f));
                b.setHidden(f <= 0);
            });
        }
    }

    private static class Tint extends GeoRenderLayer<SeismicDrill.DrillBE> {
        Tint(DrillRenderer r) {
            super(r);
        }

        @Override
        public void render(PoseStack pose, SeismicDrill.DrillBE be, BakedGeoModel model, RenderType type, MultiBufferSource buffers, VertexConsumer buffer,
                float partial, int light, int overlay) {
            RenderType t = RenderType.entityCutoutNoCull(CtcCore.id("textures/block/seismic_drill_stage" + stage(be) + "_tint.png"));
            // black coal would be a hole in the lamps: never darker than a dim grey
            int c = be.ore == null ? 0xFFFFFF : be.ore.color;
            boolean lit = stage(be) < DeepDrill.STAGE || be.deep.level() > 0;
            getRenderer().reRender(model, pose, buffers, be, t, buffers.getBuffer(t), partial, lit ? 0xF000F0 : light, OverlayTexture.NO_OVERLAY, 0xFF000000 | c);
        }
    }

    @Override
    public void render(SeismicDrill.DrillBE be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        // the block itself is in the dark inside its body: take the light above it
        int l = be.getLevel() == null ? light : LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above(stage(be) >= DeepDrill.STAGE ? 9 : 4));
        super.render(be, partial, pose, buffers, l, overlay);
    }

    @Override
    public boolean shouldRenderOffScreen(SeismicDrill.DrillBE be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(SeismicDrill.DrillBE be) {
        return new AABB(be.getBlockPos()).inflate(2.5, 0, 2.5).expandTowards(0, 9, 0);
    }
}
