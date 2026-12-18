package gg.resona.adventure.model;

/**
 * A place in the world given relative to something world builders own.
 * <ul>
 *   <li>{@link Kind#ANCHOR}: a site anchor {@code <site>.<anchor>} ({@code ZoneService.anchor}) + offset</li>
 *   <li>{@link Kind#POI}: a point of interest centre + offset</li>
 *   <li>{@link Kind#COORDS}: fixed world coordinates (offset = x, y, z)</li>
 *   <li>{@link Kind#MARKER}: admin-placed origin stored in {@code adventure/puzzle_sites.yml} + offset</li>
 * </ul>
 * {@code dy} NaN = stand on the ground of the column.
 *
 * @param fallback POI used when the anchor is missing (null = none; the admin marker is the last resort)
 */
public record SiteRef(Kind kind, String ref, double dx, double dy, double dz, String world, String fallback,
                      double fdx, double fdz) {

    public enum Kind { ANCHOR, POI, COORDS, MARKER }

    public static SiteRef marker() {
        return new SiteRef(Kind.MARKER, null, 0, Double.NaN, 0, null, null, 0, 0);
    }
}
