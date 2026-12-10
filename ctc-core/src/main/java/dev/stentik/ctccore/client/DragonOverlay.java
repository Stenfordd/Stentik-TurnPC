package dev.stentik.ctccore.client;

import java.lang.reflect.Field;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * 2.8 Phase 3B (Gemini): the vanilla Ender Dragon wears its chips in 3D: a Void spine with crystal pylons and Lunar
 * capacitors on the body, a Void crown on the head, Lunar bars on the wings, and below half health the Gravity ring
 * reactor under its chest. Each overlay part follows the dragon's own body, head and wings (the overlay is made in the
 * vanilla model's units, feet up). Drawn from DragonGlowMixin right after the dragon itself.
 */
public final class DragonOverlay {
    private static final ResourceLocation GEO = CtcCore.id("geo/entity/ender_dragon_chip_overlay.geo.json"),
            TEX = CtcCore.id("textures/entity/ender_dragon_chip_overlay.png"), GLOW = CtcCore.id("textures/entity/ender_dragon_chip_overlay_glowmask.png");
    private static Field head, body, leftWing, rightWing;
    private static boolean failed;

    private DragonOverlay() {
    }

    private static ModelPart part(Object model, Field f) throws IllegalAccessException {
        return (ModelPart) f.get(model);
    }

    public static void draw(Object model, EnderDragon dragon, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (failed || dragon.dragonDeathTime > 0) return;
        try {
            if (head == null) {
                Class<?> c = model.getClass();
                head = c.getDeclaredField("head");
                body = c.getDeclaredField("body");
                leftWing = c.getDeclaredField("leftWing");
                rightWing = c.getDeclaredField("rightWing");
                for (Field f : new Field[] { head, body, leftWing, rightWing }) f.setAccessible(true);
            }
            BakedGeoModel geo = GeckoLibCache.getBakedModels().get(GEO);
            if (geo == null) return;
            float age = dragon.tickCount + partial;
            boolean phase2 = dragon.getHealth() <= dragon.getMaxHealth() * 0.5f;
            geo.getBone("phase2_gravity_overlay").ifPresent(b -> {
                b.setHidden(!phase2);
                b.setRotY(age * 0.08f);
            });
            ModelPart l = part(model, leftWing), r = part(model, rightWing);
            attach(geo, "body_overlay", part(model, body), pose, buffers, light, age);
            attach(geo, "head_overlay", part(model, head), pose, buffers, light, age);
            // the overlay's left wing is on its +X side, which is -X in the vanilla model: pick the wing on that side
            attach(geo, "wing_l_overlay", l.x <= r.x ? l : r, pose, buffers, light, age);
            attach(geo, "wing_r_overlay", l.x <= r.x ? r : l, pose, buffers, light, age);
        } catch (Throwable e) {
            failed = true;
            com.mojang.logging.LogUtils.getLogger().warn("CtC: Ender Dragon chip overlay switched off", e);
        }
    }

    /** Draws one overlay bone (and its children) on a vanilla part: moved and turned with it, pivot on pivot. */
    private static void attach(BakedGeoModel geo, String name, ModelPart part, PoseStack pose, MultiBufferSource buffers, int light, float age) {
        GeoBone b = geo.getBone(name).orElse(null);
        if (b == null || part == null) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        // from the overlay's feet-up space (y up) to the vanilla model's (y down, x mirrored), pivot at the part's pivot
        pose.scale(-1, -1, 1);
        pose.translate(-b.getPivotX() / 16f, -b.getPivotY() / 16f, -b.getPivotZ() / 16f);
        ChipImplants.bone(pose, b, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        float k = 0.85f + 0.15f * (float) Math.sin(age * 0.12f);
        ChipImplants.bone(pose, b, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY, ChipImplants.shade(0xFFFFFF, k));
        pose.popPose();
    }
}
