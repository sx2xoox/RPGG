package gg.resona.npc.model;

/**
 * Where an NPC stands.
 *
 * <ul>
 *   <li>{@link Kind#ANCHOR}: a hub anchor ({@code ZoneService.anchor}); yaw from the anchor unless given. A
 *       3-axis offset places the NPC exactly; a horizontal offset ({@code y} NaN) stands it on the ground
 *       near anchor + offset.</li>
 *   <li>{@link Kind#WAYSTONE} / {@link Kind#POI}: the column of a shrine or landmark centre plus a horizontal
 *       offset, standing on the ground; faces the reference point unless a yaw is given.</li>
 *   <li>{@link Kind#COORDS}: fixed coordinates; {@code y} NaN = stand on the ground of that column.</li>
 * </ul>
 *
 * @param ref   anchor, waystone or POI id (null for coordinates)
 * @param world world name for coordinates, null = main world
 * @param yaw   NaN = default facing for the kind
 */
public record Placement(Kind kind, String ref, String world, double x, double y, double z, float yaw) {

    public enum Kind { ANCHOR, WAYSTONE, POI, COORDS }

    public boolean hasYaw() {
        return !Float.isNaN(yaw);
    }

    public boolean groundSnap() {
        return kind == Kind.WAYSTONE || kind == Kind.POI || Double.isNaN(y);
    }
}
