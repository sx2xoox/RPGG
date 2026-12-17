package gg.resona.hud.layout;

/**
 * Compass ribbon math (pure). Bearings are degrees clockwise from north (−z), 0..360; the player's facing bearing
 * is {@code yaw + 180}. The ribbon maps angle to pixels at {@code pxPerDegree} and is quantised as a whole: the
 * facing is rounded to a pixel offset first and every mark is placed from the same offset, so the ribbon moves in
 * rigid 1 px steps (no mark jitters against its neighbours).
 */
public final class CompassRibbon {

    /** What a tick at a given bearing shows. */
    public enum TickKind { NORTH, EAST, SOUTH, WEST, MAJOR, MINOR }

    private final double pxPerDegree;
    private final int period;      // pixels for 360°
    private final int lo;
    private final int hi;

    /**
     * @param lo first pixel column (relative to the screen centre) marks may cover
     * @param hi last pixel column marks may cover
     */
    public CompassRibbon(double pxPerDegree, int lo, int hi) {
        if (!(pxPerDegree > 0)) throw new IllegalArgumentException("pxPerDegree must be > 0");
        this.pxPerDegree = pxPerDegree;
        this.period = (int) Math.round(360 * pxPerDegree);
        this.lo = lo;
        this.hi = hi;
    }

    public int lo() {
        return lo;
    }

    public int hi() {
        return hi;
    }

    /** Facing bearing from a Minecraft yaw (0 = south, 90 = west, 180 = north, −90 = east). */
    public static double facing(float yaw) {
        return normalize(yaw + 180.0);
    }

    public static double normalize(double deg) {
        double d = deg % 360.0;
        return d < 0 ? d + 360.0 : d;
    }

    /** Bearing from one column to another. */
    public static double bearing(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX, dz = toZ - fromZ;
        if (dx == 0 && dz == 0) return 0;
        return normalize(Math.toDegrees(Math.atan2(dx, -dz)));
    }

    /** Pixel offset of the ribbon for a facing bearing (0 ≤ offset < 360 × pxPerDegree). */
    public int offset(double facingBearing) {
        int o = (int) Math.round(normalize(facingBearing) * pxPerDegree);
        return Math.floorMod(o, period);
    }

    /** Signed pixel position of a bearing on the ribbon for a ribbon offset, centre = 0, in (−period/2, period/2]. */
    public int position(double bearing, int offset) {
        int x = (int) Math.round(normalize(bearing) * pxPerDegree) - offset;
        x = Math.floorMod(x, period);
        if (x > period / 2) x -= period;
        return x;
    }

    /** True when a mark of {@code pixelWidth} centred at x lies completely inside the readable span. */
    public boolean fits(int x, int pixelWidth) {
        int left = x - pixelWidth / 2;
        return left >= lo && left + pixelWidth - 1 <= hi;
    }

    /** Left edge of a mark of {@code pixelWidth} centred at x. */
    public static int leftOf(int x, int pixelWidth) {
        return x - pixelWidth / 2;
    }

    /** Tick kind at a bearing that is a multiple of the tick step: cardinal letters, 45° majors, else minor. */
    public static TickKind kind(int bearing) {
        int b = Math.floorMod(bearing, 360);
        return switch (b) {
            case 0 -> TickKind.NORTH;
            case 90 -> TickKind.EAST;
            case 180 -> TickKind.SOUTH;
            case 270 -> TickKind.WEST;
            default -> b % 45 == 0 ? TickKind.MAJOR : TickKind.MINOR;
        };
    }

    /** Where a target marker goes. */
    public enum Side { ON_RIBBON, LEFT_EDGE, RIGHT_EDGE }

    /**
     * Side for a target at ribbon position x drawn with {@code pixelWidth}: on the ribbon when it fits, otherwise
     * pinned to the edge it is closer to (negative = left).
     */
    public Side side(int x, int pixelWidth) {
        if (fits(x, pixelWidth)) return Side.ON_RIBBON;
        return x < 0 ? Side.LEFT_EDGE : Side.RIGHT_EDGE;
    }
}
