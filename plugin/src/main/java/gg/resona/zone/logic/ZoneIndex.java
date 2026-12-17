package gg.resona.zone.logic;

import gg.resona.zone.model.Shape;
import gg.resona.zone.model.ZoneDef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spatial index of zones. Per world, the zones whose horizontal bounds overlap a chunk are cached per chunk
 * (lazily, bounded) in resolution order, so a lookup is one hash probe plus a few exact shape tests.
 *
 * <p>Resolution order: higher {@code priority} first, then smaller area (a town inside a field wins), then id.
 * Immutable after construction except for the cache; safe to query from any thread.
 */
public final class ZoneIndex {

    public static final Comparator<ZoneDef> ORDER = Comparator.comparingInt(ZoneDef::priority).reversed()
            .thenComparingDouble(z -> z.shape().area())
            .thenComparing(ZoneDef::id);

    private static final ZoneDef[] NONE = new ZoneDef[0];

    private final Map<String, List<ZoneDef>> byWorld = new HashMap<>();
    private final Map<String, Map<Long, ZoneDef[]>> cache = new ConcurrentHashMap<>();
    private final int cacheLimit;

    /**
     * @param zones      every zone
     * @param mainWorld  world name used for zones without an explicit world
     * @param cacheLimit max cached chunks per world before the cache is reset
     */
    public ZoneIndex(Collection<ZoneDef> zones, String mainWorld, int cacheLimit) {
        this.cacheLimit = Math.max(64, cacheLimit);
        for (ZoneDef z : zones) {
            String w = z.world() == null ? mainWorld : z.world();
            byWorld.computeIfAbsent(w, k -> new ArrayList<>()).add(z);
        }
        byWorld.values().forEach(l -> l.sort(ORDER));
    }

    public static ZoneIndex empty() {
        return new ZoneIndex(List.of(), "", 64);
    }

    public static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    /** Candidate zones overlapping a chunk, in resolution order. Never null. */
    public ZoneDef[] candidates(String world, int cx, int cz) {
        List<ZoneDef> all = byWorld.get(world);
        if (all == null || all.isEmpty()) return NONE;
        Map<Long, ZoneDef[]> perWorld = cache.computeIfAbsent(world, k -> new ConcurrentHashMap<>());
        long key = chunkKey(cx, cz);
        ZoneDef[] hit = perWorld.get(key);
        if (hit != null) return hit;
        List<ZoneDef> list = new ArrayList<>(4);
        for (ZoneDef z : all) {
            if (overlaps(z.shape(), cx, cz)) list.add(z);
        }
        ZoneDef[] arr = list.isEmpty() ? NONE : list.toArray(NONE);
        if (perWorld.size() >= cacheLimit) perWorld.clear();
        perWorld.put(key, arr);
        return arr;
    }

    private static boolean overlaps(Shape s, int cx, int cz) {
        if (!s.bounds().intersectsChunk(cx, cz)) return false;
        // Rings: skip chunks lying entirely inside the hole.
        if (s instanceof gg.resona.zone.model.RingShape r && r.inner() > 0) {
            double x0 = cx * 16.0 - r.cx(), z0 = cz * 16.0 - r.cz();
            double fx = Math.max(Math.abs(x0), Math.abs(x0 + 16)), fz = Math.max(Math.abs(z0), Math.abs(z0 + 16));
            return fx * fx + fz * fz >= r.inner() * r.inner();
        }
        return true;
    }

    /** The zone at an exact position, or null. */
    public ZoneDef resolve(String world, double x, double y, double z) {
        for (ZoneDef d : candidates(world, (int) Math.floorDiv((long) Math.floor(x), 16L), (int) Math.floorDiv((long) Math.floor(z), 16L))) {
            if (d.shape().contains(x, y, z)) return d;
        }
        return null;
    }

    /** The zone owning a column regardless of height (spawn areas, level hints), or null. */
    public ZoneDef resolveColumn(String world, double x, double z) {
        for (ZoneDef d : candidates(world, (int) Math.floorDiv((long) Math.floor(x), 16L), (int) Math.floorDiv((long) Math.floor(z), 16L))) {
            if (d.shape().containsColumn(x, z)) return d;
        }
        return null;
    }

    /** Every zone containing the position, in resolution order (admin diagnostics). */
    public List<ZoneDef> stack(String world, double x, double y, double z) {
        List<ZoneDef> out = new ArrayList<>();
        for (ZoneDef d : candidates(world, (int) Math.floorDiv((long) Math.floor(x), 16L), (int) Math.floorDiv((long) Math.floor(z), 16L))) {
            if (d.shape().contains(x, y, z)) out.add(d);
        }
        return out;
    }

    /** Whether any candidate of the chunk is not enterable (positions there are checked without throttling). */
    public boolean nearBorder(String world, int cx, int cz) {
        for (ZoneDef d : candidates(world, cx, cz)) {
            if (!d.rules().enterable()) return true;
        }
        return false;
    }

    public List<ZoneDef> zones(String world) {
        return List.copyOf(byWorld.getOrDefault(world, List.of()));
    }

    public int cachedChunks() {
        return cache.values().stream().mapToInt(Map::size).sum();
    }
}
