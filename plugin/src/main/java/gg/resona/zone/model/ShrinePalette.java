package gg.resona.zone.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Block palette of a waystone shrine, by role. Values are Bukkit {@code Material} names. A zone's palette is merged
 * over {@link #DEFAULT}, so YAML may name only the roles it changes.
 */
public record ShrinePalette(Map<String, String> blocks) {

    /** Roles in build order. Slab roles must be slabs, {@code lantern} a lantern. */
    public static final List<String> ROLES = List.of("foundation", "apron", "floor", "edge", "corner", "pillar", "light",
            "pedestal", "core", "crown", "beam", "cap", "lantern");

    public static final ShrinePalette DEFAULT = new ShrinePalette(Map.ofEntries(
            Map.entry("foundation", "STONE_BRICKS"),
            Map.entry("apron", "STONE_BRICK_SLAB"),
            Map.entry("floor", "POLISHED_ANDESITE"),
            Map.entry("edge", "STONE_BRICKS"),
            Map.entry("corner", "CHISELED_STONE_BRICKS"),
            Map.entry("pillar", "STONE_BRICK_WALL"),
            Map.entry("light", "SEA_LANTERN"),
            Map.entry("pedestal", "CHISELED_STONE_BRICKS"),
            Map.entry("core", "AMETHYST_BLOCK"),
            Map.entry("crown", "AMETHYST_CLUSTER"),
            Map.entry("beam", "STONE_BRICK_SLAB"),
            Map.entry("cap", "CHISELED_STONE_BRICKS"),
            Map.entry("lantern", "LANTERN")));

    public ShrinePalette {
        blocks = Map.copyOf(blocks);
    }

    public String get(String role) {
        String v = blocks.get(role);
        return v != null ? v : DEFAULT.blocks.get(role);
    }

    /** This palette with {@code overrides} applied. */
    public ShrinePalette with(Map<String, String> overrides) {
        Map<String, String> m = new LinkedHashMap<>(blocks);
        m.putAll(overrides);
        return new ShrinePalette(m);
    }
}
