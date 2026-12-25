package dev.stentik.ctccore.client;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * 3.5: each of the pack's own weapons has its own combo of four hits: the Saber fences, the Titanium Blade cuts crosses, the
 * Abyssal Blade draws wide arcs, axe and Cleaver chop, the Glaive turns the whole body and the Hammer needs both hands. Only
 * a look: how hard and how fast a weapon hits stays the same. Goes on after the short vanilla swing for the heavy ones.
 */
final class WeaponSwings {
    /**
     * One hit: the arm with the weapon from (x, y, z) to (x, y, z), radians for the right hand. both = the other hand is on the
     * grip too. twist and lean of the chest from .. to, step = how far the legs go apart, spin = degrees the body turns.
     */
    record Cut(double x0, double y0, double z0, double x1, double y1, double z1, boolean both, double t0, double t1, double l0, double l1, double step, int spin) {
    }

    /** ticks = how long one hit is to be seen (the vanilla swing: 6); wind = the part of it for lifting the weapon. */
    record Style(int ticks, float wind, Cut... cuts) {
    }

    private static final Map<String, Style> STYLES = Map.of(
            "steel_saber", new Style(7, 0.10f,
                    new Cut(-2.3, 0.6, 0.5, -0.9, -0.8, -0.2, false, 0.45, -0.45, 0, 0.08, 0.35, 0),
                    new Cut(-1.0, -1.1, 0.1, -1.9, 0.7, 0.4, false, -0.5, 0.5, 0.05, -0.05, 0.3, 0),
                    new Cut(-0.2, 0.3, 0, -2.4, -0.3, 0, false, 0.3, -0.3, 0.1, -0.12, 0.25, 0),
                    new Cut(-1.3, 0.5, 0, -1.6, -0.35, 0, false, 0.8, -0.85, 0, 0.18, 0.95, 0)),
            "titanium_blade", new Style(8, 0.14f,
                    new Cut(-2.8, 0.7, 0.6, -0.5, -0.9, -0.3, true, 0.6, -0.6, -0.08, 0.2, 0.4, 0),
                    new Cut(-2.8, -0.9, -0.4, -0.5, 0.7, 0.3, true, -0.6, 0.6, -0.08, 0.2, -0.4, 0),
                    new Cut(-1.4, 1.2, 0.2, -1.4, -1.2, 0.2, false, 0.9, -0.9, 0, 0.05, 0.3, 360),
                    new Cut(-1.1, 0.4, 0, -1.65, -0.3, 0, true, 0.7, -0.7, -0.05, 0.25, 0.9, 0)),
            "voidsteel_sword", new Style(10, 0.18f,
                    new Cut(-1.7, 1.4, 0.5, -1.2, -1.4, 0.1, true, 0.95, -0.95, 0, 0.12, 0.6, 0),
                    new Cut(-1.2, -1.4, 0.1, -1.8, 1.4, 0.5, true, -0.95, 0.95, 0.12, 0, -0.6, 0),
                    new Cut(0.4, 0.4, 0.2, -2.9, -0.4, 0, true, 0.5, -0.5, 0.25, -0.2, 0.4, 0),
                    new Cut(-3.0, -0.25, 0, -0.35, -0.25, 0, true, 0, 0, -0.25, 0.5, 0.75, 0)),
            "voidsteel_battle_axe", new Style(12, 0.26f,
                    new Cut(-2.9, 0.8, 0.5, -0.4, -0.7, -0.3, true, 0.7, -0.5, -0.15, 0.4, 0.6, 0),
                    new Cut(-1.3, 1.5, 0.5, -1.25, -1.3, 0.2, true, 1.05, -0.9, 0.05, 0.15, 0.55, 0),
                    new Cut(-1.3, -1.4, 0.2, -1.25, 1.3, 0.4, true, -1.0, 0.9, 0.05, 0.15, -0.55, 0),
                    new Cut(-1.45, 1.0, 0.3, -1.45, -1.0, 0.3, true, 0.9, -0.9, 0.05, 0.15, 0.5, 360)),
            "witherite_cleaver", new Style(11, 0.24f,
                    new Cut(-3.0, 0.15, 0.2, -0.3, -0.15, 0, false, 0.45, -0.35, -0.2, 0.42, 0.65, 0),
                    new Cut(-1.3, 1.4, 0.8, -1.0, -1.1, 0.1, false, 0.95, -0.8, 0, 0.2, 0.5, 0),
                    new Cut(0.6, 0.3, 0.3, -2.7, -0.2, 0, false, 0.5, -0.4, 0.35, -0.2, 0.4, 0),
                    new Cut(-3.1, -0.25, 0, -0.15, -0.25, 0, true, 0, 0, -0.35, 0.6, 0.9, 0)),
            "martian_glaive", new Style(11, 0.16f,
                    new Cut(-1.45, 1.35, 0.4, -1.35, -1.25, 0.1, true, 1.0, -0.95, 0, 0.1, 0.6, 0),
                    new Cut(-1.35, -1.25, 0.1, -1.45, 1.35, 0.4, true, -1.0, 0.95, 0, 0.1, -0.6, 0),
                    new Cut(-1.2, 0.55, 0, -1.65, -0.35, 0, true, 0.95, -0.85, -0.05, 0.3, 1.0, 0),
                    new Cut(-1.5, 0.9, 0.5, -1.5, -0.8, 0.4, true, 0.8, -0.8, 0, 0.12, 0.45, 720)),
            "tungsten_hammer", new Style(14, 0.34f,
                    new Cut(-3.1, -0.2, 0, -0.35, -0.25, 0, true, 0.15, -0.1, -0.3, 0.5, 0.7, 0),
                    new Cut(-1.0, 1.5, 0.6, -1.15, -1.25, 0.1, true, 1.1, -0.95, 0.1, 0.2, 0.6, 0),
                    new Cut(0.5, 0.5, 0.2, -2.9, -0.3, 0, true, 0.6, -0.4, 0.45, -0.25, 0.5, 0),
                    new Cut(-3.2, -0.25, 0, -0.1, -0.25, 0, true, 0, 0, -0.45, 0.75, 0.95, 0)));

    private WeaponSwings() {
    }

    static String test;   // pictures only

    static Style of(ItemStack s) {
        if (test != null) return STYLES.get(test);
        if (s.isEmpty()) return null;
        var id = BuiltInRegistries.ITEM.getKey(s.getItem());
        return id.getNamespace().equals("ctc") ? STYLES.get(id.getPath()) : null;
    }

    /** 0 = lifted, 1 = through; quick in the middle. */
    private static float cut(Style y, float a) {
        float k = Mth.clamp((a - y.wind) / (0.62f - y.wind * 0.35f), 0, 1);
        return k * k * (3 - 2 * k) * 0.4f + (1 - (1 - k) * (1 - k) * (1 - k)) * 0.6f;
    }

    /** How strongly the hit holds the body: into it while the weapon is lifted, softly out at the end. */
    private static float weight(Style y, float a) {
        float in = Math.max(0.1f, y.wind * 0.8f);
        return a < in ? Mth.sin(a / in * Mth.HALF_PI) : a > 0.72f ? 0.5f + 0.5f * Mth.cos((a - 0.72f) / 0.28f * Mth.PI) : 1;
    }

    /** Sets arms and legs; returns how far the chest is to be turned (for the right hand). */
    static float pose(Style y, int combo, float a, HumanoidModel<?> m, ModelPart main, ModelPart off, ModelPart mainLeg, ModelPart offLeg, int s) {
        Cut c = y.cuts[combo % y.cuts.length];
        float w = weight(y, a), k = cut(y, a), x = (float) Mth.lerp(k, c.x0, c.x1), ry = (float) Mth.lerp(k, c.y0, c.y1);
        to(main, w, x, s * ry, s * Mth.lerp(k, c.z0, c.z1));
        if (c.both) {   // the other hand on the grip: it reaches across to where the weapon is
            to(off, w, x * 0.96f + 0.05f, s * (ry * 0.55f + 0.55f), -s * Mth.lerp(k, c.z0, c.z1) * 0.3f);
        } else to(off, w * 0.8f, Mth.lerp(k, -0.35f, 0.55f), 0, -s * 0.45f);
        m.body.xRot += w * (float) Mth.lerp(k, c.l0, c.l1);
        m.head.xRot += w * (float) Mth.lerp(k, c.l0, c.l1) * 0.35f;
        float step = (float) c.step * w * (0.35f + 0.65f * k);
        mainLeg.xRot = Mth.lerp(w * 0.8f, mainLeg.xRot, step * 0.75f);
        offLeg.xRot = Mth.lerp(w * 0.8f, offLeg.xRot, -step * 0.75f);
        return w * (float) Mth.lerp(k, c.t0, c.t1);
    }

    /** Degrees the whole body has turned by now. */
    static float spin(Style y, int combo, float a) {
        int d = y.cuts[combo % y.cuts.length].spin;
        return d == 0 ? 0 : -d * cut(y, a);
    }

    /** So that the weapon stays in the picture at the ends of a wide cut. */
    private static double near(double v) {
        return Math.tanh(v);
    }

    /** The own hands: the same cut, seen from behind the weapon. */
    static void hand(Style y, int combo, float a, PoseStack pose, int s) {
        Cut c = y.cuts[combo % y.cuts.length];
        float w = weight(y, a), k = cut(y, a);
        double x = near(Mth.lerp(k, c.x0, c.x1) + 1.5), side = near(Mth.lerp(k, c.y0, c.y1)), roll = Mth.lerp(k, c.z0, c.z1);
        boolean thrust = Math.abs(c.x1 - c.x0) < 0.8 && Math.abs(c.y1 - c.y0) < 1.0;
        if (thrust) {
            float out = Mth.sin(Mth.clamp((a - y.wind * 0.5f) / 0.8f, 0, 1) * Mth.PI);
            pose.translate(-s * 0.32 * out, 0.14 * out, (0.25 * (1 - k) - 0.75 * out) * w);
            pose.mulPose(Axis.XP.rotationDegrees(-22 * out));
            pose.mulPose(Axis.YP.rotationDegrees(s * 10 * out));
            return;
        }
        // up is negative x, to the outside is positive y
        pose.translate(s * side * 0.42 * w - (c.both ? s * 0.22 * w : 0), -x * 0.36 * w, -0.18 * w - Mth.sin(k * Mth.PI) * 0.22 * w);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-s * side * 34 * w)));
        pose.mulPose(Axis.XP.rotationDegrees((float) (-x * 38 * w)));
        pose.mulPose(Axis.ZP.rotationDegrees((float) (-s * (side * 32 + roll * 14) * w)));
    }

    private static void to(ModelPart m, float w, double x, double y, double z) {
        m.xRot = Mth.lerp(w, m.xRot, (float) x);
        m.yRot = Mth.lerp(w, m.yRot, (float) y);
        m.zRot = Mth.lerp(w, m.zRot, (float) z);
    }
}
