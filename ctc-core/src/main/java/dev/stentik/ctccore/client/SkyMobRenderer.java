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
    /** The arms at rest and how far a blow swings the right one, in radians; positive is forward. */
    private record Look(String id, float right, float left, float blow) {}
    static final Map<String, Look> FULL = Map.of("Boiler Stoker", new Look("sky_boiler_stoker", 0.35f, 0.12f, 1.3f),
            "Sail Skirmisher", new Look("sky_sail_skirmisher", 0.9f, 0.45f, 0.4f), "Cog Crawler", new Look("sky_cog_crawler", 0, 0, 0),
            "Steam Foreman", new Look("sky_steam_foreman", 0.35f, 0.15f, 1.6f), "Gale Captain", new Look("sky_gale_captain", 0.45f, 0.1f, 1.5f),
            "Gear Warden", new Look("sky_gear_warden", 0.35f, 0.55f, 1.6f));
    /** How the bones stand in the model file (the pose is added to it); a resource reload makes new bones. */
    private static final Map<GeoBone, float[]> BASE = new java.util.WeakHashMap<>();

    private SkyMobRenderer() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        if (!e.hasCustomName() || e.isInvisible()) return;
        Look look = FULL.get(e.getCustomName().getString());
        if (look == null) return;
        String id = look.id;
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(ChipImplants.geo(id));
        if (model == null) return;   // the old look
        event.setCanceled(true);
        float partial = event.getPartialTick(), age = e.tickCount + partial;
        float bodyYaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot), headYaw = Mth.wrapDegrees(Mth.rotLerp(partial, e.yHeadRotO, e.yHeadRot) - bodyYaw);
        pose(model, look, e, partial, age, headYaw, Mth.lerp(partial, e.xRotO, e.getXRot()));
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        if (e.deathTime > 0) pose.mulPose(Axis.ZP.rotationDegrees(Math.min(1, Mth.sqrt((e.deathTime + partial - 1) / 20f * 1.6f)) * (id.endsWith("crawler") ? 180 : 90)));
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
            float[] r = BASE.computeIfAbsent(b, k -> new float[] { k.getRotX(), k.getRotY(), k.getRotZ() });
            b.setRotX(r[0] + x);
            b.setRotY(r[1] + y);
            b.setRotZ(r[2] + z);
        });
    }

    /** Positive X lifts an arm or a leg forward. */
    private static void pose(BakedGeoModel m, Look look, LivingEntity e, float partial, float age, float headYaw, float headPitch) {
        float step = e.walkAnimation.position(partial) * 0.75f, far = Math.min(1, e.walkAnimation.speed(partial)) * 0.8f;
        float swing = Mth.cos(step) * far, breath = Mth.sin(age * 0.08f), hit = Mth.sin(e.getAttackAnim(partial) * Mth.PI);
        rot(m, "head", -headPitch * Mth.DEG_TO_RAD, -Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD, 0);
        // what turns by itself: valve, cogs, propeller
        rot(m, "wheel", 0, age * 0.05f, 0);
        rot(m, "spin_y", 0, age * 0.06f + step, 0);
        rot(m, "spin_z", 0, 0, age * (look.id.endsWith("captain") ? 0.5f : 0.08f));
        rot(m, "spin_z2", 0, 0, -age * 0.04f);
        if (look.id.endsWith("crawler")) {
            rot(m, "body", -hit * 0.35f, 0, 0);
            for (int i = 0; i < 8; i++) {   // the legs step in two groups
                float phase = step * 2 + ((i / 2 + i) % 2) * Mth.PI, side = i % 2 == 0 ? -1 : 1;
                rot(m, "leg" + i, 0, Mth.cos(phase) * far * 0.45f * side, -Math.max(0, Mth.sin(phase)) * far * 0.45f * side);
            }
            return;
        }
        boolean aims = look.id.endsWith("skirmisher") && e instanceof net.minecraft.world.entity.Mob mob && mob.isAggressive();
        rot(m, "body", -hit * 0.25f, -swing * 0.12f, Mth.sin(step) * far * 0.08f);
        rot(m, "right_leg", swing, 0, 0);
        rot(m, "left_leg", -swing, 0, 0);
        float right = (aims ? 1.45f - headPitch * Mth.DEG_TO_RAD : look.right + breath * 0.04f - swing * 0.35f) + hit * look.blow;
        float left = (aims ? 1.1f : look.left - breath * 0.04f + swing * (look.left > 0.4f ? 0.15f : 0.7f));
        rot(m, "right_arm", right, 0, 0.06f);
        rot(m, "left_arm", left, aims ? -0.4f : 0, -0.06f);
        rot(m, "crossbow", (aims ? -headPitch * Mth.DEG_TO_RAD : 0) - right, 0, 0);   // stays level
        rot(m, "shield", -left, 0, 0);
        rot(m, "right_coat", Math.min(0, swing) * 0.5f - far * 0.2f + breath * 0.03f, 0, 0);
        rot(m, "left_coat", Math.min(0, -swing) * 0.5f - far * 0.2f + breath * 0.03f, 0, 0);
        rot(m, "right_sail", 0, breath * 0.08f, 0);
        rot(m, "left_sail", 0, -breath * 0.08f, 0);
    }
}
