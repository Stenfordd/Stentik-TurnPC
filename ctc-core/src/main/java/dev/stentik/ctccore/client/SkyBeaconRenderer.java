package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.sky.SkyBeaconBlock;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 3.1 (Gemini): the Tier 1 Sky Beacon, a brass gyroscope around an aether crystal. */
public class SkyBeaconRenderer extends GeoBlockRenderer<SkyBeaconBlock.BE> {
    public SkyBeaconRenderer(BlockEntityRendererProvider.Context ctx) {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(SkyBeaconBlock.BE be) {
                return CtcCore.id("geo/sky_beacon/sky_beacon_t1.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(SkyBeaconBlock.BE be) {
                return CtcCore.id("textures/sky_beacon/sky_beacon_t1.png");
            }

            @Override
            public ResourceLocation getAnimationResource(SkyBeaconBlock.BE be) {
                return CtcCore.id("animations/sky_beacon/sky_beacon_t1.animation.json");
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public AABB getRenderBoundingBox(SkyBeaconBlock.BE be) {
        return new AABB(be.getBlockPos()).inflate(0.5, 0, 0.5).expandTowards(0, 1.5, 0);
    }
}
