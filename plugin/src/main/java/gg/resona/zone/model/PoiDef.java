package gg.resona.zone.model;

import java.util.List;

/**
 * Point of interest ({@code content/points_of_interest}): a named landmark discovered by walking within
 * {@code radius} blocks (horizontal; vertical tolerance {@code height} when {@code y} is given).
 *
 * @param y      NaN when only the column matters
 * @param codex  codex lore entry id unlocked on discovery (owned by the progression module), or null
 * @param hidden secret landmark: not shown as a compass/map marker before discovery
 */
public record PoiDef(String id, String name, String zone, String world, double x, double y, double z, double radius,
                     double height, String codex, long discoveryXp, boolean hidden, List<String> description) {

    public PoiDef {
        description = List.copyOf(description);
    }

    public boolean inRange(double px, double py, double pz) {
        double dx = px - x, dz = pz - z;
        if (dx * dx + dz * dz > radius * radius) return false;
        return Double.isNaN(y) || Math.abs(py - y) <= height;
    }
}
