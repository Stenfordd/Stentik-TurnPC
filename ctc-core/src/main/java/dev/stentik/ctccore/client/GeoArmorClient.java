package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.GeoArmors;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 2.8 GeckoLib armor renderer: geo/armor/&lt;set&gt;_armor.geo.json, a translucent visor, the glowing parts from
 * &lt;set&gt;_armor_glowmask.png, and the jetpack bone only when the chestplate has a Jetpack Chip.
 */
public final class GeoArmorClient {
    private GeoArmorClient() {
    }

    public static GeoArmorRenderer<GeoArmors.Item> renderer(String set) {
        GeoModel<GeoArmors.Item> model = new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(GeoArmors.Item item) {
                return CtcCore.id("geo/armor/" + set + "_armor.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(GeoArmors.Item item) {
                return CtcCore.id("textures/armor/" + set + "_armor.png");
            }

            @Override
            public ResourceLocation getAnimationResource(GeoArmors.Item item) {
                return CtcCore.id("animations/armor/" + set + "_armor.animation.json");
            }
        };
        GeoArmorRenderer<GeoArmors.Item> r = new GeoArmorRenderer<>(model) {
            @Override
            public RenderType getRenderType(GeoArmors.Item item, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
                return RenderType.entityTranslucent(texture);
            }

            @Override
            public void preRender(PoseStack pose, GeoArmors.Item item, BakedGeoModel baked, MultiBufferSource buffers, VertexConsumer buffer,
                    boolean reRender, float partialTick, int light, int overlay, int color) {
                super.preRender(pose, item, baked, buffers, buffer, reRender, partialTick, light, overlay, color);
                boolean jet = getCurrentStack() != null && ChipType.has(getCurrentStack(), ChipType.JETPACK);
                baked.getBone("jetpack").ifPresent(b -> b.setHidden(!jet));
            }
        };
        // Phase 3 fix: titanium and tungsten only glow while they hold energy
        boolean needsCharge = set.equals("titanium") || set.equals("tungsten");
        r.addRenderLayer(new AutoGlowingGeoLayer<>(r) {
            @Override
            public void render(PoseStack pose, GeoArmors.Item item, BakedGeoModel baked, RenderType type, MultiBufferSource buffers, VertexConsumer buffer,
                    float partialTick, int light, int overlay) {
                if (needsCharge && (r.getCurrentStack() == null || !dev.stentik.ctccore.Energy.charged(r.getCurrentStack()))) return;
                super.render(pose, item, baked, type, buffers, buffer, partialTick, light, overlay);
            }
        });
        return r;
    }
}
