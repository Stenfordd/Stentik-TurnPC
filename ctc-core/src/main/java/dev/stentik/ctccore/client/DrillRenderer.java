package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.SeismicDrill;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 2.8 Phase 3: Gemini's 3 x 3 x 4 Seismic Drill drawn over its one block (only loaded with Create). */
public class DrillRenderer extends GeoBlockRenderer<SeismicDrill.DrillBE> {
    public DrillRenderer(BlockEntityRendererProvider.Context ctx) {
        super(new DefaultedBlockGeoModel<>(CtcCore.id("seismic_drill")));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public AABB getRenderBoundingBox(SeismicDrill.DrillBE be) {
        return new AABB(be.getBlockPos()).inflate(2, 0, 2).expandTowards(0, 4, 0);
    }
}
