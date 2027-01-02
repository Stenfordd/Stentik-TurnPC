package dev.stentik.ctccore.client;

/**
 * 3.8 the look of the Grand Cog: an eight-sided platform of 15 x 15 with four pillars, a crown and two cog rings that turn around a ball of Matter.
 * Middle of the floor at 0, right +x, front +z. In the middle of the floor a glass of 3 x 3 over the Beacon.
 * Many materials on purpose, and every box starts at another tile of its texture: nothing here is one flat colour.
 */
public final class CogModel extends MachineModel {
    private static final double R = 7.5, CUT = R * Math.tan(Math.PI / 8), FLOOR = 1, MID = 6.9, PILLAR = 6.2, CROWN = 4.7, TOP = 11.3;
    /** grand_patina is the clean copper of pipes and wheels, grand_copper the one in plates. */
    private static final String STEEL = "grand", DARK = "grand_dark", BRASS = "grand_brass", BRONZE = "grand_bronze", COPPER = "grand_copper", PATINA = "grand_patina", BRICK = "grand_brick", WOOD = "grand_wood", TREAD = "grand_tread";
    /** Where the shaft comes in: the middle of this block. */
    public static final double DRIVE_Y = 2.5;
    /** Which of many equal pieces it is, so that they do not all look the same. */
    private int piece;
    /** Which sides of the walls can be seen at all, found out once. */
    private static boolean[] seen;
    /** Seen from a side it does not know: a Ponder scene, the picture of a skin. */
    boolean free;
    /** The button of the Service Platform: 0 = not unlocked, 1 = off, 2 = on; how far a service is, 0..1; seconds since the last one; the light in the sky. */
    int button;
    double service, burst = 99;
    boolean sky = true;
    /** The lamps: 1 = on. */
    private double lit = 1;

    public CogModel(String skin) {
        this.skin = skin;
        crisp = cull = true;
    }

    /** Another tile of the texture and a shade of its own for every box. */
    @Override
    void box(String tex, double x0, double y0, double z0, double x1, double y1, double z1, boolean fit, int sides) {
        if (glow || !tex.startsWith("grand")) { super.box(tex, x0, y0, z0, x1, y1, z1, fit, sides); return; }
        int a = (int) Math.round(x0 * 37 + z1 * 91) + piece * 7, b = (int) Math.round(y0 * 53 + x1 * 17);
        double r = tr, g = tg, b2 = tb, w = skin.isEmpty() ? .9 + .16 * hash(a, b, 3) : .94 + .1 * hash(a, b, 3), k = .02 * (hash(a, b, 4) - .5);
        ou = Math.floor(hash(a, b, 1) * 4) / 4; ov = Math.floor(hash(a, b, 2) * 4) / 4;
        tint(r * (w + k), g * w, b2 * (w - k));
        super.box(tex, x0, y0, z0, x1, y1, z1, false, sides);
        tint(r, g, b2); ou = ov = 0;
    }

    private void lights(double on, double power) {
        lights.clear();
        ambient = .96;
        double k = .8 + .4 * power;
        light(0, MID, 0, (.2 + .8 * on) * k, (.14 + .55 * on) * k, (.3 + 1.1 * on) * k, 8.5);
        light(0, 1.6, 0, .14 + .2 * on, .25 + .55 * on, .3 + .6 * on, 4.8);
        for (int s = 0; s < 4; s++) {
            double q = Math.PI / 2 * s + Math.PI / 4;
            light(Math.sin(q) * 5.2, 5.4, Math.cos(q) * 5.2, .04 * on, .26 * on, .3 * on, 3);
            light(Math.sin(q) * 7.5, 9.5, Math.cos(q) * 7.5, .1 + .55 * on, .07 + .36 * on, .03 + .13 * on, 3.4);
            light(Math.sin(q) * 5.0, 9.3, Math.cos(q) * 5.0, .05 + .4 * on, .03 + .27 * on, .02 + .1 * on, 3);
        }
    }

    // ------------------------------------------------------------------ the platform

    /** Half the width of an eight-sided plate of this size at this depth. */
    private static double wide(double z, double r) {
        return Math.min(r, r * Math.sqrt(2) - Math.abs(z));
    }

    /** An eight-sided plate with a hole of the same form (in = 0: the square of the glass), in tiles of a block. */
    private void plate(String tex, double y, double r, double in) {
        Layer l = layer(tex);
        double k = unit(tex), c = r * Math.tan(Math.PI / 8), ci = in * Math.tan(Math.PI / 8);
        java.util.TreeSet<Double> zs = new java.util.TreeSet<>(java.util.List.of(-r, r, -c, c, -in, in, -ci, ci, 1.5, -1.5, 6.5));
        for (double z = -6.5; z < 7; z++) zs.add(z);
        Double[] q = zs.stream().filter(z -> Math.abs(z) <= r).toArray(Double[]::new);
        for (int i = 0; i + 1 < q.length; i++) {
            double z0 = q[i], z1 = q[i + 1], m = (z0 + z1) / 2;
            if (z1 - z0 < 1e-6) continue;
            double h = in > 0 ? Math.abs(m) < in ? 1 : 0 : Math.abs(m) < 1.5 ? 2 : 0;
            if (m > 6.5 && r > 7) h = 3;   // the stairs
            double a0 = h == 0 ? 0 : h == 1 ? wide(z0, in) : 1.5, a1 = h == 0 ? 0 : h == 1 ? wide(z1, in) : 1.5;
            for (int s = -1; s <= 1; s += 2) for (double x = 0; x < 8; x++) {
                double x0 = x == 0 ? 0 : x - .5, x1 = x + .5, w0 = wide(z0, r), w1 = wide(z1, r);
                double[] X = { Math.max(a0, Math.min(w0, x0)), Math.max(a0, Math.min(w0, x1)), Math.max(a1, Math.min(w1, x1)), Math.max(a1, Math.min(w1, x0)) }, Z = { z0, z0, z1, z1 };
                if (X[1] - X[0] < 1e-6 && X[2] - X[3] < 1e-6) continue;
                for (int n = 0; n < 4; n++) { int j = s > 0 ? n : 3 - n; vertex(l, X[j] * s, y, Z[j], 0, 1, 0, (X[j] * s + 8.5) * k, (Z[j] + 8.5) * k); }
            }
        }
    }

    /** An eight-sided band of boxes on the floor. */
    private void band(String tex, double r, double w, double y0, double y1, int n, boolean shine) {
        double h = r * Math.tan(Math.PI / n);
        for (int i = 0; i < n; i++) { piece = i; push(); ry(Math.PI * 2 * i / n); if (shine) box(tex, -h, y0, r - w, h, y1, r, true, 1); else box(tex, -h, y0, r - w, h, y1, r); pop(); }
        piece = 0;
    }

    public CogModel walls(boolean on) {
        lit = on ? 1 : .3;
        solids = new java.util.ArrayList<>();
        lights(on ? 1 : 0, .3);
        // the floor: diamond plate around the edge, a bronze line, flagstones, and an eight-sided field of dark plates around the glass
        plate(TREAD, FLOOR, R - .1, 6.0); plate("grand_floor", FLOOR, 5.9, 3.5); plate(STEEL, FLOOR + .002, 3.4, 0);
        band(BRONZE, 6.0, .12, .9, 1.04, 8, false); band(BRASS, 3.5, .12, .9, 1.03, 8, false);
        for (int s = 0; s < 8; s++) {
            piece = s; push(); ry(Math.PI / 4 * s);
            if (s == 0) for (int q = -1; q <= 1; q += 2) side(q > 0 ? 1.5 : -CUT, q > 0 ? CUT : -1.5, 1); else side(-CUT, CUT, 4);
            // the post where two sides meet
            push(); move(CUT, 0, R); ry(Math.PI / 8);
            box(BRICK, -.3, 0, -.36, .3, .4, .1); box(STEEL, -.24, .4, -.3, .24, 1.06, .06); box(BRASS, -.28, 1.06, -.34, .28, 1.14, .1); box(BRONZE, -.12, .52, .06, .12, .84, .1); box(DARK, -.16, 1.14, -.22, .16, 1.26, -.02);
            pop(); pop();
        }
        piece = 0;
        stairs();
        // thin lines in the floor that lead to the pillars
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 4 + Math.PI / 2 * s); for (int q = -1; q <= 1; q += 2) { box(COPPER, q * .6 - .05, 1, 3.45, q * .6 + .05, 1.03, 5.2); box(DARK, q * .6 - .12, 1, 4.2, q * .6 + .12, 1.06, 4.4); } pop(); }
        glass();
        for (int s = 0; s < 4; s++) { piece = s * 11; push(); ry(Math.PI / 4 + Math.PI / 2 * s); move(0, 0, PILLAR); pillar(); pop(); }
        piece = 0;
        crown();
        drive();
        power();
        for (int q = -1; q <= 1; q += 2) port(q);
        desk();
        seen = hide(seen);
        return this;
    }

    /** One side of the platform from x0 to x1: a base of bricks, steel panels between ribs, pipes, and a thin brass edge. */
    private void side(double x0, double x1, int panels) {
        box(BRICK, x0, 0, R - .5, x1, .3, R + .04); box(BRONZE, x0, .3, R - .2, x1, .35, R + .02);
        box(STEEL, x0, .35, R - .5, x1, .86, R - .1); box(DARK, x0, .86, R - .5, x1, .985, R); box(BRASS, x0, .96, R - .1, x1, 1.05, R + .04);
        double w = (x1 - x0) / panels;
        for (int i = 0; i < panels; i++) {
            double a = x0 + i * w, b = a + w;
            if (i > 0) { box(DARK, a - .09, .3, R - .2, a + .09, .88, R + .02); box(BRONZE, a - .04, .5, R, a + .04, .7, R + .05); }
            if ((i + piece) % 3 == 1) { box(DARK, a + .3, .44, R - .12, b - .3, .78, R - .07); for (int k = 0; k < 3; k++) box(STEEL, a + .34, .49 + k * .1, R - .1, b - .34, .53 + k * .1, R - .04); }   // a vent
            else if ((i + piece) % 3 == 2) box(COPPER, a + .09, .55, R - .12, b - .09, .67, R - .02);   // a pipe
        }
    }

    /** Let in, so that nothing stands out of the 15 x 15. */
    private void stairs() {
        box(STEEL, -1.5, 0, 6.5, 1.5, .44, 7.44); box(TREAD, -1.5, .44, 6.5, 1.5, .5, 7.5); box(BRASS, -1.5, .4, 7.48, 1.5, .47, 7.53); box(BRICK, -1.5, .5, 6.4, 1.5, .95, 6.5); box(BRASS, -1.5, .95, 6.38, 1.5, 1.03, 6.54);
        for (int q = -1; q <= 1; q += 2) { box(DARK, q * 1.56 - .07, 0, 6.5, q * 1.56 + .07, 1.1, 7.5); box(BRASS, q * 1.56 - .09, 1.1, 6.46, q * 1.56 + .09, 1.16, 7.54); }
    }

    private void glass() {
        for (int s = 0; s < 4; s++) { piece = s; push(); ry(Math.PI / 2 * s); box(DARK, -1.7, .1, 1.5, 1.7, 1.03, 1.7); box(BRASS, -1.56, 1.0, 1.48, 1.56, 1.06, 1.58); box(BRONZE, 1.5, 1, 1.5, 1.74, 1.09, 1.74); pop(); }
        piece = 0;
        box(DARK, -1.5, .05, -1.5, 1.5, .1, 1.5);
        for (int s = -1; s <= 1; s += 2) { box(BRASS, s * .5 - .03, .95, -1.5, s * .5 + .03, 1.01, 1.5); box(BRASS, -1.5, .95, s * .5 - .03, 1.5, 1.008, s * .5 + .03); }
        // the panes; the Beacon in the middle is the real block
        mode = "t"; for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) box("glass_cold", x - .5, .985, z - .5, x + .5, .985, z + .5, false, 1); plain();
    }

    /** Stands with its face to the outside (+z), the middle of the machine behind it. */
    private void pillar() {
        // the foot: bricks, then steel corners with wooden panels in brass frames
        box(BRICK, -1.14, .9, -1.14, 1.14, 1.4, 1.14); box(BRONZE, -1.08, 1.4, -1.08, 1.08, 1.47, 1.08);
        box(WOOD, -.86, 1.47, -.86, .86, 2.75, .86);
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) { box(STEEL, x * .83 - .2, 1.47, z * .83 - .2, x * .83 + .2, 2.75, z * .83 + .2); box(BRASS, x * .83 - .23, 1.47, z * .83 - .23, x * .83 + .23, 1.66, z * .83 + .23); box(BRASS, x * .83 - .23, 2.56, z * .83 - .23, x * .83 + .23, 2.75, z * .83 + .23); }
        box(DARK, -1.1, 2.75, -1.1, 1.1, 3.0, 1.1); box(BRASS, -1.02, 3.0, -1.02, 1.02, 3.07, 1.02); box(STEEL, -.82, 3.07, -.82, .82, 3.4, .82); box(BRONZE, -.74, 3.4, -.74, .74, 3.48, .74);
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s); frame(BRASS, .56, 1.56, 2.68, .86);
            // a small cogwheel as a badge on every panel, a slanted support above it
            push(); move(0, 2.12, .9); badge(s); pop();
            box(BRONZE, -.16, 3.07, .8, .16, 3.3, .98); box(BRONZE, -.16, 3.3, .7, .16, 3.5, .84);
            pop();
        }
        // the column: a dark heart with the line of light, four edges, copper pipes between them
        box(DARK, -.36, 3.4, -.36, .36, 8.5, .36);
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) for (int k = 0; k < 5; k++) { piece += k; box(k % 2 == 0 ? STEEL : DARK, x * .4 - .2, 3.48 + k, z * .4 - .2, x * .4 + .2, Math.min(8.5, 4.48 + k), z * .4 + .2); piece -= k; }
        for (int q = -1; q <= 1; q += 2) { box(PATINA, q * .5 - .09, 3.48, -.1, q * .5 + .09, 8.5, .1); for (double y : new double[] { 4.0, 7.5 }) box(BRASS, q * .5 - .13, y, -.14, q * .5 + .13, y + .14, .14); }
        for (double y : new double[] { 4.35, 7.0 }) { box(DARK, -.72, y, -.72, .72, y + .42, .72); box(BRASS, -.75, y + .14, -.75, .75, y + .26, .75); for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) box(BRONZE, x * .68 - .13, y - .05, z * .68 - .13, x * .68 + .13, y + .47, z * .68 + .13); }
        // the axle of the cogwheels
        box(DARK, -1.02, 5.6, -.18, 1.02, 5.96, .18);
        // the head with a lamp on every side
        box(BRONZE, -.66, 8.36, -.66, .66, 8.5, .66); box(DARK, -.9, 8.5, -.9, .9, 8.72, .9); box(BRASS, -.94, 8.72, -.94, .94, 8.8, .94); box(WOOD, -.74, 8.8, -.74, .74, 10.2, .74);
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) { box(STEEL, x * .72 - .18, 8.8, z * .72 - .18, x * .72 + .18, 10.2, z * .72 + .18); box(BRASS, x * .72 - .2, 9.94, z * .72 - .2, x * .72 + .2, 10.1, z * .72 + .2); box(BRASS, x * .72 - .2, 8.9, z * .72 - .2, x * .72 + .2, 9.06, z * .72 + .2); }
        box(DARK, -1.0, 10.2, -1.0, 1.0, 10.42, 1.0); box(BRASS, -.9, 10.42, -.9, .9, 10.5, .9); box(STEEL, -.6, 10.5, -.6, .6, 10.78, .6); box(BRONZE, -.34, 10.78, -.34, .34, 10.9, .34);
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s); frame(BRASS, .48, 8.98, 10.04, .74);
            for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) { double k = lit * (.93 + .07 * hash(a, b, s)); shine(k, .78 * k, .42 * k); box("white", -.4 + a * .2, 9.06 + b * .225, .7, -.2 + a * .2, 9.285 + b * .225, .78, true, 8); }
            plain(); box(BRONZE, -.04, 9.06, .76, .04, 9.96, .82); box(BRONZE, -.4, 9.47, .76, .4, 9.54, .81);
            pop();
        }
        // the arm up to the crown: steel with brass on its edges and a copper pipe below
        beam(STEEL, 0, 10.3, -.3, 0, TOP + .35, PILLARTOCROWN, .7, .5);
        for (int q = -1; q <= 1; q += 2) beam(BRASS, q * .34, 10.55, -.34, q * .34, TOP + .6, PILLARTOCROWN, .12, .12);
        beam(PATINA, 0, 9.95, -.7, 0, TOP - .02, PILLARTOCROWN, .18, .18);
    }

    private static final double PILLARTOCROWN = CROWN - PILLAR - .1;

    private void badge(int s) {
        for (int i = 0; i < 8; i++) { push(); rz(Math.PI / 4 * i + s * .2); box(i % 2 == 0 ? BRASS : BRONZE, -.1, .2, 0, .1, .4, .07); pop(); }
        box(DARK, -.22, -.22, 0, .22, .22, .05); box(COPPER, -.11, -.11, 0, .11, .11, .12);
    }

    /** A thin frame on a wall at z. */
    private void frame(String tex, double w, double y0, double y1, double z) {
        box(tex, -w, y0, z, w, y0 + .08, z + .07); box(tex, -w, y1 - .08, z, w, y1, z + .07); box(tex, -w, y0 + .08, z, -w + .08, y1 - .08, z + .07); box(tex, w - .08, y0 + .08, z, w, y1 - .08, z + .07);
    }

    /** The crown, a round frame of 32 pieces, and four claws that point at the ball. */
    private void crown() {
        double r = CROWN, y = TOP;
        int n = 32;
        for (int i = 0; i < n; i++) {
            piece = i; push(); ry(Math.PI * 2 * i / n);
            double h = r * Math.tan(Math.PI / n);
            box(i % 2 == 0 ? STEEL : DARK, -h, y, r - .5, h, y + .6, r - .06); box(BRASS, -h, y + .6, r - .56, h, y + .69, r); box(BRONZE, -h, y - .09, r - .56, h, y, r); box(PATINA, -h, y + .2, r - .06, h, y + .36, r + .08); box(BRASS, -h, y + .18, r - .62, h, y + .3, r - .5);
            if (i % 8 == 0) {
                box(STEEL, -.62, y - .24, r - .74, .62, y + .86, r + .26); box(BRASS, -.68, y + .86, r - .8, .68, y + .95, r + .32); box(BRONZE, -.68, y - .32, r - .8, .68, y - .24, r + .32); box(DARK, -.4, y + .95, r - .56, .4, y + 1.12, r + .08);
                push(); move(0, y + .31, r + .26); badge(i); pop();
            } else if (i % 4 == 0) { box(DARK, -.5, y - .16, r - .66, .5, y + .78, r + .16); box(BRASS, -.54, y + .22, r - .7, .54, y + .36, r + .2); }
            else if (i % 2 == 0) box(BRONZE, -.09, y - .04, r - .1, .09, y + .64, r + .12);
            pop();
        }
        for (int s = 0; s < 4; s++) {
            piece = s * 5; push(); ry(Math.PI / 2 * s);
            beam(STEEL, 0, 11.3, 4.3, 0, 10.6, 3.35, .44, .44); beam(DARK, 0, 10.65, 3.4, 0, 9.85, 2.8, .36, .36); beam(BRASS, 0, 9.9, 2.84, 0, 9.3, 2.3, .22, .22); beam(COPPER, 0, 9.4, 2.38, 0, 9.05, 2.06, .12, .12);
            box(BRONZE, -.28, 10.38, 3.1, .28, 10.86, 3.62); box(BRASS, -.32, 10.54, 3.06, .32, 10.7, 3.66); beam(PATINA, .26, 11.2, 4.1, .26, 10.1, 2.95, .1, .1);
            pop();
        }
        piece = 0;
    }

    /** Left: the bearing of the shaft; the big cog itself turns in {@link #moving}, its lower part in the floor. */
    private void drive() {
        box(DARK, -7.0, 1, -2.2, -6.0, 1.08, 2.2); for (int q = -1; q <= 1; q += 2) { box(BRASS, -7.06, 1, q * 2.2 - .07, -5.94, 1.14, q * 2.2 + .07); box(BRONZE, q > 0 ? -6.04 : -7.06, 1, -2.2, q > 0 ? -5.94 : -6.96, 1.13, 2.2); }
        // inside: a tall gear box; outside: the bearing
        box(BRICK, -5.9, 1, -.8, -4.7, 1.4, .8); box(STEEL, -5.84, 1.4, -.68, -4.8, 3.0, .68); box(DARK, -5.92, 3.0, -.76, -4.72, 3.2, .76); box(BRASS, -5.88, 3.2, -.72, -4.76, 3.28, .72); box(COPPER, -5.6, 3.28, -.3, -5.0, 3.5, .3);
        push(); move(-4.8, 2.25, 0); ry(Math.PI / 2); frame(BRASS, .5, -.62, .62, 0); badge(1); pop();
        for (int q = -1; q <= 1; q += 2) { push(); move(-5.3, 0, q * .68); if (q < 0) ry(Math.PI); box(WOOD, -.38, 1.6, 0, .38, 2.8, .05); frame(BRONZE, .42, 1.55, 2.85, 0); pop(); }
        for (int q = -1; q <= 1; q += 2) { box(STEEL, -7.48, 1, q * .42 - .16, -7.1, 2.9, q * .42 + .16); box(BRASS, -7.5, 1.5, q * .42 - .18, -7.08, 1.62, q * .42 + .18); }
        box(DARK, -7.48, 2.86, -.6, -7.08, 3.08, .6); box(BRASS, -7.5, 3.08, -.62, -7.06, 3.16, .62); box(BRONZE, -7.46, 1.9, -.3, -7.12, 2.1, .3);
    }

    /** Right: the copper port for FE with its coils, and the pipes that lead into the floor. */
    private void power() {
        box(BRICK, 5.0, 1, -1.1, 7.4, 1.3, 1.1); box(BRONZE, 5.04, 1.3, -1.04, 7.36, 1.37, 1.04);
        box(COPPER, 6.3, 1.37, -.62, 7.44, 2.6, .62); box(DARK, 6.24, 2.6, -.68, 7.46, 2.8, .68); box(BRASS, 6.28, 2.8, -.64, 7.42, 2.87, .64); box(DARK, 7.44, 1.6, -.4, 7.5, 2.4, .4); box(COPPER, 7.48, 1.76, -.24, 7.52, 2.24, .24);
        for (int q = -1; q <= 1; q += 2) { box(STEEL, 6.22, 1.37, q * .62 - .1, 6.5, 2.6, q * .62 + .1); box(STEEL, 7.2, 1.37, q * .62 - .1, 7.47, 2.6, q * .62 + .1); }
        for (int i = 0; i < 2; i++) { double x = 5.35 + i * .58; for (int k = 0; k < 6; k++) { piece = k; box(k % 2 == 0 ? COPPER : DARK, x - (k % 2 == 0 ? .24 : .17), 1.37 + k * .2, -.24, x + (k % 2 == 0 ? .24 : .17), 1.57 + k * .2, .24); } box(BRASS, x - .12, 2.57, -.12, x + .12, 2.8, .12); }
        piece = 0;
        for (int q = -1; q <= 1; q += 2) { box(PATINA, 5.1, 1.5, q * .8 - .09, 6.3, 1.68, q * .8 + .09); box(PATINA, 5.1, 1, q * .8 - .09, 5.28, 1.5, q * .8 + .09); box(BRASS, 5.7, 1.46, q * .8 - .13, 5.84, 1.72, q * .8 + .13); }
    }

    /** Back: a belt in on the left for the stone, a belt out on the right, each with its house. */
    private void port(int q) {
        double x = q * 1.7;
        piece = q + 1;
        box(BRICK, x - .72, 1, -7.4, x + .72, 1.24, -4.0); for (int k = -1; k <= 1; k += 2) { box(STEEL, x + k * .58 - .12, 1.24, -7.42, x + k * .58 + .12, 1.86, -5.6); box(BRASS, x + k * .58 - .15, 1.86, -7.46, x + k * .58 + .15, 1.94, -5.6); for (int i = 0; i < 3; i++) box(BRONZE, x + k * .58 - .15, 1.3, -7.3 + i * .62, x + k * .58 + .15, 1.8, -7.16 + i * .62); }
        box(DARK, x - .46, 1.24, -7.4, x + .46, 1.66, -4.6);
        // the house: steel corners, wood between them, a copper roof in steps
        box(BRICK, x - .98, 1, -5.7, x - .46, 1.4, -3.9); box(BRICK, x + .46, 1, -5.7, x + .98, 1.4, -3.9); box(BRICK, x - .46, 1, -4.4, x + .46, 1.4, -3.9);
        box(WOOD, x - .86, 1.4, -5.56, x - .5, 3.0, -4.02); box(WOOD, x + .5, 1.4, -5.56, x + .86, 3.0, -4.02); box(WOOD, x - .5, 1.4, -4.4, x + .5, 3.0, -4.02); box(DARK, x - .5, 2.7, -5.5, x + .5, 3.0, -4.4);
        for (int k = -1; k <= 1; k += 2) for (double z : new double[] { -5.56, -4.06 }) { box(STEEL, x + k * .84 - .14, 1.4, z - .12, x + k * .84 + .14, 3.0, z + .12); box(BRASS, x + k * .84 - .16, 2.8, z - .14, x + k * .84 + .16, 2.92, z + .14); }
        box(DARK, x - 1.06, 3.0, -5.8, x + 1.06, 3.18, -3.84); box(q < 0 ? STEEL : COPPER, x - .9, 3.18, -5.62, x + .9, 3.42, -4.0); box(q < 0 ? DARK : PATINA, x - .62, 3.42, -5.4, x + .62, 3.62, -4.24); box(BRASS, x - 1.09, 3.05, -5.83, x + 1.09, 3.12, -3.81);
        if (q < 0) { box("grate", x - .5, 3.62, -5.3, x + .5, 3.66, -4.34, false, 61); } else { box(BRONZE, x - .2, 3.62, -5.1, x + .2, 4.1, -4.7); box(DARK, x - .28, 4.1, -5.18, x + .28, 4.22, -4.62); }
        push(); move(x, 0, -5.6); ry(Math.PI); frame(BRASS, .56, 1.66, 2.78, 0); pop();
        push(); move(x, 0, -4.02); frame(BRONZE, .56, 1.6, 2.8, 0); move(0, 2.2, 0); badge(q + 2); pop();
        box(PATINA, x + q * 1.06 - .08, 1, -4.9, x + q * 1.06 + .08, 2.5, -4.74); box(PATINA, x + q * .96 - .1, 2.34, -4.9, x + q * .96 + .1, 2.5, -4.74);
        piece = 0;
    }

    /** The desk with the gauge at the right pillar in the front: a middle part and two wings. The stairs stay free. */
    private void desk() {
        push(); move(2.85, 1, 6.3); ry(.12);
        box(BRICK, -1.0, 0, -.38, 1.0, .2, .42); box(WOOD, -.9, .2, -.3, .9, .92, .3); for (int q = -1; q <= 1; q++) box(STEEL, q * .88 - .1, .2, -.34, q * .88 + .1, .94, .35); box(BRASS, -1.0, .92, -.38, 1.0, 1.0, .4);
        for (int q = -1; q <= 1; q += 2) { box(BRONZE, q * .44 - .28, .32, .3, q * .44 + .28, .38, .33); box(BRONZE, q * .44 - .28, .76, .3, q * .44 + .28, .82, .33); }
        // the wings with their levers
        for (int q = -1; q <= 1; q += 2) {
            push(); move(q * .78, 1.25, .04); rx(-.34); box(STEEL, -.26, -.28, -.16, .26, .24, .1); box(BRASS, -.28, .2, -.17, .28, .28, .13); box(BRASS, -.28, -.32, -.17, .28, -.24, .13); box(DARK, -.13, -.18, .1, .13, .14, .12); if (q < 0) box(COPPER, -.05, -.14, .12, .05, -.02, .26); else { box(BRONZE, -.19, -.2, .1, .19, .18, .15); box(DARK, -.15, -.16, .15, .15, .14, .17); } pop();
        }
        move(0, 1.47, .04); rx(-.28);
        box(DARK, -.56, -.5, -.18, .56, .52, .1); for (int q = -1; q <= 1; q += 2) { box(BRASS, q * .54 - .07, -.52, -.2, q * .54 + .07, .56, .15); box(BRASS, -.6, q > 0 ? .46 : -.54, -.2, .6, q > 0 ? .58 : -.42, .15); box(BRONZE, q * .54 - .1, .42, -.22, q * .54 + .1, .62, .18); }
        for (int i = 0; i < 4; i++) { push(); rz(Math.PI / 4 * i); box(BRONZE, -.42 * .414, -.42, .1, .42 * .414, .42, .13 + i * .0004); tint(.93, .88, .74); box("white", -.35 * .414, -.35, .11, .35 * .414, .35, .138 + i * .0004); plain(); pop(); }
        for (int i = 0; i <= 16; i++) { push(); rz(2.1 - i * 4.2 / 16); if (i > 12) tint(.75, .12, .08); else tint(.15, .13, .12); box("white", -.011, i % 2 == 0 ? .25 : .28, .138, .011, .325, .144); plain(); pop(); }
        pop();
    }

    // ------------------------------------------------------------------ what moves

    /** on 0..1 = it has power, turn = angle of the shaft, charge 0..1 = Overdrive, power 0..1 = from a few SU to millions, gauge 0..1. */
    public CogModel moving(double on, double turn, double charge, double power, double gauge, boolean near) {
        lights(on, power);
        if (!free) eye = new double[] { camX, camY, camZ };
        double t = T;
        // the big cog and the shaft on the left
        push(); move(-6.5, DRIVE_Y, 0); ry(Math.PI / 2); rz(turn); gear(BRASS, BRONZE, 1.98, 18, .5); box(STEEL, -.14, -.14, -1.0, .14, .14, 1.0); pop();
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 4 + Math.PI / 2 * s); move(0, 0, PILLAR);
            // the cogs on the pillars, a large one and a small one that turn against each other
            int w = s % 2 == 0 ? 1 : -1;
            for (int q = -1; q <= 1; q += 2) {
                push(); move(q * .92, 5.78, 0); ry(Math.PI / 2); rz(w * turn * 1.5); gear(BRASS, DARK, .98, 14, .24); pop();
                push(); move(q * .9, 4.62, .62); ry(Math.PI / 2); rz(-w * turn * 1.5 * 14 / 8 + .2); gear(PATINA, BRONZE, .4, 8, .2); pop();
            }
            // the line of light: each pillar is a quarter of the Overdrive
            double f = clamp(charge * 4 - s), y0 = 3.5, y1 = 8.34, y = lerp(y0, y1, f);
            for (int q = 0; q < 2; q++) {
                push(); ry(Math.PI * q);
                shine(.05 + .05 * on, .16 + .12 * on, .19 + .14 * on); box("white", -.11, y0, .36, .11, y1, .39, true, 8 | 16 | 32);
                if (f > 0) for (int i = 0; i < 24; i++) { double a = lerp(y0, y1, i / 24.0), b = Math.min(y, lerp(y0, y1, (i + 1) / 24.0)), k = .74 + .26 * Math.sin(i * .9 - t * 4); if (b <= a) break; shine(.28 * k, .95 * k, k); box("white", -.11, a, .39, .11, b, .42, true, 8 | 16 | 32); }
                plain(); pop();
            }
            if (f > 0 && f < 1) halo(0, y, .5, .42, .1, .35, .4);
            pop();
        }
        // light under the glass
        double b = .35 + .65 * on;
        halo(0, 1.07, 0, 1.5, .08 * b, .24 * b, .28 * b);
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); shine(.1 + .3 * on, .3 + .65 * on, .35 + .65 * on); box("white", -1.42, 1.012, 1.42, 1.42, 1.02, 1.46, true, 1); plain(); pop(); }
        // the needle
        push(); move(2.85, 1, 6.3); ry(.12); move(0, 1.47, .04); rx(-.28);
        push(); rz(2.1 - 4.2 * clamp(gauge + .006 * Math.sin(t * 9) * on)); tint(.7, .08, .05); box("white", -.017, -.08, .15, .017, .28, .16, true, 63); plain(); pop(); tint(.3, .2, .1); cube("white", 0, 0, .155, .035); plain();
        pop();
        // the button
        push(); move(2.85, 1, 6.3); ry(.12); move(.78, 1.25, .04); rx(-.34);
        double bl = .75 + .25 * Math.sin(t * 3);
        if (button == 2) shine(.25 * bl, bl, .45 * bl); else if (button == 1) shine(.85, .16, .1); else shine(.25, .24, .26);
        box("white", -.11, -.12, .17, .11, .1, button == 2 ? .19 : .24, true, 63); plain(); pop();
        // the belts run: stone in on the left, goods out on the right
        for (int q = -1; q <= 1; q += 2) for (int i = 0; i < 9; i++) { double z = -7.38 + (i + (q < 0 ? t * 1.6 * on : 100 - t * 1.6 * on) % 1) * .31; tint(.5, .48, .5); box("white", q * 1.7 - .44, 1.66, z, q * 1.7 + .44, 1.68, z + .1, true, 61); plain(); }
        // FE port
        shine(.2 + .8 * on, .25 + .2 * on, .1); box("white", 7.515, 1.9, -.1, 7.53, 2.1, .1, true, 32); plain();
        rings(on, turn);
        ball(on, power);
        if (near && on > 0) claws(on, power);
        if (service > 0 || burst < 1.6) serve(service);
        if (power > .5 && sky && on > 0) heaven(power, on);
        return this;
    }

    /** From far away only the light in the sky is left. */
    public CogModel far(double on, double power) {
        lights.clear();
        ambient = 1;
        if (!free) eye = new double[] { camX, camY, camZ };
        if (power > .5 && sky && on > 0) heaven(power, on);
        return this;
    }

    /** Somebody stands on the glass: two cogs of light go up and down around them, the claws and the ball turn to them, and a wave at the end. */
    private void serve(double p) {
        double t = T;
        if (p > 0) {
            double in = clamp(p * 6), q = p * p * (3 - 2 * p);
            mode = "a"; shine(.12 + .4 * q, .4 + .5 * q, .5 + .5 * q); box("white", -1.5, 1.03, -1.5, 1.5, 1.05, 1.5, true, 1); plain();
            for (int k = 0; k < 2; k++) {
                double h = 1.25 + 1.1 * (1 - Math.cos(p * Math.PI * 5 + k * Math.PI)), rr = (1.55 - .35 * q) * in;
                push(); move(0, h, 0); ry((k == 0 ? 1 : -1) * (t * 2 + p * 9));
                int n = 20;
                for (int i = 0; i < n; i++) {
                    push(); ry(Math.PI * 2 * i / n);
                    double w = rr * Math.tan(Math.PI / n);
                    if (k == 0) shine(1, .72, .28); else shine(.35, .95, 1);
                    box("white", -w, -.05, rr - .1, w, .05, rr, true, 63); if (i % 2 == 0) box("white", -w * .8, -.04, rr, w * .8, .04, rr + .13, true, 63);
                    plain(); pop();
                }
                pop();
            }
            for (int s = 0; s < 4; s++) {
                push(); ry(Math.PI / 2 * s);
                double w = .02 + .05 * q;
                shine(.7, 1, 1); beam("white", 0, 9.05, 2.06, 0, 2.5, .1, w, w);
                mode = "a"; shine(.2 * q, .6 * q, .7 * q); beam("white", 0, 9.05, 2.06, 0, 2.5, .1, w * 4, w * 4); plain(); pop();
            }
            for (int i = 0; i < 26; i++) {   // Matter streams down
                double u = (i / 26.0 + p * 3) % 1, a = i * 2.4 + u * 7, rr = (1.3 - .8 * u) * in, c = .05 + .05 * hash(i, 9, 1);
                push(); move(Math.cos(a) * rr, lerp(MID - .8, 1.4, u), Math.sin(a) * rr); ry(a); rx(a * 1.3); shine(1, 1, 1); cube(i % 3 == 0 ? "matter_cyan" : "matter", 0, 0, 0, c); plain(); pop();
            }
            halo(0, 2, 0, 1.6 + q, .12 + .25 * q, .4 * q + .1, .5 * q + .12);
        }
        if (burst < 1.6) {
            double k = 1 - burst / 1.6, rr = .6 + 7.5 * (1 - k * k);
            int n = 32;
            for (int i = 0; i < n; i++) { push(); ry(Math.PI * 2 * i / n); double w = rr * Math.tan(Math.PI / n); mode = "a"; shine(.45 * k, 1.1 * k, 1.2 * k); box("white", -w, 1.08, rr - .5 * k, w, 1.1 + .5 * k, rr, true, 63); plain(); pop(); }
            halo(0, 2.2, 0, 4.5 * (1.3 - k), .8 * k, 1.1 * k, 1.2 * k);
        }
    }

    /** A cogwheel around z: rim, inner rim, teeth, spokes, hub. */
    private void gear(String tex, String in2, double r, int teeth, double thick) {
        double w = r * Math.tan(Math.PI / teeth), in = r * .74, t = thick / 2;
        for (int i = 0; i < teeth; i++) {
            piece = i; push(); rz(Math.PI * 2 * i / teeth);
            box(tex, -w, in, -t, w, r, t, false, 15); box(in2, -w * .8, in - r * .07, -t * .6, w * .8, in, t * .6, false, 14); box(tex, -w * .52, r, -t * .88, w * .52, r * 1.15, t * .88, false, 61);
            if (i % 2 == 0 && r > .6) box("grand_dark", -r * .035, r * .84, -t * 1.12, r * .035, r * .91, t * 1.12);
            pop();
        }
        int n = r > 1.5 ? 3 : 2;
        for (int i = 0; i < n; i++) { piece = i; push(); rz(Math.PI / n * i); box(i == 0 ? "grand_dark" : "grand", -in, -r * .09, -t * (.5 + i * .01), in, r * .09, t * (.5 + i * .01)); pop(); }
        piece = 0;
        box("grand_dark", -r * .27, -r * .27, -t * 1.25, r * .27, r * .27, t * 1.25); box("grand_bronze", -r * .16, -r * .16, -t * 1.5, r * .16, r * .16, t * 1.5);
    }

    private void rings(double on, double turn) {
        double t = T, sway = .05 * Math.sin(t * .6) * on;
        for (int k = 0; k < 2; k++) {
            double r = k == 0 ? 3.95 : 3.15;
            String tex = k == 0 ? BRASS : PATINA, in = k == 0 ? BRONZE : DARK;
            push(); move(0, MID, 0); ry((k == 0 ? .5 : 2.5) + turn * .05); rx(k == 0 ? .34 + sway : .62 - sway); ry(k == 0 ? turn * .32 : -turn * .45);
            int n = k == 0 ? 48 : 40;
            for (int i = 0; i < n; i++) {
                piece = i; push(); ry(Math.PI * 2 * i / n);
                double h = r * Math.tan(Math.PI / n);
                box(tex, -h, -.2, r - .26, h, .2, r, false, 11); box(in, -h, -.1, r - .36, h, .1, r - .26, false, 7); box(in, -h, -.24, r - .17, h, .24, r - .08, false, 15);
                if (i % 2 == 0) box(tex, -h * .9, -.16, r, h * .9, .16, r + .2, false, 59);
                if (i % 8 == 0) { box(STEEL, -h * 1.3, -.3, r - .46, h * 1.3, .3, r + .07); box(k == 0 ? BRONZE : BRASS, -h * 1.38, -.12, r - .48, h * 1.38, .12, r + .1); shine(.12 + .38 * on, .3 + .65 * on, .34 + .66 * on); box("white", -h * .6, .3, r - .28, h * .6, .32, r - .1, true, 63); box("white", -h * .6, -.32, r - .28, h * .6, -.3, r - .1, true, 63); plain(); }
                pop();
            }
            piece = 0;
            pop();
        }
    }

    /** The ball of Matter: a white heart and cubes that fly around it; more of them the more SU it gets. */
    private void ball(double on, double power) {
        double t = T, beat = 1 + .05 * Math.sin(t * 2.2) * on, s = (.4 + .2 * power) * beat;
        push(); move(0, MID, 0);
        for (int k = 0; k < (on > 0 ? 3 : 1); k++) {   // three cubes in each other: no plain white box
            push(); ry(t * (.5 - k * .35) * on + k * .6); rx(.6 + k * .5 + t * .3 * on);
            if (on > 0) { double v = k == 0 ? 1 : k == 1 ? .94 : .88; shine(.35 + .65 * on * v, .3 + .66 * on * v * v, .4 + .6 * on); cube("white", 0, 0, 0, s * (1 - k * .03)); plain(); } else cube("void_s", 0, 0, 0, s);
            pop();
        }
        int n = 34 + (int) Math.round(40 * power);
        for (int i = 0; i < n; i++) {
            double r = 1.05 + .5 * (i % 3) + .3 * hash(i, 3, 1), a = i * 2.39996 + t * (i % 3 == 1 ? -.5 : .4) * on, e = Math.asin(1 - 2 * (i + .5) / n) * .85 + .08 * Math.sin(t + i) * on, c = .08 + .14 * hash(i, 3, 4);
            push(); move(Math.cos(a) * Math.cos(e) * r, Math.sin(e) * r, Math.sin(a) * Math.cos(e) * r); ry(i + t * .8 * on); rx(i * 1.7 + t * .6 * on);
            double l = (.35 + .65 * on) * (.8 + .2 * hash(i, 3, 5));
            shine(l, l, l); cube(i % 4 == 0 ? "matter_cyan" : i % 4 < 3 ? "matter" : "matter_dark", 0, 0, 0, i % 4 == 0 ? c * .85 : c); plain(); pop();
        }
        pop();
        halo(0, MID, 0, 2.3 + 1.0 * power, .5 * on, .34 * on, .68 * on);
        halo(0, MID, 0, 4.8 + 1.0 * power, .17 * on, .11 * on, .3 * on);
    }

    /** Thin light from the four claws into the ball. */
    private void claws(double on, double power) {
        for (int s = 0; s < 4; s++) {
            double w = .5 + .5 * Math.sin(T * 6 + s * 1.9);
            if (w < .25) continue;
            push(); ry(Math.PI / 2 * s);
            mode = "a"; shine(.10 * w * on, .34 * w * on, .42 * w * on); beam("white", 0, 9.05, 2.06, .1 * Math.sin(T * 9 + s), MID + .4, .25, .06 + .04 * power, .06 + .04 * power); plain();
            pop();
        }
    }

    /** Height of the great wheel in the sky. */
    public static final double SKY = 74;

    /**
     * The sign in the sky, made to be seen from far away and to grow with the SU: first a beam, from about 200,000 SU two bands of Matter wind around it
     * and rings of light climb up, from half a million a second ball of Matter stands in the sky, and with a million it has its own great cog rings.
     */
    private void heaven(double power, double on) {
        double t = T, g = clamp((power - .5) / .5) * on, w = clamp((power - .62) / .2) * on, sun = clamp((power - .78) / .1) * on, great = clamp((power - .86) / .12) * on;
        double top = free ? 26 : sun > 0 ? SKY : 46 + 60 * g, r = .10 + .26 * g;
        // the beam: a heart of light and two hulls around it, waves run up in them
        shine(.8, 1, 1); box("white", -r, MID + .3, -r, r, top, r, true, 60);
        int n = (int) ((top - MID) / 5);
        for (int i = 0; i < n; i++) {
            double a = MID + .3 + i * 5, b = a + 5, v = .6 + .4 * Math.sin(i * .9 - t * 5), f = sun > 0 ? 1 : clamp(2.2 * (1 - i / (double) n));
            for (int k = 0; k < 2; k++) {
                double h = r * (k == 0 ? 2.4 : 4.6) * (.9 + .2 * v);
                push(); ry(t * (k == 0 ? .5 : -.35)); mode = "a";
                if (k == 0) shine(.18 * v * f, .5 * v * f, .6 * v * f); else shine(.26 * v * f, .1 * v * f, .46 * v * f);
                box("white", -h, a, -h, h, b, h, true, 60); plain(); pop();
            }
        }
        if (free) return;
        // two bands of Matter wind around it
        if (w > 0) for (int s = 0; s < 2; s++) {
            int m = (int) ((top - 13) / 1.15);
            for (int i = 0; i < m; i++) {
                double u = i / (double) m, y = 13 + i * 1.15 + (t * 1.6) % 1.15, a = (y * .17 - t * .9) + s * Math.PI, rr = (1.5 + 2.6 * u) * (.5 + .5 * w), c = (.16 + .24 * u) * w * (.7 + .6 * hash(i, s, 5));
                push(); move(Math.cos(a) * rr, y, Math.sin(a) * rr); ry(a * 1.7 + t); rx(i + t * .7); shine(1, 1, 1); cube(s == 0 ? "matter" : "matter_cyan", 0, 0, 0, c); plain(); pop();
            }
        }
        // rings of golden light climb up and grow
        if (w > 0) for (int k = 0; k < 5; k++) {
            double u = (k / 5.0 + t * .05) % 1, y = lerp(13, top - 4, u), rr = (2.2 + 5 * u) * (.5 + .5 * w), e = w * clamp(u * 8) * clamp((1 - u) * 6);
            circle(y, rr, 28, .09 + .14 * u, t * (k % 2 == 0 ? .6 : -.6), e, 1, .74, .3, true);
        }
        if (sun <= 0) return;
        // the second ball
        push(); move(0, SKY, 0);
        double big = (1.5 + 1.1 * great) * sun * (1 + .04 * Math.sin(t * 1.8));
        for (int k = 0; k < 3; k++) { push(); ry(t * (.35 - .25 * k) + k * .7); rx(.6 + k * .5 + t * .2); shine(1, k == 0 ? 1 : .93, 1); cube("white", 0, 0, 0, big * (1 - k * .03)); plain(); pop(); }
        int m = (int) (36 + 34 * great);
        for (int i = 0; i < m; i++) {
            double rr = (4.2 + 1.7 * (i % 3) + hash(i, 4, 1)) * (.55 + .45 * great) * sun, a = i * 2.39996 + t * (i % 3 == 1 ? -.3 : .22), e = Math.asin(1 - 2 * (i + .5) / m) * .9, c = (.34 + .55 * hash(i, 4, 2)) * (.6 + .4 * great) * sun;
            push(); move(Math.cos(a) * Math.cos(e) * rr, Math.sin(e) * rr, Math.sin(a) * Math.cos(e) * rr); ry(i + t * .5); rx(i * 1.7 + t * .4); shine(1, 1, 1); cube(i % 4 == 0 ? "matter_cyan" : i % 4 < 3 ? "matter" : "matter_dark", 0, 0, 0, c); plain(); pop();
        }
        halo(0, 0, 0, 11 * sun + 5 * great, .5, .34, .7);
        halo(0, 0, 0, 22 * sun + 12 * great, .16, .12, .3);
        // its great rings, the same as on the ground but six times as large
        if (great > 0) for (int k = 0; k < 2; k++) {
            push(); ry((k == 0 ? .5 : 2.5) + t * .05); rx(k == 0 ? .34 : .62); ry(t * (k == 0 ? .16 : -.22));
            double rr = (k == 0 ? 17 : 13) * (.4 + .6 * great), h0 = .75 * great;
            int q = k == 0 ? 48 : 40;
            for (int i = 0; i < q; i++) {
                push(); ry(Math.PI * 2 * i / q);
                double h = rr * Math.tan(Math.PI / q), v = .82 + .18 * Math.sin(i * .5 - t * 3);
                if (k == 0) shine(v, .70 * v, .26 * v); else shine(.28 * v, .9 * v, v);
                box("white", -h, -h0, rr - 1.1, h, h0, rr, true, 15); if (i % 2 == 0) box("white", -h * .85, -h0 * .8, rr, h * .85, h0 * .8, rr + .95, true, 59);
                if (i % 8 == 0) { shine(1, 1, 1); box("white", -h * .5, -h0 * 1.4, rr - .8, h * .5, h0 * 1.4, rr - .2, true, 63); }
                plain(); pop();
            }
            pop();
        }
        // and a thin wide circle that lies flat
        circle(0, 23 * (.4 + .6 * great), 56, .16, -t * .1, great, .62, .36, 1, false);
        pop();
    }

    /** A thin circle of light, with teeth if it should be a cog. */
    private void circle(double y, double r, int n, double thick, double turn, double e, double cr, double cg, double cb, boolean teeth) {
        if (e <= .01) return;
        push(); move(0, y, 0); ry(turn);
        double h = r * Math.tan(Math.PI / n), k = thick * e;
        for (int i = 0; i < n; i++) { push(); ry(Math.PI * 2 * i / n); shine(cr, cg, cb); box("white", -h, -k, r - 2 * k, h, k, r, true, 15); if (teeth && i % 2 == 0) box("white", -h * .8, -k, r, h * .8, k, r + 2.2 * k, true, 59); plain(); pop(); }
        pop();
    }
}
