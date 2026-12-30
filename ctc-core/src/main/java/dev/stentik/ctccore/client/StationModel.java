package dev.stentik.ctccore.client;

/** 3.7 the look of the Research Station: 5 x 5 x 5 and closed. Middle of the floor at 0, right +x, front +z. */
public final class StationModel extends MachineModel {
    /** Where the gear floats; the chip flies around it and into it. */
    public static final double GEAR_Y = 2.5;
    private double p;

    public StationModel(String skin) {
        this.skin = skin;
    }

    private void lights(double on, double flash) {
        lights.clear();
        p = .28 + .72 * on;
        ambient = .88;
        light(0, 4.0, 0, .5 + .5 * on, .42 + .36 * on, .75 + .65 * on, 4.4);
        light(0, 1.2, 0, .3 * p, .2 * p, .6 * p, 3.4);
        for (int s = 0; s < 4; s++) { double q = Math.PI / 2 * s; light(Math.sin(q) * 3.6, 2.4, Math.cos(q) * 3.6, .24 * p, .16 * p, .5 * p, 3.6); }
        light(0, 2.6, 0, 1.6 * flash, 1.2 * flash, 2 * flash, 7);
    }

    public StationModel walls(boolean on) {
        lights(on ? 1 : 0, 0);
        shadow(4.4, 4.4);
        box("dark", -2.65, 0, -2.65, 2.65, .3, 2.65);
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s);
            // the closed lower part and the sill
            box("navy", -2.5, .3, 1.9, 1.9, 1.05, 2.5); box("brass", -2.56, 1.05, 1.95, 1.95, 1.2, 2.56);
            // corners
            box("navy", 1.62, 1.2, 1.62, 2.5, 4.05, 2.5); box("brass", 1.56, 1.9, 1.56, 2.55, 2.02, 2.55); box("brass", 1.56, 3.3, 1.56, 2.55, 3.42, 2.55);
            // the window: cut corners and thin bars
            mode = "t"; box("glass_violet", -1.62, 1.2, 2.2, 1.62, 4.05, 2.2, false, 8); plain();
            for (int q = -1; q <= 1; q += 2) {
                for (int i = 0; i < 3; i++) {
                    double c = .5 - i * .17;
                    box("navy_s", q > 0 ? 1.62 - c : -1.62, 1.2 + i * .17, 2.08, q > 0 ? 1.62 : -1.62 + c, 1.2 + (i + 1) * .17, 2.32);
                    box("navy_s", q > 0 ? 1.62 - c : -1.62, 4.05 - (i + 1) * .17, 2.08, q > 0 ? 1.62 : -1.62 + c, 4.05 - i * .17, 2.32);
                }
                box("brass", q * .56 - .03, 1.2, 2.15, q * .56 + .03, 4.05, 2.27);
            }
            // the roof, stepped
            box("brass", -2.56, 4.05, 1.95, 1.95, 4.2, 2.56); box("navy", -2.5, 4.2, 1.75, 1.75, 4.6, 2.5); box("navy_s", -2.0, 4.6, 1.35, 1.35, 4.85, 2.0); box("brass", -1.45, 4.85, 1.2, 1.2, 4.97, 1.45);
            box("navy_s", -1.98, 4.0, 1.2, 1.98, 4.05, 1.98, false, 2);
            pop();
        }
        mode = "t"; box("glass_violet", -1.25, 4.9, -1.25, 1.25, 4.9, 1.25, false, 1); plain();
        for (int i = 0; i < 2; i++) { push(); ry(Math.PI / 2 * i); box("brass", -.05, 4.88, -1.25, .05, 4.95, 1.25); pop(); }
        for (int s = -1; s <= 1; s += 2) box("dark", s * 1.7 - .06, 4.85, -1.76, s * 1.7 + .06, 5.75, -1.64);
        // the desk in the front; any other place works too
        box("brass", -.62, .58, 2.5, .62, 1.1, 2.6);
        // inside: floor and table
        box("navy", -1.9, .9, -1.9, 1.9, 1.05, 1.9, false, 1);
        for (int i = 0; i < 4; i++) { push(); ry(Math.PI * i / 8); box("dark", -.36, 1.05, -.86, .36, 1.35, .86); box("brass", -.3, 1.35, -.72, .3, 1.45, .72); pop(); }
        return this;
    }

    /** on 0..1 = has power, work 0..1 = the lasers, done 0..1 = how far it is, flash 0..1 = it has just finished. */
    public StationModel moving(double on, double work, double done, double flash, boolean gear, boolean near) {
        lights(on, flash);
        double t = T, P = p * (.9 + .1 * Math.sin(t * 5));
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s);
            strip(-1.55, .62, 2.5, 1.55, .72, 2.53, P, t, s);
            strip(1.98, 2.1, 2.5, 2.14, 3.22, 2.53, P, t, s + 2); strip(-2.14, 2.1, 2.5, -1.98, 3.22, 2.53, P, t, s + 3);
            strip(-1.2, 4.36, 2.5, 1.2, 4.44, 2.53, P, t, s + 1);
            if (s > 0) { mode = "a"; shine(.55 * on, .55 * on, .55 * on); box("screen", -.75, 2.32, 1.75, .75, 3.08, 1.751, true, 12); plain(); }   // small pictures of light by the walls
            pop();
        }
        for (int s = -1; s <= 1; s += 2) { double b = (int) (t * 2) % 2 == 0 ? 1 : .35; shine(b * (.3 + .7 * on), .3 * b, .9 * b * (.3 + .7 * on)); cube("white", s * 1.7, 5.8, -1.7, .08); plain(); }
        shine(.35 + .65 * on, .35 + .65 * on, .35 + .65 * on); box("screen", -.54, .64, 2.6, .54, 1.04, 2.61, true, 8); plain();
        ring(1.08, 1.0, 24, "white", P, t);
        shine(.5 * P + .1, .3 * P + .06, .9 * P + .1); box("white", -.3, 1.45, -.3, .3, 1.47, .3, true, 1); plain();
        mode = "a"; for (int i = 0; i < 3; i++) { double r = .3 + i * .16; shine(.10 * P, .07 * P, .20 * P); box("white", -r, 1.46, -r, r, 1.46 + 1.5 * on + .3, r, true, 60); } plain();
        // the ring with its four laser arms
        double low = 1 - .55 * work;
        push(); ry(t * .25 + work * .8);
        ringSolid(1.35, 3.92, 24);
        for (int i = 0; i < 4; i++) {
            push(); ry(Math.PI / 2 * i);
            double ey = 3.2 - .1 * (1 - low), er = 1.45, tipR = lerp(.75, 1.05, low), tipY = lerp(2.95, 3.5, low);
            beam("steel_s", 0, 3.88, 1.35, 0, ey, er, .16, .16); beam("brass", 0, ey, er, 0, tipY, tipR, .12, .12); cube("dark", 0, ey, er, .13); cube("dark", 0, tipY, tipR, .09);
            shine(.9, .5 + .3 * work, 1); cube("white", 0, tipY - .07, tipR - .07, .045); plain();
            if (work > .3) {
                double hx = .12 * Math.sin(t * 7 + i * 2), hy = GEAR_Y + .22 * Math.sin(t * 5 + i * 1.6);
                shine(1, .85, 1); beam("white", 0, tipY - .07, tipR - .07, hx, hy, .06, .02, .02);
                mode = "a"; shine(.55 * work, .25 * work, .85 * work); beam("white", 0, tipY - .07, tipR - .07, hx, hy, .06, .075, .075); plain();
            }
            pop();
        }
        pop();
        if (work > .5 && near) sparks(0, GEAR_Y + .05, 0, 0, 1e9, 46, 1.1, 1.3, 400, .95, .7, 1);
        if (gear) halo(0, GEAR_Y, 0, 1.7, .10 * P + .9 * flash, .06 * P + .7 * flash, .18 * P + flash);
        if (flash > 0) for (int i = 0; i < 14; i++) { double k = (t * .6 + hash(i, 9, 1)) % 1, q = hash(i, 9, 2) * 6.28 + t; shine(.8, .5, 1); cube("white", Math.cos(q) * .72, 1.7 + k * 1.7, Math.sin(q) * .72, .022 * Math.min(1, flash * 3)); plain(); }
        return this;
    }

    /** Where the chip is (x, y, z, size): it rises, circles around the gear and goes in at the end. */
    public static double[] chip(double t, double done) {
        double go = step(0, .2, done), in = step(.8, .98, done), q = t * 1.1, r = lerp(.95, 0, in);
        return new double[] { Math.sin(q) * r, lerp(1.75, GEAR_Y + .25, go) - .2 * in, Math.cos(q) * r, .42 * (1 - .45 * in) };
    }

    /** After a click: a wave of light over the whole outside, c = seconds since then. */
    public StationModel wave(double c) {
        if (c < 0 || c > 1) return this;
        double y = c * 5.4;
        mode = "a";
        for (int i = 0; i < 6; i++) { double h = y - i * .16, k = (1 - i / 6.0) * (1 - c); if (h < 0 || h > 5) continue; shine(.4 * k, .25 * k, .7 * k); box("white", -2.7, h, -2.7, 2.7, h + .16, 2.7, true, 60); }
        plain();
        return this;
    }
}
