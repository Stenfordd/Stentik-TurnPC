package dev.stentik.ctccore.client;

/**
 * 3.8 the look of the Grand Cog: an eight-sided platform of 11 x 11 with four pillars, a crown and two cog rings that turn around a ball of Matter.
 * Middle of the floor at 0, right +x, front +z. In the middle of the floor a glass of 3 x 3 over the Beacon.
 */
public final class CogModel extends MachineModel {
    private static final double R = 5.5, CUT = R * Math.tan(Math.PI / 8), FLOOR = 1, MID = 5.7, PILLAR = 3.18;
    private static final String G = "grand", D = "grand_dark", B = "grand_brass";
    /** Where the shaft comes in: the middle of this block. */
    public static final double DRIVE_Y = 1.5;

    public CogModel(String skin) {
        this.skin = skin;
    }

    private void lights(double on, double power) {
        lights.clear();
        ambient = .98;
        light(0, MID, 0, (.25 + .75 * on) * (.8 + .4 * power), (.18 + .55 * on) * (.8 + .4 * power), (.35 + 1.05 * on) * (.8 + .4 * power), 7);
        light(0, 1.5, 0, .14 + .3 * on, .25 + .6 * on, .3 + .62 * on, 4.6);
        for (int s = 0; s < 4; s++) { double q = Math.PI / 2 * s + Math.PI / 4; light(Math.sin(q) * 4.0, 4.6, Math.cos(q) * 4.0, .05 * on, .3 * on, .34 * on, 3); light(Math.sin(q) * 5.6, 8.3, Math.cos(q) * 5.6, .1 + .5 * on, .07 + .33 * on, .03 + .12 * on, 2.6); }
    }

    // ------------------------------------------------------------------ the platform

    /** Half the width of the eight-sided floor at this depth. */
    private static double wide(double z, double r) {
        return Math.min(r, r * Math.sqrt(2) - Math.abs(z));
    }

    /** The eight-sided floor in tiles of a block; the glass and the stairs stay open. */
    private void floor(String tex, double y, double r) {
        Layer l = layer(tex);
        double c = r * Math.tan(Math.PI / 8), k = unit(tex);
        double[] zs = { -r, -4.5, -3.5, -2.5, -c, -1.5, -.5, .5, 1.5, c, 2.5, 3.5, 4.5, r };
        for (int i = 0; i + 1 < zs.length; i++) for (double x = -5.5; x < 5.4; x++) {
            double z0 = zs[i], z1 = zs[i + 1], mz = (z0 + z1) / 2, mx = x + .5;
            if (Math.abs(mx) < 1.5 && (Math.abs(mz) < 1.5 || mz > 4.5)) continue;
            double w0 = wide(z0, r), w1 = wide(z1, r);
            double[] X = { Math.max(-w0, Math.min(w0, x)), Math.max(-w0, Math.min(w0, x + 1)), Math.max(-w1, Math.min(w1, x + 1)), Math.max(-w1, Math.min(w1, x)) }, Z = { z0, z0, z1, z1 };
            if (X[1] - X[0] < 1e-6 && X[2] - X[3] < 1e-6) continue;
            for (int q = 0; q < 4; q++) vertex(l, X[q], y, Z[q], 0, 1, 0, (X[q] + 5.5) * k, (Z[q] + 5.5) * k);
        }
    }

    /** The lamps: 1 = on. */
    private double lit = 1;

    public CogModel walls(boolean on) {
        lit = on ? 1 : .3;
        lights(on ? 1 : 0, .3);
        floor("grand_floor", FLOOR, R - .1);
        for (int s = 0; s < 8; s++) {
            push(); ry(Math.PI / 4 * s);
            double a = CUT, b = a - .05;
            if (s == 0) for (int q = -1; q <= 1; q += 2) { double x0 = q > 0 ? 1.5 : -a, x1 = q > 0 ? a : -1.5; side(x0, x1, 2); }
            else side(-a, a, 3);
            // the seam where two sides meet
            push(); move(a, 0, R); ry(Math.PI / 8); box("grand_dark", -.16, 0, -.2, .16, .98, .05, true, 63); box("grand_brass", -.18, .99, -.26, .18, 1.07, .07, true, 63); pop();
            pop();
        }
        // the stairs, let in so that nothing stands out of the 11 x 11
        box("grand", -1.5, 0, 4.5, 1.5, .5, 5.5); box("grand_brass", -1.5, .46, 5.44, 1.5, .52, 5.52); box("grand_dark", -1.5, .5, 4.46, 1.5, .96, 4.5); box("grand_brass", -1.5, .95, 4.44, 1.5, 1.01, 4.52);
        for (int q = -1; q <= 1; q += 2) box("grand_dark", q * 1.5 - .04, 0, 4.5, q * 1.5 + .04, .985, 5.46);
        // thin lines in the floor that lead to the pillars
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 4 + Math.PI / 2 * s); box("grand_brass", -.5, 1, 2.35, -.44, 1.012, 4.2); box("grand_brass", .44, 1, 2.35, .5, 1.012, 4.2); pop(); }
        glass();
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 4 + Math.PI / 2 * s); move(0, 0, PILLAR * Math.sqrt(2)); pillar(); pop(); }
        crown();
        drive();
        power();
        for (int q = -1; q <= 1; q += 2) port(q);
        desk();
        return this;
    }

    /** One side of the platform from x0 to x1: panels between thin ribs, a thin brass line on top and at the bottom. */
    private void side(double x0, double x1, int panels) {
        box("grand_dark", x0, 0, R - .5, x1, .16, R + .02); box("grand", x0, .16, R - .5, x1, .9, R - .06); box("grand_dark", x0, .88, R - .6, x1, .985, R);
        box("grand_brass", x0, .985, R - .14, x1, 1.05, R + .03); box("grand_brass", x0, .15, R - .1, x1, .19, R + .03);
        double w = (x1 - x0) / panels;
        for (int i = 0; i <= panels; i++) { double x = x0 + i * w; if (i > 0 && i < panels) box("grand_dark", x - .06, .18, R - .2, x + .06, .9, R); }
    }

    private void glass() {
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); box("grand_dark", -1.5, .1, 1.5, 1.5, 1, 1.54); box("grand_brass", -1.56, .98, 1.49, 1.56, 1.03, 1.57); pop(); }
        box("grand_dark", -1.5, .05, -1.5, 1.5, .1, 1.5);
        for (int s = -1; s <= 1; s += 2) { box("grand_brass", s * .5 - .02, .96, -1.5, s * .5 + .02, 1.005, 1.5); box("grand_brass", -1.5, .96, s * .5 - .02, 1.5, 1.005, s * .5 + .02); }
        // the panes; the Beacon in the middle is the real block
        mode = "t"; for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) box("glass_cold", x - .5, .985, z - .5, x + .5, .985, z + .5, false, 1); plain();
    }

    /** Stands with its face to the outside (+z), the middle of the machine behind it. */
    private void pillar() {
        box(D, -.86, 1, -.86, .86, 1.16, .86); box(B, -.8, 1.16, -.8, .8, 1.22, .8);
        box(G, -.7, 1.22, -.7, .7, 2.2, .7); box(D, -.78, 2.2, -.78, .78, 2.4, .78); box(B, -.72, 2.4, -.72, .72, 2.46, .72); box(D, -.58, 2.46, -.58, .58, 2.8, .58);
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); frame(.34, 1.36, 2.06, .7); box(G, -.2, 1.5, .7, .2, 1.92, .78); box(B, -.08, 1.63, .78, .08, 1.79, .84); pop(); }
        // the column: four edges around the line of light
        box(D, -.28, 2.8, -.28, .28, 7.3, .28);
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) box(G, x * .3 - .17, 2.8, z * .3 - .17, x * .3 + .17, 7.3, z * .3 + .17);
        for (double y : new double[] { 3.7, 6.0 }) { box(D, -.55, y, -.55, .55, y + .36, .55); box(B, -.57, y + .15, -.57, .57, y + .21, .57); }
        // the head with a lamp on every side
        box(D, -.6, 7.1, -.6, .6, 7.4, .6); box(B, -.64, 7.4, -.64, .64, 7.47, .64); box(G, -.62, 7.47, -.62, .62, 8.75, .62); box(D, -.72, 8.75, -.72, .72, 8.95, .72); box(B, -.66, 8.95, -.66, .66, 9.01, .66);
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); frame(.36, 7.7, 8.5, .62); shine(lit, .8 * lit, .47 * lit); box("white", -.3, 7.76, .6, .3, 8.44, .64, true, 8); plain(); box(B, -.03, 7.76, .62, .03, 8.44, .67); pop(); }
        // the arm up to the crown
        box(G, -.4, 9.01, -.4, .4, 9.3, .4);
        beam(G, 0, 9.18, .22, 0, 10.24, -1.3, .56, .46);
        for (int q = -1; q <= 1; q += 2) beam(B, q * .26, 9.43, .28, q * .26, 10.45, -1.2, .1, .1);
    }

    /** A thin brass frame on a wall at z. */
    private void frame(double w, double y0, double y1, double z) {
        box(B, -w, y0, z, w, y0 + .06, z + .06); box(B, -w, y1 - .06, z, w, y1, z + .06); box(B, -w, y0 + .06, z, -w + .06, y1 - .06, z + .06); box(B, w - .06, y0 + .06, z, w, y1 - .06, z + .06);
    }

    /** The crown, a round frame of 32 pieces, and four claws that point at the ball. */
    private void crown() {
        double r = 3.3, y = 10.0;
        int n = 32;
        for (int i = 0; i < n; i++) {
            push(); ry(Math.PI * 2 * i / n);
            double h = r * Math.tan(Math.PI / n);
            box(D, -h, y, r - .42, h, y + .46, r - .04, true, 63); box(B, -h, y + .46, r - .46, h, y + .53, r, true, 63); box(B, -h, y - .07, r - .46, h, y, r, true, 63);
            if (i % 8 == 0) { box(G, -.42, y - .16, r - .56, .42, y + .64, r + .16, true, 63); box(B, -.46, y + .64, r - .6, .46, y + .71, r + .2, true, 63); box(B, -.46, y - .23, r - .6, .46, y - .16, r + .2, true, 63); box(B, -.1, y + .06, r + .16, .1, y + .42, r + .2, true, 63); }
            else if (i % 4 == 0) { box(G, -.4, y - .1, r - .5, .4, y + .58, r + .08, true, 63); }
            else if (i % 2 == 0) box(B, -.05, y, r - .05, .05, y + .46, r - .02, true, 63);
            pop();
        }
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s);
            beam(G, 0, 9.95, 3.05, 0, 9.3, 2.4, .32, .32); beam(G, 0, 9.35, 2.42, 0, 8.6, 1.95, .26, .26); beam(B, 0, 8.66, 1.98, 0, 8.1, 1.5, .16, .16);
            box(D, -.2, 9.14, 2.2, .2, 9.52, 2.58); box(B, -.22, 9.29, 2.18, .22, 9.37, 2.6);
            pop();
        }
    }

    /** Left: the bearing of the shaft; the big cog itself turns in {@link #moving}, half of it in the floor. */
    private void drive() {
        box(D, -5.3, 1, -1.75, -4.4, 1.06, 1.75); for (int q = -1; q <= 1; q += 2) { box(B, -5.34, 1, q * 1.75 - .05, -4.36, 1.1, q * 1.75 + .05); }
        box(B, -5.36, 1, -1.8, -5.28, 1.1, 1.8); box(B, -4.42, 1, -1.8, -4.34, 1.1, 1.8);
        box(G, -4.36, 1, -.42, -3.7, 1.92, .42); box(D, -4.4, 1.92, -.48, -3.64, 2.06, .48); box(B, -4.42, 2.06, -.44, -3.68, 2.11, .44); box(B, -3.7, 1.28, -.22, -3.66, 1.72, .22);
        box(G, -5.5, 1, -.36, -5.26, 1.9, .36); box(B, -5.52, 1.9, -.38, -5.24, 1.96, .38);
    }

    /** Right: the copper port for FE. */
    private void power() {
        box(D, 4.2, 1, -.66, 5.46, 1.14, .66); box("copper", 4.5, 1.14, -.5, 5.42, 1.92, .5); box(D, 4.44, 1.92, -.56, 5.46, 2.06, .56); box("copper", 5.4, 1.2, -.34, 5.5, 1.8, .34); box(D, 5.5, 1.32, -.2, 5.51, 1.68, .2, true, 32);
        box(G, 4.2, 1.14, -.42, 4.5, 1.8, .42);
        for (int i = 0; i < 3; i++) { box(D, 4.62 + i * .28, 2.06, -.3, 4.78 + i * .28, 2.16, .3); box("copper", 4.64 + i * .28, 2.16, -.26, 4.76 + i * .28, 2.34, .26); }
    }

    /** Back: a belt in on the left for the stone, a belt out on the right, each with its hood. */
    private void port(int q) {
        double x = q * 1.05;
        box(D, x - .62, 1, -5.5, x + .62, 1.1, -2.5); box(G, x - .6, 1.1, -5.5, x - .42, 1.62, -2.6); box(G, x + .42, 1.1, -5.5, x + .6, 1.62, -2.6); box(B, x - .62, 1.62, -5.52, x - .4, 1.67, -3.8); box(B, x + .4, 1.62, -5.52, x + .62, 1.67, -3.8);
        tint(.5, .5, .52); box(D, x - .42, 1.1, -5.46, x + .42, 1.46, -2.8); plain();
        box(G, x - .7, 1.1, -3.8, x - .42, 2.5, -2.5); box(G, x + .42, 1.1, -3.8, x + .7, 2.5, -2.5); box(G, x - .42, 1.1, -2.9, x + .42, 2.5, -2.5); box(G, x - .42, 2.2, -3.8, x + .42, 2.5, -2.9);
        box(D, x - .78, 2.5, -3.9, x + .78, 2.68, -2.42); box(D, x - .6, 2.68, -3.7, x + .6, 2.86, -2.6); box(B, x - .8, 2.56, -3.92, x + .8, 2.61, -2.4);
        push(); move(x, 0, -3.8); ry(Math.PI); frame(.48, 1.46, 2.26, 0); pop();
        push(); move(x, 0, -2.5); frame(.42, 1.35, 2.25, 0); pop();
    }

    /** The desk with the gauge at the right pillar in the front; the stairs stay free. */
    private void desk() {
        push(); move(2.25, 1, 4.72);
        box("grand_dark", -.56, 0, -.34, .56, .12, .34); box("grand", -.48, .12, -.26, .48, .95, .22); box("grand_brass", -.52, .9, -.3, .52, .96, .27);
        move(0, 1.33, .02); rx(-.28);
        box("grand", -.6, -.42, -.16, .6, .46, .1); for (int q = -1; q <= 1; q += 2) { box("grand_brass", q * .6 - .03, -.44, -.17, q * .6 + .03, .48, .13); box("grand_brass", -.62, q > 0 ? .44 : -.46, -.17, .62, q > 0 ? .5 : -.4, .13); }
        // the dial
        for (int i = 0; i < 4; i++) { push(); rz(Math.PI / 4 * i); box("grand_dark", -.37 * .414, -.37, .1, .37 * .414, .37, .125 + i * .0004); tint(.93, .88, .74); box("white", -.31 * .414, -.31, .11, .31 * .414, .31, .132 + i * .0004); plain(); pop(); }
        for (int i = 0; i <= 8; i++) { push(); rz(2.1 - i * 4.2 / 8); if (i > 6) tint(.75, .12, .08); else tint(.15, .13, .12); box("white", -.011, .225, .132, .011, .285, .138); plain(); pop(); }
        box("grand_brass", -.53, -.3, .1, -.45, -.14, .16); box("grand_brass", .45, -.3, .1, .53, -.14, .16);
        pop();
    }

    // ------------------------------------------------------------------ what moves

    /** on 0..1 = it has power, turn = angle of the shaft, load 0..1 = how much of what it may take, charge 0..1 = Overdrive, power 0..1 = from a few SU to millions, gauge 0..1. */
    public CogModel moving(double on, double turn, double load, double charge, double power, double gauge, boolean near) {
        lights(on, power);
        double t = T;
        // the big cog and the shaft on the left
        push(); move(-4.85, DRIVE_Y, 0); ry(Math.PI / 2); rz(turn); gear(1.42, 16, .4); box(G, -.125, -.125, -.66, .125, .125, .6); pop();
        // the cogs on the pillars, two of them against the other two
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 4 + Math.PI / 2 * s); move(0, 0, PILLAR * Math.sqrt(2));
            for (int q = -1; q <= 1; q += 2) { push(); move(q * .64, 5.05, 0); ry(Math.PI / 2); rz((s % 2 == 0 ? 1 : -1) * turn * 1.5); gear(.74, 12, .2); pop(); }
            // the line of light: each pillar is a quarter of the Overdrive
            double f = clamp(charge * 4 - s), y0 = 2.82, y1 = 7.08, y = lerp(y0, y1, f);
            for (int q = 0; q < 2; q++) {
                push(); ry(Math.PI * q);
                shine(.05 + .05 * on, .16 + .12 * on, .19 + .14 * on); box("white", -.075, y0, .28, .075, y1, .31, true, 8 | 16 | 32);
                if (f > 0) for (int i = 0; i < 24; i++) { double a = lerp(y0, y1, i / 24.0), b = Math.min(y, lerp(y0, y1, (i + 1) / 24.0)), w = .8 + .2 * Math.sin(i * .6 - t * 4); if (b <= a) break; shine(.25 * w, .95 * w, w); box("white", -.075, a, .31, .075, b, .33, true, 8 | 16 | 32); }
                plain(); pop();
            }
            if (f > 0 && f < 1) halo(0, y, .36, .3, .1, .35, .4);
            pop();
        }
        // light under the glass
        double b = .35 + .65 * on;
        halo(0, 1.05, 0, 1.3, .08 * b, .24 * b, .28 * b);
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); shine(.1 + .3 * on, .3 + .65 * on, .35 + .65 * on); box("white", -1.42, 1.004, 1.43, 1.42, 1.012, 1.46, true, 1); plain(); pop(); }
        // the needle
        push(); move(2.25, 2.33, 4.74); rx(-.28); rz(2.1 - 4.2 * clamp(gauge + .006 * Math.sin(t * 9) * on)); tint(.7, .08, .05); box("white", -.014, -.06, .14, .014, .24, .15, true, 63); plain(); cube("grand_brass", 0, 0, .145, .03); pop();
        // the belts run: stone in on the left, goods out on the right
        for (int q = -1; q <= 1; q += 2) for (int i = 0; i < 9; i++) { double z = -5.44 + (i + (q < 0 ? t * 1.6 * on : 100 - t * 1.6 * on) % 1) * .29; tint(.72, .72, .75); box(D, q * 1.05 - .4, 1.46, z, q * 1.05 + .4, 1.475, z + .1, true, 61); plain(); }
        // FE port
        shine(.2 + .8 * on, .25 + .2 * on, .1); box("white", 5.505, 1.42, -.1, 5.515, 1.58, .1, true, 32); plain();
        rings(on, turn, power);
        ball(on, power);
        if (near && on > 0) claws(on, power);
        if (power > .55) ray(clamp((power - .55) / .45) * on);
        return this;
    }

    /** A cogwheel around z: rim, teeth, four spokes, hub. */
    private void gear(double r, int teeth, double thick) {
        double w = r * Math.tan(Math.PI / teeth), in = r * .74, t = thick / 2;
        for (int i = 0; i < teeth; i++) {
            push(); rz(Math.PI * 2 * i / teeth);
            box(B, -w, in, -t, w, r, t, true, 63); box("grand_bronze", -w * .78, in - .05, -t * .6, w * .78, in, t * .6, true, 63); box(B, -w * .5, r, -t * .9, w * .5, r * 1.16, t * .9, true, 63);
            pop();
        }
        for (int i = 0; i < 2; i++) { push(); rz(Math.PI / 2 * i); box(D, -in, -r * .1, -t * .5, in, r * .1, t * .5 + i * .002); pop(); }
        box(D, -r * .28, -r * .28, -t * 1.3, r * .28, r * .28, t * 1.3, true, 63); box(B, -r * .15, -r * .15, -t * 1.5, r * .15, r * .15, t * 1.5, true, 63);
    }

    private void rings(double on, double turn, double power) {
        double t = T, sway = .05 * Math.sin(t * .6) * on;
        for (int k = 0; k < 2; k++) {
            double r = k == 0 ? 2.85 : 2.3;
            push(); move(0, MID, 0); ry((k == 0 ? .5 : 2.5) + turn * .05); rx(k == 0 ? .34 + sway : .62 - sway); ry(k == 0 ? turn * .32 : -turn * .45);
            int n = k == 0 ? 48 : 40;
            for (int i = 0; i < n; i++) {
                push(); ry(Math.PI * 2 * i / n);
                double h = r * Math.tan(Math.PI / n);
                box(B, -h, -.15, r - .24, h, .15, r, true, 63); box("grand_bronze", -h, -.06, r - .28, h, .06, r - .24, true, 4);
                if (i % 2 == 0) box(B, -h * .9, -.12, r, h * .9, .12, r + .17, true, 63);
                if (i % 8 == 0) { box(D, -h * 1.25, -.2, r - .32, h * 1.25, .2, r + .05, true, 63); shine(.12 + .38 * on, .3 + .65 * on, .34 + .66 * on); box("white", -h * .6, .2, r - .2, h * .6, .215, r - .08, true, 63); box("white", -h * .6, -.215, r - .2, h * .6, -.2, r - .08, true, 63); plain(); }
                pop();
            }
            pop();
        }
    }

    /** The ball of Matter: a white heart and cubes that fly around it; more of them the more SU it gets. */
    private void ball(double on, double power) {
        double t = T, beat = 1 + .05 * Math.sin(t * 2.2) * on, s = (.30 + .16 * power) * beat;
        push(); move(0, MID, 0);
        push(); ry(t * .5 * on); rx(.6 + t * .3 * on);
        if (on > 0) { shine(.35 + .65 * on, .3 + .68 * on, .4 + .6 * on); cube("white", 0, 0, 0, s); plain(); } else cube("void_s", 0, 0, 0, s);
        pop();
        int n = 26 + (int) Math.round(34 * power);
        for (int i = 0; i < n; i++) {
            double r = .78 + .42 * (i % 3) + .2 * hash(i, 3, 1), a = i * 2.39996 + t * (i % 3 == 1 ? -.5 : .4) * on, e = Math.asin(1 - 2 * (i + .5) / n) * .85 + .08 * Math.sin(t + i) * on, c = .075 + .085 * hash(i, 3, 4);
            push(); move(Math.cos(a) * Math.cos(e) * r, Math.sin(e) * r, Math.sin(a) * Math.cos(e) * r); ry(i + t * .8 * on); rx(i * 1.7 + t * .6 * on);
            double l = .35 + .65 * on;
            if (i % 4 == 0) { shine(l, l, l); cube("matter_cyan", 0, 0, 0, c * .9); }
            else if (i % 4 < 3) { shine(l, l, l); cube("matter", 0, 0, 0, c * 1.1); }
            else { shine(l, l, l); cube("matter_dark", 0, 0, 0, c * 1.25); }
            plain(); pop();
        }
        pop();
        halo(0, MID, 0, 1.7 + .8 * power, .5 * on, .34 * on, .68 * on);
        halo(0, MID, 0, 3.6 + .8 * power, .17 * on, .11 * on, .3 * on);
    }

    /** Thin light from the four claws into the ball. */
    private void claws(double on, double power) {
        for (int s = 0; s < 4; s++) {
            double w = .5 + .5 * Math.sin(T * 6 + s * 1.9);
            if (w < .25) continue;
            push(); ry(Math.PI / 2 * s);
            mode = "a"; shine(.10 * w * on, .34 * w * on, .42 * w * on); beam("white", 0, 8.1, 1.55, .1 * Math.sin(T * 9 + s), MID + .3, .2, .05 + .04 * power, .05 + .04 * power); plain();
            pop();
        }
    }

    /** The beam into the sky, from the ball up. */
    private void ray(double k) {
        mode = "a";
        for (int j = 0; j < 3; j++) {
            double r = .26 + j * .42, q = (j == 0 ? .6 : .2) * k;
            for (int i = 0; i < 10; i++) { double a = MID + .2 + i * i * .42, b = MID + .2 + (i + 1) * (i + 1) * .42, f = q * (1 - i / 10.0) * (.9 + .1 * Math.sin(T * 5 + i)); shine(.42 * f, .95 * f, f); push(); ry(T * .2 * (j % 2 == 0 ? 1 : -1)); box("white", -r, a, -r, r, b, r, true, 60); pop(); }
        }
        plain();
    }
}
