package gg.resona.mob.logic;

/**
 * Launch velocity for a mob leap that lands at a given offset after a given number of ticks, using the vanilla
 * living-entity air physics: per tick, position += velocity, then vertical velocity = (vy − 0.08) × 0.98 and
 * horizontal velocity × 0.91.
 */
public final class LeapArc {
    private LeapArc() {
    }

    public static final double GRAVITY = 0.08;
    public static final double DRAG_Y = 0.98;
    public static final double DRAG_XZ = 0.91;

    /** Horizontal speed covering {@code distance} in {@code ticks} with air drag. */
    public static double horizontalSpeed(double distance, int ticks) {
        if (ticks <= 0) return 0;
        double sum = (1 - Math.pow(DRAG_XZ, ticks)) / (1 - DRAG_XZ);
        return distance / sum;
    }

    /** Height reached after {@code ticks} for initial vertical speed {@code vy}. */
    public static double heightAfter(double vy, int ticks) {
        double y = 0;
        double v = vy;
        for (int i = 0; i < ticks; i++) {
            y += v;
            v = (v - GRAVITY) * DRAG_Y;
        }
        return y;
    }

    /** Initial vertical speed so the mob is {@code dy} higher after {@code ticks} (bisection, ±0.01 block). */
    public static double verticalSpeed(double dy, int ticks) {
        if (ticks <= 0) return 0;
        double lo = -2, hi = 4;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2;
            if (heightAfter(mid, ticks) < dy) lo = mid;
            else hi = mid;
        }
        return (lo + hi) / 2;
    }
}
