package gg.resona.zone.terrain;

import java.util.ArrayList;
import java.util.List;

/** Small geometry helpers shared by the terrain model (pure, allocation-free on the hot path). */
public final class Geo {
    private Geo() {
    }

    public static double smoothstep(double e0, double e1, double x) {
        double t = (x - e0) / (e1 - e0);
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        return t * t * (3 - 2 * t);
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    /** Signed distance to a closed polygon {@code pts = [x0, z0, x1, z1, ...]}, positive inside. */
    public static double polygonSdf(double px, double pz, double[] pts) {
        int n = pts.length / 2;
        double best = Double.MAX_VALUE;
        boolean inside = false;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double ax = pts[j * 2], az = pts[j * 2 + 1], bx = pts[i * 2], bz = pts[i * 2 + 1];
            double dx = bx - ax, dz = bz - az;
            double l2 = dx * dx + dz * dz;
            double t = l2 == 0 ? 0 : clamp(((px - ax) * dx + (pz - az) * dz) / l2, 0, 1);
            double qx = ax + t * dx - px, qz = az + t * dz - pz;
            double d2 = qx * qx + qz * qz;
            if (d2 < best) best = d2;
            if ((az > pz) != (bz > pz) && px < (bx - ax) * (pz - az) / (bz - az) + ax) inside = !inside;
        }
        double d = Math.sqrt(best);
        return inside ? d : -d;
    }

    /** Catmull-Rom smoothing with the prototype's subdivision ({@code step} blocks per sample). */
    public static double[] catmull(double[] pts, double step) {
        int n = pts.length / 2;
        if (n < 3) return pts.clone();
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < n - 1; i++) {
            int i0 = Math.max(i - 1, 0), i2 = i + 1, i3 = Math.min(i + 2, n - 1);
            double p0x = pts[i0 * 2], p0z = pts[i0 * 2 + 1], p1x = pts[i * 2], p1z = pts[i * 2 + 1];
            double p2x = pts[i2 * 2], p2z = pts[i2 * 2 + 1], p3x = pts[i3 * 2], p3z = pts[i3 * 2 + 1];
            double len = Math.hypot(p2x - p1x, p2z - p1z);
            int k = Math.max(2, (int) (len / step));
            for (int s = 0; s < k; s++) {
                double t = (double) s / k, t2 = t * t, t3 = t2 * t;
                double qx = 0.5 * (2 * p1x + (-p0x + p2x) * t + (2 * p0x - 5 * p1x + 4 * p2x - p3x) * t2 + (-p0x + 3 * p1x - 3 * p2x + p3x) * t3);
                double qz = 0.5 * (2 * p1z + (-p0z + p2z) * t + (2 * p0z - 5 * p1z + 4 * p2z - p3z) * t2 + (-p0z + 3 * p1z - 3 * p2z + p3z) * t3);
                out.add(new double[]{qx, qz});
            }
        }
        out.add(new double[]{pts[(n - 1) * 2], pts[(n - 1) * 2 + 1]});
        double[] r = new double[out.size() * 2];
        for (int i = 0; i < out.size(); i++) {
            r[i * 2] = out.get(i)[0];
            r[i * 2 + 1] = out.get(i)[1];
        }
        return r;
    }

    /** Result of a nearest-point query on a {@link Polyline}. Mutable scratch object (one per thread). */
    public static final class Hit {
        public double dist;
        /** Arc length (blocks from the first point) of the closest point. */
        public double pos;
        public int segment;

        void reset() {
            dist = Double.MAX_VALUE;
            pos = 0;
            segment = -1;
        }
    }

    /**
     * Polyline with cumulative arc length and a uniform bucket grid for nearest-segment queries within a radius.
     * Immutable once built.
     */
    public static final class Polyline {
        public final double[] pts;
        public final double[] acc;
        public final double length;
        private final double reach;
        private final int gx0, gz0, gw, gh;
        private final int[][] buckets;
        private static final int CELL = 64;
        public final double minX, minZ, maxX, maxZ;

        /** @param reach the largest query radius that must find a segment */
        public Polyline(double[] pts, double reach) {
            this.pts = pts;
            this.reach = reach;
            int n = pts.length / 2;
            acc = new double[n];
            double a = 0, x0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                if (i > 0) a += Math.hypot(pts[i * 2] - pts[i * 2 - 2], pts[i * 2 + 1] - pts[i * 2 - 1]);
                acc[i] = a;
                x0 = Math.min(x0, pts[i * 2]);
                z0 = Math.min(z0, pts[i * 2 + 1]);
                x1 = Math.max(x1, pts[i * 2]);
                z1 = Math.max(z1, pts[i * 2 + 1]);
            }
            length = a;
            minX = x0 - reach;
            minZ = z0 - reach;
            maxX = x1 + reach;
            maxZ = z1 + reach;
            gx0 = (int) Math.floor(minX / CELL);
            gz0 = (int) Math.floor(minZ / CELL);
            gw = (int) Math.floor(maxX / CELL) - gx0 + 1;
            gh = (int) Math.floor(maxZ / CELL) - gz0 + 1;
            List<List<Integer>> tmp = new ArrayList<>(gw * gh);
            for (int i = 0; i < gw * gh; i++) tmp.add(new ArrayList<>(2));
            for (int s = 0; s < n - 1; s++) {
                double sx0 = Math.min(pts[s * 2], pts[s * 2 + 2]) - reach, sx1 = Math.max(pts[s * 2], pts[s * 2 + 2]) + reach;
                double sz0 = Math.min(pts[s * 2 + 1], pts[s * 2 + 3]) - reach, sz1 = Math.max(pts[s * 2 + 1], pts[s * 2 + 3]) + reach;
                for (int cx = (int) Math.floor(sx0 / CELL); cx <= (int) Math.floor(sx1 / CELL); cx++) {
                    for (int cz = (int) Math.floor(sz0 / CELL); cz <= (int) Math.floor(sz1 / CELL); cz++) {
                        tmp.get((cz - gz0) * gw + (cx - gx0)).add(s);
                    }
                }
            }
            buckets = new int[gw * gh][];
            for (int i = 0; i < buckets.length; i++) buckets[i] = tmp.get(i).stream().mapToInt(Integer::intValue).toArray();
        }

        /** Fills {@code hit}; leaves dist = MAX_VALUE if no segment lies within {@code reach}. */
        public void nearest(double px, double pz, Hit hit) {
            hit.reset();
            if (px < minX || px > maxX || pz < minZ || pz > maxZ) return;
            int cx = (int) Math.floor(px / CELL) - gx0, cz = (int) Math.floor(pz / CELL) - gz0;
            if (cx < 0 || cz < 0 || cx >= gw || cz >= gh) return;
            double best = Double.MAX_VALUE;
            for (int s : buckets[cz * gw + cx]) {
                double ax = pts[s * 2], az = pts[s * 2 + 1], bx = pts[s * 2 + 2], bz = pts[s * 2 + 3];
                double dx = bx - ax, dz = bz - az;
                double l2 = dx * dx + dz * dz;
                double t = l2 == 0 ? 0 : clamp(((px - ax) * dx + (pz - az) * dz) / l2, 0, 1);
                double qx = ax + t * dx - px, qz = az + t * dz - pz;
                double d2 = qx * qx + qz * qz;
                if (d2 < best) {
                    best = d2;
                    hit.segment = s;
                    hit.pos = acc[s] + t * Math.sqrt(l2);
                }
            }
            if (hit.segment >= 0) {
                double d = Math.sqrt(best);
                if (d <= reach) hit.dist = d;
                else hit.segment = -1;
            }
        }

        /** Point at arc length {@code pos} (clamped). */
        public double[] at(double pos) {
            int n = acc.length;
            if (pos <= 0) return new double[]{pts[0], pts[1]};
            if (pos >= length) return new double[]{pts[(n - 1) * 2], pts[(n - 1) * 2 + 1]};
            int lo = 0, hi = n - 1;
            while (hi - lo > 1) {
                int m = (lo + hi) >>> 1;
                if (acc[m] <= pos) lo = m;
                else hi = m;
            }
            double t = (pos - acc[lo]) / Math.max(1e-9, acc[hi] - acc[lo]);
            return new double[]{lerp(pts[lo * 2], pts[hi * 2], t), lerp(pts[lo * 2 + 1], pts[hi * 2 + 1], t)};
        }
    }

    /** Stable hash of integer coordinates to [0, 1). */
    public static double hash01(int x, int z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    public static double hash01(int x, int y, int z, int salt) {
        return hash01(x * 31 + y * 1_000_003, z ^ (y * 7919), salt);
    }
}
