package dev.stentik.ctccore.client;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * 3.2: Sky mobs have a whole model of their own instead of parts worn over a vanilla mob. The entity (its AI, hits and
 * sounds) stays the vanilla one, only its look is replaced; it is recognised by its name, like the overlays before.
 * The bones move from the mob's own steps, look and swing, so nothing has to be synced.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT)
public final class SkyMobRenderer {
    static final Map<String, String> FULL = Map.of("Boiler Stoker", "sky_boiler_stoker");

    private SkyMobRenderer() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        if (!e.hasCustomName() || e.isInvisible()) return;
        String id = FULL.get(e.getCustomName().getString());
        if (id == null) return;
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(ChipImplants.geo(id));
        if (model == null) return;   // the old look
        event.setCanceled(true);
        float partial = event.getPartialTick(), age = e.tickCount + partial;
        float bodyYaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot), headYaw = Mth.wrapDegrees(Mth.rotLerp(partial, e.yHeadRotO, e.yHeadRot) - bodyYaw);
        pose(model, e, partial, age, headYaw, Mth.lerp(partial, e.xRotO, e.getXRot()));
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        if (e.deathTime > 0) pose.mulPose(Axis.ZP.rotationDegrees(Math.min(1, Mth.sqrt((e.deathTime + partial - 1) / 20f * 1.6f)) * 90));
        int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
        var base = event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(ChipImplants.tex(id)));
        for (GeoBone b : model.topLevelBones()) ChipImplants.bone(pose, b, base, event.getPackedLight(), overlay, 0xFFFFFFFF);
        int glowing = ChipImplants.shade(0xFFFFFF, 0.8f + 0.2f * Mth.sin(age * 0.15f));
        var glow = event.getMultiBufferSource().getBuffer(RenderType.eyes(ChipImplants.tex(id + "_glowmask")));
        for (GeoBone b : model.topLevelBones()) ChipImplants.bone(pose, b, glow, 0xF000F0, OverlayTexture.NO_OVERLAY, glowing);
        pose.popPose();
    }

    private static void rot(BakedGeoModel m, String bone, float x, float y, float z) {
        m.getBone(bone).ifPresent(b -> {
            b.setRotX(x);
            b.setRotY(y);
            b.setRotZ(z);
        });
    }

    /** Positive X lifts an arm or a leg forward. */
    private static void pose(BakedGeoModel m, LivingEntity e, float partial, float age, float headYaw, float headPitch) {
        float step = e.walkAnimation.position(partial) * 0.75f, far = Math.min(1, e.walkAnimation.speed(partial)) * 0.8f;
        float swing = Mth.cos(step) * far, breath = Mth.sin(age * 0.08f), hit = Mth.sin(e.getAttackAnim(partial) * Mth.PI);
        rot(m, "head", -headPitch * Mth.DEG_TO_RAD, -Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD, 0);
        rot(m, "body", -hit * 0.25f, -swing * 0.12f, Mth.sin(step) * far * 0.08f);
        rot(m, "right_leg", swing, 0, 0);
        rot(m, "left_leg", -swing, 0, 0);
        rot(m, "right_arm", 0.35f + breath * 0.04f - swing * 0.35f + hit * 1.3f, 0, 0.06f);
        rot(m, "left_arm", 0.12f - breath * 0.04f + swing * 0.7f, 0, -0.06f);
        rot(m, "wheel", 0, age * 0.05f, 0);
    }
}
