package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.RiftTrophy;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 2.8 Phase 3B: Gemini's Rift Trophy on the shelf, in the colours of its place. */
public class TrophyRenderer extends GeoBlockRenderer<RiftTrophy.BE> {
    public TrophyRenderer(BlockEntityRendererProvider.Context ctx) {
        super(new DefaultedBlockGeoModel<RiftTrophy.BE>(CtcCore.id("rift_trophy")) {
            @Override
            public ResourceLocation getTextureResource(RiftTrophy.BE be) {
                return CtcCore.id("textures/block/rift_trophy_" + (be.place == null ? "wilds" : be.place) + ".png");
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
