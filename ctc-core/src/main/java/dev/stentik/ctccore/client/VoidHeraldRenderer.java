package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.VoidHerald;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class VoidHeraldRenderer extends MobRenderer<VoidHerald, VoidHeraldModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(CtcCore.id("void_herald"), "main");
    private static final ResourceLocation TEX = CtcCore.id("textures/entity/void_herald.png");
    private static final RenderType GLOW = RenderType.eyes(CtcCore.id("textures/entity/void_herald_glow.png"));

    public VoidHeraldRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new VoidHeraldModel(ctx.bakeLayer(LAYER)), 1.6f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    /** 2.8: the Herald towers over you (x1.6, the hitbox grew with it). */
    @Override
    protected void scale(VoidHerald e, com.mojang.blaze3d.vertex.PoseStack pose, float partial) {
        pose.scale(1.6f, 1.6f, 1.6f);
    }

    @Override
    public ResourceLocation getTextureLocation(VoidHerald e) {
        return TEX;
    }
}
