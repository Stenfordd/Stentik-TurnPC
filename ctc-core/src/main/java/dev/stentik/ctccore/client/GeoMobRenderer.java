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
    private GeoMobRenderer() {
    }

    public static GeoEntityRenderer<CtcGeoMob> mob(EntityRendererProvider.Context ctx, CtcGeoMob.Kind kind) {
        boolean drill = kind == CtcGeoMob.Kind.DRILL_BREAKER || kind == CtcGeoMob.Kind.RIFT_DISRUPTOR || kind == CtcGeoMob.Kind.SIEGE_WARDEN;
        GeoEntityRenderer<CtcGeoMob> r = new GeoEntityRenderer<>(ctx, new DefaultedEntityGeoModel<CtcGeoMob>(CtcCore.id(kind.id), true) {
            // Phase 3: the drill's mobs wear the colours of the place they are summoned in
            @Override
            public ResourceLocation getTextureResource(CtcGeoMob mob) {
                String place = drill && mob.level() != null ? Rifts.place(mob.level()) : null;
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
