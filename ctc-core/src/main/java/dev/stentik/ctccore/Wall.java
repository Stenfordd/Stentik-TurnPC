package dev.stentik.ctccore;

/**
 * 2.8 The Wall around the Overworld base (X, Z corners in order, the last one joins back to the first).
 * Inside it is the old world; outside are the Wilds with the Seismic anomalies.
 */
public final class Wall {
    /** Phase 3B: the smaller wall (14 900 blocks around, about 7 km2); spawn (0, 0) is no longer on it. */
    public static final int[][] POINTS = { { 500, -3050 }, { 500, -350 }, { -350, -350 }, { -350, 900 }, { 150, 900 },
            { 150, 2600 }, { 1450, 2600 }, { 1450, -3050 } };

    /** Where the wall of beta 3 ran (only for /ctcwall clearold, which takes its remains away). */
    public static final int[][] OLD_POINTS = { { 550, -3050 }, { 550, 0 }, { -380, 0 }, { -380, 1300 }, { -1000, 1300 },
            { -1000, 3000 }, { 2000, 3000 }, { 2000, -3050 } };

    private Wall() {
    }

    /** Whether a point is inside the wall (ray casting). */
    public static boolean inside(double x, double z) {
        boolean in = false;
        for (int i = 0, j = POINTS.length - 1; i < POINTS.length; j = i++) {
            double xi = POINTS[i][0], zi = POINTS[i][1], xj = POINTS[j][0], zj = POINTS[j][1];
            if ((zi > z) != (zj > z) && x < (xj - xi) * (z - zi) / (zj - zi) + xi) in = !in;
        }
        return in;
    }

    /** Horizontal distance to the nearest stretch of the wall. */
    public static double distance(double x, double z) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < POINTS.length; i++) {
            int[] a = POINTS[i], b = POINTS[(i + 1) % POINTS.length];
            double dx = b[0] - a[0], dz = b[1] - a[1];
            double t = ((x - a[0]) * dx + (z - a[1]) * dz) / (dx * dx + dz * dz);
            t = Math.max(0, Math.min(1, t));
            double px = a[0] + t * dx, pz = a[1] + t * dz;
            best = Math.min(best, Math.hypot(x - px, z - pz));
        }
        return best;
    }
}
