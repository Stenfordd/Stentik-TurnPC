package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.CtcGeoMob;
import dev.stentik.ctccore.Rifts;
import dev.stentik.ctccore.VoidHerald;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 2.8 GeckoLib renderers: the Phase 2 mobs (model, texture and animations named after the kind) and the Void Herald. */
public final class GeoMobRenderer {
    /** Only for pictures in the client test: draw the drill's mobs as if they stood in this place. */
    public static String show;

    private static String place(CtcGeoMob mob, boolean drill) {
        if (!drill || mob.level() == null) return null;
        String at = show != null ? show : Rifts.place(mob.level());
        return at == null && mob.kind.deep() ? "wilds" : at;   // the new kinds only have models of a place
    }

    private GeoMobRenderer() {
    }

    public static GeoEntityRenderer<CtcGeoMob> mob(EntityRendererProvider.Context ctx, CtcGeoMob.Kind kind) {
        boolean drill = kind.drill();
        GeoEntityRenderer<CtcGeoMob> r = new GeoEntityRenderer<>(ctx, new DefaultedEntityGeoModel<CtcGeoMob>(CtcCore.id(kind.id), true) {
            // Phase 3: the drill's mobs wear the colours of the place they are summoned in; 3.2: and have a model of their own there
            @Override
            public ResourceLocation getModelResource(CtcGeoMob mob) {
                String place = place(mob, drill);
                return place == null ? super.getModelResource(mob) : CtcCore.id("geo/entity/" + kind.id + "_" + place + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(CtcGeoMob mob) {
                String place = place(mob, drill);
                return place == null ? super.getTextureResource(mob) : CtcCore.id("textures/entity/" + kind.id + "_" + place + ".png");
            }
        });
        r.addRenderLayer(new AutoGlowingGeoLayer<>(r));
        r.addRenderLayer(new GeoChipLayer<>(r));
        return r;
    }

    public static GeoEntityRenderer<VoidHerald> herald(EntityRendererProvider.Context ctx) {
        GeoEntityRenderer<VoidHerald> r = new GeoEntityRenderer<>(ctx, new DefaultedEntityGeoModel<VoidHerald>(CtcCore.id("void_herald"), true));
        r.addRenderLayer(new AutoGlowingGeoLayer<>(r));
        return r;
    }
}
