package gg.resona.dungeon.content;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Block palette of a rift theme: every role maps to weighted block strings ({@code name[states]}). Picking is driven
 * by a positional hash, so the same seed always paints the same blocks.
 */
public final class ThemeStyle {

    public record Entry(String block, int weight) {
    }

    private static final Map<StyleRole, List<Entry>> DEFAULTS = Map.of(
            StyleRole.PUZZLE, List.of(new Entry("red_terracotta", 1), new Entry("yellow_terracotta", 1),
                    new Entry("lime_terracotta", 1), new Entry("light_blue_terracotta", 1)),
            StyleRole.EXIT, List.of(new Entry("lodestone", 1)),
            StyleRole.CHEST, List.of(new Entry("chest", 1)));

    private final Map<StyleRole, List<Entry>> roles;
    private final int[] totals;
    private final boolean beamAxis;

    public ThemeStyle(Map<StyleRole, List<Entry>> roles, boolean beamAxis) {
        EnumMap<StyleRole, List<Entry>> m = new EnumMap<>(StyleRole.class);
        for (var e : DEFAULTS.entrySet()) m.put(e.getKey(), e.getValue());
        for (var e : roles.entrySet()) if (!e.getValue().isEmpty()) m.put(e.getKey(), List.copyOf(e.getValue()));
        this.roles = Collections.unmodifiableMap(m);
        this.totals = new int[StyleRole.values().length];
        for (var e : m.entrySet()) {
            int t = 0;
            for (Entry en : e.getValue()) t += Math.max(1, en.weight());
            totals[e.getKey().ordinal()] = t;
        }
        this.beamAxis = beamAxis;
    }

    public boolean has(StyleRole role) {
        return roles.containsKey(role);
    }

    public List<Entry> entries(StyleRole role) {
        return roles.getOrDefault(role, List.of());
    }

    public Map<StyleRole, List<Entry>> all() {
        return roles;
    }

    public boolean beamAxis() {
        return beamAxis;
    }

    /** Weighted pick by hash. Roles without entries return "air". */
    public String pick(StyleRole role, long hash) {
        List<Entry> list = roles.get(role);
        if (list == null || list.isEmpty()) return "air";
        if (list.size() == 1) return list.getFirst().block();
        int r = (int) Math.floorMod(hash, (long) totals[role.ordinal()]);
        for (Entry e : list) {
            r -= Math.max(1, e.weight());
            if (r < 0) return e.block();
        }
        return list.getLast().block();
    }

    /** The first entry (roles used as a single block, such as stairs). */
    public String first(StyleRole role) {
        List<Entry> list = roles.get(role);
        return list == null || list.isEmpty() ? "air" : list.getFirst().block();
    }

    /** Adds block states to a block string, merging with states it already carries. */
    public static String withState(String block, String states) {
        if (states == null || states.isEmpty()) return block;
        if (block.endsWith("]")) return block.substring(0, block.length() - 1) + "," + states + "]";
        return block + "[" + states + "]";
    }

    /** Block name without namespace or states. */
    public static String baseName(String block) {
        int b = block.indexOf('[');
        String n = b < 0 ? block : block.substring(0, b);
        int c = n.indexOf(':');
        return c < 0 ? n : n.substring(c + 1);
    }

    /** Bars and panes connect sideways; their seals need connection states. */
    public static boolean connects(String block) {
        String n = baseName(block);
        return n.endsWith("_bars") || n.endsWith("_pane");
    }
}
