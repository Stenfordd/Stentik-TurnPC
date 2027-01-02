package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 3.6: draws machines out of textured boxes with their own light in them. Knows nothing of the game, tools/machines looks at the same models without it. */
public class Mesh {
    /** One texture in one way of drawing: o solid, t see-through, a glowing. Ten floats a corner: place, texture, colour, block light. */
    public static final class Layer {
        public static final int V = 10, QUAD = 4 * V;
        public float[] d = new float[QUAD * 64];
        public int n;

        void add(float x, float y, float z, float u, float v, float r, float g, float b, float a, float light) {
            if (n + V > d.length) d = java.util.Arrays.copyOf(d, d.length * 2);
            d[n++] = x; d[n++] = y; d[n++] = z; d[n++] = u; d[n++] = v; d[n++] = r; d[n++] = g; d[n++] = b; d[n++] = a; d[n++] = light;
        }
    }

    /** The pixels of a texture, ARGB. */
    public record Pic(int w, int h, int[] argb) {}
    protected record Light(double x, double y, double z, double r, double g, double b, double far) {}

    public final Map<String, Layer> out = new LinkedHashMap<>();
    final List<Light> lights = new ArrayList<>();
    double ambient = 0.86;
    double[] m = { 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0 };
    final java.util.ArrayDeque<double[]> stack = new java.util.ArrayDeque<>();
    double tr = 1, tg = 1, tb = 1, ta = 1;
    boolean glow;
    String mode = "o";
    /** 3.8: where in the texture a side starts, and sides shaded like blocks (top, front and side clearly apart). */
    double ou, ov;
    boolean crisp;

    public int quads() {
        int q = 0;
        for (Layer l : out.values()) q += l.n / Layer.QUAD;
        return q;
    }

    static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static double step(double a, double b, double v) { double x = clamp((v - a) / (b - a)); return x * x * (3 - 2 * x); }
    static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    static double hash(int a, int b, int c) { int h = a * 374761393 + b * 668265263 + c * 2147483647; h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFF) / 65535.0; }
    static double noise(double x, double y, double z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double a = x - i, b = y - j, c = z - k, s = 0;
        a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b); c = c * c * (3 - 2 * c);
        for (int q = 0; q < 8; q++) s += hash(i + (q & 1), j + (q >> 1 & 1), k + (q >> 2)) * ((q & 1) == 0 ? 1 - a : a) * ((q >> 1 & 1) == 0 ? 1 - b : b) * (q >> 2 == 0 ? 1 - c : c);
        return s;
    }

    void push() { stack.push(m.clone()); }
    void pop() { m = stack.pop(); }
    void mul(double[] b) {
        double[] a = m, r = new double[12];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) r[i * 4 + j] = a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j == 3 ? a[i * 4 + 3] : 0);
        m = r;
    }
    void move(double x, double y, double z) { mul(new double[] { 1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z }); }
    void size(double s) { mul(new double[] { s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0 }); }
    void ry(double a) { double c = Math.cos(a), s = Math.sin(a); mul(new double[] { c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0 }); }
    void rx(double a) { double c = Math.cos(a), s = Math.sin(a); mul(new double[] { 1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0 }); }
    void rz(double a) { double c = Math.cos(a), s = Math.sin(a); mul(new double[] { c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0 }); }

    void plain() { tr = tg = tb = ta = 1; glow = false; mode = "o"; }
    void tint(double r, double g, double b) { tr = r; tg = g; tb = b; }
    void shine(double r, double g, double b) { tint(r, g, b); glow = true; }
    void light(double x, double y, double z, double r, double g, double b, double far) { if (r + g + b > 0.02) lights.add(new Light(x, y, z, r, g, b, far)); }

    /** Colour = texture x tint x (shade + the machine's own lights). Those lights also raise the block light, so that a hot machine shines at night and a cold one is dark. */
    void vertex(Layer l, double x, double y, double z, double nx, double ny, double nz, double u, double v) {
        double X = m[0] * x + m[1] * y + m[2] * z + m[3], Y = m[4] * x + m[5] * y + m[6] * z + m[7], Z = m[8] * x + m[9] * y + m[10] * z + m[11];
        double r = tr, g = tg, b = tb, lum = 1;
        if (!glow) {
            double NX = m[0] * nx + m[1] * ny + m[2] * nz, NY = m[4] * nx + m[5] * ny + m[6] * nz, NZ = m[8] * nx + m[9] * ny + m[10] * nz, L = Math.sqrt(NX * NX + NY * NY + NZ * NZ);
            NX /= L; NY /= L; NZ /= L;
            double a = ambient * (crisp ? NY * NY * (NY > 0 ? 1.08 : 0.5) + NZ * NZ * 0.86 + NX * NX * 0.66 : 0.72 + 0.3 * NY + 0.08 * Math.abs(NZ) - 0.06 * Math.abs(NX)) * (0.55 + 0.45 * clamp(Y / 1.6)), R = 0, G = 0, B = 0;
            for (Light q : lights) {
                double dx = q.x() - X, dy = q.y() - Y, dz = q.z() - Z, d = dx * dx + dy * dy + dz * dz;
                if (d >= q.far() * q.far()) continue;
                d = Math.sqrt(d) + 1e-6;
                double f = 1 - d / q.far();
                f *= f * (0.12 + 0.88 * Math.max(0, (dx * NX + dy * NY + dz * NZ) / d));
                R += q.r() * f; G += q.g() * f; B += q.b() * f;
            }
            lum = clamp(Math.max(R, Math.max(G, B)) * 2.2);
            r *= Math.min(1.25, a + R); g *= Math.min(1.25, a + G); b *= Math.min(1.25, a + B);
        }
        l.add((float) X, (float) Y, (float) Z, (float) (u + ou), (float) (v + ov), (float) clamp(r), (float) clamp(g), (float) clamp(b), (float) clamp(ta), (float) (glow ? 15 : lum * 14));
    }

    /** 3.7: the materials that every skin has its own picture of (tools/machines/skins.py); the rest looks the same in all of them. */
    private static final java.util.Set<String> SKINNED = java.util.Set.of("grand", "grand_dark", "grand_brass", "grand_bronze", "grand_copper", "grand_patina", "grand_brick", "grand_wood", "grand_tread", "grand_floor", "navy", "navy_s", "steel", "steel_s", "tungsten", "tungsten_s", "tung_trim", "void", "void_s", "dark", "brass", "copper", "brick", "hazard", "tread",
            "glass_warm", "glass_cold", "glass_violet");
    /** Folder of the skin, empty = the machine as it is built. */
    public String skin = "";

    Layer layer(String tex) { return out.computeIfAbsent(mode + (skin.isEmpty() || !SKINNED.contains(tex) ? tex : "skin/" + skin + "/" + tex), k -> new Layer()); }
    static double unit(String tex) { return switch (tex) { case "steel", "tungsten", "void", "navy", "glass_warm", "glass_cold", "glass_violet", "grand_brass", "grand_bronze", "grand_patina", "grand_brick", "grand_wood", "grand_tread" -> 0.5; case "grand", "grand_dark", "grand_copper", "grand_floor" -> 0.25; default -> 1; }; }

    /** Boxes so far, while a mesh that stands still is built; then {@link #hide} throws away every side that is buried in another box. */
    List<double[]> solids;
    /** Only sides that look at the camera are drawn. */
    boolean cull;
    /** From where it is looked at, for a mesh that is made new for every frame. */
    double[] eye;

    /** keep = what an earlier mesh of the same form found (only the light differs), or null. */
    boolean[] hide(boolean[] keep) {
        int all = 0, at = 0;
        for (var e : out.entrySet()) if (e.getKey().charAt(0) == 'o') all += e.getValue().n / Layer.QUAD;
        boolean[] k = keep != null && keep.length == all ? keep : null;
        double[][] box = new double[solids.size()][];
        for (int i = 0; i < box.length; i++) {   // its middle and how far it reaches, to skip most of them
            double[] b = solids.get(i), q = new double[22];
            System.arraycopy(b, 0, q, 0, 18);
            double x = (b[12] + b[15]) / 2, y = (b[13] + b[16]) / 2, z = (b[14] + b[17]) / 2;
            q[18] = b[0] * x + b[1] * y + b[2] * z + b[3]; q[19] = b[4] * x + b[5] * y + b[6] * z + b[7]; q[20] = b[8] * x + b[9] * y + b[10] * z + b[11];
            q[21] = Math.sqrt(Math.pow(b[15] - b[12], 2) + Math.pow(b[16] - b[13], 2) + Math.pow(b[17] - b[14], 2)) / 2;
            box[i] = q;
        }
        boolean[] is = k != null ? k : new boolean[all];
        for (var e : out.entrySet()) {
            if (e.getKey().charAt(0) != 'o') continue;
            Layer l = e.getValue();
            int to = 0;
            for (int i = 0; i < l.n; i += Layer.QUAD, at++) {
                if (k == null) is[at] = !buried(l.d, i, box);
                if (!is[at]) continue;
                if (to != i) System.arraycopy(l.d, i, l.d, to, Layer.QUAD);
                to += Layer.QUAD;
            }
            l.n = to;
        }
        solids = null;
        return is;
    }

    private static boolean buried(float[] d, int i, double[][] box) {
        int V = Layer.V;
        double ax = d[i + 2 * V] - d[i], ay = d[i + 2 * V + 1] - d[i + 1], az = d[i + 2 * V + 2] - d[i + 2], bx = d[i + 3 * V] - d[i + V], by = d[i + 3 * V + 1] - d[i + V + 1], bz = d[i + 3 * V + 2] - d[i + V + 2];
        double nx = by * az - bz * ay, ny = bz * ax - bx * az, nz = bx * ay - by * ax, L = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (L < 1e-9) return false;
        nx *= .004 / L; ny *= .004 / L; nz *= .004 / L;
        for (int s = 0; s < 9; s++) {
            double u = s % 3 == 0 ? .02 : s % 3 == 1 ? .5 : .98, v = s / 3 == 0 ? .02 : s / 3 == 1 ? .5 : .98;
            double k0 = (1 - u) * (1 - v), k1 = u * (1 - v), k2 = u * v, k3 = (1 - u) * v;
            double x = d[i] * k0 + d[i + V] * k1 + d[i + 2 * V] * k2 + d[i + 3 * V] * k3 + nx, y = d[i + 1] * k0 + d[i + V + 1] * k1 + d[i + 2 * V + 1] * k2 + d[i + 3 * V + 1] * k3 + ny, z = d[i + 2] * k0 + d[i + V + 2] * k1 + d[i + 2 * V + 2] * k2 + d[i + 3 * V + 2] * k3 + nz;
            boolean in = false;
            for (double[] b : box) {
                double dx = x - b[18], dy = y - b[19], dz = z - b[20];
                if (dx * dx + dy * dy + dz * dz > b[21] * b[21]) continue;
                double px = x - b[3], py = y - b[7], pz = z - b[11], X = b[0] * px + b[4] * py + b[8] * pz, Y = b[1] * px + b[5] * py + b[9] * pz, Z = b[2] * px + b[6] * py + b[10] * pz;
                if (X > b[12] && X < b[15] && Y > b[13] && Y < b[16] && Z > b[14] && Z < b[17]) { in = true; break; }
            }
            if (!in) return false;
        }
        return true;
    }

    /** Whether the front of this side (corners against the clock) looks at the point. */
    static boolean faces(float[] d, int i, double x, double y, double z) {
        int V = Layer.V;
        double ax = d[i + 2 * V] - d[i], ay = d[i + 2 * V + 1] - d[i + 1], az = d[i + 2 * V + 2] - d[i + 2], bx = d[i + 3 * V] - d[i + V], by = d[i + 3 * V + 1] - d[i + V + 1], bz = d[i + 3 * V + 2] - d[i + V + 2];
        return (by * az - bz * ay) * (x - d[i]) + (bz * ax - bx * az) * (y - d[i + 1]) + (bx * ay - by * ax) * (z - d[i + 2]) > 0;
    }

    /** One side: corner, two edges, the normal and the texture span, cut in pieces of at most a block for the light. */
    void side(Layer l, double[] o, double[] a, double[] b, double[] n, double la, double lb, double u0, double v0, double u1, double v1) {
        if (eye != null) {   // it looks away: nothing to work out
            double X = m[0] * n[0] + m[1] * n[1] + m[2] * n[2], Y = m[4] * n[0] + m[5] * n[1] + m[6] * n[2], Z = m[8] * n[0] + m[9] * n[1] + m[10] * n[2];
            if (X * (eye[0] - m[0] * o[0] - m[1] * o[1] - m[2] * o[2] - m[3]) + Y * (eye[1] - m[4] * o[0] - m[5] * o[1] - m[6] * o[2] - m[7]) + Z * (eye[2] - m[8] * o[0] - m[9] * o[1] - m[10] * o[2] - m[11]) <= 0) return;
        }
        int p = glow ? 1 : Math.max(1, (int) Math.ceil(la - 0.01)), q = glow ? 1 : Math.max(1, (int) Math.ceil(lb - 0.01));
        for (int i = 0; i < p; i++) for (int j = 0; j < q; j++) for (int c = 0; c < 4; c++) {
            double s = (i + (c == 1 || c == 2 ? 1 : 0)) / (double) p, t = (j + (c > 1 ? 1 : 0)) / (double) q;
            vertex(l, o[0] + a[0] * s + b[0] * t, o[1] + a[1] * s + b[1] * t, o[2] + a[2] * s + b[2] * t, n[0], n[1], n[2], lerp(u0, u1, s), lerp(v0, v1, t));
        }
    }

    /** A box, the texture laid from its corner in the block grid; fit = one picture a side. sides: bits up down north south west east. */
    void box(String tex, double x0, double y0, double z0, double x1, double y1, double z1, boolean fit, int sides) {
        Layer l = layer(tex);
        if (solids != null && mode.equals("o")) solids.add(new double[] { m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], x0, y0, z0, x1, y1, z1 });
        double w = x1 - x0, h = y1 - y0, d = z1 - z0, k = unit(tex), U = fit ? 1 : w * k, V = fit ? 1 : h * k, W = fit ? 1 : d * k;
        if ((sides & 1) != 0) side(l, new double[] { x0, y1, z0 }, new double[] { w, 0, 0 }, new double[] { 0, 0, d }, new double[] { 0, 1, 0 }, w, d, 0, 0, U, W);
        if ((sides & 2) != 0) side(l, new double[] { x0, y0, z1 }, new double[] { w, 0, 0 }, new double[] { 0, 0, -d }, new double[] { 0, -1, 0 }, w, d, 0, 0, U, W);
        if ((sides & 4) != 0) side(l, new double[] { x1, y1, z0 }, new double[] { -w, 0, 0 }, new double[] { 0, -h, 0 }, new double[] { 0, 0, -1 }, w, h, 0, 0, U, V);
        if ((sides & 8) != 0) side(l, new double[] { x0, y1, z1 }, new double[] { w, 0, 0 }, new double[] { 0, -h, 0 }, new double[] { 0, 0, 1 }, w, h, 0, 0, U, V);
        if ((sides & 16) != 0) side(l, new double[] { x0, y1, z0 }, new double[] { 0, 0, d }, new double[] { 0, -h, 0 }, new double[] { -1, 0, 0 }, d, h, 0, 0, W, V);
        if ((sides & 32) != 0) side(l, new double[] { x1, y1, z1 }, new double[] { 0, 0, -d }, new double[] { 0, -h, 0 }, new double[] { 1, 0, 0 }, d, h, 0, 0, W, V);
    }
    void box(String tex, double x0, double y0, double z0, double x1, double y1, double z1) { box(tex, x0, y0, z0, x1, y1, z1, false, 63); }
    void cube(String tex, double x, double y, double z, double r) { box(tex, x - r, y - r, z - r, x + r, y + r, z + r, true, 63); }

    /** A bar of thickness w from one point to another. */
    void beam(String tex, double ax, double ay, double az, double bx, double by, double bz, double w, double w2) {
        double dx = bx - ax, dy = by - ay, dz = bz - az, l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        push();
        move(ax, ay, az);
        ry(Math.atan2(dx, dz));
        rx(-Math.asin(dy / Math.max(l, 1e-6)));
        box(tex, -w / 2, -w2 / 2, 0, w / 2, w2 / 2, l);
        pop();
    }

    void cog(String rim, String mid, double r, int teeth, double thick) {   // around z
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

    /** An item standing up, one box a pixel, width 1 around the middle. hotness 1 = glowing, 0 = its own colours. */
    void item(Pic p, boolean violet, double hot, double thick) {
        if (p == null) return;
        int w = p.w, n = Math.min(p.h, w);
        double c = 1.0 / w, t = thick / 2;
        double[] h = { 1, 0.30 + 0.62 * hot, 0.05 + 0.6 * hot * hot };
        if (violet) h = new double[] { 0.6 + 0.4 * hot, 0.2 + 0.7 * hot, 1 };
        for (int y = 0; y < n; y++) for (int x = 0; x < w; x++) {
            int a = p.argb[y * w + x];
            if ((a >>> 24) < 128) continue;
            double R = (a >> 16 & 255) / 255.0, G = (a >> 8 & 255) / 255.0, B = (a & 255) / 255.0, L = 0.75 + 0.25 * (a >> 8 & 255) / 255.0, k = clamp(hot * 1.6);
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
}
