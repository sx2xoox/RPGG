package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;

/**
 * Worked stone for every region (docs/WORLD.md §2.3, §7.1): standing stones (menhirs) with optional wind holes,
 * recumbent altar stones, broken stumps, fallen slabs and dry-stone cairns, as signed distance pieces added to a
 * {@link Sculpture} and painted with a {@link Rocks} skin. Shapes taper, lean and wobble so no two read alike; every
 * one is a pure function of its arguments and salt.
 */
public final class Megaliths {
    private Megaliths() {
    }

    /**
     * A standing stone rooted at ground (x, y0, z): {@code h} tall, {@code w} wide (across {@code facingDeg}),
     * {@code t} thick (along it), leaning {@code leanDeg} toward the facing direction. {@code holeAt} &gt; 0 bores a
     * wind hole of radius {@code holeR} straight through along the facing at that fraction of the height. The foot is
     * sunk 1.5 blocks so it never sits on the grass like a prop.
     */
    public static void standing(Sculpture s, String part, double x, double y0, double z, double facingDeg, double h,
                                double w, double t, double leanDeg, double holeAt, double holeR, long salt) {
        Frame f = new Frame(x, y0 - 1.5, z, facingDeg);
        double H = h + 1.5;
        double lean = Math.tan(Math.toRadians(leanDeg));
        double twist = (Rand.u(salt, 1) - 0.5) * 0.5;
        Sdf local = (u, v, ww) -> {
            double k = Math.max(0, Math.min(1, v / H));
            // lean: the section moves forward with height; shoulders taper and the top rounds off unevenly
            double cu = u - lean * v;
            double cw = ww - twist * v * 0.15;
            double hw = w * 0.5 * (1 - 0.28 * k * k) * (1 + 0.07 * Math.sin(v * 0.9 + salt % 7));
            double ht = t * 0.5 * (1 - 0.22 * k);
            double top = H - 0.9 * Math.abs(cw) / Math.max(0.5, w * 0.5) * (0.6 + 0.8 * Rand.u(salt, 2)) - 0.6 * Rand.u(salt, 3);
            double qx = Math.abs(cu) - ht, qz = Math.abs(cw) - hw, qy = Math.max(-v, v - top);
            double ox = Math.max(qx, 0), oz = Math.max(qz, 0), oy = Math.max(qy, 0);
            double d = Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0);
            return d - 0.35;
        };
        Sdf body = Sdfs.displace(f.wrap(local), salt + 5, 0.35, 2.2);
        double pad = Math.max(w, t) + lean * H + 1.5;
        double[] box = {x - pad, y0 - 2, z - pad, x + pad, y0 + h + 1.5, z + pad};
        s.add(part, body, box, 0);
        if (holeAt > 0) {
            double hv = H * holeAt;
            double[] a = f.world(-t - 1, hv, 0), b = f.world(t + 1, hv, 0);
            // the bore leans with the stone
            double sh = lean * hv;
            double[] fa = f.world(-t - 1 + sh, hv, 0), fb = f.world(t + 1 + sh, hv, 0);
            s.carve(Sdfs.capsule(fa[0], fa[1], fa[2], fb[0], fb[1], fb[2], holeR),
                    new double[]{Math.min(a[0], b[0]) - 3, hv + y0 - 4, Math.min(a[2], b[2]) - 3,
                            Math.max(a[0], b[0]) + 3, hv + y0 + 2, Math.max(a[2], b[2]) + 3}, 0.4);
        }
    }

    /** A low recumbent stone (altar) lying across {@code facingDeg}: long {@code l}, deep {@code d}, high {@code h}. */
    public static void recumbent(Sculpture s, String part, double x, double y0, double z, double facingDeg, double l,
                                 double d, double h, long salt) {
        Frame f = new Frame(x, y0, z, facingDeg);
        Sdf local = Sdfs.box(0, h * 0.5 - 0.4, 0, d * 0.5, h * 0.5 + 0.4, l * 0.5, 0.6);
        Sdf body = Sdfs.displace(f.wrap(local), salt, 0.3, 1.8);
        double pad = Math.max(l, d) * 0.5 + 2;
        s.add(part, body, new double[]{x - pad, y0 - 1.5, z - pad, x + pad, y0 + h + 1, z + pad}, 0);
    }

    /** A stone that broke at {@code brokeAt} of its height: a jagged stump. */
    public static void stump(Sculpture s, String part, double x, double y0, double z, double facingDeg, double h,
                             double w, double t, long salt) {
        Frame f = new Frame(x, y0 - 1.5, z, facingDeg);
        double H = h + 1.5;
        Sdf local = (u, v, ww) -> {
            double jag = H - 1.2 * Math.abs(Math.sin(ww * 1.7 + salt % 5)) - 0.8 * Rand.patch(salt, u, 0, ww, 0.8);
            double qx = Math.abs(u) - t * 0.5, qz = Math.abs(ww) - w * 0.5, qy = Math.max(-v, v - jag);
            double ox = Math.max(qx, 0), oz = Math.max(qz, 0), oy = Math.max(qy, 0);
            return Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0) - 0.3;
        };
        double pad = Math.max(w, t) + 1.5;
        s.add(part, Sdfs.displace(f.wrap(local), salt + 3, 0.3, 1.6), new double[]{x - pad, y0 - 2, z - pad, x + pad, y0 + h + 1, z + pad}, 0);
    }

    /** A fallen standing stone lying on its side, half sunk in the turf, pointing along {@code facingDeg}. */
    public static void fallen(Sculpture s, String part, double x, double y0, double z, double facingDeg, double l,
                              double w, double t, long salt) {
        Frame f = new Frame(x, y0, z, facingDeg);
        Sdf local = (u, v, ww) -> {
            double k = Math.max(0, Math.min(1, (u + l * 0.5) / l));
            double hw = w * 0.5 * (1 - 0.3 * k * k);
            double qx = Math.abs(u) - l * 0.5, qy = Math.abs(v - t * 0.15) - t * 0.5, qz = Math.abs(ww) - hw;
            double ox = Math.max(qx, 0), oy = Math.max(qy, 0), oz = Math.max(qz, 0);
            return Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0) - 0.35;
        };
        double pad = l * 0.5 + 2;
        s.add(part, Sdfs.displace(f.wrap(local), salt, 0.3, 2.0), new double[]{x - pad, y0 - 2, z - pad, x + pad, y0 + t + 1, z + pad}, 0);
    }

    /**
     * A dry-stone cairn: stacked rounded stones narrowing upward to {@code h}, base radius {@code r}. Built from
     * boulders so its outline is knobbly instead of a cone.
     */
    public static void cairn(Sculpture s, String part, double x, double y0, double z, double h, double r, long salt) {
        int layers = Math.max(2, (int) Math.round(h / 1.2));
        for (int i = 0; i < layers; i++) {
            double k = i / (double) Math.max(1, layers - 1);
            double rr = r * (1 - 0.75 * k);
            int n = i == layers - 1 ? 1 : Math.max(1, (int) Math.round(rr * 1.6));
            for (int j = 0; j < n; j++) {
                double a = (j + Rand.u(salt, i, j) * 0.6) * Math.PI * 2 / n + i;
                double off = n == 1 ? 0 : rr * 0.55;
                double sr = Math.max(0.7, rr * (n == 1 ? 0.75 : 0.5));
                Rocks.add(s, part, x + Math.cos(a) * off, y0 + 0.4 + i * h / layers, z + Math.sin(a) * off,
                        sr * 1.1, sr * 0.7, sr, salt + i * 31 + j, 0.5);
            }
        }
    }
}
