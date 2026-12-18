package gg.resona.zone.build;

import gg.resona.zone.terrain.TerrainModel;

import java.util.HashMap;
import java.util.Map;

/**
 * The generated ground as plans see it, straight from {@link TerrainModel} (no chunk needed, identical to what the
 * chunk generator wrote): top solid block, water level, road and river facts per column. Caches columns; not thread-safe
 * (one instance per plan).
 */
public final class Ground {

    /** Facts about one column. */
    public record Col(int top, int water, int roadClass, double roadD, double roadHalf, int road, boolean river,
                      double riverD, double riverHalf, boolean lake, double rock) {
        public boolean wet() {
            return water != TerrainModel.NONE && water > top + 1;
        }

        /** Inside the painted road surface (generator paints roadD < roadHalf). */
        public boolean onRoad() {
            return roadClass > 0 && roadD < roadHalf;
        }
    }

    private final TerrainModel model;
    private final TerrainModel.Column scratch = new TerrainModel.Column();
    private final Map<Long, Col> cache = new HashMap<>();

    public Ground(TerrainModel model) {
        this.model = model;
    }

    public TerrainModel model() {
        return model;
    }

    public Col col(int x, int z) {
        long k = ((long) x << 32) ^ (z & 0xffffffffL);
        Col c = cache.get(k);
        if (c != null) return c;
        model.sample(x, z, scratch);
        TerrainModel.Column s = scratch;
        c = new Col(s.top(), s.water, s.roadClass, s.roadD, s.roadHalf, s.road, s.river >= 0, s.riverD, s.riverHalf,
                s.lake >= 0, s.rock);
        cache.put(k, c);
        return c;
    }

    /** Top solid block y. */
    public int top(int x, int z) {
        return col(x, z).top();
    }

    /** Water surface y (first non-water block above the column's water) or {@link TerrainModel#NONE}. */
    public int water(int x, int z) {
        return col(x, z).water();
    }

    public boolean wet(int x, int z) {
        return col(x, z).wet();
    }

    /** Lowest / highest top in a square of half-size {@code r} sampled every {@code step}. */
    public int[] range(int cx, int cz, int r, int step) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -r; dx <= r; dx += step) {
            for (int dz = -r; dz <= r; dz += step) {
                int t = top(cx + dx, cz + dz);
                lo = Math.min(lo, t);
                hi = Math.max(hi, t);
            }
        }
        return new int[]{lo, hi};
    }
}
