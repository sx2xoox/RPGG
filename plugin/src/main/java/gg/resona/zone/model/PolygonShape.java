package gg.resona.zone.model;

import java.util.Arrays;
import java.util.random.RandomGenerator;

/**
 * Simple polygon prism: vertices {@code (xs[i], zs[i])} in order (either winding), extruded over {@code [minY, maxY)}.
 * Containment uses the even-odd rule; points exactly on an edge may fall on either side.
 */
public record PolygonShape(double[] xs, double[] zs, double minY, double maxY) implements Shape {

    public PolygonShape {
        if (xs.length != zs.length || xs.length < 3) throw new IllegalArgumentException("polygon needs at least 3 points");
        if (!(maxY > minY)) throw new IllegalArgumentException("polygon needs min_y < max_y");
        xs = xs.clone();
        zs = zs.clone();
        if (Math.abs(signedArea(xs, zs)) < 1e-9) throw new IllegalArgumentException("polygon has no area");
    }

    @Override
    public boolean containsColumn(double x, double z) {
        boolean inside = false;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            double zi = zs[i], zj = zs[j];
            if ((zi > z) != (zj > z)) {
                double xCross = xs[j] + (z - zj) * (xs[i] - xs[j]) / (zi - zj);
                if (x < xCross) inside = !inside;
            }
        }
        return inside;
    }

    @Override
    public Bounds bounds() {
        return new Bounds(Arrays.stream(xs).min().orElseThrow(), Arrays.stream(zs).min().orElseThrow(),
                Arrays.stream(xs).max().orElseThrow(), Arrays.stream(zs).max().orElseThrow());
    }

    @Override
    public double area() {
        return Math.abs(signedArea(xs, zs));
    }

    private static double signedArea(double[] xs, double[] zs) {
        double a = 0;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) a += (xs[j] * zs[i]) - (xs[i] * zs[j]);
        return a / 2;
    }

    @Override
    public double[] sample(RandomGenerator rng) {
        Bounds b = bounds();
        for (int i = 0; i < 32; i++) {
            double x = b.minX() + rng.nextDouble() * (b.maxX() - b.minX());
            double z = b.minZ() + rng.nextDouble() * (b.maxZ() - b.minZ());
            if (containsColumn(x, z)) return new double[]{x, z};
        }
        return center();
    }

    @Override
    public double[] center() {
        // Area centroid; falls back to the first vertex nudged inward when the centroid lies outside (concave shapes).
        double a = signedArea(xs, zs), cx = 0, cz = 0;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            double f = xs[j] * zs[i] - xs[i] * zs[j];
            cx += (xs[j] + xs[i]) * f;
            cz += (zs[j] + zs[i]) * f;
        }
        cx /= 6 * a;
        cz /= 6 * a;
        if (containsColumn(cx, cz)) return new double[]{cx, cz};
        Bounds b = bounds();
        for (int step = 1; step <= 64; step++) {
            for (int k = 0; k < xs.length; k++) {
                double px = xs[k] + (cx - xs[k]) * step / 64.0, pz = zs[k] + (cz - zs[k]) * step / 64.0;
                if (containsColumn(px, pz)) return new double[]{px, pz};
            }
        }
        return new double[]{(b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2};
    }

    @Override
    public String describe() {
        return "polygon(" + xs.length + " points, y " + RingShape.fmt(minY) + "–" + RingShape.fmt(maxY) + ")";
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PolygonShape p && Arrays.equals(xs, p.xs) && Arrays.equals(zs, p.zs) && minY == p.minY && maxY == p.maxY;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(xs) * 31 + Arrays.hashCode(zs);
    }

    @Override
    public String toString() {
        return describe();
    }
}
