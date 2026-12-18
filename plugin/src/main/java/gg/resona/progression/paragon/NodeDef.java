package gg.resona.progression.paragon;

import gg.resona.stat.Stat;

import java.util.List;
import java.util.Map;

/**
 * One constellation node. {@code stats} are granted per rank. Id is {@code <x>_<y>} on the board grid.
 *
 * @param template normal/magic template key or rare id (null for start/keystone)
 * @param name     display name (rare/keystone; null otherwise, the menu names normal nodes by their stat)
 * @param keystone keystone effect (KEYSTONE only)
 * @param params   keystone parameters
 */
public record NodeDef(String id, int x, int y, NodeKind kind, String template, String name, List<String> description,
                      Map<Stat, Double> stats, int ranks, Keystone keystone, Map<String, Double> params) {

    public NodeDef {
        description = description == null ? List.of() : List.copyOf(description);
        stats = stats == null ? Map.of() : Map.copyOf(stats);
        params = params == null ? Map.of() : Map.copyOf(params);
    }

    public static String id(int x, int y) {
        return x + "_" + y;
    }

    public double param(String key) {
        return params.getOrDefault(key, 0.0);
    }

    public boolean allocatable() {
        return kind != NodeKind.START && ranks > 0;
    }
}
