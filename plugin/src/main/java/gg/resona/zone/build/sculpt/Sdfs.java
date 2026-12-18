package gg.resona.zone.build.sculpt;

import gg.resona.zone.build.Rand;

/** Primitive fields and combinators (all coordinates in the same space as the caller's frame). */
public final class Sdfs {
    private Sdfs() {
    }

    public static Sdf sphere(double cx, double cy, double cz, double r) {
        return (x, y, z) -> Math.sqrt(sq(x - cx) + sq(y - cy) + sq(z - cz)) - r;
    }

    /** Ellipsoid (bound, exact on the axes). */
    public static Sdf ellipsoid(double cx, double cy, double cz, double rx, double ry, double rz) {
        double m = Math.min(rx, Math.min(ry, rz));
        return (x, y, z) -> {
            double k = Math.sqrt(sq((x - cx) / rx) + sq((y - cy) / ry) + sq((z - cz) / rz));
            return (k - 1) * m;
        };
    }

    /** Segment a→b with radius ra at a and rb at b (round cone, good bound). */
    public static Sdf cone(double ax, double ay, double az, double bx, double by, double bz, double ra, double rb) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double len2 = dx * dx + dy * dy + dz * dz;
        return (x, y, z) -> {
            double t = len2 == 0 ? 0 : ((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / len2;
            t = Math.max(0, Math.min(1, t));
            double px = ax + dx * t, py = ay + dy * t, pz = az + dz * t;
            return Math.sqrt(sq(x - px) + sq(y - py) + sq(z - pz)) - (ra + (rb - ra) * t);
        };
    }

    public static Sdf capsule(double ax, double ay, double az, double bx, double by, double bz, double r) {
        return cone(ax, ay, az, bx, by, bz, r, r);
    }

    /** Rounded box centred at c with half extents h and corner radius r. */
    public static Sdf box(double cx, double cy, double cz, double hx, double hy, double hz, double r) {
        return (x, y, z) -> {
            double qx = Math.abs(x - cx) - hx + r, qy = Math.abs(y - cy) - hy + r, qz = Math.abs(z - cz) - hz + r;
            double ox = Math.max(qx, 0), oy = Math.max(qy, 0), oz = Math.max(qz, 0);
            return Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0) - r;
        };
    }

    /** Vertical cylinder (axis y) between y0 and y1. */
    public static Sdf cylinder(double cx, double cz, double r, double y0, double y1) {
        return (x, y, z) -> {
            double dr = Math.hypot(x - cx, z - cz) - r;
            double dy = Math.max(y0 - y, y - y1);
            return Math.min(Math.max(dr, dy), 0) + Math.hypot(Math.max(dr, 0), Math.max(dy, 0));
        };
    }

    /** Tube through points {x,y,z,...} with one radius per point (chain of round cones). */
    public static Sdf tube(double[] pts, double[] radii) {
        int n = radii.length;
        Sdf[] segs = new Sdf[n - 1];
        for (int i = 0; i + 1 < n; i++) {
            segs[i] = cone(pts[i * 3], pts[i * 3 + 1], pts[i * 3 + 2], pts[i * 3 + 3], pts[i * 3 + 4], pts[i * 3 + 5],
                    radii[i], radii[i + 1]);
        }
        return (x, y, z) -> {
            double d = Double.MAX_VALUE;
            for (Sdf s : segs) d = Math.min(d, s.d(x, y, z));
            return d;
        };
    }

    public static Sdf union(Sdf... fs) {
        return (x, y, z) -> {
            double d = Double.MAX_VALUE;
            for (Sdf f : fs) d = Math.min(d, f.d(x, y, z));
            return d;
        };
    }

    /** Polynomial smooth minimum (k = blend radius in blocks). */
    public static double smin(double a, double b, double k) {
        if (k <= 0) return Math.min(a, b);
        double h = Math.max(k - Math.abs(a - b), 0) / k;
        return Math.min(a, b) - h * h * k * 0.25;
    }

    public static double smax(double a, double b, double k) {
        return -smin(-a, -b, k);
    }

    public static Sdf smooth(double k, Sdf... fs) {
        return (x, y, z) -> {
            double d = fs[0].d(x, y, z);
            for (int i = 1; i < fs.length; i++) d = smin(d, fs[i].d(x, y, z), k);
            return d;
        };
    }

    public static Sdf subtract(Sdf a, Sdf cut) {
        return (x, y, z) -> Math.max(a.d(x, y, z), -cut.d(x, y, z));
    }

    public static Sdf intersect(Sdf a, Sdf b) {
        return (x, y, z) -> Math.max(a.d(x, y, z), b.d(x, y, z));
    }

    /** Half-space y <= h (useful to cut flat bottoms). */
    public static Sdf below(double h) {
        return (x, y, z) -> y - h;
    }

    /** Adds smooth value-noise relief of amplitude {@code amp} and feature size {@code scale}. */
    public static Sdf displace(Sdf f, long salt, double amp, double scale) {
        return (x, y, z) -> f.d(x, y, z) - amp * Rand.patch(salt, x, y, z, scale);
    }

    /**
     * Lumpy relief: bumps of radius about {@code cell}/2 on a jittered 3D lattice (curly fleece, cobbly rock). Positive
     * bumps only, so the surface swells outward in rounded knobs with creases between them.
     */
    public static Sdf lumps(Sdf f, long salt, double amp, double cell) {
        return (x, y, z) -> {
            double base = f.d(x, y, z);
            if (base > amp + 1.5) return base;
            double fx = x / cell, fy = y / cell, fz = z / cell;
            int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
            double best = 9;
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    for (int c = -1; c <= 1; c++) {
                        int gx = ix + a, gy = iy + b, gz = iz + c;
                        double px = gx + 0.2 + 0.6 * Rand.u(salt, gx, gy, gz);
                        double py = gy + 0.2 + 0.6 * Rand.u(salt + 1, gx, gy, gz);
                        double pz = gz + 0.2 + 0.6 * Rand.u(salt + 2, gx, gy, gz);
                        double dd = sq(fx - px) + sq(fy - py) + sq(fz - pz);
                        if (dd < best) best = dd;
                    }
                }
            }
            double bump = Math.max(0, 1 - Math.sqrt(best) * 1.6);
            return base - amp * bump * bump * (3 - 2 * bump);
        };
    }

    static double sq(double v) {
        return v * v;
    }
}
