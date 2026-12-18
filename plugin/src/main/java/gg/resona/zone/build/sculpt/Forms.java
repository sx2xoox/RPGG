package gg.resona.zone.build.sculpt;

/**
 * Figure-sculpting forms beyond the primitives in {@link Sdfs}: oriented ellipsoids (torsos, hands, muscles), tori
 * (belts, rings), draped cloth sheets swept along a curve with folds (cloaks, banners, robes) and faceted crystals.
 * All fields are in whatever coordinates the caller works in (usually a {@link Frame}'s local u, v, w) and are pure.
 */
public final class Forms {

    private Forms() {
    }

    /** Unit vector. */
    public static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }

    /**
     * Ellipsoid centred at {@code c} with semi-axis {@code ra} along unit {@code a}, {@code rb} along {@code b} (made
     * orthogonal to a) and {@code rc} along a × b.
     */
    public static Sdf ellipsoid(double[] c, double[] a, double ra, double[] b0, double rb, double rc) {
        double k = a[0] * b0[0] + a[1] * b0[1] + a[2] * b0[2];
        double[] b = unit(b0[0] - a[0] * k, b0[1] - a[1] * k, b0[2] - a[2] * k);
        double[] cc = {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
        double m = Math.min(ra, Math.min(rb, rc));
        return (x, y, z) -> {
            double px = x - c[0], py = y - c[1], pz = z - c[2];
            double ea = (px * a[0] + py * a[1] + pz * a[2]) / ra;
            double eb = (px * b[0] + py * b[1] + pz * b[2]) / rb;
            double ec = (px * cc[0] + py * cc[1] + pz * cc[2]) / rc;
            return (Math.sqrt(ea * ea + eb * eb + ec * ec) - 1) * m;
        };
    }

    /** Torus round unit axis {@code a} through {@code c}: ring radius {@code R}, tube radius {@code r}. */
    public static Sdf torus(double[] c, double[] a, double R, double r) {
        return (x, y, z) -> {
            double px = x - c[0], py = y - c[1], pz = z - c[2];
            double h = px * a[0] + py * a[1] + pz * a[2];
            double qx = px - a[0] * h, qy = py - a[1] * h, qz = pz - a[2] * h;
            double q = Math.sqrt(qx * qx + qy * qy + qz * qz) - R;
            return Math.sqrt(q * q + h * h) - r;
        };
    }

    /**
     * A faceted crystal (hexagonal bipyramid prism) from {@code a} to {@code b}: the middle {@code body} fraction is a
     * hexagonal prism of circumradius {@code r}, both ends taper to points. Rotated {@code twist} radians round its axis.
     */
    public static Sdf crystal(double[] a, double[] b, double r, double body, double twist) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double[] ax = {dx / len, dy / len, dz / len};
        double[] ref = Math.abs(ax[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
        double k = ref[0] * ax[0] + ref[1] * ax[1] + ref[2] * ax[2];
        double[] e1 = unit(ref[0] - ax[0] * k, ref[1] - ax[1] * k, ref[2] - ax[2] * k);
        double[] e2 = {ax[1] * e1[2] - ax[2] * e1[1], ax[2] * e1[0] - ax[0] * e1[2], ax[0] * e1[1] - ax[1] * e1[0]};
        double half = len / 2, flat = half * body;
        double[] mid = {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2};
        return (x, y, z) -> {
            double px = x - mid[0], py = y - mid[1], pz = z - mid[2];
            double h = px * ax[0] + py * ax[1] + pz * ax[2];
            double s = px * e1[0] + py * e1[1] + pz * e1[2], t = px * e2[0] + py * e2[1] + pz * e2[2];
            double ang = Math.atan2(t, s) + twist, rad = Math.hypot(s, t);
            // hexagon: distance to the nearest of six faces at apothem
            double sector = Math.PI / 3;
            double local = ang - sector * Math.floor(ang / sector + 0.5);
            double hex = rad * Math.cos(local);
            double ah = Math.abs(h);
            double taper = ah <= flat ? 1 : Math.max(0, 1 - (ah - flat) / (half - flat));
            double apothem = r * Math.cos(Math.PI / 6) * taper;
            double side = (hex - apothem) * (ah <= flat ? 1 : 0.7);
            return Math.max(side, ah - half);
        };
    }

    /**
     * A draped cloth sheet: its spine is a polyline in the (u, v) plane ({@code curve} = u0, v0, u1, v1, ...) swept
     * along w. Per curve point: half width {@code width}, centre offset {@code centre} along w, {@code wrap} (how far
     * the edges curl toward the side the spine's normal faces away from, e.g. round a body) and fold amplitude
     * {@code fold}; folds are sine ridges across the width with wavelength {@code wave}. {@code thick} is the cloth
     * thickness. The field is first-order corrected for the fold slope so steep folds keep their thickness.
     *
     * <p>Use {@link #drapeAt} to read back the sheet parameters of a point (for hems and trims in a skin).
     */
    public static Drape drape(double[] curve, double[] width, double[] centre, double[] wrap, double[] fold, double wave,
                              double thick, double phase) {
        return new Drape(curve, width, centre, wrap, fold, wave, thick, phase, null);
    }

    /**
     * A draped sheet that is solid on its normal side: from the outer cloth surface it fills {@code fill[t]} blocks
     * toward the spine normal (e.g. a mantle filled in to the body it hangs on, so it has volume seen from the side).
     */
    public static Drape drape(double[] curve, double[] width, double[] centre, double[] wrap, double[] fold, double wave,
                              double thick, double phase, double[] fill) {
        return new Drape(curve, width, centre, wrap, fold, wave, thick, phase, fill);
    }

    /**
     * Rounded solid triangle a, b, c (each {x, y, z}) with radius {@code r}: webs between limbs, drapery stretched
     * between two points of support.
     */
    public static Sdf triangle(double[] a, double[] b, double[] c, double r) {
        double[] ba = sub(b, a), cb = sub(c, b), ac = sub(a, c);
        double[] nor = cross(ba, ac);
        double[] e0 = cross(ba, nor), e1 = cross(cb, nor), e2 = cross(ac, nor);
        double dba = dot(ba, ba), dcb = dot(cb, cb), dac = dot(ac, ac), dn = dot(nor, nor);
        return (x, y, z) -> {
            double[] p = {x, y, z};
            double[] pa = sub(p, a), pb = sub(p, b), pc = sub(p, c);
            double sgn = Math.signum(dot(e0, pa)) + Math.signum(dot(e1, pb)) + Math.signum(dot(e2, pc));
            double d2;
            if (sgn < 2) {
                d2 = Math.min(Math.min(seg2(ba, pa, dba), seg2(cb, pb, dcb)), seg2(ac, pc, dac));
            } else {
                double k = dot(nor, pa);
                d2 = k * k / dn;
            }
            return Math.sqrt(d2) - r;
        };
    }

    private static double seg2(double[] e, double[] p, double ee) {
        double t = Math.max(0, Math.min(1, dot(e, p) / ee));
        double dx = e[0] * t - p[0], dy = e[1] * t - p[1], dz = e[2] * t - p[2];
        return dx * dx + dy * dy + dz * dz;
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    /** Sheet coordinates of a point: t (0 at the first curve point .. 1 at the last), s = w across (−1 .. 1). */
    public record SheetPoint(double t, double s, double normal) {
    }

    /** See {@link #drape}. */
    public static final class Drape implements Sdf {
        private final double[] cu, cv, len, width, centre, wrap, fold, fill;
        private final double total, wave, thick, phase;

        Drape(double[] curve, double[] width, double[] centre, double[] wrap, double[] fold, double wave, double thick,
              double phase, double[] fill) {
            this.fill = fill;
            int n = curve.length / 2;
            cu = new double[n];
            cv = new double[n];
            len = new double[n];
            for (int i = 0; i < n; i++) {
                cu[i] = curve[2 * i];
                cv[i] = curve[2 * i + 1];
                if (i > 0) len[i] = len[i - 1] + Math.hypot(cu[i] - cu[i - 1], cv[i] - cv[i - 1]);
            }
            total = len[n - 1];
            this.width = width;
            this.centre = centre;
            this.wrap = wrap;
            this.fold = fold;
            this.wave = wave;
            this.thick = thick;
            this.phase = phase;
        }

        private double at(double[] a, double t) {
            double f = t * (a.length - 1);
            int i = (int) Math.floor(f);
            if (i >= a.length - 1) return a[a.length - 1];
            if (i < 0) return a[0];
            double r = f - i;
            r = r * r * (3 - 2 * r);
            return a[i] + (a[i + 1] - a[i]) * r;
        }

        /** Nearest spine point: {t, signed normal distance, along-overshoot}. */
        private double[] spine(double u, double v) {
            double best = Double.MAX_VALUE, bt = 0, bn = 0, over = 0;
            for (int i = 1; i < cu.length; i++) {
                double ax = cu[i - 1], ay = cv[i - 1], dx = cu[i] - ax, dy = cv[i] - ay;
                double l2 = dx * dx + dy * dy;
                double s = ((u - ax) * dx + (v - ay) * dy) / l2;
                double sc = Math.max(0, Math.min(1, s));
                double px = ax + dx * sc, py = ay + dy * sc;
                double d = Math.hypot(u - px, v - py);
                if (d < best) {
                    best = d;
                    double l = Math.sqrt(l2);
                    // normal = spine direction rotated +90° (u, v) -> (-v, u)
                    double nx = -dy / l, ny = dx / l;
                    bn = (u - px) * nx + (v - py) * ny;
                    bt = (len[i - 1] + sc * l) / total;
                    over = (i == 1 && s < 0) ? -s * l : (i == cu.length - 1 && s > 1) ? (s - 1) * l : 0;
                }
            }
            return new double[]{bt, bn, over};
        }

        private double offset(double t, double w, double[] slope) {
            double W = at(width, t), c = at(centre, t);
            double s = (w - c) / W;
            double wr = at(wrap, t), fa = at(fold, t);
            double k = 2 * Math.PI / wave;
            double arg = k * (w - c) + phase * t * 6.0 + 1.3 * Math.sin(t * 5.0 + phase);
            if (slope != null) slope[0] = -2 * wr * s / W + fa * k * Math.cos(arg);
            return -wr * s * s + fa * Math.sin(arg);
        }

        @Override
        public double d(double u, double v, double w) {
            double[] sp = spine(u, v);
            double t = sp[0];
            double[] slope = new double[1];
            double off = offset(t, w, slope);
            double x = sp[1] - off;
            double inner = fill == null ? thick / 2 : thick / 2 + at(fill, t);
            double sheet = Math.max(-thick / 2 - x, x - inner) / Math.sqrt(1 + slope[0] * slope[0]);
            double edge = Math.abs(w - at(centre, t)) - at(width, t);
            return Math.max(Math.max(sheet, edge), sp[2] - 0.01);
        }

        /** Where a point lies on the sheet. */
        public SheetPoint at(double u, double v, double w) {
            double[] sp = spine(u, v);
            double W = at(width, sp[0]);
            return new SheetPoint(sp[0], (w - at(centre, sp[0])) / W, sp[1] - offset(sp[0], w, null));
        }
    }

    /** Convenience: the {@link Drape#at} read-back as a static call. */
    public static SheetPoint drapeAt(Drape d, double u, double v, double w) {
        return d.at(u, v, w);
    }
}
