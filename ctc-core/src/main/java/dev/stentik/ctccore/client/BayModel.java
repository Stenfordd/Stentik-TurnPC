package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

/** 3.7 the look of the Assembly Bay: a floor of 9 x 9, a crane and four arms that put a machine together piece by piece. Middle of the floor at 0, right +x, front +z. */
public final class BayModel extends MachineModel {
    /** A piece of what is built: its picture, its quads (4 corners of x y z u v), its middle and half size. big = the crane brings it. */
    public record Part(String name, String tex, float[] q, double[] mid, double[] half, boolean big) {}

    /** The film of one machine runs through this many seconds, however long the recipe takes. */
    private static final double FIRST = 1.0, STEP = .4, END = 1.4, BASE = .62;
    /** Shoulders of the four arms. */
    private static final double[][] ARM = { { 3.35, 2.75 }, { -3.35, 2.75 }, { 3.35, -2.75 }, { -3.35, -2.75 } };

    public BayModel(String skin) {
        this.skin = skin;
    }

    public static List<Part> parse(String text) {
        List<Part> out = new ArrayList<>();
        for (String l : text.split("\n")) {
            if (l.isBlank()) continue;
            String[] a = l.trim().split(" ");
            float[] q = new float[(a.length - 1) / 20 * 20];
            double[] lo = { 9, 9, 9 }, hi = { -9, -9, -9 };
            for (int i = 0; i < q.length; i++) {
                q[i] = Float.parseFloat(a[i + 1]);
                if (i % 5 < 3) { lo[i % 5] = Math.min(lo[i % 5], q[i]); hi[i % 5] = Math.max(hi[i % 5], q[i]); }
            }
            double[] mid = new double[3], half = new double[3];
            for (int k = 0; k < 3; k++) { mid[k] = (lo[k] + hi[k]) / 2; half[k] = (hi[k] - lo[k]) / 2; }
            String[] n = a[0].split("@");
            out.add(new Part(n[0], n[1], q, mid, half, half[0] * half[1] * half[2] * 8 > .9 || mid[1] > 3.1));
        }
        return out;
    }

    public static double length(List<Part> parts) {
        return FIRST + parts.size() * STEP + END;
    }

    private void lights(double done) {
        lights.clear();
        ambient = .95;
        light(0, 7.2, 0, .55, .52, .46, 9);
        light(0, 4.6, 3, .5 * done, .3 * done, .1 * done, 5);
    }

    public BayModel walls() {
        lights(0);
        shadow(6.6, 6.6);
        box("dark", -4.5, 0, -4.5, 4.5, .32, 4.5); box("tread", -4.5, .32, -4.5, 4.5, .4, 4.5, false, 1);
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); box("hazard", -4.54, .3, 4.22, 4.22, .42, 4.54); pop(); }
        // the turning plate in the middle
        for (int i = 0; i < 16; i++) { push(); ry(Math.PI * i / 8); double r = 2.15, h = r * Math.tan(Math.PI / 16); box("brass", -h, .4, r - .22, h, .6, r); pop(); }
        for (int i = 0; i < 4; i++) { push(); ry(Math.PI * i / 8); box("dark", -.82, .4, -2.0, .82, .58, 2.0, false, 61); pop(); }
        // the gantry
        for (int s = 0; s < 4; s++) {
            double x = s < 2 ? -4.05 : 4.05, z = s % 2 == 0 ? -4.05 : 4.05, q = Math.signum(x), f = z - Math.signum(z) * .33;
            box("dark", x - .45, .4, z - .45, x + .45, .9, z + .45); box("steel", x - .32, .9, z - .32, x + .32, 7.6, z + .32);
            box("brass", x - .4, 2.6, z - .4, x + .4, 2.85, z + .4); box("brass", x - .4, 6.6, z - .4, x + .4, 6.85, z + .4);
            shine(1, .86, .56); box("white", x - .12, 5.2, f - .01, x + .12, 6.4, f + .01, true, 63); plain();
            beam("dark", x, 6.3, z, x - q * 1.1, 7.6, z, .18, .18);
        }
        for (int s = -1; s <= 1; s += 2) {
            box("steel_s", -4.5, 7.6, s * 4.05 - .3, 4.5, 8.05, s * 4.05 + .3); box("brass", -4.5, 8.05, s * 4.05 - .1, 4.5, 8.15, s * 4.05 + .1); box("steel_s", s * 4.05 - .25, 7.65, -4.05, s * 4.05 + .25, 8.0, 4.05);
        }
        for (double[] a : ARM) {   // feet of the arms and their racks
            box("dark", a[0] - .66, .4, a[1] - .66, a[0] + .66, .66, a[1] + .66); box("brass", a[0] - .52, .66, a[1] - .52, a[0] + .52, 1.0, a[1] + .52);
            box("dark", a[0] * 1.02 - .45, .4, a[1] * 1.42 - .28, a[0] * 1.02 + .45, .85, a[1] * 1.42 + .28); box("copper", a[0] * 1.02 - .5, .85, a[1] * 1.42 - .33, a[0] * 1.02 + .5, .93, a[1] * 1.42 + .33);
        }
        push(); move(0, .4, 3.95); box("dark", -.8, 0, -.3, .8, .75, .3); box("brass", -.85, .75, -.35, .85, .85, .35); move(0, .85, 0); rx(-.5); box("dark", -.72, 0, -.06, .72, .72, .04); shine(1, 1, 1); box("screen", -.66, .05, .045, .66, .67, .046, true, 8); plain(); pop();
        return this;
    }

    private void draw(Part a, String tex) {
        Layer l = layer(tex);
        boolean own = tex.contains("/");
        float[] p = a.q;
        for (int q = 0; q < p.length; q += 20) {
            double ux = p[q + 5] - p[q], uy = p[q + 6] - p[q + 1], uz = p[q + 7] - p[q + 2], vx = p[q + 15] - p[q], vy = p[q + 16] - p[q + 1], vz = p[q + 17] - p[q + 2];
            double nx = vy * uz - vz * uy, ny = vz * ux - vx * uz, nz = vx * uy - vy * ux;
            if (nx * nx + ny * ny + nz * nz < 1e-12) continue;
            for (int c = 0; c < 4; c++) vertex(l, p[q + c * 5], p[q + c * 5 + 1], p[q + c * 5 + 2], nx, ny, nz, own ? p[q + c * 5 + 3] : c == 1 || c == 2 ? 1 : 0, own ? p[q + c * 5 + 4] : c > 1 ? 1 : 0);
        }
    }

    /** What is built keeps its own colours in every skin. */
    private void piece(Part a) {
        String s = skin;
        skin = "";
        draw(a, a.tex);
        skin = s;
    }

    /**
     * parts = what stands on the plate or shall be built (may be empty). done 0..1 = how far, below 0 = only its shape in light, above 1 = finished.
     */
    public BayModel moving(List<Part> parts, double done, boolean near) {
        double w = T, len = length(parts), t = done < 0 ? 0 : done > 1 ? len + .7 : done * len, ready = done > 1 ? 1 : 0;
        lights(ready);
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s);
            boolean lit = ready > 0 || done >= 0 && (int) (w * 3 + s) % 2 == 0;
            shine(lit ? 1 : .35, lit ? .72 : .22, lit ? .25 : .08); for (double x : new double[] { -2.6, 0, 2.6 }) box("white", x - .35, .12, 4.5, x + .35, .22, 4.53, true, 8); plain(); pop();
        }
        double[][] hand = new double[4][];
        double[] crane = { 0, 6.2, -2.8 };
        int armNo = 0;
        double turn = ready > 0 ? w * .35 : 0;
        for (int i = 0; i < parts.size(); i++) {
            Part a = parts.get(i);
            double at = FIRST + i * STEP, x = t - at;
            int who = armNo % 4;
            if (!a.big) armNo++;
            double tx = a.mid[0], ty = a.mid[1] + BASE, tz = a.mid[2], sx = Math.signum(ARM[who][0]), sz = Math.signum(ARM[who][1]);
            if (x > 1.05) {   // it is in
                push(); move(0, BASE, 0); ry(turn); piece(a); pop();
                double f = 1 - (x - 1.05) / .35;
                if (f > 0 && near) {
                    if (!a.big) halo(tx + sx * a.half[0], ty, tz, .8 * f + .3, .9 * f, .75 * f, .45 * f);
                    double old = T;
                    T = t;
                    for (int k = 0; k < (a.big ? 4 : 1); k++) sparks(tx + (a.big ? k % 2 == 0 ? 1 : -1 : sx) * a.half[0], a.big ? ty - a.half[1] + .05 : ty, tz + (a.big ? k < 2 ? a.half[2] : -a.half[2] : 0), at + 1.05, at + 1.35, 80, 2, 2.4, 100 + i * 4 + k, 1, .85, .5);
                    T = old;
                }
            } else {
                push(); move(0, BASE, 0); mode = "a";
                double g = (x > 0 ? .8 : 1) * (a.q.length > 2000 ? .25 : 1), u = .55 + .45 * Math.sin(a.mid[1] * 5 - w * 5);
                shine((.02 + .03 * u) * g, (.085 + .085 * u) * g, (.12 + .12 * u) * g); draw(a, "white"); plain(); pop();
                if (x > 0) {
                    double k = step(.18, 1.0, x), fx = a.big ? 0 : ARM[who][0] * 1.02, fy = a.big ? 6.2 : 1.1, fz = a.big ? -3.2 : ARM[who][1] * 1.42;
                    double X = lerp(fx, tx, k), Z = lerp(fz, tz, k), Y = a.big ? lerp(fy, ty, step(.55, 1.05, x)) : lerp(fy, ty, k) + Math.sin(k * Math.PI) * .8;
                    push(); move(X - a.mid[0], Y - a.mid[1], Z - a.mid[2]); piece(a); pop();
                    if (a.big) crane = new double[] { X, Y + a.half[1], Z };
                    else hand[who] = new double[] { X + sx * (a.half[0] + .22), Y + .1, Z + sz * a.half[2] * .4 };
                }
            }
            double back = x - 1.05;
            if (done > 1) continue;
            if (!a.big && back > 0 && back < 1.4 && hand[who] == null) {
                double k = step(.3, .95, back);
                hand[who] = new double[] { lerp(tx + sx * (a.half[0] + .22), ARM[who][0] * 1.02, k), lerp(ty + .1, 1.4, k) + Math.sin(k * Math.PI) * .7, lerp(tz, ARM[who][1] * 1.42, k) };
            }
            if (a.big && back > 0 && back < .7) { double k = step(.1, .7, back); crane = new double[] { lerp(tx, 0, k), lerp(ty + a.half[1], 6.2, k), lerp(tz, -2.8, k) }; }
        }
        // the crane
        double bx = crane[0];
        box("brass", bx - .42, 8.15, -4.3, bx + .42, 8.5, 4.3); box("hazard", bx - .45, 8.2, -4.45, bx + .45, 8.45, -4.3); box("hazard", bx - .45, 8.2, 4.3, bx + .45, 8.45, 4.45);
        box("dark", bx - .55, 7.75, crane[2] - .5, bx + .55, 8.6, crane[2] + .5); box("copper", bx - .3, 8.6, crane[2] - .3, bx + .3, 8.85, crane[2] + .3);
        for (int s = -1; s <= 1; s += 2) box("dark", bx + s * .2 - .03, crane[1] + .25, crane[2] - .03, bx + s * .2 + .03, 7.8, crane[2] + .03);
        box("brass", bx - .38, crane[1] + .08, crane[2] - .38, bx + .38, crane[1] + .32, crane[2] + .38); box("dark", bx - .3, crane[1], crane[2] - .3, bx + .3, crane[1] + .1, crane[2] + .3);
        for (int i = 0; i < 4; i++) arm(ARM[i][0], ARM[i][1], hand[i] != null ? hand[i] : new double[] { ARM[i][0] * .86, 2.7 + .1 * Math.sin(w * 1.5 + i), ARM[i][1] * .6 });
        if (ready > 0) halo(0, .7, 0, 2.6, .10, .08, .04);
        return this;
    }

    /** Two thick pieces with joints; the hand stands at h. */
    private void arm(double ax, double az, double[] h) {
        double sy = 1.15, dx = h[0] - ax, dy = h[1] - sy, dz = h[2] - az, d = Math.min(4.55, Math.sqrt(dx * dx + dy * dy + dz * dz)), L = 2.3, fl = Math.max(1e-4, Math.hypot(dx, dz));
        double up = Math.atan2(dy, fl) + Math.acos(clamp(d / 2 / L)), ex = ax + dx / fl * Math.cos(up) * L, ey = sy + Math.sin(up) * L, ez = az + dz / fl * Math.cos(up) * L;
        beam("steel_s", ax, sy, az, ex, ey, ez, .5, .5); beam("copper", ax, sy + .02, az, ex, ey + .02, ez, .62, .22);
        beam("brass", ex, ey, ez, h[0], h[1], h[2], .42, .42); beam("dark", ex, ey, ez, h[0], h[1], h[2], .5, .16);
        cube("dark", ax, sy, az, .46); cube("dark", ex, ey, ez, .4); box("brass", ex - .46, ey - .2, ez - .2, ex + .46, ey + .2, ez + .2, true, 63); box("brass", ex - .2, ey - .2, ez - .46, ex + .2, ey + .2, ez + .46, true, 63);
        cube("dark", h[0], h[1], h[2], .27);
        push(); move(h[0], h[1], h[2]); ry(Math.atan2(-Math.signum(ax), 0)); for (int s = -1; s <= 1; s += 2) box("steel_s", s * .2 - .07, -.1, 0, s * .2 + .07, .1, .46, true, 63); pop();
    }
}
