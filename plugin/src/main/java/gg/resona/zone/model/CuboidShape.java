package gg.resona.zone.model;

import java.util.random.RandomGenerator;

/** Axis-aligned box in exact coordinates: {@code [minX, maxX) × [minY, maxY) × [minZ, maxZ)}. */
public record CuboidShape(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) implements Shape {

    public CuboidShape {
        if (!(maxX > minX) || !(maxY > minY) || !(maxZ > minZ)) throw new IllegalArgumentException("cuboid has no volume");
    }

    /** Box covering the inclusive block range {@code [x0..x1] × [y0..y1] × [z0..z1]} (corners in any order). */
    public static CuboidShape ofBlocks(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new CuboidShape(Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1),
                Math.max(x0, x1) + 1, Math.max(y0, y1) + 1, Math.max(z0, z1) + 1);
    }

    @Override
    public boolean containsColumn(double x, double z) {
        return x >= minX && x < maxX && z >= minZ && z < maxZ;
    }

    @Override
    public Bounds bounds() {
        return new Bounds(minX, minZ, maxX, maxZ);
    }

    @Override
    public double area() {
        return (maxX - minX) * (maxZ - minZ);
    }

    @Override
    public double[] sample(RandomGenerator rng) {
        return new double[]{minX + rng.nextDouble() * (maxX - minX), minZ + rng.nextDouble() * (maxZ - minZ)};
    }

    @Override
    public double[] center() {
        return new double[]{(minX + maxX) / 2, (minZ + maxZ) / 2};
    }

    @Override
    public String describe() {
        return "cuboid(" + RingShape.fmt(minX) + ", " + RingShape.fmt(minY) + ", " + RingShape.fmt(minZ) + " → "
                + RingShape.fmt(maxX) + ", " + RingShape.fmt(maxY) + ", " + RingShape.fmt(maxZ) + ")";
    }
}
