package gg.resona.npc.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Spatial index of NPC positions per world: square cells of {@link #CELL} blocks. Lookups for "NPCs within r of a
 * point" touch only the cells the circle overlaps, so marker sweeps stay linear in the number of players.
 *
 * @param <T> what is stored (NPC handles)
 */
public final class NpcGrid<T> {

    public static final int CELL = 32;

    public record Entry<T>(T value, double x, double y, double z) {
    }

    private final Map<String, Map<Long, List<Entry<T>>>> worlds = new HashMap<>();

    static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xffffffffL);
    }

    static int cell(double v) {
        return Math.floorDiv((int) Math.floor(v), CELL);
    }

    public void clear() {
        worlds.clear();
    }

    public void put(String world, T value, double x, double y, double z) {
        worlds.computeIfAbsent(world, w -> new HashMap<>())
                .computeIfAbsent(key(cell(x), cell(z)), k -> new ArrayList<>())
                .add(new Entry<>(value, x, y, z));
    }

    /** Entries within {@code radius} (3D) of the point. */
    public List<Entry<T>> near(String world, double x, double y, double z, double radius) {
        Map<Long, List<Entry<T>>> cells = worlds.get(world);
        if (cells == null) return List.of();
        List<Entry<T>> out = new ArrayList<>();
        double r2 = radius * radius;
        int x0 = cell(x - radius), x1 = cell(x + radius), z0 = cell(z - radius), z1 = cell(z + radius);
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                List<Entry<T>> list = cells.get(key(cx, cz));
                if (list == null) continue;
                for (Entry<T> e : list) {
                    double dx = e.x - x, dy = e.y - y, dz = e.z - z;
                    if (dx * dx + dy * dy + dz * dz <= r2) out.add(e);
                }
            }
        }
        return out;
    }

    public int size() {
        int n = 0;
        for (Map<Long, List<Entry<T>>> m : worlds.values()) for (List<Entry<T>> l : m.values()) n += l.size();
        return n;
    }
}
