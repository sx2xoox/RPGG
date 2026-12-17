package gg.resona.zone.logic;

/**
 * Bearings for quest tracking and the HUD compass. Bearing: degrees clockwise from north (−z), 0..360.
 * Minecraft yaw: 0 = south, 90 = west, 180 = north, −90 = east.
 */
public final class Compass {

    /** The eight winds, clockwise from north. Lang keys {@code zone.compass.<id>}. */
    public static final String[] WINDS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    private Compass() {
    }

    /** Result of {@link #read}: absolute bearing, signed angle relative to the view (+ = to the right), distance. */
    public record Reading(double bearing, double relative, double distance, double dy) {
        public String wind() {
            return WINDS[wind8(bearing)];
        }
    }

    public static double bearing(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX, dz = toZ - fromZ;
        if (dx == 0 && dz == 0) return 0;
        return normalize(Math.toDegrees(Math.atan2(dx, -dz)));
    }

    /** Bearing the player is looking toward. */
    public static double yawToBearing(float yaw) {
        return normalize(yaw + 180.0);
    }

    /** Signed difference {@code target − facing} in (−180, 180]; positive means the target is to the right. */
    public static double relative(float yaw, double bearing) {
        double d = normalize(bearing - yawToBearing(yaw));
        return d > 180 ? d - 360 : d;
    }

    /** Index into {@link #WINDS}. */
    public static int wind8(double bearing) {
        return (int) Math.floor(normalize(bearing + 22.5) / 45.0) % 8;
    }

    public static Reading read(double fromX, double fromY, double fromZ, float yaw, double toX, double toY, double toZ) {
        double b = bearing(fromX, fromZ, toX, toZ);
        return new Reading(b, relative(yaw, b), Math.hypot(toX - fromX, toZ - fromZ), toY - fromY);
    }

    public static double normalize(double deg) {
        double d = deg % 360.0;
        return d < 0 ? d + 360.0 : d;
    }
}
