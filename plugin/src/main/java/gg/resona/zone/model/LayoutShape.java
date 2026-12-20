package gg.resona.zone.model;

import java.util.random.RandomGenerator;

/**
 * A continent region of {@code world/layout.yml} as a zone shape (docs/WORLD.md §11.1): containment is the terrain
 * raster's region layer for ground regions, and the sky-island discs plus link corridors for the Fallen Belfry.
 * The geometry is precomputed by {@code gg.resona.zone.content.LayoutShapes} from the same model the chunk
 * generator uses, so zone resolution, terrain and biomes agree. Immutable and thread-safe.
 */
public final class LayoutShape implements Shape {

    /** Horizontal containment test (raster lookup or island/corridor geometry). */
    @FunctionalInterface
    public interface ColumnTest {
        boolean test(double x, double z);
    }

    /** 0..1 level-gradient position (layout {@code regions.<id>.level}). */
    @FunctionalInterface
    public interface Progress {
        double at(double x, double z);
    }

    private final String region;
    private final ColumnTest columns;
    private final Progress progress;
    private final Bounds bounds;
    private final double area;
    private final double minY;
    private final double maxY;
    /** Packed sample columns {@code (x << 32) | (z & 0xffffffff)}: dry, walkable-ish cells inside the region. */
    private final long[] samples;
    private final double centerX;
    private final double centerZ;

    public LayoutShape(String region, ColumnTest columns, Progress progress, Bounds bounds, double area,
                       double minY, double maxY, long[] samples, double centerX, double centerZ) {
        if (!(maxY > minY)) throw new IllegalArgumentException("layout shape needs min_y < max_y");
        if (samples.length == 0) throw new IllegalArgumentException("layout region '" + region + "' has no columns");
        this.region = region;
        this.columns = columns;
        this.progress = progress;
        this.bounds = bounds;
        this.area = area;
        this.minY = minY;
        this.maxY = maxY;
        this.samples = samples.clone();
        this.centerX = centerX;
        this.centerZ = centerZ;
    }

    public String region() {
        return region;
    }

    @Override
    public boolean containsColumn(double x, double z) {
        return columns.test(x, z);
    }

    @Override
    public double minY() {
        return minY;
    }

    @Override
    public double maxY() {
        return maxY;
    }

    @Override
    public Bounds bounds() {
        return bounds;
    }

    @Override
    public double area() {
        return area;
    }

    @Override
    public double progress(double x, double z) {
        return Math.clamp(progress.at(x, z), 0, 1);
    }

    @Override
    public double[] sample(RandomGenerator rng) {
        long k = samples[rng.nextInt(samples.length)];
        // Jitter inside the 4-block raster cell the sample came from; callers re-check containment.
        return new double[]{(int) (k >> 32) + rng.nextDouble() * 4, (int) k + rng.nextDouble() * 4};
    }

    @Override
    public double[] center() {
        return new double[]{centerX, centerZ};
    }

    @Override
    public String describe() {
        return "layout(" + region + ", y " + RingShape.fmt(minY) + "–" + RingShape.fmt(maxY) + ")";
    }
}
