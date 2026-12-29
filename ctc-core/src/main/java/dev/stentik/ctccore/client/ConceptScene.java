package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Pictures only (branch metro-shots): how the three late game machines could look. Plain geometry, so it can also be drawn without the game. */
public final class ConceptScene {
    /** One texture in one way of drawing: o solid, t see-through, a glowing. Nine floats a corner. */
    public static final class Layer {
        public float[] d = new float[9 * 4096];
        public int n;

        void add(float x, float y, float z, float u, float v, float r, float g, float b, float a) {
            if (n + 9 > d.length) d = java.util.Arrays.copyOf(d, d.length * 2);
            d[n++] = x; d[n++] = y; d[n++] = z; d[n++] = u; d[n++] = v; d[n++] = r; d[n++] = g; d[n++] = b; d[n++] = a;
        }
    }

    public record Pic(int w, int h, int[] argb) {}
    private record Light(double x, double y, double z, double r, double g, double b, double far) {}

    public final Map<String, Layer> out = new LinkedHashMap<>();
    public double camX, camY, camZ, toX, toY, toZ;
    private final List<Light> lights = new ArrayList<>();
    private final Function<String, Pic> pics;
    private final List<String[]> drill;
    private double ambient = 0.62, ar = 1, ag = 1, ab = 1;
    private double[] m = { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0 };
    private final java.util.ArrayDeque<double[]> stack = new java.util.ArrayDeque<>();
    private double tr = 1, tg = 1, tb = 1, ta = 1;
    private boolean glow;
    private String mode = "o";
    private double T;

    private final List<String[]> bore = new ArrayList<>();
    private boolean mole;

    public ConceptScene(Function<String, Pic> pics, String drill, String mole) {
        for (String l : mole.split("\n")) if (!l.isBlank()) bore.add(l.trim().split(" "));
        this.pics = pics;
        this.drill = new ArrayList<>();
        for (String l : drill.split("\n")) if (!l.isBlank()) this.drill.add(l.trim().split(" "));
    }

    public static double length(int scene) {
        return new double[] { 19, 15.5, 14, 12.5 }[scene];
    }

    public void build(int scene, double t) {
        out.clear();
        lights.clear();
        stack.clear();
        m = new double[] { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0 };
        plain();
        T = t;
        switch (scene) {
            case 0 -> foundry(t);
            case 1 -> { mole = false; bay(t); }
            case 3 -> { mole = true; bay(t); }
            default -> station(t);
        }
    }

    // ------------------------------------------------------------------ small tools

    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static double step(double a, double b, double v) { double x = clamp((v - a) / (b - a)); return x * x * (3 - 2 * x); }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double hash(int a, int b, int c) { int h = a * 374761393 + b * 668265263 + c * 2147483647; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFF) / 65535.0; }
    private static double noise(double x, double y, double z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double a = x - i, b = y - j, c = z - k, s = 0;
        a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b); c = c * c * (3 - 2 * c);
        for (int q = 0; q < 8; q++) s += hash(i + (q & 1), j + (q >> 1 & 1), k + (q >> 2)) * ((q & 1) == 0 ? 1 - a : a) * ((q >> 1 & 1) == 0 ? 1 - b : b) * (q >> 2 == 0 ? 1 - c : c);
        return s;
    }

    private void push() { stack.push(m.clone()); }
    private void pop() { m = stack.pop(); }
    private void mul(double[] b) {
        double[] a = m, r = new double[12];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) r[i * 4 + j] = a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j == 3 ? a[i * 4 + 3] : 0);
        m = r;
    }
    private void move(double x, double y, double z) { mul(new double[] { 1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z }); }
    private void size(double s) { mul(new double[] { s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0 }); }
    private void ry(double a) { double c = Math.cos(a), s = Math.sin(a); mul(new double[] { c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0 }); }
    private void rx(double a) { double c = Math.cos(a), s = Math.sin(a); mul(new double[] { 1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0 }); }
    private void rz(double a) { double c = Math.cos(a), s = Math.sin(a); mul(new double[] { c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0 }); }

    private void plain() { tr = tg = tb = ta = 1; glow = false; mode = "o"; }
    private void tint(double r, double g, double b) { tr = r; tg = g; tb = b; }
    private void shine(double r, double g, double b) { tint(r, g, b); glow = true; }
    private void light(double x, double y, double z, double r, double g, double b, double far) { if (r + g + b > 0.02) lights.add(new Light(x, y, z, r, g, b, far)); }

    private void vertex(Layer l, double x, double y, double z, double nx, double ny, double nz, double u, double v) {
        double X = m[0] * x + m[1] * y + m[2] * z + m[3], Y = m[4] * x + m[5] * y + m[6] * z + m[7], Z = m[8] * x + m[9] * y + m[10] * z + m[11];
        double r = tr, g = tg, b = tb;
        if (!glow) {
            double NX = m[0] * nx + m[1] * ny + m[2] * nz, NY = m[4] * nx + m[5] * ny + m[6] * nz, NZ = m[8] * nx + m[9] * ny + m[10] * nz, L = Math.sqrt(NX * NX + NY * NY + NZ * NZ);
            NX /= L; NY /= L; NZ /= L;
            double a = ambient * (0.72 + 0.3 * NY + 0.08 * Math.abs(NZ) - 0.06 * Math.abs(NX)) * (0.55 + 0.45 * clamp(Y / 1.6)), R = a * ar, G = a * ag, B = a * ab;
            for (Light q : lights) {
                double dx = q.x - X, dy = q.y - Y, dz = q.z - Z, d = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6, f = clamp(1 - d / q.far);
                f *= f * (0.12 + 0.88 * Math.max(0, (dx * NX + dy * NY + dz * NZ) / d));
                R += q.r * f; G += q.g * f; B += q.b * f;
            }
            r *= Math.min(1.25, R); g *= Math.min(1.25, G); b *= Math.min(1.25, B);
        }
        l.add((float) X, (float) Y, (float) Z, (float) u, (float) v, (float) clamp(r), (float) clamp(g), (float) clamp(b), (float) clamp(ta));
    }

    private Layer layer(String tex) { return out.computeIfAbsent(mode + tex, k -> new Layer()); }
    private static double unit(String tex) { return switch (tex) { case "steel", "tungsten", "void", "navy", "glass_warm", "glass_cold", "glass_violet" -> 0.5; default -> 1; }; }

    /** One side: corner, two edges, the normal and the texture span, cut in pieces of at most a block for the light. */
    private void side(Layer l, double[] o, double[] a, double[] b, double[] n, double la, double lb, double u0, double v0, double u1, double v1) {
        int p = glow ? 1 : Math.max(1, (int) Math.ceil(la - 0.01)), q = glow ? 1 : Math.max(1, (int) Math.ceil(lb - 0.01));
        for (int i = 0; i < p; i++) for (int j = 0; j < q; j++) for (int c = 0; c < 4; c++) {
            double s = (i + (c == 1 || c == 2 ? 1 : 0)) / (double) p, t = (j + (c > 1 ? 1 : 0)) / (double) q;
            vertex(l, o[0] + a[0] * s + b[0] * t, o[1] + a[1] * s + b[1] * t, o[2] + a[2] * s + b[2] * t, n[0], n[1], n[2], lerp(u0, u1, s), lerp(v0, v1, t));
        }
    }

    /** A box, the texture laid from its corner in the block grid; fit = one picture a side. sides: bits up down north south west east. */
    private void box(String tex, double x0, double y0, double z0, double x1, double y1, double z1, boolean fit, int sides) {
        Layer l = layer(tex);
        double w = x1 - x0, h = y1 - y0, d = z1 - z0, k = unit(tex), U = fit ? 1 : w * k, V = fit ? 1 : h * k, W = fit ? 1 : d * k;
        if ((sides & 1) != 0) side(l, new double[] { x0, y1, z0 }, new double[] { w, 0, 0 }, new double[] { 0, 0, d }, new double[] { 0, 1, 0 }, w, d, 0, 0, U, W);
        if ((sides & 2) != 0) side(l, new double[] { x0, y0, z1 }, new double[] { w, 0, 0 }, new double[] { 0, 0, -d }, new double[] { 0, -1, 0 }, w, d, 0, 0, U, W);
        if ((sides & 4) != 0) side(l, new double[] { x1, y1, z0 }, new double[] { -w, 0, 0 }, new double[] { 0, -h, 0 }, new double[] { 0, 0, -1 }, w, h, 0, 0, U, V);
        if ((sides & 8) != 0) side(l, new double[] { x0, y1, z1 }, new double[] { w, 0, 0 }, new double[] { 0, -h, 0 }, new double[] { 0, 0, 1 }, w, h, 0, 0, U, V);
        if ((sides & 16) != 0) side(l, new double[] { x0, y1, z0 }, new double[] { 0, 0, d }, new double[] { 0, -h, 0 }, new double[] { -1, 0, 0 }, d, h, 0, 0, W, V);
        if ((sides & 32) != 0) side(l, new double[] { x1, y1, z1 }, new double[] { 0, 0, -d }, new double[] { 0, -h, 0 }, new double[] { 1, 0, 0 }, d, h, 0, 0, W, V);
    }
    private void box(String tex, double x0, double y0, double z0, double x1, double y1, double z1) { box(tex, x0, y0, z0, x1, y1, z1, false, 63); }
    private void cube(String tex, double x, double y, double z, double r) { box(tex, x - r, y - r, z - r, x + r, y + r, z + r, true, 63); }

    /** A bar of thickness w from one point to another. */
    private void beam(String tex, double ax, double ay, double az, double bx, double by, double bz, double w, double w2) {
        double dx = bx - ax, dy = by - ay, dz = bz - az, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        push();
        move(ax, ay, az);
        ry(Math.atan2(dx, dz));
        rx(-Math.asin(dy / Math.max(l, 1e-6)));
        box(tex, -w / 2, -w2 / 2, 0, w / 2, w2 / 2, l);
        pop();
    }

    /** A flat picture turned to the camera. */
    private void sprite(String tex, double x, double y, double z, double r) {
        double dx = camX - x, dy = camY - y, dz = camZ - z, h = Math.hypot(dx, dz);
        push();
        move(x, y, z);
        ry(Math.atan2(dx, dz));
        rx(-Math.atan2(dy, h));
        box(tex, -r, -r, 0, r, r, 0, true, 8);
        pop();
    }
    private void halo(double x, double y, double z, double r, double cr, double cg, double cb) {
        if (cr + cg + cb < 0.02) return;
        mode = "a"; shine(cr * 1.9, cg * 1.9, cb * 1.9); sprite("glow", x, y, z, r); plain();
    }
    /** Light on the floor. */
    private void pool(double x, double z, double r, double cr, double cg, double cb) {
        if (cr + cg + cb < 0.02) return;
        mode = "a"; shine(cr * 2, cg * 2, cb * 2); box("glow", x - r, 0, z - r, x + r, 0.012, z + r, true, 1); plain();
    }
    private void shadow(double w, double d) { mode = "t"; shine(1, 1, 1); box("shadow", -w, 0, -d, w, 0.008, d, true, 1); plain(); }

    /** Sparks that fly from a point: worked out from the time, so every picture is the same each run. */
    private void sparks(double x, double y, double z, double from, double to, int rate, double speed, double up, int seed, double r, double g, double b) {
        mode = "o";
        double life = 0.75;
        int a = (int) Math.max(0, Math.ceil((T - life - from) * rate)), e = (int) Math.floor((Math.min(T, to) - from) * rate);
        for (int i = a; i <= e; i++) {
            double age = T - from - i / (double) rate, L = life * (0.5 + 0.5 * hash(i, seed, 1));
            if (age < 0 || age > L) continue;
            double q = hash(i, seed, 2) * 6.283, s = speed * (0.3 + hash(i, seed, 3)), vy = up * (0.4 + hash(i, seed, 4)), k = 1 - age / L;
            double X = x + Math.cos(q) * s * age, Z = z + Math.sin(q) * s * age, Y = Math.max(0.03, y + vy * age - 6.5 * age * age);
            shine(r, g * (0.45 + 0.55 * k), b * k);
            cube("white", X, Y, Z, 0.028 + 0.03 * k);
        }
        plain();
    }
    private void smoke(double x, double y, double z, double from, double to, double rate, double rise, double life, double size, double shade, double alpha, int seed) {
        int a = (int) Math.max(0, Math.ceil((T - life - from) * rate)), e = (int) Math.floor((Math.min(T, to) - from) * rate);
        for (int i = a; i <= e; i++) {
            double age = T - from - i / rate, k = age / life;
            if (k < 0 || k > 1) continue;
            mode = "t"; tint(shade, shade, shade); glow = true; ta = alpha * Math.min(1, k * 6) * (1 - k);
            sprite("smoke", x + (hash(i, seed, 1) - 0.5) * 0.9 * k * size * 2, y + rise * age, z + (hash(i, seed, 2) - 0.5) * 0.9 * k * size * 2, size * (0.45 + 0.9 * k));
        }
        plain();
    }

    // ------------------------------------------------------------------ molten metal

    private static final double[][][] MELT = {
            { { .36, .07, .03 }, { .74, .20, .04 }, { .95, .42, .07 }, { 1, .64, .17 }, { 1, .86, .45 } },
            { { .72, .34, .10 }, { .95, .62, .24 }, { 1, .82, .46 }, { 1, .95, .74 }, { 1, 1, .96 } },
            { { .08, .03, .16 }, { .24, .07, .46 }, { .46, .17, .84 }, { .72, .42, 1 }, { .94, .80, 1 } } };
    private double[] melt = { 1, 0, 0 };   // how much of each kind it is now

    private double[] hot(double n) {
        double v = clamp((n - 0.22) / 0.56) * 4.99;
        double[] c = new double[3];
        for (int k = 0; k < 3; k++) if (melt[k] > 0) for (int i = 0; i < 3; i++) c[i] += MELT[k][(int) v][i] * melt[k];
        return c;
    }
    private double[] warm(double s) { double[] c = hot(0.62); return new double[] { c[0] * s, c[1] * s, c[2] * s }; }
    private void meltTop(double x0, double z0, double x1, double z1, double y) {
        double c = 0.125;
        mode = "o";
        for (double x = x0; x < x1 - 0.01; x += c) for (double z = z0; z < z1 - 0.01; z += c) {
            double[] h = hot(0.65 * noise(x * 1.5 + T * 0.25, z * 1.5, T * 0.55) + 0.35 * noise(x * 4, z * 4 + T * 0.4, T * 0.9));
            shine(h[0], h[1], h[2]);
            box("white", x, y, z, x + c, y, z + c, true, 1);
        }
        plain();
    }
    /** The melt behind the glass, on the four sides of a square pool. */
    private void meltSides(double r, double y0, double y1) {
        double c = 0.125;
        for (int s = 0; s < 4; s++) {
            push();
            ry(Math.PI / 2 * s);
            for (double y = y0; y < y1 - 0.01; y += c) for (double x = -r; x < r - 0.01; x += c) {
                double top = clamp(1 - (y1 - y) * 1.6) * 0.16;
                double[] h = hot(0.6 * noise(x * 1.4 + s * 9, y * 1.7 - T * 0.5, T * 0.35) + 0.4 * noise(x * 3.6, y * 3.6 - T * 0.9, s * 5 + T * 0.4) + top);
                shine(h[0], h[1], h[2]);
                box("white", x, y, r, x + c, Math.min(y1, y + c), r, true, 8);
            }
            pop();
        }
        plain();
    }
    /** Metal falling from y1 to y0; from/to: when it starts and ends. */
    private void fall(double x, double z, double y1, double y0, double w, double from, double to) {
        double v = 5, head = y1 - (T - from) * v, tail = y1 - (T - to) * v, a = Math.max(y0, head), b = Math.min(y1, T > to ? tail : y1), c = 0.0625;
        if (T < from || b <= a) return;
        int cells = Math.max(2, (int) Math.round(w / c));
        c = w / cells;
        for (double y = a; y < b - 0.001; y += 0.125) for (int s = 0; s < 4; s++) {
            push();
            move(x, 0, z);
            ry(Math.PI / 2 * s);
            for (int i = 0; i < cells; i++) {
                double[] h = hot(0.42 + 0.45 * noise(i * 0.8 + s * 7, y * 2.2 + T * 9, 3));
                shine(h[0], h[1], h[2]);
                box("white", -w / 2 + i * c, y, w / 2, -w / 2 + (i + 1) * c, Math.min(b, y + 0.125), w / 2, true, 8);
            }
            pop();
        }
        plain();
        double[] g = warm(0.35);
        for (double y = a; y < b; y += 0.45) halo(x, y, z, 0.6, g[0] * .4, g[1] * .4, g[2] * .4);
    }

    // ------------------------------------------------------------------ pixels made solid

    /** An item standing up, one box a pixel, width 1 around the middle. hotness 1 = glowing, 0 = its own colours. */
    private void item(String tex, double r, double g, double b, double hot, double thick) {
        Pic p = pics.apply(tex);
        if (p == null) return;
        int w = p.w, n = Math.min(p.h, w);
        double c = 1.0 / w, t = thick / 2;
        double[] h = { 1, 0.30 + 0.62 * hot, 0.05 + 0.6 * hot * hot };
        if (melt[2] > 0.5) h = new double[] { 0.6 + 0.4 * hot, 0.2 + 0.7 * hot, 1 };
        for (int y = 0; y < n; y++) for (int x = 0; x < w; x++) {
            int a = p.argb[y * w + x];
            if ((a >>> 24) < 128) continue;
            double R = (a >> 16 & 255) / 255.0 * r, G = (a >> 8 & 255) / 255.0 * g, B = (a & 255) / 255.0 * b, L = 0.75 + 0.25 * (a >> 8 & 255) / 255.0, k = clamp(hot * 1.6);
            if (k > 0.5) shine(lerp(R, h[0] * L, k), lerp(G, h[1] * L, k), lerp(B, h[2] * L, k)); else { glow = false; tint(lerp(R, h[0] * L, k), lerp(G, h[1] * L, k), lerp(B, h[2] * L, k)); }
            int s = 12;
            if (y == 0 || (p.argb[y * w - w + x] >>> 24) < 128) s |= 1;
            if (y == n - 1 || (p.argb[y * w + w + x] >>> 24) < 128) s |= 2;
            if (x == 0 || (p.argb[y * w + x - 1] >>> 24) < 128) s |= 16;
            if (x == w - 1 || (p.argb[y * w + x + 1] >>> 24) < 128) s |= 32;
            box("white", x * c - 0.5, 0.5 - (y + 1) * c, -t, (x + 1) * c - 0.5, 0.5 - y * c, t, true, s);
        }
        plain();
    }

    private void cog(String rim, String mid, double r, int teeth, double thick) {   // around z
        for (int i = 0; i < teeth; i++) {
            push();
            rz(Math.PI * 2 * i / teeth);
            box(rim, r - 0.08, -0.13, -thick / 2, r + 0.22, 0.13, thick / 2, true, 63);
            double w = r * Math.tan(Math.PI / teeth);
            box(rim, r - 0.3, -w, -thick / 2.2, r, w, thick / 2.2);
            pop();
        }
        for (int i = 0; i < 2; i++) { push(); rz(Math.PI / 2 * i + 0.4); box(mid, -r + 0.2, -0.11, -thick / 4, r - 0.2, 0.11, thick / 4); pop(); }
        box("dark", -0.22, -0.22, -thick, 0.22, 0.22, thick, true, 63);
    }

    /** The camera on a smooth line through its points: { time, x, y, z, lookx, looky, lookz }. */
    private void camera(double[][] k) {
        int i = 0;
        while (i < k.length - 2 && T > k[i + 1][0]) i++;
        double[] a = k[Math.max(0, i - 1)], b = k[i], c = k[i + 1], d = k[Math.min(k.length - 1, i + 2)];
        double t = clamp((T - b[0]) / (c[0] - b[0])), h = c[0] - b[0];
        double[] r = new double[6];
        for (int j = 1; j < 7; j++) {
            double m0 = a == b ? 0 : (c[j] - a[j]) / (c[0] - a[0]) * h, m1 = c == d ? 0 : (d[j] - b[j]) / (d[0] - b[0]) * h, t2 = t * t, t3 = t2 * t;
            r[j - 1] = (2 * t3 - 3 * t2 + 1) * b[j] + (t3 - 2 * t2 + t) * m0 + (-2 * t3 + 3 * t2) * c[j] + (t3 - t2) * m1;
        }
        camX = r[0]; camY = r[1]; camZ = r[2]; toX = r[3]; toY = r[4]; toZ = r[5];
    }
    public void look(double x, double y, double z, double a, double b, double c) { camX = x; camY = y; camZ = z; toX = a; toY = b; toZ = c; }
    public double[] still;

    // ------------------------------------------------------------------ 1: the Foundry

    private static final double B_AT = 6.4, C_AT = 11.4;

    private double drop(double at, double high) {   // falls in and stops with a small bounce
        double x = (T - at) / 0.55;
        if (x >= 1) { double q = (T - at - 0.55) * 9; return q < 3.14 ? Math.sin(q) * 0.07 * (1 - q / 3.14) : 0; }
        return high * (1 - x * x);
    }

    private void foundry(double t) {
        camera(new double[][] { { 0, 9.5, 5.2, 11.5, 0, 3.2, 0 }, { 2.6, 5.2, 3.6, 8.8, 0, 2.6, 2 }, { 5.6, -3.4, 3.4, 8.2, 0, 1.7, 2.6 }, { 7.4, -9.5, 6.5, 11, 0, 4.6, 0 }, { 10.4, -3.0, 4.6, 9.6, 0, 3.0, 2 }, { 12.8, 7.5, 5.5, 13, 0, 7.2, 0 }, { 15.4, 4.6, 3.8, 8.6, 0, 3.2, 1.4 }, { 19, 5.0, 8.4, 17.6, 0, 6.5, 0 } });
        if (still != null) look(still[0], still[1], still[2], still[3], still[4], still[5]);
        double kb = step(B_AT + 1.6, B_AT + 2.4, t), kc = step(C_AT + 2.0, C_AT + 2.9, t);
        melt = new double[] { 1 - kb, kb * (1 - kc), kc };
        double level = 2.3 + 1.75 * step(0.2, 1.9, t) - 0.5 * step(2.2, 4.0, t) + 0.5 * step(B_AT + 1.2, B_AT + 2.2, t) - 0.45 * step(9.0, 10.6, t) + 0.45 * step(C_AT + 1.6, C_AT + 2.6, t) - 0.4 * step(14.6, 16.2, t);
        double[][] pour = { { 2.2, 4.0 }, { 9.0, 10.6 }, { 14.6, 16.2 } };
        double[] w = warm(1);
        double fl = 0.92 + 0.08 * noise(t * 6, 0, 0);
        ambient = 0.86; ar = 1; ag = 0.97; ab = 0.95;
        light(0, 4.6, 0, w[0] * 1.5 * fl, w[1] * 1.5 * fl, w[2] * 1.5 * fl, 5.5);
        light(0, 3.2, 3.0, w[0] * .55 * fl, w[1] * .55 * fl, w[2] * .55 * fl, 5);
        light(3.4, 3.2, 0, w[0] * .4 * fl, w[1] * .4 * fl, w[2] * .4 * fl, 4);
        light(-3.4, 3.2, 0, w[0] * .4 * fl, w[1] * .4 * fl, w[2] * .4 * fl, 4);
        light(0, .8, 2.9, .9 * fl, .42 * fl, .12 * fl, 2.6);
        double pr = 0;
        for (double[] p : pour) pr = Math.max(pr, step(p[0], p[0] + .5, t) * (1 - step(p[1], p[1] + 2, t)));
        light(0, 1.4, 4.6, w[0] * pr, w[1] * pr, w[2] * pr, 5);

        shadow(4.6, 5.6);
        pool(0, 4.2, 5, w[0] * (.10 + .22 * pr), w[1] * (.10 + .22 * pr), w[2] * (.10 + .22 * pr));

        // the foot with the fire in it
        box("dark", -2.75, 0, -2.75, 2.75, .25, 2.75);
        for (int s = 0; s < 4; s++) {
            push();
            ry(Math.PI / 2 * s);
            box("brick", -2.5, .25, 1.6, -.95, 1.6, 2.5); box("brick", .95, .25, 1.6, 1.6, 1.6, 2.5); box("brick", -.95, 1.2, 1.6, .95, 1.6, 2.5);
            shine(1, .55 * fl, .16); box("white", -.95, .25, 1.7, .95, 1.2, 1.7, true, 8); plain();
            for (int i = 0; i < 12; i++) { double h = .25 + .6 * noise(i * 1.7, t * 3, s); shine(1, .75 * fl, .3); box("white", -.95 + i * .158, .25, 1.75, -.95 + (i + 1) * .158, .25 + h, 1.75, true, 8); plain(); }
            for (int i = 0; i < 6; i++) box("dark", -.86 + i * .32, .25, 2.36, -.74 + i * .32, 1.2, 2.46);
            box("brass", -1.1, 1.2, 2.44, 1.1, 1.36, 2.56);
            pop();
        }
        box("brass", -2.62, 1.6, -2.62, 2.62, 1.9, 2.62);
        // the crucible: corners, plates and big windows with the melt behind them
        for (int s = 0; s < 4; s++) {
            push();
            ry(Math.PI / 2 * s);
            box("steel", 1.75, 1.9, 1.75, 2.5, 5, 2.5);
            box("copper", 1.68, 2.35, 1.68, 2.57, 2.6, 2.57); box("copper", 1.68, 4.3, 1.68, 2.57, 4.55, 2.57);
            box("steel_s", -1.75, 1.9, 2.05, 1.75, 2.4, 2.4); box("steel_s", -1.75, 4.35, 2.05, 1.75, 5, 2.4);
            for (double x : new double[] { -.62, .5 }) box("dark", x, 2.4, 2.18, x + .12, 4.35, 2.36);
            box("brass", -1.75, 2.36, 2.3, 1.75, 2.48, 2.46); box("brass", -1.75, 4.28, 2.3, 1.75, 4.4, 2.46);
            mode = "t"; glow = true; box("glass_warm", -1.75, 2.4, 2.22, 1.75, 4.35, 2.22, false, 8); plain();
            pop();
        }
        box("dark", -2, 1.9, -2, 2, 2, 2);
        meltSides(2, 2, level);
        meltTop(-2, -2, 2, 2, level);
        double top = 5;
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); box("brass", -2.65, 5, 1.95, 1.95, 5.25, 2.65); pop(); }
        for (int i = 0; i < 4; i++) { double[] g = warm(.16); halo(new double[] { 2.6, -2.6, 0, 0 }[i], 3.3, new double[] { 0, 0, 2.6, -2.6 }[i], 2.4, g[0], g[1], g[2]); }
        // cogs that keep it running, one on each side
        for (int s = -1; s <= 1; s += 2) {
            push(); move(s * 2.86, 3.2, -1.1); ry(Math.PI / 2); rz(t * 1.1 * s); cog("brass", "copper", .95, 12, .28); pop();
            push(); move(s * 2.86, 1.55, -.2); ry(Math.PI / 2); rz(-t * 2.05 * s + .3); cog("steel_s", "dark", .42, 8, .24); pop();
        }
        // gauges
        for (int s = -1; s <= 1; s += 2) {
            push(); move(s * 2.12, 3.45, 2.53); box("brass", -.27, -.27, 0, .27, .27, .07, true, 63);
            tint(.95, .9, .8); box("white", -.2, -.2, .07, .2, .2, .085, true, 63); plain();
            rz(1.9 - 2.6 * clamp((level - 2.2) / 1.9) + .05 * Math.sin(t * 9 + s)); shine(.75, .12, .08); box("white", -.02, -.02, .09, .02, .17, .1, true, 63); plain(); pop();
        }
        // chimneys: they grow with the floors
        double chim = 6.4 + 3.2 * step(B_AT + .2, B_AT + .9, t);
        for (int s = -1; s <= 1; s += 2) {
            box("copper", s * 1.5 - .3, 0, -3.25, s * 1.5 + .3, chim, -2.65);
            box("dark", s * 1.5 - .4, chim - .35, -3.35, s * 1.5 + .4, chim, -2.55);
            for (double y = 1.4; y < chim - 1; y += 1.9) box("brass", s * 1.5 - .36, y, -3.31, s * 1.5 + .36, y + .22, -2.6);
            smoke(s * 1.5, chim + .2, -2.95, -4, 99, 3.2, .95, 3.2, .75, .55, .5, 11 + s);
        }

        // the spout, the runner and three moulds on the casting table
        box("dark", -2.75, 0, 3.05, 2.75, .5, 4.95); box("hazard", -2.8, .36, 4.9, 2.8, .52, 5.0);
        box("tread", -2.75, .5, 3.05, 2.75, .56, 4.95);
        box("brick", -.42, 1.95, 2.35, .42, 2.12, 3.45); box("brick", -.42, 2.12, 2.35, -.24, 2.42, 3.45); box("brick", .24, 2.12, 2.35, .42, 2.42, 3.45);
        box("copper", -.5, 1.88, 2.3, .5, 2.6, 2.5);
        box("sand", -2.15, 1.35, 3.25, 2.15, 1.47, 3.75); box("sand", -2.15, 1.47, 3.25, 2.15, 1.66, 3.33);
        for (double[] a : new double[][] { { -2.15, -1.75 }, { -1.45, -.15 }, { .15, 1.45 }, { 1.75, 2.15 } }) box("sand", a[0], 1.47, 3.67, a[1], 1.66, 3.75);
        for (int s = -1; s <= 1; s += 2) { box("sand", s * 2.15 - .06, 1.35, 3.25, s * 2.15 + .06, 1.66, 3.75); box("dark", s * 1.95 - .1, .5, 3.4, s * 1.95 + .1, 1.35, 3.6); }
        String[][] casts = { { "plate", "pick", "gear" }, { "gear", "plate", "pick" }, { "blade", "plate", "blade" } };
        double[][] metal = { { .80, .88, .98 }, { .44, .54, .68 }, { .52, .34, .80 } };
        int k = t < 8.7 ? 0 : t < 14.3 ? 1 : 2;
        double p0 = pour[k][0], p1 = pour[k][1];
        double[] keep = melt;
        double run = clamp((t - p0) / .7), dry = clamp((t - p1 - .3) / 1.2);
        if (run > 0) {
            if (t < p1 + .5) meltTop(-.24, 2.4, .24, 3.45, 2.16 + .1 * Math.min(1, run * 2));
            fall(0, 3.5, 2.24, 1.5, .26, p0 + .15, p1);
            double r = 2.0 * clamp((t - p0 - .35) / .5);
            if (r > .1 && dry < 1) meltTop(-r, 3.36, r, 3.64, 1.6 - .1 * dry);
        }
        double[] at = { -1.6, 0, 1.6 };
        for (int i = 0; i < 3; i++) {
            double a = p0 + .55 + Math.abs(at[i]) * .22, fill = clamp((t - a - .3) / (p1 - a)), cold = clamp((t - p1 - .5 - i * .12) / 1.5), up = step(p1 + 1.35 + i * .12, p1 + 2.1 + i * .12, t);
            box("mold_" + casts[k][i], at[i] - .65, .56, 3.55, at[i] + .65, .84, 4.85, true, 63);
            if (dry < 1) fall(at[i], 3.8, 1.6, .86, .2, a, p1 + .15);
            double ez = 4.2;
            if (fill > 0) {
                push();
                move(at[i], .87 + .95 * up, ez + .15 * up);
                ry(up * (t - p1) * 1.3 + up * .6);
                rx(-Math.PI / 2 * (1 - up));
                size(1.02);
                item("concept/cast_" + casts[k][i], metal[k][0], metal[k][1], metal[k][2], fill < 1 ? 1 : 1 - cold, .09);
                pop();
                double q = Math.min(fill, 1) * (1 - cold);
                halo(at[i], 1, ez, 1.1, w[0] * .5 * q, w[1] * .5 * q, w[2] * .5 * q);
                sparks(at[i], .92, 3.85, a + .15, p1 + .1, 34, 1.5, 2.4, 40 + i + k * 5, 1, k == 2 ? .6 : .85, k == 2 ? 1 : .4);
                smoke(at[i], 1, ez, p1 + .3, p1 + 1.6, 7, 1.3, 1.1, .42, .92, .45, 60 + i);
            }
        }
        sparks(0, 1.65, 3.5, p0 + .3, p1, 40, 1.4, 2.6, 71 + k, 1, k == 2 ? .6 : .85, k == 2 ? 1 : .4);
        melt = keep;

        // raw metal going in from above
        double open = t > C_AT ? 14.5 : t > B_AT ? 10.5 : 7.5;
        double[][] feed = { { .2, 1.8, 0 }, { B_AT + 1.2, B_AT + 2.4, 1 }, { C_AT + 1.8, C_AT + 2.9, 2 } };
        for (double[] f : feed) for (int i = 0; i < 7; i++) {
            double s = f[0] + i * (f[1] - f[0]) / 7, y = open - 4.9 * (t - s) * (t - s) * 1.3;
            if (t < s || y < level) continue;
            push(); move((hash(i, 3, 3) - .5) * 1.8, y, (hash(i, 4, 4) - .5) * 1.8); ry(i + t * 3); rx(t * 4 + i);
            double[] c = metal[(int) f[2]]; tint(c[0], c[1], c[2]); box("white", -.24, -.1, -.12, .24, .1, .12, true, 63); plain(); pop();
        }
        if (t < B_AT + 2.6) for (int i = 0; i < 1; i++) sparks(0, level + .1, 0, .7, 2.4, 26, 1.2, 4, 90, 1, .8, .35);

        if (t > B_AT - .01) tungstenFloor(t, w);
        if (t > C_AT - .01) voidFloor(t, level);
    }

    private void slam(double at, double y, double r) {
        double a = T - at - .55;
        if (a < 0 || a > 1.3) return;
        for (int i = 0; i < 26; i++) {
            double q = i * 6.283 / 26 + hash(i, (int) (at * 10), 1), d = r + a * 1.5 * (.6 + hash(i, 5, 5));
            mode = "t"; glow = true; tint(.72, .70, .68); ta = .55 * (1 - a / 1.3);
            sprite("smoke", Math.cos(q) * d, y + .1 + a * .4 * hash(i, 6, 6), Math.sin(q) * d, .28 + a * .35);
        }
        plain();
    }

    private void tungstenFloor(double t, double[] w) {
        double y0 = 5.25, on = step(B_AT + 1.6, B_AT + 2.1, t), pulse = on * (.75 + .25 * Math.sin(t * 7));
        light(0, 6.8, 0, .5 * on, .7 * on, 1.0 * on, 5.5);
        for (int s = 0; s < 4; s++) {
            push(); move(0, drop(B_AT + s * .09, 9), 0); ry(Math.PI / 2 * s);
            box("tungsten", 1.8, y0, 1.8, 2.5, 8.6, 2.5); box("tung_trim", 1.74, y0 + .25, 1.74, 2.56, y0 + .5, 2.56); box("tung_trim", 1.74, 7.95, 1.74, 2.56, 8.2, 2.56);
            // white insulators with a cable on every corner
            for (int i = 0; i < 4; i++) { if (i % 2 == 0) tint(.92, .9, .86); else tint(.62, .34, .22); double r = i % 2 == 0 ? .2 : .14; box("white", 2.15 - r, 8.95 + i * .13, 2.15 - r, 2.15 + r, 9.08 + i * .13, 2.15 + r, true, 63); plain(); }
            pop();
            push(); move(0, drop(B_AT + .45 + s * .09, 9), 0); ry(Math.PI / 2 * s);
            box("tungsten_s", -1.8, y0, 2.05, 1.8, y0 + .55, 2.42); box("tungsten_s", -1.8, 8.1, 2.05, 1.8, 8.6, 2.42);
            box("tung_trim", -1.8, y0 + .5, 2.3, 1.8, y0 + .64, 2.48); box("tung_trim", -1.8, 8.0, 2.3, 1.8, 8.14, 2.48);
            box("dark", -.06, y0 + .6, 2.2, .06, 8.05, 2.38);
            mode = "t"; glow = true; box("glass_cold", -1.8, y0 + .55, 2.24, 1.8, 8.1, 2.24, false, 8); plain();
            // a light strip that shows it has power
            shine(lerp(.12, .45, pulse), lerp(.16, .8, pulse), lerp(.2, 1, pulse)); box("white", 2.02, 6.0, 2.5, 2.28, 7.7, 2.53, true, 63); plain();
            pop();
            push(); move(0, drop(B_AT + .8 + s * .04, 8), 0); ry(Math.PI / 2 * s);
            box("tung_trim", -2.65, 8.6, 1.95, 1.95, 8.9, 2.65);
            for (double y : new double[] { 5.95, 6.6, 7.25 }) { box("copper", -1.95, y, 1.65, 1.95, y + .26, 1.92); if (on > 0) { double q = clamp(Math.sin(t * 6 - y * 2)) * on; mode = "a"; shine(.25 * q, .4 * q, .6 * q); box("white", -1.97, y - .02, 1.93, 1.97, y + .28, 1.94, true, 8); plain(); } }
            pop();
        }
        slam(B_AT, 5.1, 2.7);
        slam(B_AT + .45, 5.1, 2.7);
        // three electrodes and the arc between them
        double[][] e = { { 0, .85 }, { -.75, -.45 }, { .75, -.45 } };
        double low = 5.4 - 1.1 * on;
        for (int i = 0; i < 3; i++) {
            double y = drop(B_AT + .9 + i * .1, 9), q = low + .12 * Math.sin(t * 2 + i * 2);
            push(); move(e[i][0], y, e[i][1]);
            box("dark", -.24, q, -.24, .24, 9.5, .24); box("tung_trim", -.32, 8.95, -.32, .32, 9.25, .32); box("copper", -.16, 9.5, -.16, .16, 9.75, .16);
            if (on > 0) { shine(1, lerp(.5, .95, pulse), lerp(.2, .8, pulse)); box("white", -.25, q - .02, -.25, .25, q + .3, .25, true, 63); plain(); }
            pop();
        }
        if (on > .3) for (int i = 0; i < 5; i++) {
            int f = (int) (t * 15);
            double[] a = e[i % 3], b = i < 3 ? e[(i + 1) % 3] : new double[] { (hash(f, i, 1) - .5) * 3, (hash(f, i, 2) - .5) * 3 };
            bolt(a[0], low, a[1], b[0], i < 3 ? low : low - .5, b[1], f * 7 + i, .55, .75, 1);
        }
        if (on > 0) { halo(0, 5.4, 0, 2.6, .20 * pulse, .28 * pulse, .42 * pulse); halo(0, 6.8, 2.6, 2.2, .05 * pulse, .09 * pulse, .16 * pulse); }
    }

    private void bolt(double ax, double ay, double az, double bx, double by, double bz, int seed, double r, double g, double b) {
        int n = 7;
        double px = ax, py = ay, pz = az;
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n, j = i == n ? 0 : .22;
            double x = lerp(ax, bx, k) + (hash(seed, i, 1) - .5) * j * 2, y = lerp(ay, by, k) + (hash(seed, i, 2) - .5) * j * 2, z = lerp(az, bz, k) + (hash(seed, i, 3) - .5) * j * 2;
            shine(1, 1, 1); beam("white", px, py, pz, x, y, z, .035, .035);
            mode = "a"; shine(r * .5, g * .5, b * .5); beam("white", px, py, pz, x, y, z, .12, .12); plain();
            px = x; py = y; pz = z;
        }
    }

    private void voidFloor(double t, double level) {
        double y0 = 8.9, on = step(C_AT + 1.9, C_AT + 2.6, t), p = on * (.8 + .2 * Math.sin(t * 4));
        light(0, 11.6, 0, .95 * p, .45 * p, 1.5 * p, 6.5);
        for (int s = 0; s < 4; s++) {
            push(); move(0, drop(C_AT + s * .08, 9), 0); ry(Math.PI / 2 * s);
            box("void", -2.7, y0, 1.7, 1.7, y0 + .7, 2.7); box("brass", -2.75, y0 + .7, 1.95, 1.95, y0 + .84, 2.75);
            shine(lerp(.10, .72, p), lerp(.05, .36, p), lerp(.18, 1, p)); box("white", -1.9, y0 + .28, 2.7, 1.9, y0 + .4, 2.72, true, 63); plain();
            pop();
            // a planet on every side: something from every world is in this floor
            push(); move(0, drop(C_AT + .5 + s * .1, 8), 0); ry(Math.PI / 2 * s); move(0, y0 + 1.42, 2.3);
            box("void_s", -.3, -.6, -.3, .3, -.4, .3, true, 63); box("brass", -.2, -.42, -.2, .2, -.34, .2, true, 63);
            double[][] c = { { .78, .78, .82 }, { .82, .36, .20 }, { .92, .76, .38 }, { .52, .44, .40 } };
            ry(t * .9 + s);
            for (int i = 0; i < 3; i++) { double[] v = { .20, .29, .20 }, u = { .29, .20, .20 }, z = { .20, .20, .29 }; double b = .55 + .45 * on; glow = on > .5; tint(c[s][0] * b, c[s][1] * b, c[s][2] * b); box("smoke", -u[i], -v[i], -z[i], u[i], v[i], z[i], true, 63); }
            plain(); pop();
            // the claws
            push(); move(0, drop(C_AT + .28 + s * .08, 9), 0); ry(Math.PI / 4 + Math.PI / 2 * s);
            double[][] claw = { { 2.75, .42 }, { 3.0, .40 }, { 3.05, .37 }, { 2.9, .33 }, { 2.55, .28 }, { 2.05, .22 }, { 1.5, .15 } };
            for (int i = 0; i < claw.length; i++) {
                double y = y0 + .75 + i * .62, r = claw[i][1], n = i + 1 < claw.length ? claw[i + 1][0] : claw[i][0] - .3;
                push(); move(0, y, claw[i][0]); rx(Math.atan2(n - claw[i][0], .62)); box("void_s", -r, 0, -r, r, .74, r, true, 63);
                shine(lerp(.10, .80, p), lerp(.05, .42, p), lerp(.18, 1, p)); box("white", -r * .22, .06, -r - .012, r * .22, .68, -r, true, 63); box("white", -r * .22, .06, r, r * .22, .68, r + .012, true, 63); plain();
                if (i % 2 == 1) box("brass", -r - .04, .26, -r - .04, r + .04, .42, r + .04, true, 63);
                pop();
            }
            pop();
        }
        slam(C_AT, 8.8, 2.8);
        // the rift core with two rings
        double cy = 11.9, big = step(C_AT + 1.3, C_AT + 2.4, t);
        if (big > 0) {
            for (int i = 0; i < 3; i++) {
                push(); move(0, cy, 0); ry(t * 1.3 + i * 1.05); rx(.95 + i * .6); rz(t * .8); size(big);
                double q = .46 - i * .09;
                shine(new double[] { .30, .58, .95 }[i], new double[] { .10, .28, .82 }[i], new double[] { .62, .95, 1 }[i]); cube("white", 0, 0, 0, i == 2 ? .3 : q); plain(); pop();
            }
            for (int i = 0; i < 2; i++) {
                push(); move(0, cy, 0); rx(.35 + i * .9 + .15 * Math.sin(t)); rz(i * .8 + .15 * Math.cos(t * .8)); ry(t * (i == 0 ? 1.4 : -1)); size(big);
                int n = i == 0 ? 20 : 28; double r = i == 0 ? 1.0 : 1.4, h = r * Math.tan(Math.PI / n);
                for (int j = 0; j < n; j++) { push(); ry(Math.PI * 2 * j / n); box(j % 4 == 0 ? "brass" : "void_s", -h, -.08, r - .08, h, .08, r + .08, true, 63); if (j % 4 == 2) { shine(.75, .4, 1); box("white", -h * .6, -.03, r + .08, h * .6, .03, r + .1, true, 63); plain(); } pop(); }
                pop();
            }
            halo(0, cy, 0, 2.4 * big, .34, .16, .55);
        }
        if (on > 0) {
            mode = "a";
            for (int i = 0; i < 3; i++) { double r = .10 + .11 * i + .02 * Math.sin(t * 20 + i); shine(.42 * p / (i + 1), .22 * p / (i + 1), .62 * p / (i + 1)); push(); ry(t * (i + 1)); box("white", -r, level, -r, r, cy, r, true, 60); pop(); }
            plain();
            for (int i = 0; i < 22; i++) {   // dust drawn to the core
                double k = (t * .5 + hash(i, 8, 1)) % 1, q = hash(i, 8, 2) * 6.28 + k * 3, r = 3.2 * (1 - k), y = cy + (hash(i, 8, 3) - .6) * 4 * (1 - k);
                shine(.7, .42, 1); cube("white", Math.cos(q) * r, y, Math.sin(q) * r, .045 * (on)); plain();
            }
            if (Math.floorMod((int) (t * 9), 3) != 0) for (int s = 0; s < 2; s++) { int f = (int) (t * 9) * 3 + s; double q = Math.PI / 4 + Math.PI / 2 * (f % 4); bolt(Math.sin(q) * 1.35, 13.8, Math.cos(q) * 1.35, 0, cy + .3, 0, f, .7, .4, 1); }
        }
    }

    // ------------------------------------------------------------------ 2: the Assembly Bay

    private static final double FIRST = 1.0;

    /** Where a drill part goes: its middle and half size. */
    private double[] part(String[] a) {
        double[] lo = { 9, 9, 9 }, hi = { -9, -9, -9 };
        for (int i = 1; i + 4 < a.length; i += 5) for (int k = 0; k < 3; k++) { double v = Double.parseDouble(a[i + k]); lo[k] = Math.min(lo[k], v); hi[k] = Math.max(hi[k], v); }
        return new double[] { (lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2, (hi[0] - lo[0]) / 2, (hi[1] - lo[1]) / 2, (hi[2] - lo[2]) / 2 };
    }
    private void drawPart(String[] a, String tex) {
        Layer l = layer(tex);
        boolean own = tex.contains("/");
        for (int q = 1; q + 19 < a.length; q += 20) {
            double[][] p = new double[4][5];
            for (int c = 0; c < 4; c++) for (int k = 0; k < 5; k++) p[c][k] = Double.parseDouble(a[q + c * 5 + k]);
            double ux = p[1][0] - p[0][0], uy = p[1][1] - p[0][1], uz = p[1][2] - p[0][2], vx = p[3][0] - p[0][0], vy = p[3][1] - p[0][1], vz = p[3][2] - p[0][2];
            double nx = vy * uz - vz * uy, ny = vz * ux - vx * uz, nz = vx * uy - vy * ux;
            if (nx * nx + ny * ny + nz * nz < 1e-12) continue;
            for (int c = 0; c < 4; c++) vertex(l, p[c][0], p[c][1], p[c][2], nx, ny, nz, own ? p[c][3] : c == 1 || c == 2 ? 1 : 0, own ? p[c][4] : c > 1 ? 1 : 0);
        }
    }

    private void bay(double t) {
        camera(new double[][] { { 0, 6.0, 6.4, 13.6, 0, 3.4, 0 }, { 3.6, 3.0, 3.6, 9.4, 0, 2.5, 0 }, { 7.4, -2.6, 2.9, 7.6, 0, 2.4, 0 }, { 11, -3.0, 4.6, 8.4, 0, 3.0, 0 }, { 15.5, 3.4, 4.2, 12.6, 0, 3.7, 0 } });
        if (still != null) look(still[0], still[1], still[2], still[3], still[4], still[5]);
        ambient = .95; ar = 1; ag = .98; ab = .94;
        List<String[]> parts = new ArrayList<>();
        if (mole) parts.addAll(bore);
        else for (String b : new String[] { "base", "pistons", "drill_head", "shaft_left", "shaft_right", "exhaust", "lamps" }) {
            List<String[]> q = new ArrayList<>();
            for (String[] a : drill) if (a[0].equals(b)) q.add(a);
            q.sort(java.util.Comparator.comparingDouble(a -> part(a)[1]));
            parts.addAll(q);
        }
        int n = parts.size();
        double PART = mole ? .46 : .36;
        double end = FIRST + n * PART + 1.4, done = step(end, end + .7, t);
        double base = .62;
        light(0, 7.2, 0, .55, .52, .46, 9);
        light(0, 4.6, 3, .9 * done, .55 * done, .2 * done, 5);
        shadow(6.6, 6.6);
        // the floor of the bay
        box("dark", -4.6, 0, -4.6, 4.6, .32, 4.6); box("tread", -4.5, .32, -4.5, 4.5, .4, 4.5, false, 1);
        for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s); box("hazard", -4.62, .3, 4.3, 4.3, .42, 4.62);
            boolean lit = done > .5 || (int) (t * 3 + s) % 2 == 0; shine(lit ? 1 : .35, lit ? .72 : .22, lit ? .25 : .08); for (double x : new double[] { -2.6, 0, 2.6 }) box("white", x - .35, .12, 4.6, x + .35, .22, 4.63, true, 63); plain(); pop(); }
        // the turning plate in the middle
        for (int i = 0; i < 16; i++) { push(); ry(Math.PI * i / 8); double r = 2.15, h = r * Math.tan(Math.PI / 16); box("brass", -h, .4, r - .22, h, .6, r); pop(); }
        for (int i = 0; i < 4; i++) { push(); ry(Math.PI * i / 8); box("dark", -.82, .4, -2.0, .82, .58, 2.0, false, 61); pop(); }
        // the gantry
        for (int s = 0; s < 4; s++) {
            double x = s < 2 ? -4.15 : 4.15, z = s % 2 == 0 ? -4.15 : 4.15;
            box("dark", x - .5, .4, z - .5, x + .5, .9, z + .5); box("steel", x - .32, .9, z - .32, x + .32, 7.6, z + .32);
            box("brass", x - .4, 2.6, z - .4, x + .4, 2.85, z + .4); box("brass", x - .4, 6.6, z - .4, x + .4, 6.85, z + .4);
            shine(1, .86, .56); box("white", x - .12, 5.2, z - Math.signum(z) * .33 - .01, x + .12, 6.4, z - Math.signum(z) * .33 + .01, true, 63); plain();
            double q = Math.signum(x);
            beam("dark", x, 6.3, z, x - q * 1.1, 7.6, z, .18, .18);
        }
        for (int s = -1; s <= 1; s += 2) { box("steel_s", -4.6, 7.6, s * 4.15 - .3, 4.6, 8.05, s * 4.15 + .3); box("brass", -4.6, 8.05, s * 4.15 - .1, 4.6, 8.15, s * 4.15 + .1); box("steel_s", s * 4.15 - .25, 7.65, -4.15, s * 4.15 + .25, 8.0, 4.15); }

        // who brings what: the big parts hang on the crane, the arms take the rest
        double[][] arm = { { 3.35, 2.75 }, { -3.35, 2.75 }, { 3.35, -2.75 }, { -3.35, -2.75 } };
        double[][] hand = new double[4][];
        double[] crane = { 0, 6.2, -2.8, 0 };
        double cw = 0;
        int armNo = 0;
        for (int i = 0; i < n; i++) {
            String[] a = parts.get(i);
            String skin = mole ? a[0].substring(a[0].indexOf('@') + 1) : "block/seismic_drill_stage1";
            double[] p = part(a);
            double at = FIRST + i * PART, x = t - at;
            boolean big = mole ? a[0].startsWith("h0") || a[0].startsWith("b04") : p[3] * p[4] * p[5] * 8 > .9 || p[1] > 3.1;
            int who = armNo % 4;
            if (!big) armNo++;
            double tx = p[0], ty = p[1] + base, tz = p[2];
            if (x > 1.05) {   // it is in
                push(); move(0, base, 0); if (a[0].equals("drill_head") && t > end + .3) ry(-(t - end - .3) * (t - end - .3) * 1.6);
                drawPart(a, skin); if (done > 0 && !mole) { mode = "a"; shine(done, done, done); drawPart(a, "block/seismic_drill_stage1_glowmask"); plain(); }
                else if (done > 0 && a[0].startsWith("h")) { mode = "a"; shine(done, done, done); drawPart(a, "entity/bore_head_glowmask"); plain(); }
                pop();
                double f = 1 - (x - 1.05) / .35;
                if (f > 0 && !big) { halo(tx + Math.signum(arm[who][0]) * p[3], ty, tz, .8 * f + .3, .9 * f, .75 * f, .45 * f); sparks(tx + Math.signum(arm[who][0]) * p[3], ty, tz, at + 1.05, at + 1.35, 90, 2.2, 2.6, 100 + i, 1, .85, .5); }
                if (f > 0 && big) { double[] hh = { tx, ty - p[4], tz }; for (int k = 0; k < 4; k++) sparks(hh[0] + (k % 2 == 0 ? p[3] : -p[3]), hh[1] + .05, hh[2] + (k < 2 ? p[5] : -p[5]), at + 1.05, at + 1.3, 60, 1.6, 2, 200 + i * 4 + k, 1, .85, .5); }
            } else {
                push(); move(0, base, 0); mode = "a"; double g = (x > 0 ? .8 : 1) * (mole && a[0].startsWith("h") ? .22 : 1), u = .55 + .45 * Math.sin(p[1] * 5 - t * 5); shine(.02 * g + .03 * u * g, .085 * g + .085 * u * g, .12 * g + .12 * u * g); drawPart(a, "white"); plain(); pop();
                if (x > 0) {
                    double k = step(.18, 1.0, x), sx = big ? 0 : arm[who][0] * 1.02, sy = big ? 6.2 : 1.1, sz = big ? -3.2 : arm[who][1] * 1.42;
                    double X = lerp(sx, tx, big ? k : k), Z = lerp(sz, tz, k), Y = big ? lerp(sy, ty, step(.55, 1.05, x)) : lerp(sy, ty, k) + Math.sin(k * Math.PI) * .8;
                    push(); move(X - p[0], Y - p[1], Z - p[2]); size(1); drawPart(a, skin); pop();
                    if (big) { crane = new double[] { X, Y + p[4], Z, 1 }; cw = Math.max(p[3], .4); }
                    else hand[who] = new double[] { X + Math.signum(arm[who][0]) * (p[3] + .22), Y + .1, Z + Math.signum(arm[who][1]) * p[5] * .4 };
                }
            }
            double back = x - 1.05;
            if (!big && back > 0 && back < 1.4 && hand[who] == null) {
                double k = step(.3, .95, back);
                hand[who] = new double[] { lerp(tx + Math.signum(arm[who][0]) * (p[3] + .22), arm[who][0] * 1.02, k), lerp(ty + .1, 1.4, k) + Math.sin(k * Math.PI) * .7, lerp(tz, arm[who][1] * 1.42, k), 0 };
            }
            if (big && back > 0 && back < .7) { double k = step(.1, .7, back); crane = new double[] { lerp(tx, 0, k), lerp(ty + p[4], 6.2, k), lerp(tz, -2.8, k), 1 }; cw = .4; }
        }
        // the crane
        double bx = crane[0];
        box("brass", bx - .42, 8.15, -4.4, bx + .42, 8.5, 4.4); box("hazard", bx - .45, 8.2, -4.55, bx + .45, 8.45, -4.4); box("hazard", bx - .45, 8.2, 4.4, bx + .45, 8.45, 4.55);
        box("dark", bx - .55, 7.75, crane[2] - .5, bx + .55, 8.6, crane[2] + .5); box("copper", bx - .3, 8.6, crane[2] - .3, bx + .3, 8.85, crane[2] + .3);
        for (int s = -1; s <= 1; s += 2) box("dark", bx + s * .2 - .03, crane[1] + .25, crane[2] - .03, bx + s * .2 + .03, 7.8, crane[2] + .03);
        box("brass", bx - .38, crane[1] + .08, crane[2] - .38, bx + .38, crane[1] + .32, crane[2] + .38); box("dark", bx - .3, crane[1], crane[2] - .3, bx + .3, crane[1] + .1, crane[2] + .3);
        // the arms
        for (int i = 0; i < 4; i++) {
            double ax = arm[i][0], az = arm[i][1];
            double[] h = hand[i] != null ? hand[i] : new double[] { ax * .82, 2.6 + .1 * Math.sin(t * 1.5 + i), az * .55 };
            box("dark", ax - .66, .4, az - .66, ax + .66, .66, az + .66); box("brass", ax - .52, .66, az - .52, ax + .52, 1.0, az + .52);
            double sy = 1.15, dx = h[0] - ax, dy = h[1] - sy, dz = h[2] - az, d = Math.min(4.55, Math.sqrt(dx * dx + dy * dy + dz * dz)), L = 2.3, fl = Math.max(1e-4, Math.hypot(dx, dz));
            double lift = Math.atan2(dy, fl), bend = Math.acos(clamp(d / 2 / L)), up = lift + bend;
            double ex = ax + dx / fl * Math.cos(up) * L, ey = sy + Math.sin(up) * L, ez = az + dz / fl * Math.cos(up) * L;
            beam("steel_s", ax, sy, az, ex, ey, ez, .5, .5); beam("copper", ax, sy + .02, az, ex, ey + .02, ez, .62, .22);
            beam("brass", ex, ey, ez, h[0], h[1], h[2], .42, .42); beam("dark", ex, ey, ez, h[0], h[1], h[2], .5, .16);
            cube("dark", ax, sy, az, .46); cube("dark", ex, ey, ez, .4); box("brass", ex - .46, ey - .2, ez - .2, ex + .46, ey + .2, ez + .2, true, 63); box("brass", ex - .2, ey - .2, ez - .46, ex + .2, ey + .2, ez + .46, true, 63);
            cube("dark", h[0], h[1], h[2], .27);
            double q = Math.atan2(-Math.signum(ax), 0);
            push(); move(h[0], h[1], h[2]); ry(q); for (int s = -1; s <= 1; s += 2) box("steel_s", s * .2 - .07, -.1, 0, s * .2 + .07, .1, .46, true, 63); pop();
            // its rack with the next parts
            box("dark", ax * 1.02 - .45, .4, az * 1.42 - .28, ax * 1.02 + .45, .85, az * 1.42 + .28); box("copper", ax * 1.02 - .5, .85, az * 1.42 - .33, ax * 1.02 + .5, .93, az * 1.42 + .33);
        }
        // the desk
        push(); move(0, .4, 3.75); box("dark", -.8, 0, -.3, .8, .75, .3); box("brass", -.85, .75, -.35, .85, .85, .35); move(0, .85, 0); rx(-.5); box("dark", -.72, 0, -.06, .72, .72, .04); shine(1, 1, 1); box("screen", -.66, .05, .045, .66, .67, .046, true, 8); plain(); pop();
        double f = clamp((t - end + .1) / .15) * (1 - step(end + .1, end + .8, t));
        halo(0, 3, 0, 5, .5 * f, .42 * f, .25 * f);
        if (done > 0) { if (!mole) halo(0, 3.9, 1.5, 1.3, .35 * done, .2 * done, .06 * done); if (!mole) smoke(0, base + 4.2, 0, end + .2, 99, 5, 1.2, 1.6, .5, .75, .5, 300); }
    }

    // ------------------------------------------------------------------ 3: the Research Station, 5 x 5 and closed

    private static final double CLICK = 2.7;

    private void station(double t) {
        camera(new double[][] { { 0, 8.6, 3.4, 9.6, 0, 2.5, 0 }, { 2.3, 3.6, 1.75, 7.4, 1.0, 1.9, 0 }, { 3.6, 3.4, 1.9, 7.2, .6, 2.2, 0 }, { 6.2, 1.5, 2.6, 5.4, 0, 2.5, 0 }, { 9.4, -1.6, 2.9, 5.2, 0, 2.5, 0 }, { 11.2, -4.2, 3.4, 6.6, 0, 2.5, 0 }, { 14, -8.2, 4.6, 8.6, 0, 2.6, 0 } });
        if (still != null) look(still[0], still[1], still[2], still[3], still[4], still[5]);
        double on = step(CLICK, CLICK + .9, t), work = step(CLICK + 1.6, CLICK + 2.2, t) * (1 - step(9.3, 9.8, t)), flash = clamp((t - 9.2) / .12) * (1 - step(9.35, 10.4, t)), after = step(9.3, 10, t);
        double glowing = .28 + .72 * on, p = glowing * (.9 + .1 * Math.sin(t * 5));
        ambient = .84; ar = .98; ag = .98; ab = 1.04;
        light(0, 4.0, 0, .5 + .5 * on, .42 + .36 * on, .75 + .65 * on, 4.4);
        light(0, 1.2, 0, .3 * p, .2 * p, .6 * p, 3.4);
        for (int s = 0; s < 4; s++) { double q = Math.PI / 2 * s; light(Math.sin(q) * 3.6, 2.4, Math.cos(q) * 3.6, .24 * p, .16 * p, .5 * p, 3.6); }
        light(0, 2.6, 0, 1.6 * flash, 1.2 * flash, 2 * flash, 7);
        shadow(4.4, 4.4);
        pool(0, 0, 6, .10 * p + .3 * flash, .06 * p + .2 * flash, .20 * p + .5 * flash);

        box("dark", -2.65, 0, -2.65, 2.65, .3, 2.65);
        for (int s = 0; s < 4; s++) {
            push(); ry(Math.PI / 2 * s);
            // the closed lower part with a light line and the sill
            box("navy", -2.5, .3, 1.9, 1.9, 1.05, 2.5); box("brass", -2.56, 1.05, 1.95, 1.95, 1.2, 2.56);
            strip(-1.55, .62, 2.5, 1.55, .72, 2.53, p, t, s);
            // corners
            box("navy", 1.62, 1.2, 1.62, 2.5, 4.05, 2.5); box("brass", 1.56, 1.9, 1.56, 2.55, 2.02, 2.55); box("brass", 1.56, 3.3, 1.56, 2.55, 3.42, 2.55);
            strip(1.98, 2.1, 2.5, 2.14, 3.22, 2.53, p, t, s + 2); strip(-2.14, 2.1, 2.5, -1.98, 3.22, 2.53, p, t, s + 3);
            // the window: cut corners and one thin cross bar, so it is glass but not a glass box
            mode = "t"; glow = true; ta = 1; box("glass_violet", -1.62, 1.2, 2.2, 1.62, 4.05, 2.2, false, 8); plain();
            for (int q = -1; q <= 1; q += 2) { for (int i = 0; i < 3; i++) { double c = .5 - i * .17; box("navy_s", q > 0 ? 1.62 - c : -1.62, 1.2 + i * .17, 2.08, q > 0 ? 1.62 : -1.62 + c, 1.2 + (i + 1) * .17, 2.32); box("navy_s", q > 0 ? 1.62 - c : -1.62, 4.05 - (i + 1) * .17, 2.08, q > 0 ? 1.62 : -1.62 + c, 4.05 - i * .17, 2.32); }
                tint(.80, .58, .24); box("white", q * .56 - .03, 1.2, 2.15, q * .56 + .03, 4.05, 2.27, true, 63); plain(); }
            // the roof, stepped, with glass in the slope
            box("brass", -2.56, 4.05, 1.95, 1.95, 4.2, 2.56); box("navy", -2.5, 4.2, 1.75, 1.75, 4.6, 2.5); box("navy_s", -2.0, 4.6, 1.35, 1.35, 4.85, 2.0); box("brass", -1.45, 4.85, 1.2, 1.2, 4.97, 1.45);
            strip(-1.2, 4.36, 2.5, 1.2, 4.44, 2.53, p, t, s + 1);
            box("navy_s", -1.98, 4.0, 1.2, 1.98, 4.05, 1.98, false, 2);
            pop();
        }
        mode = "t"; glow = true; box("glass_violet", -1.25, 4.9, -1.25, 1.25, 4.9, 1.25, false, 1); plain();
        for (int i = 0; i < 2; i++) { push(); ry(Math.PI / 2 * i); box("brass", -.05, 4.88, -1.25, .05, 4.95, 1.25); pop(); }
        for (int s = -1; s <= 1; s += 2) { box("dark", s * 1.7 - .06, 4.85, -1.76, s * 1.7 + .06, 5.75, -1.64); double b = (int) (t * 2) % 2 == 0 ? 1 : .35; shine(b, .3 * b, .9 * b); cube("white", s * 1.7, 5.8, -1.7, .08); plain(); }

        // the front has the desk; any other place works too
        push(); move(0, .84, 2.5); rx(0); box("brass", -.62, -.26, 0, .62, .26, .1); shine(.35 + .65 * on, .35 + .65 * on, .35 + .65 * on); box("screen", -.54, -.2, .1, .54, .2, .11, true, 8); plain(); pop();

        // inside: floor, table, the ring with four laser arms
        box("navy", -1.9, .9, -1.9, 1.9, 1.05, 1.9, false, 1);
        for (int i = 0; i < 4; i++) { push(); ry(Math.PI * i / 8); box("dark", -.36, 1.05, -.86, .36, 1.35, .86); box("brass", -.3, 1.35, -.72, .3, 1.45, .72); pop(); }
        ring(1.02 + .06, 1.0, 24, "white", p, t);
        shine(.5 * p + .1, .3 * p + .06, .9 * p + .1); box("white", -.3, 1.45, -.3, .3, 1.47, .3, true, 1); plain();
        mode = "a"; for (int i = 0; i < 3; i++) { double r = .3 + i * .16; shine(.10 * p, .07 * p, .20 * p); box("white", -r, 1.46, -r, r, 1.46 + 1.5 * on + .3, r, true, 60); } plain();
        double turn = t * .25 + 2.2 * step(CLICK + .4, CLICK + 1.6, t) + work * 0;
        double low = 1 - .55 * step(CLICK + .5, CLICK + 1.6, t) * (1 - after);
        push(); ry(turn);
        ringSolid(1.35, 3.92, 24);
        for (int i = 0; i < 4; i++) {
            push(); ry(Math.PI / 2 * i);
            double ey = 3.2 - .1 * (1 - low), er = 1.45, tipR = lerp(.75, 1.05, low), tipY = lerp(2.95, 3.5, low);
            beam("steel_s", 0, 3.88, 1.35, 0, ey, er, .16, .16); beam("brass", 0, ey, er, 0, tipY, tipR, .12, .12); cube("dark", 0, ey, er, .13); cube("dark", 0, tipY, tipR, .09);
            shine(.9, .5 + .3 * work, 1); cube("white", 0, tipY - .07, tipR - .07, .045); plain();
            if (work > 0) {
                double hx = .12 * Math.sin(t * 7 + i * 2), hy = 2.5 + .22 * Math.sin(t * 5 + i * 1.6);
                shine(1, .85, 1); beam("white", 0, tipY - .07, tipR - .07, hx, hy, .06, .02, .02);
                mode = "a"; shine(.55 * work, .25 * work, .85 * work); beam("white", 0, tipY - .07, tipR - .07, hx, hy, .06, .075, .075); plain();
                halo(Math.sin(0) * 0 + hx, hy, .06, .3, .5 * work, .3 * work, .7 * work);
            }
            pop();
        }
        pop();
        if (work > .5) sparks(0, 2.55, 0, CLICK + 1.9, 9.2, 46, 1.1, 1.3, 400, .95, .7, 1);

        // the armour in the air and the chip that goes in
        push(); move(0, 2.5 + .05 * Math.sin(t * 1.7), 0); ry(t * .55 + .3); size(1.25);
        item("item/voidsteel_chestplate", 1, 1, 1, 0, .1); pop();
        double go = step(CLICK + .7, CLICK + 2.0, t), in = step(8.2, 9.2, t);
        if (t < 9.25) {
            double q = t * 1.1, r = lerp(.95, 0, in), y = lerp(1.5, 2.75, go) - .2 * in;
            push(); move(Math.sin(q) * r, y, Math.cos(q) * r); ry(q + t); size(.42 * (1 - .45 * in)); item("item/void_chip", 1, 1, 1, 0, .1); pop();
            halo(Math.sin(q) * r, y, Math.cos(q) * r, .42, .28, .14, .42);
        }
        halo(0, 2.5, 0, 1.7, .10 * p + .9 * flash, .06 * p + .7 * flash, .18 * p + 1 * flash);
        if (after > 0) for (int i = 0; i < 14; i++) { double k = (t * .6 + hash(i, 9, 1)) % 1, q = hash(i, 9, 2) * 6.28 + t; shine(.8, .5, 1); cube("white", Math.cos(q) * .72, 1.7 + k * 1.7, Math.sin(q) * .72, .022 * after); plain(); }
        // small pictures of light by the walls
        for (int s = 1; s < 4; s++) { push(); ry(Math.PI / 2 * s); move(0, 2.7, 1.75); mode = "a"; shine(.55 * on, .55 * on, .55 * on); box("screen", -.75, -.38, 0, .75, .38, .001, true, 12); plain(); pop(); }

        // the click: a wave of light runs over the whole outside
        double c = t - CLICK;
        if (c > -.6 && c < 1.6) {
            double see = clamp((c + .6) / .3) * (1 - step(1.0, 1.6, c));
            for (int s = 0; s < 4; s++) { push(); ry(Math.PI / 2 * s);
                shine(.85 * see + .1, .65 * see + .1, 1 * see); if (see > .25) { double w = .03, q = 2.68; box("white", -q, -.0, q - w, q, w, q, true, 63); box("white", -q, 5.0, q - w, q, 5.0 + w, q, true, 63); box("white", q - w, 0, q - w, q, 5.0, q, true, 63); }
                plain(); pop(); }
            if (c > 0 && c < 1) { double y = c * 5.4; mode = "a"; for (int i = 0; i < 6; i++) { double h = y - i * .16, k = (1 - i / 6.0) * (1 - c); if (h < 0 || h > 5) continue; shine(.4 * k, .25 * k, .7 * k); box("white", -2.7, h, -2.7, 2.7, h + .16, 2.7, true, 60); } plain(); }
        }
    }

    private void strip(double x0, double y0, double z0, double x1, double y1, double z1, double p, double t, int s) {
        boolean up = y1 - y0 > x1 - x0;
        double l = up ? y1 - y0 : x1 - x0;
        int n = (int) Math.max(2, Math.round(l / .125));
        for (int i = 0; i < n; i++) {
            double q = p * (.72 + .28 * Math.sin(i * .5 - t * 4 + s)), a = i / (double) n * l, b = (i + 1) / (double) n * l;
            shine(.14 + .52 * q, .10 + .26 * q, .28 + .72 * q);
            if (up) box("white", x0, y0 + a, z0, x1, y0 + b, z1, true, 63); else box("white", x0 + a, y0, z0, x0 + b, y1, z1, true, 63);
        }
        plain();
    }
    private void ring(double y, double r, int n, String tex, double p, double t) {
        double h = r * Math.tan(Math.PI / n);
        for (int i = 0; i < n; i++) { push(); ry(Math.PI * 2 * i / n); double q = p * (.6 + .4 * Math.sin(i * .8 - t * 5)); shine(.2 + .5 * q, .12 + .25 * q, .35 + .65 * q); box(tex, -h, y, r, h, y + .05, r + .08, true, 63); plain(); pop(); }
    }
    private void ringSolid(double r, double y, int n) {
        double h = r * Math.tan(Math.PI / n);
        for (int i = 0; i < n; i++) { push(); ry(Math.PI * 2 * i / n); box(i % 6 == 0 ? "brass" : "steel_s", -h, y - .1, r - .1, h, y + .1, r + .1, true, 63); pop(); }
    }
}
