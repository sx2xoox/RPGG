package gg.resona.adventure.logic;

/**
 * Compass words for treasure clues. World axes: x east, z south (north = -z). Pure.
 */
public final class Bearing {

    /** Eight compass point ids, clockwise from north. */
    public static final String[] POINTS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    private Bearing() {
    }

    /** Compass point of the vector (dx, dz) from a reference; "here" when shorter than 2 blocks. */
    public static String point(double dx, double dz) {
        if (dx * dx + dz * dz < 4) return "here";
        double deg = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = north, 90 = east
        if (deg < 0) deg += 360;
        int i = (int) Math.round(deg / 45.0) % 8;
        return POINTS[i];
    }

    /** Distance rounded like a person would say it: 5s under 30, 10s under 150, 50s beyond. */
    public static int roughSteps(double blocks) {
        double b = Math.max(0, blocks);
        if (b < 30) return (int) Math.max(5, Math.round(b / 5) * 5);
        if (b < 150) return (int) Math.round(b / 10) * 10;
        return (int) Math.round(b / 50) * 50;
    }
}
