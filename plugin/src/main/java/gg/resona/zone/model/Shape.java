package gg.resona.zone.model;

import java.util.random.RandomGenerator;

/**
 * Zone geometry in world coordinates. Horizontal containment is evaluated on the exact (double) position;
 * the vertical range is half-open {@code [minY, maxY)} so a YAML block range {@code [y0, y1]} maps to
 * {@code [y0, y1 + 1)}. Implementations are immutable and thread-safe.
 */
public sealed interface Shape permits RingShape, CuboidShape, CylinderShape, PolygonShape, LayoutShape {

    /** Horizontal containment (ignores height). */
    boolean containsColumn(double x, double z);

    double minY();

    double maxY();

    default boolean contains(double x, double y, double z) {
        return y >= minY() && y < maxY() && containsColumn(x, z);
    }

    /** Horizontal bounding box. May be infinite for unbounded rings. */
    Bounds bounds();

    /** Horizontal area in blocks²; {@link Double#POSITIVE_INFINITY} for unbounded shapes. */
    double area();

    /**
     * 0..1 position inside the shape used to interpolate a zone's level range (ring: inner → outer edge).
     * Shapes without a natural gradient return 0.5.
     */
    default double progress(double x, double z) {
        return 0.5;
    }

    /** A uniformly distributed random column {x, z}, best effort; callers re-check containment. */
    double[] sample(RandomGenerator rng);

    /** A representative column {x, z} inside the shape (admin teleport, map markers). */
    double[] center();

    /** Short human-readable description for admin output. */
    String describe();

    /** Axis-aligned horizontal bounds. */
    record Bounds(double minX, double minZ, double maxX, double maxZ) {

        public static final Bounds INFINITE = new Bounds(Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY,
                Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);

        /** Whether the box overlaps chunk {@code (cx, cz)} (16×16 blocks starting at cx·16, cz·16). */
        public boolean intersectsChunk(int cx, int cz) {
            double x0 = cx * 16.0, z0 = cz * 16.0;
            return maxX > x0 && minX < x0 + 16 && maxZ > z0 && minZ < z0 + 16;
        }

        public boolean finite() {
            return Double.isFinite(minX) && Double.isFinite(minZ) && Double.isFinite(maxX) && Double.isFinite(maxZ);
        }
    }
}
