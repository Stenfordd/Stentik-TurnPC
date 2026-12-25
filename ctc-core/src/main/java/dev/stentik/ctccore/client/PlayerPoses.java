package dev.stentik.ctccore.client;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.PlayerMoves;
import dev.stentik.ctccore.PlayerMoves.Move;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * 3.3: how players look while they fight. Hits with a weapon run through a combo of four different swings, chips and
 * weapon arts have a move of their own (spin, slam, somersault ...). Called at the end of the player model's own pose
 * (mixin PlayerPoseMixin; next to Punchy! Moves only the moves for chips and arts); the turning of the whole body happens around the renderer. Can be switched off in the Chip panel.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class PlayerPoses {
    private record Now(Move move, long from) {
    }

    private static final class Swing {
        int combo = -1;
        long last;
        boolean on;
    }

    private static final Map<Integer, Now> NOW = new HashMap<>();
    private static final Map<Integer, Swing> SWINGS = new HashMap<>();

    private PlayerPoses() {
    }

    public static boolean on() {
        return ClientPrefs.get("combat_anims", true);
    }

    public static void start(PlayerMoves.Go g) {
        var level = Minecraft.getInstance().level;
        if (level == null || g.move() < 0 || g.move() >= Move.values().length) return;
        if (NOW.size() > 60) NOW.clear();
        NOW.put(g.entity(), new Now(Move.values()[g.move()], level.getGameTime()));
    }

    /** 0..1 through the move, or below 0 when there is none. */
    private static float progress(Player p, float partial) {
        Now n = NOW.get(p.getId());
        if (n == null) return -1;
        float t = (p.level().getGameTime() - n.from + partial) / n.move.ticks;
        return t < 0 || t >= 1 ? -1 : t;
    }

    private static boolean weapon(ItemStack s) {
        if (s.getItem() instanceof SwordItem) return true;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return id.contains("saber") || id.contains("glaive") || id.contains("cleaver") || id.contains("hammer") || id.contains("blade") || id.equals("mace");
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            NOW.clear();
            SWINGS.clear();
            return;
        }
        for (Player p : level.players()) {
            Swing s = SWINGS.computeIfAbsent(p.getId(), k -> new Swing());
            boolean on = p.swinging && p.swingTime >= 0;
            if (on && (!s.on || p.swingTime <= 0 && level.getGameTime() - s.last > 3)) {
                s.combo = level.getGameTime() - s.last > 24 ? 0 : (s.combo + 1) % 4;
                s.last = level.getGameTime();
            }
            s.on = on;
        }
        if (SWINGS.size() > 100) SWINGS.clear();
    }

    /** 3.5: 0..1 through a hit with one of the pack's own weapons, or below 0. */
    private static float own(Player p, WeaponSwings.Style y, float partial) {
        Swing w = SWINGS.get(p.getId());
        if (y == null || w == null || w.combo < 0 || p.isUsingItem() || w.last == 0) return -1;
        float a = (p.level().getGameTime() - w.last + partial) / y.ticks();
        return a < 0 || a >= 1 ? -1 : a;
    }

    private static float out(float x) {   // fast at first
        x = Mth.clamp(x, 0, 1);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    /** How strongly a move holds the body: quickly there, a while, softly back. */
    private static float hold(float t) {
        return t < 0.14f ? Mth.sin(t / 0.14f * Mth.HALF_PI) : t < 0.62f ? 1 : 0.5f + 0.5f * Mth.cos((t - 0.62f) / 0.38f * Mth.PI);
    }

    private static void to(ModelPart m, float w, double x, double y, double z) {
        m.xRot = Mth.lerp(w, m.xRot, (float) x);
        m.yRot = Mth.lerp(w, m.yRot, (float) y);
        m.zRot = Mth.lerp(w, m.zRot, (float) z);
    }

    /** Punchy! Moves has swings of its own, then only chips and weapon arts get a move from here. */
    private static final boolean PUNCHY = net.neoforged.fml.ModList.get().isLoaded("punchy_moves");

    /** After the vanilla pose. Returns whether it changed anything. */
    public static boolean apply(HumanoidModel<?> m, Player p, float age) {
        if (!on() || p.isPassenger() || p.isSleeping() || p.isFallFlying() || p.isVisuallySwimming()) return false;
        float partial = Mth.clamp(age - p.tickCount, 0, 1);
        float t = progress(p, partial);
        boolean right = p.getMainArm() == HumanoidArm.RIGHT;
        ModelPart main = right ? m.rightArm : m.leftArm, off = right ? m.leftArm : m.rightArm;
        ModelPart mainLeg = right ? m.rightLeg : m.leftLeg, offLeg = right ? m.leftLeg : m.rightLeg;
        int s = right ? 1 : -1;
        if (t >= 0) {
            float lean = m.body.xRot;
            move(m, NOW.get(p.getId()).move, t, main, off, mainLeg, offLeg, s);
            hips(m, m.body.xRot - lean);
            return true;
        }
        var style = WeaponSwings.of(p.getMainHandItem());
        if (style != null) {
            float a = own(p, style, partial);
            if (a < 0) return false;
            float lean = m.body.xRot;
            twist(m, s * WeaponSwings.pose(style, SWINGS.get(p.getId()).combo, a, m, main, off, mainLeg, offLeg, s));
            hips(m, m.body.xRot - lean);
            return true;
        }
        if (!PUNCHY) {
            float a = p.getAttackAnim(partial);
            Swing w = SWINGS.get(p.getId());
            if (a > 0 && w != null && w.combo >= 0 && weapon(p.getMainHandItem()) && p.swingingArm == InteractionHand.MAIN_HAND && !p.isUsingItem()) {
                float lean = m.body.xRot;
                swing(m, w.combo, a, main, off, mainLeg, offLeg, s);
                hips(m, m.body.xRot - lean);
                return true;
            }
        }
        return false;
    }

    private static void swing(HumanoidModel<?> m, int combo, float a, ModelPart main, ModelPart off, ModelPart mainLeg, ModelPart offLeg, int s) {
        float w = a < 0.12f ? a / 0.12f : a > 0.7f ? (1 - a) / 0.3f : 1, k = out(a * 1.5f), twist;
        switch (combo) {
            case 0 -> {   // from the shoulder down across the body
                twist = Mth.lerp(k, 0.5f, -0.55f);
                to(main, w, Mth.lerp(k, -2.7f, -0.55f), s * Mth.lerp(k, 0.45f, -0.75f), s * Mth.lerp(k, 0.35f, -0.25f));
                to(off, w * 0.7f, Mth.lerp(k, -0.5f, 0.6f), 0, -s * 0.35);
            }
            case 1 -> {   // backhand
                twist = Mth.lerp(k, -0.65f, 0.6f);
                to(main, w, -1.45, s * Mth.lerp(k, -1.25f, 0.75f), s * 0.15);
                to(off, w * 0.7f, Mth.lerp(k, 0.4f, -0.5f), 0, -s * 0.45);
            }
            case 2 -> {   // both hands over the head
                twist = 0;
                to(main, w, Mth.lerp(k, -3.0f, -0.65f), -s * 0.28, 0);
                to(off, w, Mth.lerp(k, -2.9f, -0.7f), s * 0.45, 0);
                m.body.xRot += w * Mth.lerp(k, -0.12f, 0.28f);
            }
            default -> {   // a thrust with a step
                twist = Mth.lerp(k, 0.6f, -0.7f);
                to(main, w, -1.55, s * Mth.lerp(k, 0.3f, -0.55f), 0);
                main.z += w * Mth.lerp(k, 2.5f, -3f);
                to(off, w * 0.8f, 0.7, 0, -s * 0.3);
                mainLeg.xRot = Mth.lerp(w * 0.7f, mainLeg.xRot, 0.55f);
                offLeg.xRot = Mth.lerp(w * 0.7f, offLeg.xRot, -0.6f);
            }
        }
        twist(m, s * twist * w);
    }

    /** The chest leans around the neck: the legs follow the hips. */
    private static void hips(HumanoidModel<?> m, float lean) {
        float z = Mth.sin(lean) * 11, y = (Mth.cos(lean) - 1) * 11;
        m.rightLeg.z += z;
        m.leftLeg.z += z;
        m.rightLeg.y += y;
        m.leftLeg.y += y;
    }

    /** Turns the chest and takes the arms with it. */
    private static void twist(HumanoidModel<?> m, float a) {
        m.body.yRot += a;
        m.rightArm.z += Mth.sin(a) * 5;
        m.rightArm.x -= (Mth.cos(a) - 1) * 5;
        m.leftArm.z -= Mth.sin(a) * 5;
        m.leftArm.x += (Mth.cos(a) - 1) * 5;
        m.rightArm.yRot += a;
        m.leftArm.yRot += a;
    }

    private static void move(HumanoidModel<?> m, Move v, float t, ModelPart main, ModelPart off, ModelPart mainLeg, ModelPart offLeg, int s) {
        float w = hold(t);
        switch (v) {
            case SLAM -> {
                float k = out((t - 0.12f) * 4);
                to(main, w, Mth.lerp(k, -3.05f, -0.5f), -s * 0.25, 0);
                to(off, w, Mth.lerp(k, -3.05f, -0.5f), s * 0.25, 0);
                m.body.xRot += w * Mth.lerp(k, -0.2f, 0.45f);
                m.head.xRot += w * Mth.lerp(k, -0.3f, 0.35f);
                to(mainLeg, w, Mth.lerp(k, 0.1f, 0.5f), 0, s * 0.15);
                to(offLeg, w, Mth.lerp(k, -0.1f, -0.6f), 0, -s * 0.15);
            }
            case SPIN -> {
                to(main, w, -1.45, s * 0.2, s * 1.35);
                to(off, w, -1.35, -s * 0.2, -s * 1.35);
                to(mainLeg, w, 0.15, 0, s * 0.22);
                to(offLeg, w, -0.15, 0, -s * 0.22);
            }
            case THRUST -> {
                float k = out(t * 5);
                twist(m, -s * 0.75f * w * k);
                to(main, w, -1.6, -s * 0.4, 0);
                to(off, w, 0.9, 0, -s * 0.35);
                to(mainLeg, w, 0.75, 0, 0);
                to(offLeg, w, -0.75, 0, 0);
                m.body.xRot += 0.22f * w;
            }
            case UPPER -> {
                float k = out(t * 3);
                to(main, w, Mth.lerp(k, 0.7f, -2.85f), -s * 0.25, 0);
                to(off, w, 0.6, 0, -s * 0.5);
                twist(m, -s * 0.5f * w * k);
                m.head.xRot -= 0.35f * w * k;
            }
            case CAST -> {
                float wave = Mth.sin(t * 22) * 0.08f;
                to(main, w, -2.7 + wave, s * 0.3, s * 0.45);
                to(off, w, -2.7 - wave, -s * 0.3, -s * 0.45);
                m.head.xRot = Mth.lerp(w, m.head.xRot, -0.6f);
                to(mainLeg, w, 0.3, 0, s * 0.06);
                to(offLeg, w, 0.12, 0, -s * 0.06);
            }
            case SWEEP -> {
                float k = out(t * 3.2f);
                twist(m, s * w * Mth.lerp(k, 0.9f, -0.95f));
                to(main, w, -1.5, s * Mth.lerp(k, 1.0f, -1.2f), s * 0.1);
                to(off, w, -1.1, s * Mth.lerp(k, 0.8f, 0.1f), -s * 0.3);
                to(mainLeg, w, 0.45, 0, s * 0.12);
                to(offLeg, w, -0.45, 0, -s * 0.12);
            }
            case GUARD -> {
                to(main, w, -1.9, -s * 0.75, 0);
                to(off, w, -1.75, s * 0.75, 0);
                m.body.xRot += 0.15f * w;
                m.head.xRot += 0.2f * w;
                to(mainLeg, w, 0.4, 0, s * 0.1);
                to(offLeg, w, -0.35, 0, -s * 0.1);
            }
            case STOMP -> {
                float k = out((t - 0.18f) * 5);
                to(mainLeg, w, Mth.lerp(k, -1.5f, -0.15f), 0, s * 0.08);
                to(offLeg, w, 0.1, 0, -s * 0.12);
                to(main, w, Mth.lerp(k, -0.9f, 0.5f), 0, s * Mth.lerp(k, 0.5f, 0.9f));
                to(off, w, Mth.lerp(k, -0.9f, 0.5f), 0, -s * Mth.lerp(k, 0.5f, 0.9f));
                m.head.xRot += 0.3f * w * k;
            }
            case BURST -> {
                float k = out((t - 0.16f) * 5);
                to(main, w, Mth.lerp(k, -1.5f, 0.35f), -s * Mth.lerp(k, 0.7f, 0f), s * Mth.lerp(k, 0f, 1.15f));
                to(off, w, Mth.lerp(k, -1.5f, 0.35f), s * Mth.lerp(k, 0.7f, 0f), -s * Mth.lerp(k, 0f, 1.15f));
                m.body.xRot += w * Mth.lerp(k, 0.3f, -0.22f);
                m.head.xRot += w * Mth.lerp(k, 0.4f, -0.5f);
                to(mainLeg, w, 0.2, 0, s * 0.2);
                to(offLeg, w, -0.2, 0, -s * 0.2);
            }
            case POINT -> {
                float back = t < 0.3f ? Mth.sin(t / 0.3f * Mth.PI) : 0;
                to(main, w, -1.55 - back * 0.35 + m.head.xRot, m.head.yRot - s * 0.05, 0);
                to(off, w, -1.35 + m.head.xRot, m.head.yRot + s * 0.7, 0);
                main.z += back * 2.5f;
            }
            case FLIP -> {
                to(main, w, -0.9, -s * 0.5, 0);
                to(off, w, -0.9, s * 0.5, 0);
                to(mainLeg, w, -1.7, 0, 0);
                to(offLeg, w, -1.5, 0, 0);
                m.head.xRot += 0.5f * w;
            }
            case DOUBLE -> {
                float k = Mth.sin(Math.min(1, t * 1.6f) * Mth.TWO_PI);
                to(main, w, -1.5, s * (0.2 - k * 0.9), 0);
                to(off, w, -1.5, -s * (0.2 + k * 0.9), 0);
                twist(m, -s * 0.5f * k * w);
            }
            case DIG -> {
                float k = Mth.sin(t * Mth.PI * 6);
                to(main, w, -1.3 + k * 0.7, -s * 0.2, 0);
                to(off, w, -1.3 - k * 0.7, s * 0.2, 0);
                m.body.xRot += 0.3f * w;
            }
            case THROW -> {   // over the shoulder
                float k = out((t - 0.3f) * 4);
                to(main, w, Mth.lerp(k, -3.3f, -0.9f), s * Mth.lerp(k, 0.35f, -0.45f), 0);
                to(off, w, Mth.lerp(k, -1.5f, 0.6f), 0, -s * 0.35);
                twist(m, s * w * Mth.lerp(k, 0.85f, -0.7f));
                m.body.xRot += w * Mth.lerp(k, -0.18f, 0.3f);
                to(mainLeg, w, Mth.lerp(k, 0.5f, 0.35f), 0, 0);
                to(offLeg, w, Mth.lerp(k, -0.3f, -0.7f), 0, 0);
            }
            case SHIVER -> {
                float k = Mth.sin(t * 90) * 0.06f;
                to(main, w, -0.6 + k, -s * 0.9, 0);
                to(off, w, -0.6 - k, s * 0.9, 0);
                m.body.zRot += k * w;
                m.head.xRot += 0.4f * w;
            }
        }
    }

    // ---------- the whole body: spins, somersaults, hops ----------

    private static boolean pushed;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderPlayerEvent.Pre e) {
        pushed = false;
        Player p = e.getEntity();
        float t = progress(p, e.getPartialTick());
        if (!on() || p.isPassenger() || p.isFallFlying() || p.isSleeping()) return;
        PoseStack pose = e.getPoseStack();
        if (t < 0) {
            var style = WeaponSwings.of(p.getMainHandItem());
            float a = own(p, style, e.getPartialTick()), spin = a < 0 ? 0 : WeaponSwings.spin(style, SWINGS.get(p.getId()).combo, a);
            if (spin == 0) return;
            pose.pushPose();
            pushed = true;
            pose.mulPose(Axis.YP.rotationDegrees((p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1) * spin));
            return;
        }
        pose.pushPose();
        pushed = true;
        float yaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot), w = hold(t);
        switch (NOW.get(p.getId()).move) {
            case SPIN -> pose.mulPose(Axis.YP.rotationDegrees(-720 * out(t)));
            case SWEEP -> pose.mulPose(Axis.YP.rotationDegrees(-360 * out(t * 1.2f)));
            case FLIP -> {
                float a = Mth.clamp(t * 1.25f, 0, 1);
                pose.translate(0, 0.9 + Mth.sin(a * Mth.PI) * 0.7, 0);
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                pose.mulPose(Axis.XP.rotationDegrees(360 * a));
                pose.mulPose(Axis.YP.rotationDegrees(yaw));
                pose.translate(0, -0.9, 0);
            }
            case UPPER -> pose.translate(0, Mth.sin(Math.min(1, t * 1.4f) * Mth.PI) * 0.45, 0);
            case CAST -> pose.translate(0, w * 0.28 + Mth.sin(t * 9) * 0.03 * w, 0);
            case SLAM -> pose.translate(0, t < 0.14f ? t * 2 : Math.max(0, 0.28 - (t - 0.14) * 3), 0);
            case THRUST -> {
                double r = Math.toRadians(yaw), f = Mth.sin(Math.min(1, t * 1.3f) * Mth.PI) * 0.45;
                pose.translate(-Math.sin(r) * f, 0, Math.cos(r) * f);
            }
            default -> { }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderPlayerEvent.Post e) {
        if (pushed) e.getPoseStack().popPose();
        pushed = false;
    }

    // ---------- the own hands ----------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hand(RenderHandEvent e) {
        var p = Minecraft.getInstance().player;
        if (p == null || !on() || e.getHand() != InteractionHand.MAIN_HAND || e.getItemStack().isEmpty() || p.isUsingItem()) return;
        int s = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        PoseStack pose = e.getPoseStack();
        float t = progress(p, e.getPartialTick()), a = e.getSwingProgress();
        if (t >= 0) {
            float w = hold(t);
            switch (NOW.get(p.getId()).move) {
                case SLAM, STOMP, THROW -> {
                    float k = out((t - 0.12f) * 4);
                    pose.translate(-s * 0.25 * w, Mth.lerp(k, 0.55f, -0.25f) * w, -0.15 * w);
                    pose.mulPose(Axis.XP.rotationDegrees(w * Mth.lerp(k, 50, -55)));
                }
                case SPIN, SWEEP -> {
                    float k = out(t * 1.6f);
                    pose.translate(s * Mth.lerp(k, 0.5f, -0.9f) * w, 0.05 * w, -0.2 * w);
                    pose.mulPose(Axis.YP.rotationDegrees(s * w * Mth.lerp(k, -70, 95)));
                    pose.mulPose(Axis.ZP.rotationDegrees(s * w * 25));
                }
                case THRUST, POINT -> {
                    float k = Mth.sin(Math.min(1, t * 1.6f) * Mth.PI);
                    pose.translate(-s * 0.3 * k, 0.12 * k, -0.7 * k);
                    pose.mulPose(Axis.XP.rotationDegrees(-25 * k));
                }
                case UPPER, FLIP -> {
                    float k = Mth.sin(Math.min(1, t * 1.4f) * Mth.PI);
                    pose.translate(-s * 0.2 * k, 0.5 * k, -0.25 * k);
                    pose.mulPose(Axis.XP.rotationDegrees(55 * k));
                }
                case CAST, BURST -> {
                    pose.translate(0, 0.28 * w, -0.1 * w);
                    pose.mulPose(Axis.ZP.rotationDegrees(s * w * (18 + 6 * Mth.sin(t * 20))));
                }
                case GUARD -> {
                    pose.translate(-s * 0.45 * w, 0.12 * w, 0);
                    pose.mulPose(Axis.ZP.rotationDegrees(s * w * 65));
                }
                default -> { }
            }
            return;
        }
        Swing w = SWINGS.get(p.getId());
        var style = WeaponSwings.of(e.getItemStack());
        if (style != null) {
            float n = own(p, style, e.getPartialTick());
            if (n >= 0) WeaponSwings.hand(style, w.combo, n, pose, s);
            return;
        }
        if (a <= 0 || w == null || w.combo <= 0 || !weapon(e.getItemStack())) return;
        float k = Mth.sin(a * Mth.PI);
        switch (w.combo) {   // the first hit of a combo is the one everybody knows
            case 1 -> {
                pose.translate(-s * 0.55 * k, 0.1 * k, 0);
                pose.mulPose(Axis.YP.rotationDegrees(-s * 40 * k));
                pose.mulPose(Axis.ZP.rotationDegrees(-s * 55 * k));
            }
            case 2 -> {
                pose.translate(-s * 0.3 * k, 0.35 * (1 - a) * k, -0.1 * k);
                pose.mulPose(Axis.XP.rotationDegrees(-30 * k));
            }
            default -> {
                pose.translate(-s * 0.25 * k, 0.15 * k, -0.65 * k);
                pose.mulPose(Axis.YP.rotationDegrees(s * 14 * k));
            }
        }
    }
}
