package gg.resona.zone.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Chunk-bucketed index of circular points (points of interest, waystones). Each point is stored in every chunk its
 * radius touches, so a query only looks at one bucket.
 */
public final class PointIndex<T> {

    /** Position accessor. */
    public interface Locator<T> {
        String world(T t);

        double x(T t);

        double z(T t);

        double radius(T t);
    }

    private final Map<String, Map<Long, List<T>>> buckets = new HashMap<>();
    private final int size;

    public PointIndex(Collection<T> points, Locator<T> loc) {
        for (T p : points) {
            double r = Math.max(0, loc.radius(p));
            int cx0 = (int) Math.floor((loc.x(p) - r) / 16), cx1 = (int) Math.floor((loc.x(p) + r) / 16);
            int cz0 = (int) Math.floor((loc.z(p) - r) / 16), cz1 = (int) Math.floor((loc.z(p) + r) / 16);
            Map<Long, List<T>> w = buckets.computeIfAbsent(loc.world(p), k -> new HashMap<>());
            for (int cx = cx0; cx <= cx1; cx++) {
                for (int cz = cz0; cz <= cz1; cz++) {
                    w.computeIfAbsent(ZoneIndex.chunkKey(cx, cz), k -> new ArrayList<>(2)).add(p);
                }
            }
        }
        this.size = points.size();
    }

    public static <T> PointIndex<T> of(Collection<T> points, Function<T, String> world, Function<T, Double> x,
                                       Function<T, Double> z, Function<T, Double> radius) {
        return new PointIndex<>(points, new Locator<>() {
            public String world(T t) {
                return world.apply(t);
            }

            public double x(T t) {
                return x.apply(t);
            }

            public double z(T t) {
                return z.apply(t);
            }

            public double radius(T t) {
                return radius.apply(t);
            }
        });
    }

    /** Points whose bucket covers the chunk of {@code (x, z)}; callers apply the exact range test. */
    public List<T> bucket(String world, double x, double z) {
        Map<Long, List<T>> w = buckets.get(world);
        if (w == null) return List.of();
        List<T> l = w.get(ZoneIndex.chunkKey((int) Math.floor(x / 16), (int) Math.floor(z / 16)));
        return l == null ? List.of() : l;
    }

    /** Points registered in a chunk. */
    public List<T> chunk(String world, int cx, int cz) {
        Map<Long, List<T>> w = buckets.get(world);
        if (w == null) return List.of();
        List<T> l = w.get(ZoneIndex.chunkKey(cx, cz));
        return l == null ? List.of() : l;
    }

    public int size() {
        return size;
    }
}
