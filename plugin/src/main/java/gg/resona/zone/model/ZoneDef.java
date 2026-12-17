package gg.resona.zone.model;

import java.util.List;

/**
 * A zone definition ({@code content/zones}).
 *
 * @param world      world name, or null for the main RPG world
 * @param priority   higher wins where zones overlap; ties go to the smaller area, then the id
 * @param levelMin   0 when the zone has no level range (towns)
 * @param color      palette name for the zone name
 * @param aliases    extra ids accepted by lookups (e.g. the short ids used by spawn groups)
 * @param palette    waystone shrine palette for shrines in this zone
 */
public record ZoneDef(String id, String name, String subtitle, ZoneType type, int levelMin, int levelMax, String world,
                      int priority, Shape shape, ZoneRules rules, TitleStyle title, long discoveryXp, String color,
                      List<String> aliases, ShrinePalette palette, List<String> description) {

    public ZoneDef {
        aliases = List.copyOf(aliases);
        description = List.copyOf(description);
    }

    public boolean hasLevel() {
        return levelMin > 0;
    }

    /** Suggested level at a column: the level range interpolated across the shape (ring: inner → outer). */
    public int levelAt(double x, double z) {
        if (!hasLevel()) return 0;
        return (int) Math.round(levelMin + (levelMax - levelMin) * shape.progress(x, z));
    }
}
