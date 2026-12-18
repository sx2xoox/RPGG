package gg.resona.zone.build.statues;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.worldgen.BlockPlan;

/**
 * Shared helpers for the mascot statues (docs/world/statues/PLAN.md §0): oriented boxy forms for carapace plates and
 * claws, a swept rounded-square tube with arc-length read-back for segmented tails and limbs, and camera anchors that
 * look at a point (the client harness teleports to them: view1..3, drawing, close_a..d).
 */
public final class StatueKit {
    private StatueKit() {
    }

    // ------------------------------------------------------------------ vectors

    public static double[] v(double x, double y, double z) {
        return new double[]{x, y, z};
    }

    public static double[] unit(double[] a) {
        double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        return new double[]{a[0] / l, a[1] / l, a[2] / l};
    }

    public static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    public static double[] add(double[] a, double[] b, double k) {
        return new double[]{a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k};
    }

    public static double[] lerp(double[] a, double[] b, double t) {
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    public static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    public static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    public static double dist(double[] a, double[] b) {
        return Math.sqrt(sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2]));
    }

    static double sq(double v) {
        return v * v;
    }

    // ------------------------------------------------------------------ forms

    /**
     * Superellipsoid centred at {@code c}: semi-axis {@code ra} along unit {@code a}, {@code rb} along {@code b} (made
     * orthogonal to a), {@code rc} along a × b; exponent {@code p} (2 = ellipsoid, 3–4 = rounded box). A distance bound.
     */
    public static Sdf block(double[] c, double[] a0, double[] b0, double ra, double rb, double rc, double p) {
        double[] a = unit(a0);
        double k = dot(a, b0);
        double[] b = unit(new double[]{b0[0] - a[0] * k, b0[1] - a[1] * k, b0[2] - a[2] * k});
        double[] cc = cross(a, b);
        double m = Math.min(ra, Math.min(rb, rc));
        double ip = 1 / p;
        return (x, y, z) -> {
            double px = x - c[0], py = y - c[1], pz = z - c[2];
            double ea = Math.abs((px * a[0] + py * a[1] + pz * a[2]) / ra);
            double eb = Math.abs((px * b[0] + py * b[1] + pz * b[2]) / rb);
            double ec = Math.abs((px * cc[0] + py * cc[1] + pz * cc[2]) / rc);
            double s = Math.pow(Math.pow(ea, p) + Math.pow(eb, p) + Math.pow(ec, p), ip);
            return (s - 1) * m;
        };
    }

    /** Axis-aligned (in the caller's frame) superellipsoid. */
    public static Sdf block(double[] c, double ra, double rb, double rc, double p) {
        return block(c, v(1, 0, 0), v(0, 1, 0), ra, rb, rc, p);
    }

    /**
     * A tube swept along a smoothed spine (Catmull-Rom through {@code pts}), with a rounded-square cross-section
     * (exponent {@code p}; 2 = round) whose "up" side is {@code up} projected off the tangent. Radius by arc length via
     * {@link Radius}. {@link #at} reads back arc length, so skins can band segments.
     */
    public static final class Sweep implements Sdf {
        public interface Radius {
            double r(double s);
        }

        private final double[][] q;     // samples
        private final double[] s;       // arc length at each sample
        private final double[] up;
        private final Radius radius;
        private final double p;
        public final double length;
        /** Local box of the sweep {u0, v0, w0, u1, v1, w1} (frame coordinates), padded by the largest radius. */
        public final double[] box;

        public Sweep(double[][] pts, int perSpan, double[] up, double rMax, Radius radius, double p) {
            int n = pts.length;
            int m = (n - 1) * perSpan + 1;
            q = new double[m][];
            for (int i = 0; i < n - 1; i++) {
                double[] p0 = pts[Math.max(0, i - 1)], p1 = pts[i], p2 = pts[i + 1], p3 = pts[Math.min(n - 1, i + 2)];
                for (int j = 0; j < perSpan; j++) q[i * perSpan + j] = catmull(p0, p1, p2, p3, j / (double) perSpan);
            }
            q[m - 1] = pts[n - 1].clone();
            s = new double[m];
            for (int i = 1; i < m; i++) s[i] = s[i - 1] + dist(q[i], q[i - 1]);
            length = s[m - 1];
            this.up = up;
            this.radius = radius;
            this.p = p;
            double[] b = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
            for (double[] pt : q) {
                for (int a = 0; a < 3; a++) {
                    b[a] = Math.min(b[a], pt[a] - rMax - 1);
                    b[a + 3] = Math.max(b[a + 3], pt[a] + rMax + 1);
                }
            }
            box = b;
        }

        private static double[] catmull(double[] p0, double[] p1, double[] p2, double[] p3, double t) {
            double t2 = t * t, t3 = t2 * t;
            double[] r = new double[3];
            for (int a = 0; a < 3; a++) {
                r[a] = 0.5 * ((2 * p1[a]) + (-p0[a] + p2[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t2
                        + (-p0[a] + 3 * p1[a] - 3 * p2[a] + p3[a]) * t3);
            }
            return r;
        }

        /** {arc length, offset along the section "up", offset sideways, along-overshoot} of the nearest spine point. */
        public double[] at(double x, double y, double z) {
            double best = Double.MAX_VALUE;
            double[] out = new double[4];
            for (int i = 1; i < q.length; i++) {
                double[] a = q[i - 1], b = q[i];
                double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
                double l2 = dx * dx + dy * dy + dz * dz;
                double t = ((x - a[0]) * dx + (y - a[1]) * dy + (z - a[2]) * dz) / l2;
                double tc = Math.max(0, Math.min(1, t));
                double px = a[0] + dx * tc, py = a[1] + dy * tc, pz = a[2] + dz * tc;
                double d2 = sq(x - px) + sq(y - py) + sq(z - pz);
                if (d2 < best) {
                    best = d2;
                    double l = Math.sqrt(l2);
                    double[] tan = {dx / l, dy / l, dz / l};
                    double k = dot(up, tan);
                    double[] nu = unit(new double[]{up[0] - tan[0] * k, up[1] - tan[1] * k, up[2] - tan[2] * k});
                    double[] side = cross(tan, nu);
                    double[] off = {x - px, y - py, z - pz};
                    out[0] = s[i - 1] + tc * l;
                    out[1] = dot(off, nu);
                    out[2] = dot(off, side);
                    out[3] = (i == 1 && t < 0) ? -t * l : (i == q.length - 1 && t > 1) ? (t - 1) * l : 0;
                }
            }
            return out;
        }

        @Override
        public double d(double x, double y, double z) {
            double[] a = at(x, y, z);
            double r = radius.r(a[0]);
            double e = Math.pow(Math.pow(Math.abs(a[1]) / r, p) + Math.pow(Math.abs(a[2]) / r, p), 1 / p);
            double sec = (e - 1) * r;
            return Math.max(sec, a[3] - 0.01);
        }

        /** Spine point at arc length {@code t} (clamped). */
        public double[] point(double t) {
            if (t <= 0) return q[0].clone();
            for (int i = 1; i < q.length; i++) {
                if (s[i] >= t) return lerp(q[i - 1], q[i], (t - s[i - 1]) / (s[i] - s[i - 1]));
            }
            return q[q.length - 1].clone();
        }
    }

    // ------------------------------------------------------------------ anchors

    /** Minecraft yaw (0 = south, 90 = west) looking from (fx, fz) toward (tx, tz). */
    public static float yaw(double fx, double fz, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - fx), tz - fz));
    }

    /** Minecraft pitch (positive = down) from an eye at height ey looking at ty over horizontal distance. */
    public static float pitch(double fx, double ey, double fz, double tx, double ty, double tz) {
        return (float) -Math.toDegrees(Math.atan2(ty - ey, Math.hypot(tx - fx, tz - fz)));
    }

    /**
     * Anchor standing at (x, z) on the ground (or at {@code feetY} when not NaN), looking at the target point. The eye is
     * 1.62 above the feet.
     */
    public static void anchor(BlockPlan plan, Ground g, String name, double x, double feetY, double z, double[] target) {
        double fy = Double.isNaN(feetY) ? g.top((int) Math.floor(x), (int) Math.floor(z)) + 1 : feetY;
        plan.anchor(new BlockPlan.Anchor(name, x, fy, z, yaw(x, z, target[0], target[2]),
                pitch(x, fy + 1.62, z, target[0], target[1], target[2])));
    }
}
