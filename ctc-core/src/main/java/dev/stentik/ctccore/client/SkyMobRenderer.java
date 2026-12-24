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
    static final Map<String, Look> FULL = new java.util.HashMap<>();
    static {
        look("Boiler Stoker", "sky_boiler_stoker", 0.35f, 0.12f, 1.3f);
        look("Sail Skirmisher", "sky_sail_skirmisher", 0.9f, 0.45f, 0.4f);
        look("Cog Crawler", "sky_cog_crawler", 0, 0, 0);
        look("Steam Foreman", "sky_steam_foreman", 0.35f, 0.15f, 1.6f);
        look("Gale Captain", "sky_gale_captain", 0.45f, 0.1f, 1.5f);
        look("Gear Warden", "sky_gear_warden", 0.35f, 0.55f, 1.6f);
        // 3.3: the upper Sky
        look("Star Cartographer", "sky_star_cartographer", 0.35f, 0.9f, 1.4f);
        look("Tide Marshal", "sky_tide_marshal", 0.4f, 0.55f, 1.5f);
        look("Eclipse Regent", "sky_eclipse_regent", 0.5f, 0.7f, 1.6f);
        look("Tempest Engine", "sky_tempest_engine", 0.2f, 0.2f, 1.7f);
        look("Grand Horologist", "sky_grand_horologist", 0.4f, 0.5f, 1.5f);
        look("Star Gazer", "sky_star_gazer", 0.8f, 0.4f, 0.4f);
        look("Harpooner", "sky_harpooner", 0.9f, 0.5f, 0.4f);
        look("Solar Sentry", "sky_solar_sentry", 0.8f, 0.4f, 0.4f);
        look("Pressure Diver", "sky_pressure_diver", 0.35f, 0.15f, 1.4f);
        look("Umbral Acolyte", "sky_umbral_acolyte", 0.6f, 0.6f, 1.4f);
        look("Coil Trooper", "sky_coil_trooper", 0.4f, 0.4f, 1.3f);
        look("Hour Hand", "sky_hour_hand", 0.45f, 0.1f, 1.3f);
        look("Orbit Drone", "sky_orbit_drone", 0, 0, 0);
        look("Broken Minute", "sky_broken_minute", 0, 0, 0);
        look("Volt Hound", "sky_volt_hound", 0, 0, 0);
    }

    private static void look(String name, String id, float right, float left, float blow) {
        FULL.put(name, new Look(id, right, left, blow));
    }

    private static boolean flies(String id) {
        return id.endsWith("drone") || id.endsWith("minute");
    }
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
        pose.scale(e.getScale(), e.getScale(), e.getScale());
        if (flies(id)) pose.translate(0, 0.12 * Mth.sin(age * 0.12f), 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        if (e.deathTime > 0) pose.mulPose(Axis.ZP.rotationDegrees(Math.min(1, Mth.sqrt((e.deathTime + partial - 1) / 20f * 1.6f)) * (id.endsWith("crawler") || flies(id) ? 180 : 90)));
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

    private static float easeOut(float t) {
        return 1 - (1 - t) * (1 - t);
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
        if (flies(look.id)) {
            rot(m, "body", -headPitch * Mth.DEG_TO_RAD - hit * 0.6f, 0, Mth.sin(age * 0.09f) * 0.15f);
            return;
        }
        if (look.id.endsWith("hound")) {
            rot(m, "body", -hit * 0.3f, 0, Mth.sin(step * 2) * far * 0.05f);
            rot(m, "tail", 0, Mth.sin(age * 0.2f) * 0.35f, 0);
            for (int i = 0; i < 4; i++) rot(m, "paw" + i, Mth.cos(step * 1.6f + (i == 0 || i == 3 ? 0 : Mth.PI)) * far * 0.9f, 0, 0);
            return;
        }
        rot(m, "cape", -0.05f - far * 0.35f + breath * 0.04f, 0, 0);
        rot(m, "cape_r", -0.05f - far * 0.35f + breath * 0.05f, 0, 0);
        rot(m, "cape_l", -0.05f - far * 0.35f - breath * 0.05f, 0, 0);
        rot(m, "pendulum", 0, 0, Mth.sin(age * 0.157f) * 0.5f);
        boolean aims = m.getBone("crossbow").isPresent() && e instanceof net.minecraft.world.entity.Mob mob && mob.isAggressive();
        rot(m, "body", -hit * 0.25f, -swing * 0.12f, Mth.sin(step) * far * 0.08f);
        rot(m, "right_leg", swing, 0, 0);
        rot(m, "left_leg", -swing, 0, 0);
        float right = (aims ? 1.45f - headPitch * Mth.DEG_TO_RAD : look.right + breath * 0.04f - swing * 0.35f) + hit * look.blow;
        float left = (aims ? 1.1f : look.left - breath * 0.04f + swing * (look.left > 0.4f ? 0.15f : 0.7f));
        // 3.3: the big attacks: wind up until the mark on the ground is full, then the blow
        dev.stentik.ctccore.Omen.Move move = MobMoves.move(e.getId());
        float rz = 0.06f, lz = -0.06f, bodyX = 0, bodyY = 0, headX = 0;
        if (move != null) {
            float p = MobMoves.progress(e.getId(), partial), up = p < 1 ? easeOut(p) : 0, down = p >= 1 ? 1 - (p - 1) : 0, shake = Mth.sin(age * 1.9f) * 0.05f;
            switch (move) {
                case SLAM -> {
                    right = left = 2.7f * up + 0.7f * down;
                    bodyX = -0.3f * up + 0.55f * down;
                }
                case SWEEP -> {
                    right = 1.35f;
                    rz = 1.2f * up - 1.1f * down;
                    bodyY = -0.8f * up + 0.9f * down;
                }
                case CAST -> {
                    right = left = 1.5f * up + 2.6f * down;
                    rz = 0.7f * up + 1.0f * down;
                    lz = -rz;
                    headX = 0.35f * (up + down);
                    bodyX = shake;
                }
                case SPIN -> {
                    right = left = 0.2f;
                    rz = 1.45f * (up + down);
                    lz = -rz;
                    bodyY = age * 0.75f * (up + down);
                }
                case POINT -> {
                    right = 1.55f * (up + down);
                    bodyY = 0.35f * (up + down);
                    left = -0.4f * (up + down);
                }
                case ROAR -> {
                    right = left = -0.5f * (up + down);
                    rz = 0.9f * (up + down) + shake;
                    lz = -rz;
                    headX = 0.7f * (up + down);
                    bodyX = -0.25f * (up + down) + shake;
                }
                case STAGGER -> {
                    float s = Math.min(1, p * 6) * (p < 1 ? 1 : down);
                    right = left = 0.35f * s + shake * 2;
                    bodyX = 0.5f * s;
                    headX = -0.6f * s;
                }
                case LEAP -> {
                    right = left = -0.9f * up + 1.9f * down;
                    bodyX = 0.45f * up;
                }
            }
            rot(m, "body", bodyX - hit * 0.25f, bodyY, 0);
            rot(m, "head", headX - headPitch * Mth.DEG_TO_RAD, move == dev.stentik.ctccore.Omen.Move.SPIN ? 0 : -bodyY - Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD, 0);
        }
        rot(m, "right_arm", right, 0, rz);
        rot(m, "left_arm", left, aims ? -0.4f : 0, lz);
        rot(m, "crossbow", (aims ? -headPitch * Mth.DEG_TO_RAD : 0) - right, 0, 0);   // stays level
        rot(m, "shield", -left, 0, 0);
        rot(m, "right_coat", Math.min(0, swing) * 0.5f - far * 0.2f + breath * 0.03f, 0, 0);
        rot(m, "left_coat", Math.min(0, -swing) * 0.5f - far * 0.2f + breath * 0.03f, 0, 0);
        rot(m, "right_sail", 0, breath * 0.08f, 0);
        rot(m, "left_sail", 0, -breath * 0.08f, 0);
    }
}
