package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 3.2: the jumps of the three parkour routes from the arrival hub to the Tier 1 arenas, worked out from a fixed seed (no
 * Minecraft classes, so it can be checked on its own). Every pad can be reached from the one before: at most 2.9 blocks
 * of air on the level, 2.1 going one up. Every ~48 blocks there is a checkpoint.
 */
public final class SkyPath {
    /** One thing to stand on: the blocks of its top, and what it is (0 pad, 1 single, 2 beam, 3 checkpoint). */
    public record Pad(int[][] blocks, int y, int kind, int segment, double cx, double cz) {}

    /** Start and end are the first and the last checkpoint; the points between lead the way. */
    private static final double[][][] WAY = {
            { { 0, -16 }, { 14, -130 }, { -14, -260 }, { 0, -384 } },
            { { 11, 4 }, { 120, 100 }, { 240, 160 }, { 335, 258 }, { 365, 245 } },
            { { -14, 5 }, { -120, 100 }, { -240, 160 }, { -335, 258 }, { -364, 247 } },
            // 3.3: Tier 2 (a landing in front of every arena), then Tier 3; harder: longer jumps, more single blocks
            { { 612, -392 }, { 660, -458 }, { 735, -450 } }, { { 46, 738 }, { -14, 800 }, { 0, 856 } }, { { -612, -392 }, { -660, -458 }, { -735, -450 } },
            { { 1222, 52 }, { 1282, -16 }, { 1356, 0 } }, { { -1222, -52 }, { -1282, 16 }, { -1356, 0 } } };
    public static final int ROUTES = WAY.length;

    static int endY(int route) {
        return route < 3 ? 142 : route < 6 ? 168 : 192;
    }

    static int startY(int route) {
        return route < 3 ? 122 : endY(route) - 9;
    }

    private static final double FLAT = 2.9, UP = 2.1;

    private SkyPath() {
    }

    public static double[][] way(int route) {
        return WAY[route];
    }

    public static List<Pad> route(int route) {
        double[][] way = WAY[route];
        int START_Y = startY(route), END_Y = endY(route), HIGH_Y = END_Y - 1, singles = route < 3 ? 60 : route < 6 ? 72 : 80, pads = route < 3 ? 52 : route < 6 ? 42 : 34;
        Random r = new Random(0x5C1A20L + route);
        List<Pad> out = new ArrayList<>();
        out.add(disc(way[0][0], way[0][1], START_Y, 0));
        double[] goal = way[way.length - 1];
        Pad end = disc(goal[0], goal[1], END_Y, 0);
        int next = 1, y = START_Y, segment = 0;
        double since = 0, turn = 0;
        while (out.size() < 400) {
            Pad last = out.get(out.size() - 1);
            double left = gap(last, end);
            if (last.y >= END_Y - 1 && left <= (last.y < END_Y ? UP : FLAT)) break;
            while (next < way.length - 1 && Math.hypot(way[next][0] - last.cx, way[next][1] - last.cz) < 14) next++;
            boolean near = next == way.length - 1 && left < 40;
            double heading = Math.atan2(way[next][1] - last.cz, way[next][0] - last.cx);
            if (left > FLAT && left < 7.4 && y == END_Y) {   // one more jump and it is the last one
                Pad p = single(last, end, y, segment);
                out.add(p);
                continue;
            }
            // up to the arenas' height early (above the islands), then up and down a little
            int dy;
            if (near) dy = Integer.compare(END_Y, y);
            else if (y < HIGH_Y - 2) dy = r.nextInt(100) < 62 ? 1 : 0;
            else dy = r.nextInt(3) - 1;
            if (!near && y + dy > HIGH_Y + 1) dy = 0;
            if (last.kind == 3) dy = 0;
            boolean rest = since > (route < 3 ? 46 : 38) && left > 24;
            // the way winds: the turn changes slowly
            turn = near || rest ? 0 : Math.max(-0.75, Math.min(0.75, turn * 0.6 + (r.nextDouble() - 0.5) * 0.9));
            double h = heading + turn, air = dy > 0 ? 1.6 + r.nextDouble() * 0.4 : 1.8 + r.nextDouble() * 0.9;
            int kind = rest ? 3 : r.nextInt(100) < pads ? 0 : r.nextInt(100) < singles ? 1 : 2;
            if (near && kind == 2) kind = 0;
            if (rest) segment++;
            int length = 5 + r.nextInt(3);
            y += dy;
            Pad p = null;
            for (double d = 1; d < 16; d += 0.2) {
                Pad before = p;
                double x = last.cx + Math.cos(h) * d, z = last.cz + Math.sin(h) * d;
                p = kind == 3 ? disc(x, z, y, segment) : kind == 2 ? beam(x, z, h, length, y, segment) : square(x, z, kind == 0 ? 2 : 1, y, segment, kind);
                double g = gap(last, p);
                if (g < air) continue;
                if (before != null && g > (dy > 0 ? UP + 0.2 : FLAT + 0.2)) p = before;   // whole blocks: rather a bit closer than too far
                break;
            }
            if (near && y == END_Y && gap(p, end) < 1.5) {
                Pad s = single(last, end, y, segment);
                if (gap(s, end) >= 1 || gap(s, last) >= 1) p = s;
            }
            since = rest ? 0 : since + Math.hypot(p.cx - last.cx, p.cz - last.cz);
            out.add(p);
        }
        out.add(new Pad(end.blocks, END_Y, 3, segment + 1, end.cx, end.cz));
        return out;
    }

    /** Blocks of air between the nearest edges of the two. */
    public static double gap(Pad a, Pad b) {
        double best = 1e9;
        for (int[] p : a.blocks)
            for (int[] q : b.blocks) {
                double dx = Math.max(0, Math.abs(p[0] - q[0]) - 1), dz = Math.max(0, Math.abs(p[1] - q[1]) - 1);
                best = Math.min(best, Math.hypot(dx, dz));
            }
        return best;
    }

    /** A single block half way between the nearest edges. */
    private static Pad single(Pad a, Pad b, int y, int segment) {
        double best = 1e9, x = 0, z = 0;
        for (int[] p : a.blocks)
            for (int[] q : b.blocks) {
                double d = Math.hypot(p[0] - q[0], p[1] - q[1]);
                if (d < best) {
                    best = d;
                    x = (p[0] + q[0]) / 2.0 + 0.5;
                    z = (p[1] + q[1]) / 2.0 + 0.5;
                }
            }
        return square(x, z, 1, y, segment, 1);
    }

    private static Pad square(double x, double z, int size, int y, int segment, int kind) {
        int x0 = (int) Math.floor(x - (size - 1) / 2.0), z0 = (int) Math.floor(z - (size - 1) / 2.0);
        int[][] b = new int[size * size][];
        for (int i = 0; i < b.length; i++) b[i] = new int[] { x0 + i % size, z0 + i / size };
        return new Pad(b, y, kind, segment, x0 + size / 2.0, z0 + size / 2.0);
    }

    private static Pad disc(double x, double z, int y, int segment) {
        int cx = (int) Math.floor(x), cz = (int) Math.floor(z);
        List<int[]> b = new ArrayList<>();
        for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) if (i * i + j * j <= 11) b.add(new int[] { cx + i, cz + j });
        return new Pad(b.toArray(int[][]::new), y, 3, segment, cx + 0.5, cz + 0.5);
    }

    /** A line one block wide from here on; its centre is the far end, so the way goes on from there. */
    private static Pad beam(double x, double z, double h, int length, int y, int segment) {
        List<int[]> b = new ArrayList<>();
        boolean alongX = Math.abs(Math.cos(h)) > Math.abs(Math.sin(h));
        int sx = Math.cos(h) < 0 ? -1 : 1, sz = Math.sin(h) < 0 ? -1 : 1, x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        for (int i = 0; i < length; i++) b.add(alongX ? new int[] { x0 + i * sx, z0 } : new int[] { x0, z0 + i * sz });
        int[] e = b.get(length - 1);
        return new Pad(b.toArray(int[][]::new), y, 2, segment, e[0] + 0.5, e[1] + 0.5);
    }

    /** What is wrong with a route, or null: used by the CI test. */
    public static String check(int route) {
        List<Pad> pads = route(route);
        if (pads.size() > 300) return "no end: " + pads.size();
        for (int i = 1; i < pads.size(); i++) {
            Pad a = pads.get(i - 1), b = pads.get(i);
            double g = gap(a, b);
            int up = b.y - a.y;
            if (up > 1 || up < -2 || g > (up > 0 ? UP + 0.45 : FLAT + 0.4)) return "jump " + i + ": " + g + " up " + up;
            for (int j = 0; j < i - 1; j++) {
                Pad c = pads.get(j);
                if (Math.abs(c.y - b.y) < 4 && gap(c, b) < 1 && c.kind != 3) return "pad " + i + " touches " + j;
            }
        }
        return null;
    }
}
