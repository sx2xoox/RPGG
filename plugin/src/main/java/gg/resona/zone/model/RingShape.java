package gg.resona.zone.model;

import java.util.random.RandomGenerator;

/**
 * Annulus around a center: {@code inner <= distance < outer}. {@code inner = 0} is a disc and
 * {@code outer = +∞} an unbounded ring ("everything beyond").
 */
public record RingShape(double cx, double cz, double inner, double outer, double minY, double maxY) implements Shape {

    public RingShape {
        if (inner < 0 || !(outer > inner)) throw new IllegalArgumentException("ring needs 0 <= inner < outer");
        if (!(maxY > minY)) throw new IllegalArgumentException("ring needs min_y < max_y");
    }

    @Override
    public boolean containsColumn(double x, double z) {
        double dx = x - cx, dz = z - cz;
        double d2 = dx * dx + dz * dz;
        return d2 >= inner * inner && (outer == Double.POSITIVE_INFINITY || d2 < outer * outer);
    }

    @Override
    public Bounds bounds() {
        if (outer == Double.POSITIVE_INFINITY) return Bounds.INFINITE;
        return new Bounds(cx - outer, cz - outer, cx + outer, cz + outer);
    }

    @Override
    public double area() {
        if (outer == Double.POSITIVE_INFINITY) return Double.POSITIVE_INFINITY;
        return Math.PI * (outer * outer - inner * inner);
    }

    @Override
    public double progress(double x, double z) {
        if (outer == Double.POSITIVE_INFINITY) return 1;
        double d = Math.hypot(x - cx, z - cz);
        return Math.clamp((d - inner) / (outer - inner), 0, 1);
    }

    @Override
    public double[] sample(RandomGenerator rng) {
        double o = outer == Double.POSITIVE_INFINITY ? inner + 256 : outer;
        double r = Math.sqrt(inner * inner + rng.nextDouble() * (o * o - inner * inner));
        double a = rng.nextDouble() * Math.PI * 2;
        return new double[]{cx + Math.cos(a) * r, cz + Math.sin(a) * r};
    }

    @Override
    public double[] center() {
        if (inner == 0) return new double[]{cx, cz};
        double o = outer == Double.POSITIVE_INFINITY ? inner + 32 : outer;
        // Middle of the band, due north of the center (−z).
        return new double[]{cx, cz - (inner + o) / 2};
    }

    @Override
    public String describe() {
        String o = outer == Double.POSITIVE_INFINITY ? "∞" : fmt(outer);
        return "ring(" + fmt(cx) + ", " + fmt(cz) + " r " + fmt(inner) + "–" + o + ")";
    }

    static String fmt(double v) {
        if (Double.isInfinite(v)) return v > 0 ? "∞" : "-∞";
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }
}
