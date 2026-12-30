package dev.stentik.ctccore.client;

/** 3.6 the look of the Foundry: middle of the floor at 0, right +x, front +z, one block = 1. The walls are built once, everything that moves in every picture. */
public final class FoundryModel extends Mesh {
    /** Something on the table: how far it is (0..1, below 0 = nothing) and its picture. */
    public record Cast(double done, Pic pic, boolean violet) {}

    public static final double[] PLACE = { -1.6, 0, 1.6 };
    public static final double TABLE_Z = 3.75, TABLE_Y = .87;
    /** look 0 orange, 1 white hot, 2 violet; hot = there is metal in it or a fire under it. */
    private final int look;
    private final boolean hot;
    private static final double[][] GLOW = { { 1, .58, .16 }, { 1, .86, .56 }, { .66, .34, 1 } };
    private double T, camX, camY, camZ;
    private double[] age;

    public FoundryModel(int look, boolean hot, String skin) {
        this.skin = skin;
        this.look = look;
        this.hot = hot;
    }

    private void lights(int floors, double pour, double arc, double rift) {
        lights.clear();
        if (hot) {
            double[] w = GLOW[look];
            light(0, 4.6, 0, w[0] * 1.5, w[1] * 1.5, w[2] * 1.5, 5.5);
            light(0, 3.2, 2.7, w[0] * .55, w[1] * .55, w[2] * .55, 5);
            light(3.4, 3.2, 0, w[0] * .4, w[1] * .4, w[2] * .4, 4);
            light(-3.4, 3.2, 0, w[0] * .4, w[1] * .4, w[2] * .4, 4);
            light(0, 3.2, -3.4, w[0] * .4, w[1] * .4, w[2] * .4, 4);
            light(0, .8, 2.7, .9, .42, .12, 2.6);
            light(0, 1.4, 4.2, w[0] * pour, w[1] * pour, w[2] * pour, 5);
        }
        light(0, 6.8, 0, .5 * arc, .7 * arc, arc, 5.5);
        light(0, 11.6, 0, .95 * rift, .45 * rift, 1.5 * rift, 6.5);
    }

    /** Falls in and stops with a small bounce. */
    private double drop(int floor, double late, double high) {
        double t = age[floor] - late, x = t / .55;
        if (x >= 1) { double q = (t - .55) * 9; return q < 3.14 ? Math.sin(q) * .07 * (1 - q / 3.14) : 0; }
        return x < 0 ? high : high * (1 - x * x);
    }

    // ------------------------------------------------------------------ what stands still

    /** age: seconds since each floor was put on (1 to 3), big when it is long there. */
    public FoundryModel walls(int floors, double[] age) {
        this.age = age;
        lights(floors, 0, hot && floors > 1 ? .5 : 0, floors > 2 ? .8 : 0);
        mode = "t"; shine(1, 1, 1); box("shadow", -4.2, 0, -4.2, 4.2, .008, 5.2, true, 1); plain();
        push(); move(0, -drop(1, 0, 0), 0);
        box("dark", -2.72, 0, -2.72, 2.72, .25, 2.5);
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s);
            box("brick", -2.5, .25, 1.6, -.95, 1.6, 2.5); box("brick", .95, .25, 1.6, 1.6, 1.6, 2.5); box("brick", -.95, 1.2, 1.6, .95, 1.6, 2.5);
            if (!hot) { tint(.16, .13, .12); box("white", -.95, .25, 1.7, .95, 1.2, 1.7, true, 8); plain(); }
            for (int i = 0; i < 6; i++) box("dark", -.86 + i * .32, .25, 2.36, -.74 + i * .32, 1.2, 2.46);
            box("brass", -1.1, 1.2, 2.44, 1.1, 1.36, 2.56);
            box("brass", -2.62, 1.6, 1.9, 1.9, 1.9, 2.62);
            box("steel", 1.75, 1.9, 1.75, 2.5, 5, 2.5);
            box("copper", 1.68, 2.35, 1.68, 2.57, 2.6, 2.57); box("copper", 1.68, 4.3, 1.68, 2.57, 4.55, 2.57);
            box("steel_s", -1.75, 1.9, 2.05, 1.75, 2.4, 2.4); box("steel_s", -1.75, 4.35, 2.05, 1.75, 5, 2.4);
            for (double x : new double[] { -.62, .5 }) box("dark", x, 2.4, 2.18, x + .12, 4.35, 2.36);
            box("brass", -1.75, 2.36, 2.3, 1.75, 2.48, 2.46); box("brass", -1.75, 4.28, 2.3, 1.75, 4.4, 2.46);
            mode = "t"; box("glass_warm", -1.75, 2.4, 2.22, 1.75, 4.35, 2.22, false, 8); plain();
            box("brass", -2.65, 5, 1.95, 1.95, 5.25, 2.65);
            pop();
        }
        box("dark", -2, 1.9, -2, 2, 2, 2);
        // the shaft goes in between the two sides
        for (int s = -1; s <= 1; s += 2) { box("brass", s * 2.6 - .12, 1.12, -.38, s * 2.6 + .12, 1.88, .38); box("dark", s * 2.62 - .12, 1.32, -.18, s * 2.62 + .12, 1.68, .18, true, 63); }
        for (int s = -1; s <= 1; s += 2) { push(); move(s * 2.12, 3.45, 2.53); box("brass", -.27, -.27, 0, .27, .27, .07, true, 63); tint(.95, .9, .8); box("white", -.2, -.2, .07, .2, .2, .085, true, 63); plain(); pop(); }
        // the spout, the runner and the casting table
        box("dark", -2.5, 0, 2.5, 2.5, .5, 4.45); box("hazard", -2.54, .36, 4.42, 2.54, .52, 4.5); box("tread", -2.5, .5, 2.5, 2.5, .56, 4.45);
        box("brick", -.42, 1.95, 2.35, .42, 2.12, 3.0); box("brick", -.42, 2.12, 2.35, -.24, 2.42, 3.0); box("brick", .24, 2.12, 2.35, .42, 2.42, 3.0);
        box("copper", -.5, 1.88, 2.3, .5, 2.6, 2.5);
        box("sand", -2.15, 1.35, 2.8, 2.15, 1.47, 3.3); box("sand", -2.15, 1.47, 2.8, 2.15, 1.66, 2.88);
        for (double[] a : new double[][] { { -2.15, -1.75 }, { -1.45, -.15 }, { .15, 1.45 }, { 1.75, 2.15 } }) box("sand", a[0], 1.47, 3.22, a[1], 1.66, 3.3);
        for (int s = -1; s <= 1; s += 2) { box("sand", s * 2.15 - .06, 1.35, 2.8, s * 2.15 + .06, 1.66, 3.3); box("dark", s * 1.95 - .1, .5, 2.95, s * 1.95 + .1, 1.35, 3.15); }
        for (double x : PLACE) box("sand", x - .65, .56, 3.1, x + .65, .84, 4.4, true, 63);
        pop();
        // chimneys on whatever is the roof now
        double roof = floors == 1 ? 5.2 : floors == 2 ? 8.85 : 9.7;
        push(); move(0, drop(floors, .85, 6), 0);
        for (int s = -1; s <= 1; s += 2) {
            box("copper", s * 1.25 - .27, roof, -2.6, s * 1.25 + .27, roof + 1.5, -2.06); box("dark", s * 1.25 - .36, roof + 1.2, -2.69, s * 1.25 + .36, roof + 1.5, -1.97); box("brass", s * 1.25 - .32, roof + .3, -2.65, s * 1.25 + .32, roof + .5, -2.01);
        }
        pop();
        if (floors > 1) tungsten();
        if (floors > 2) voidsteel();
        return this;
    }

    private void tungsten() {
        double y0 = 5.25;
        for (int s = 0; s < 4; s++) {
            push(); move(0, drop(2, s * .09, 9), 0); ry(Math.PI / 2 * s);
            box("tungsten", 1.8, y0, 1.8, 2.5, 8.6, 2.5); box("tung_trim", 1.74, y0 + .25, 1.74, 2.56, y0 + .5, 2.56); box("tung_trim", 1.74, 7.95, 1.74, 2.56, 8.2, 2.56);
            for (int i = 0; i < 4 && age[3] > 90000; i++) { if (i % 2 == 0) tint(.92, .9, .86); else tint(.62, .34, .22); double r = i % 2 == 0 ? .2 : .14; box("white", 2.15 - r, 8.88 + i * .13, 2.15 - r, 2.15 + r, 9.01 + i * .13, 2.15 + r, true, 63); plain(); }
            pop();
            push(); move(0, drop(2, .45 + s * .09, 9), 0); ry(Math.PI / 2 * s);
            box("tungsten_s", -1.8, y0, 2.05, 1.8, y0 + .55, 2.42); box("tungsten_s", -1.8, 8.1, 2.05, 1.8, 8.6, 2.42);
            box("tung_trim", -1.8, y0 + .5, 2.3, 1.8, y0 + .64, 2.48); box("tung_trim", -1.8, 8.0, 2.3, 1.8, 8.14, 2.48);
            box("dark", -.06, y0 + .6, 2.2, .06, 8.05, 2.38);
            mode = "t"; box("glass_cold", -1.8, y0 + .55, 2.24, 1.8, 8.1, 2.24, false, 8); plain();
            pop();
            push(); move(0, drop(2, .8 + s * .04, 8), 0); ry(Math.PI / 2 * s);
            box("tung_trim", -2.65, 8.6, 1.95, 1.95, 8.9, 2.65);
            for (double y : new double[] { 5.95, 6.6, 7.25 }) box("copper", -1.95, y, 1.65, 1.65, y + .26, 1.92);
            pop();
        }
    }

    private static final double[][] CLAW = { { 2.75, .42 }, { 3.0, .40 }, { 3.05, .37 }, { 2.9, .33 }, { 2.55, .28 }, { 2.05, .22 }, { 1.5, .15 } };

    private void voidsteel() {
        double y0 = 8.9;
        for (int s = 0; s < 4; s++) {
            push(); move(0, drop(3, s * .08, 9), 0); ry(Math.PI / 2 * s);
            box("void", -2.7, y0, 1.7, 1.7, y0 + .7, 2.7); box("brass", -2.75, y0 + .7, 1.95, 1.95, y0 + .84, 2.75);
            shine(.72, .36, 1); box("white", -1.9, y0 + .28, 2.7, 1.9, y0 + .4, 2.72, true, 63); plain();
            pop();
            push(); move(0, drop(3, .5 + s * .1, 8), 0); ry(Math.PI / 2 * s); move(0, y0 + 1.42, 2.3);
            box("void_s", -.3, -.6, -.3, .3, -.4, .3, true, 63); box("brass", -.2, -.42, -.2, .2, -.34, .2, true, 63);
            pop();
            push(); move(0, drop(3, .28 + s * .08, 9), 0); ry(Math.PI / 4 + Math.PI / 2 * s);
            for (int i = 0; i < CLAW.length; i++) {
                double y = y0 + .75 + i * .62, r = CLAW[i][1], n = i + 1 < CLAW.length ? CLAW[i + 1][0] : CLAW[i][0] - .3;
                push(); move(0, y, CLAW[i][0]); rx(Math.atan2(n - CLAW[i][0], .62)); box("void_s", -r, 0, -r, r, .74, r, true, 63);
                shine(.80, .42, 1); box("white", -r * .22, .06, -r - .012, r * .22, .68, -r, true, 63); box("white", -r * .22, .06, r, r * .22, .68, r + .012, true, 63); plain();
                if (i % 2 == 1) box("brass", -r - .04, .26, -r - .04, r + .04, .42, r + .04, true, 63);
                pop();
            }
            pop();
        }
    }

    // ------------------------------------------------------------------ what moves

    private void sprite(String tex, double x, double y, double z, double r) {
        double dx = camX - x, dy = camY - y, dz = camZ - z;
        push(); move(x, y, z); ry(Math.atan2(dx, dz)); rx(-Math.atan2(dy, Math.hypot(dx, dz))); box(tex, -r, -r, 0, r, r, 0, true, 8); pop();
    }

    private void halo(double x, double y, double z, double r, double k) {
        double[] w = GLOW[look];
        if (k < .01) return;
        mode = "a"; shine(w[0] * k, w[1] * k, w[2] * k); sprite("glow", x, y, z, r); plain();
    }

    /** One picture of a texture strip, u and v inside that picture. */
    private void frame(String tex, double[] o, double[] a, double[] b, double u1, double v0, double v1) {
        int f = (int) Math.floorMod((long) (T * 8), 20L);
        side(layer(tex), o, a, b, new double[] { 0, 1, 0 }, 1, 1, 0, (f + v0) / 20, u1, (f + v1) / 20);
    }

    private void flow(double x, double z, double y1, double y0, double w) {
        shine(1, 1, 1);
        double v = -T * 1.9, h = (y1 - y0) / 2.6;
        for (int s = 0; s < 4; s++) {
            push(); move(x, 0, z); ry(Math.PI / 2 * s);
            side(layer("flow" + look), new double[] { -w / 2, y1, w / 2 }, new double[] { w, 0, 0 }, new double[] { 0, y0 - y1, 0 }, new double[] { 0, 0, 1 }, 1, 1, s * .25, v - Math.floor(v), s * .25 + .5, v - Math.floor(v) + h);
            pop();
        }
        plain();
        for (double y = y0; y < y1; y += .45) halo(x, y, z, .6, .2);
    }

    private void sparks(double x, double y, double z, int rate, double speed, double up, int seed) {
        double life = .7;
        int e = (int) Math.floor(T * rate);
        for (int i = e; i > e - life * rate; i--) {
            double old = T - i / (double) rate, L = life * (.5 + .5 * hash(i, seed, 1));
            if (old < 0 || old > L) continue;
            double q = hash(i, seed, 2) * 6.283, s = speed * (.3 + hash(i, seed, 3)), vy = up * (.4 + hash(i, seed, 4)), k = 1 - old / L;
            if (look == 2) shine(.8, .4 + .5 * k, 1); else shine(1, .4 + .5 * k, .35 * k);
            cube("white", x + Math.cos(q) * s * old, Math.max(.58, y + vy * old - 6.5 * old * old), z + Math.sin(q) * s * old, .024 + .026 * k);
        }
        plain();
    }

    private void smoke(double x, double y, double z, double rate, double rise, double life, double size, double shade, double alpha, int seed) {
        int e = (int) Math.floor(T * rate);
        for (int i = e; i > e - life * rate; i--) {
            double k = (T - i / rate) / life;
            if (k < 0 || k > 1) continue;
            mode = "t"; tint(shade, shade, shade); ta = alpha * Math.min(1, k * 6) * (1 - k);
            sprite("smoke", x + (hash(i, seed, 1) - .5) * 1.8 * k * size, y + rise * k * life, z + (hash(i, seed, 2) - .5) * 1.8 * k * size, size * (.45 + .9 * k));
        }
        plain();
    }

    private void bolt(double ax, double ay, double az, double bx, double by, double bz, int seed, double r, double g, double b) {
        int n = 6;
        double px = ax, py = ay, pz = az;
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n, j = i == n ? 0 : .22, x = lerp(ax, bx, k) + (hash(seed, i, 1) - .5) * j * 2, y = lerp(ay, by, k) + (hash(seed, i, 2) - .5) * j * 2, z = lerp(az, bz, k) + (hash(seed, i, 3) - .5) * j * 2;
            shine(1, 1, 1); beam("white", px, py, pz, x, y, z, .035, .035);
            mode = "a"; shine(r * .5, g * .5, b * .5); beam("white", px, py, pz, x, y, z, .12, .12); plain();
            px = x; py = y; pz = z;
        }
    }

    /**
     * time in seconds, full 0..1 how high the metal stands, work = it melts now, arc = with electricity, turn = angle of the wheels, near = with sparks and smoke.
     */
    public FoundryModel moving(int floors, double[] age, double time, double full, boolean work, boolean arc, double turn, Cast[] casts, boolean near, double cx, double cy, double cz) {
        this.age = age;
        T = time;
        camX = cx; camY = cy; camZ = cz;
        boolean pouring = false;
        for (Cast c : casts) pouring |= c.done >= 0 && c.done < .5;
        lights(floors, pouring ? 1 : .15, arc ? 1 : 0, floors > 2 ? .8 : 0);
        double top = 2 + .1 + 1.9 * full;
        // wheels: the small one sits on the shaft
        for (int s = -1; s <= 1; s += 2) {
            push(); move(s * 2.86, 2.9, -.62); ry(Math.PI / 2); rz(turn * s * .44); cog("brass", "copper", .95, 12, .24); pop();
            push(); move(s * 2.86, 1.5, 0); ry(Math.PI / 2); rz(-turn * s + .3); cog("steel_s", "dark", .42, 8, .2); pop();
            push(); move(s * 2.12, 3.45, 2.53); rz(1.4 - 2.8 * full + (work ? .05 * Math.sin(T * 9 + s) : 0)); shine(.75, .12, .08); box("white", -.02, -.02, .09, .02, .17, .1, true, 63); plain(); pop();
        }
        if (work || hot) for (int s = 0; s < 4; s++) {   // the fire
            push(); ry(Math.PI / 2 * s);
            double k = work ? 1 : .55;
            shine(k, .5 * k, .14 * k); box("white", -.95, .25, 1.7, .95, 1.2, 1.7, true, 8);
            for (int i = 0; i < 12; i++) { double h = (.2 + .6 * noise(i * 1.7, T * 3, s)) * k; shine(1, .75, .3); box("white", -.95 + i * .158, .25, 1.75, -.95 + (i + 1) * .158, .25 + h, 1.75, true, 8); }
            plain(); pop();
        }
        if (full > 0) {
            shine(1, 1, 1);
            frame("melt" + look, new double[] { -2, top, -2 }, new double[] { 4, 0, 0 }, new double[] { 0, 0, 4 }, 1, 0, 1);
            for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); frame("melt" + look, new double[] { -2, top, 2 }, new double[] { 4, 0, 0 }, new double[] { 0, 2 - top, 0 }, 1, 0, (top - 2) / 4); pop(); }
            plain();
            for (int i = 0; i < 4; i++) halo(new double[] { 2.6, -2.6, 0, 0 }[i], 3.1, new double[] { 0, 0, 2.6, -2.6 }[i], 2.4, .2);
            if (work && near) sparks(0, top + .05, 0, 14, .9, 2.6, 90);
        }
        table(casts, near, pouring);
        if (near && work) for (int s = -1; s <= 1; s += 2) smoke(s * 1.25, (floors == 1 ? 5.2 : floors == 2 ? 8.85 : 9.7) + 1.6, -2.33, 3, .95, 3, .7, .62, .5, 11 + s);
        if (floors > 1) electrodes(arc, near);
        if (floors > 2) core(top, work && look == 2, near);
        for (int f = 2; f <= floors; f++) if (near) dust(f);
        return this;
    }

    private void table(Cast[] casts, boolean near, boolean pouring) {
        double l = 0, r = 0;
        for (int i = 0; i < 3; i++) if (casts[i].done >= 0 && casts[i].done < .5) { l = Math.min(l, PLACE[i]); r = Math.max(r, PLACE[i]); }
        if (pouring) {
            shine(1, 1, 1);
            frame("melt" + look, new double[] { -.24, 2.2, 2.4 }, new double[] { .48, 0, 0 }, new double[] { 0, 0, .6 }, .12, .1, .25);
            frame("melt" + look, new double[] { l - .22, 1.59, 2.88 }, new double[] { r - l + .44, 0, 0 }, new double[] { 0, 0, .34 }, (r - l + .44) / 4, .3, .385);
            plain();
            flow(0, 3.05, 2.24, 1.58, .26);
            if (near) sparks(0, 1.7, 3.05, 22, 1.3, 2.4, 71);
        }
        for (int i = 0; i < 3; i++) {
            Cast c = casts[i];
            if (c.done < 0) continue;
            double x = PLACE[i], in = clamp((c.done - .06) / .42), cold = clamp((c.done - .55) / .42);
            if (c.done < .5) flow(x, 3.35, 1.6, TABLE_Y, .2);
            if (in <= 0) continue;
            push(); move(x, TABLE_Y, TABLE_Z); rx(-Math.PI / 2); size(1.02 * (in < 1 ? .55 + .45 * in : 1)); item(c.pic, c.violet, Math.round((1 - cold) * 8) / 8.0, .09); pop();
            halo(x, 1, TABLE_Z, 1.1, .8 * in * (1 - cold));
            if (near && c.done < .5) sparks(x, .92, 3.4, 26, 1.4, 2.2, 40 + i);
            if (near && c.done > .52) smoke(x, 1, TABLE_Z, 7, 1.3, 1.1, .4, .92, .45 * (1 - cold * .7), 60 + i);
        }
        if (pouring) { double[] w = GLOW[look]; mode = "a"; shine(w[0] * .4, w[1] * .4, w[2] * .4); box("glow", -4.6, 0, -.6, 4.6, .012, 8.4, true, 1); plain(); }
    }

    private static final double[][] ELECTRODE = { { 0, .85 }, { -.75, -.45 }, { .75, -.45 } };

    private void electrodes(boolean on, boolean near) {
        double pulse = on ? .75 + .25 * Math.sin(T * 7) : 0, low = on ? 4.3 : 5.4;
        for (int i = 0; i < 3; i++) {
            double q = low + (on ? .12 * Math.sin(T * 2 + i * 2) : 0);
            push(); move(ELECTRODE[i][0], drop(2, .9 + i * .1, 9), ELECTRODE[i][1]);
            box("dark", -.24, q, -.24, .24, 9.5, .24); box("tung_trim", -.32, 8.95, -.32, .32, 9.25, .32); box("copper", -.16, 9.5, -.16, .16, 9.75, .16);
            if (on) { shine(1, lerp(.5, .95, pulse), lerp(.2, .8, pulse)); box("white", -.25, q - .02, -.25, .25, q + .3, .25, true, 63); plain(); }
            pop();
        }
        for (int s = 0; s < 4; s++) {
            push(); move(0, drop(2, .45 + s * .09, 9), 0); ry(Math.PI / 2 * s);
            shine(lerp(.12, .45, pulse), lerp(.16, .8, pulse), lerp(.2, 1, pulse)); box("white", 2.02, 6.0, 2.5, 2.28, 7.7, 2.53, true, 63); plain();
            if (on) for (double y : new double[] { 5.95, 6.6, 7.25 }) { double q = clamp(Math.sin(T * 6 - y * 2)); mode = "a"; shine(.25 * q, .4 * q, .6 * q); box("white", -1.97, y - .02, 1.93, 1.97, y + .28, 1.94, true, 8); plain(); }
            pop();
        }
        if (!on) return;
        int f = (int) (T * 15);
        if (near) for (int i = 0; i < 5; i++) {
            double[] a = ELECTRODE[i % 3], b = i < 3 ? ELECTRODE[(i + 1) % 3] : new double[] { (hash(f, i, 1) - .5) * 3, (hash(f, i, 2) - .5) * 3 };
            bolt(a[0], low, a[1], b[0], i < 3 ? low : low - .5, b[1], f * 7 + i, .55, .75, 1);
        }
        mode = "a"; shine(.3 * pulse, .42 * pulse, .64 * pulse); sprite("glow", 0, 5.4, 0, 2.6); plain();
    }

    private void core(double melt, boolean on, boolean near) {
        double cy = 11.9, big = step(1.3, 2.4, age[3]), p = on ? .8 + .2 * Math.sin(T * 4) : 0, fast = on ? 1 : .35;
        if (big <= 0) return;
        double[][] planet = { { .78, .78, .82 }, { .82, .36, .20 }, { .92, .76, .38 }, { .52, .44, .40 } };
        for (int s = 0; s < 4; s++) {
            push(); move(0, drop(3, .5 + s * .1, 8), 0); ry(Math.PI / 2 * s); move(0, 10.32, 2.3); ry(T * .9 * fast + s);
            for (int i = 0; i < 3; i++) { double[] v = { .20, .29, .20 }, u = { .29, .20, .20 }, z = { .20, .20, .29 }; shine(planet[s][0], planet[s][1], planet[s][2]); box("smoke", -u[i], -v[i], -z[i], u[i], v[i], z[i], true, 63); }
            plain(); pop();
        }
        for (int i = 0; i < 3; i++) {
            push(); move(0, cy, 0); ry(T * 1.3 * fast + i * 1.05); rx(.95 + i * .6); rz(T * .8 * fast); size(big);
            shine(new double[] { .30, .58, .95 }[i], new double[] { .10, .28, .82 }[i], new double[] { .62, .95, 1 }[i]); cube("white", 0, 0, 0, i == 2 ? .3 : .46 - i * .09); plain(); pop();
        }
        for (int i = 0; i < 2; i++) {
            push(); move(0, cy, 0); rx(.35 + i * .9 + .15 * Math.sin(T * fast)); rz(i * .8 + .15 * Math.cos(T * .8 * fast)); ry(T * fast * (i == 0 ? 1.4 : -1)); size(big);
            int n = i == 0 ? 20 : 28; double r = i == 0 ? 1.0 : 1.4, h = r * Math.tan(Math.PI / n);
            for (int j = 0; j < n; j++) { push(); ry(Math.PI * 2 * j / n); box(j % 4 == 0 ? "brass" : "void_s", -h, -.08, r - .08, h, .08, r + .08, true, 63); if (j % 4 == 2) { shine(.75, .4, 1); box("white", -h * .6, -.03, r + .08, h * .6, .03, r + .1, true, 63); plain(); } pop(); }
            pop();
        }
        mode = "a"; shine(.6 * big, .3 * big, big); sprite("glow", 0, cy, 0, 2.4 * big);
        if (on) for (int i = 0; i < 3; i++) { double r = .10 + .11 * i + .02 * Math.sin(T * 20 + i); shine(.42 * p / (i + 1), .22 * p / (i + 1), .62 * p / (i + 1)); push(); ry(T * (i + 1)); box("white", -r, melt, -r, r, cy, r, true, 60); pop(); }
        plain();
        if (!near) return;
        for (int i = 0; i < (on ? 22 : 8); i++) {
            double k = (T * .5 * fast + hash(i, 8, 1)) % 1, q = hash(i, 8, 2) * 6.28 + k * 3, r = 3.2 * (1 - k), y = cy + (hash(i, 8, 3) - .6) * 4 * (1 - k);
            shine(.7, .42, 1); cube("white", Math.cos(q) * r, y, Math.sin(q) * r, .045); plain();
        }
        int f = (int) (T * 9);
        if (on && f % 3 != 0) for (int s = 0; s < 2; s++) { double q = Math.PI / 4 + Math.PI / 2 * ((f * 3 + s) % 4); bolt(Math.sin(q) * 1.35, 13.8, Math.cos(q) * 1.35, 0, cy + .3, 0, f * 3 + s, .7, .4, 1); }
    }

    private void dust(int floor) {
        double a = age[floor] - .55, y = floor == 2 ? 5.1 : 8.8;
        if (a < 0 || a > 1.3) return;
        for (int i = 0; i < 26; i++) {
            double q = i * 6.283 / 26 + hash(i, floor, 1), d = 2.75 + a * 1.5 * (.6 + hash(i, 5, 5));
            mode = "t"; tint(.72, .70, .68); ta = .55 * (1 - a / 1.3);
            sprite("smoke", Math.cos(q) * d, y + .1 + a * .4 * hash(i, 6, 6), Math.sin(q) * d, .28 + a * .35);
        }
        plain();
    }
}
