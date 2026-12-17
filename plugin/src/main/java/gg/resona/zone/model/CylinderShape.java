package gg.resona.zone.model;

import java.util.random.RandomGenerator;

/** Vertical cylinder: horizontal distance to {@code (cx, cz)} below {@code radius}, height {@code [minY, maxY)}. */
public record CylinderShape(double cx, double cz, double radius, double minY, double maxY) implements Shape {

    public CylinderShape {
        if (!(radius > 0)) throw new IllegalArgumentException("cylinder radius must be positive");
        if (!(maxY > minY)) throw new IllegalArgumentException("cylinder needs min_y < max_y");
    }

    @Override
    public boolean containsColumn(double x, double z) {
        double dx = x - cx, dz = z - cz;
        return dx * dx + dz * dz < radius * radius;
    }

    @Override
    public Bounds bounds() {
        return new Bounds(cx - radius, cz - radius, cx + radius, cz + radius);
    }

    @Override
    public double area() {
        return Math.PI * radius * radius;
    }

    @Override
    public double progress(double x, double z) {
        return Math.clamp(Math.hypot(x - cx, z - cz) / radius, 0, 1);
    }

    @Override
    public double[] sample(RandomGenerator rng) {
        double r = Math.sqrt(rng.nextDouble()) * radius;
        double a = rng.nextDouble() * Math.PI * 2;
        return new double[]{cx + Math.cos(a) * r, cz + Math.sin(a) * r};
    }

    @Override
    public double[] center() {
        return new double[]{cx, cz};
    }

    @Override
    public String describe() {
        return "cylinder(" + RingShape.fmt(cx) + ", " + RingShape.fmt(cz) + " r " + RingShape.fmt(radius)
                + ", y " + RingShape.fmt(minY) + "–" + RingShape.fmt(maxY) + ")";
    }
}
