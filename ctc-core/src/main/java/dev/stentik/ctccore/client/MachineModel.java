package dev.stentik.ctccore.client;

/** 3.7: what the Research Station and the Assembly Bay have in common: light, sparks, smoke. T is the time in seconds. */
abstract class MachineModel extends Mesh {
    double T, camX, camY, camZ;

    void camera(double time, double x, double y, double z) {
        T = time;
        camX = x;
        camY = y;
        camZ = z;
    }

    /** A flat picture turned to the camera. */
    void sprite(String tex, double x, double y, double z, double r) {
        double dx = camX - x, dy = camY - y, dz = camZ - z, h = Math.hypot(dx, dz);
        push();
        move(x, y, z);
        ry(Math.atan2(dx, dz));
        rx(-Math.atan2(dy, h));
        box(tex, -r, -r, 0, r, r, 0, true, 8);
        pop();
    }
    void halo(double x, double y, double z, double r, double cr, double cg, double cb) {
        if (cr + cg + cb < 0.02) return;
        mode = "a"; shine(cr * 1.9, cg * 1.9, cb * 1.9); sprite("glow", x, y, z, r); plain();
    }
    void shadow(double w, double d) { mode = "t"; shine(1, 1, 1); box("shadow", -w, 0, -d, w, 0.008, d, true, 1); plain(); }

    /** Sparks that fly from a point: worked out from the time, so every picture is the same each run. */
    void sparks(double x, double y, double z, double from, double to, int rate, double speed, double up, int seed, double r, double g, double b) {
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
    void smoke(double x, double y, double z, double from, double to, double rate, double rise, double life, double size, double shade, double alpha, int seed) {
        int a = (int) Math.max(0, Math.ceil((T - life - from) * rate)), e = (int) Math.floor((Math.min(T, to) - from) * rate);
        for (int i = a; i <= e; i++) {
            double age = T - from - i / rate, k = age / life;
            if (k < 0 || k > 1) continue;
            mode = "t"; tint(shade, shade, shade); ta = alpha * Math.min(1, k * 6) * (1 - k);
            sprite("smoke", x + (hash(i, seed, 1) - 0.5) * 0.9 * k * size * 2, y + rise * age, z + (hash(i, seed, 2) - 0.5) * 0.9 * k * size * 2, size * (0.45 + 0.9 * k));
        }
        plain();
    }

    void strip(double x0, double y0, double z0, double x1, double y1, double z1, double p, double t, int s) {
        boolean up = y1 - y0 > x1 - x0;
        double l = up ? y1 - y0 : x1 - x0;
        int n = (int) Math.max(2, Math.round(l / .125));
        for (int i = 0; i < n; i++) {
            double q = p * (.72 + .28 * Math.sin(i * .5 - t * 4 + s)), a = i / (double) n * l, b = (i + 1) / (double) n * l;
            shine(.14 + .52 * q, .10 + .26 * q, .28 + .72 * q);
            if (up) box("white", x0, y0 + a, z0, x1, y0 + b, z1, true, 8); else box("white", x0 + a, y0, z0, x0 + b, y1, z1, true, 8);
        }
        plain();
    }
    void ring(double y, double r, int n, String tex, double p, double t) {
        double h = r * Math.tan(Math.PI / n);
        for (int i = 0; i < n; i++) { push(); ry(Math.PI * 2 * i / n); double q = p * (.6 + .4 * Math.sin(i * .8 - t * 5)); shine(.2 + .5 * q, .12 + .25 * q, .35 + .65 * q); box(tex, -h, y, r, h, y + .05, r + .08, true, 63); plain(); pop(); }
    }
    void ringSolid(double r, double y, int n) {
        double h = r * Math.tan(Math.PI / n);
        for (int i = 0; i < n; i++) { push(); ry(Math.PI * 2 * i / n); box(i % 6 == 0 ? "brass" : "steel_s", -h, y - .1, r - .1, h, y + .1, r + .1, true, 63); pop(); }
    }
}
