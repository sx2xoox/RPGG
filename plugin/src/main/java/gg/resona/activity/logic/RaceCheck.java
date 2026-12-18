package gg.resona.activity.logic;

/**
 * Race anti-cheat checks (§6). The runner's horizontal travel is sampled once per second; a sample over the cap
 * (with a small burst allowance for knockback and slopes) disqualifies. A checkpoint reached faster than the
 * straight-line distance allows at the cap is also refused. Pure.
 */
public final class RaceCheck {

    private RaceCheck() {
    }

    /** Horizontal distance per second allowed: foot 9.5, mount 18 blocks. */
    public static double cap(boolean mounted) {
        return mounted ? 18.0 : 9.5;
    }

    /** A one-second sample is fine when under the cap plus 25% burst allowance. */
    public static boolean sampleOk(double horizontalBlocks, double seconds, boolean mounted) {
        if (seconds <= 0) return true;
        return horizontalBlocks / seconds <= cap(mounted) * 1.25;
    }

    /** Minimum plausible time (ms) to cover a straight segment at the cap. */
    public static long minSegmentMillis(double distance, boolean mounted) {
        return Math.round(Math.max(0, distance - 4) / cap(mounted) * 1000);
    }

    /** Within the ring (horizontal radius, generous vertical band). */
    public static boolean inRing(double dx, double dy, double dz, double radius) {
        return dx * dx + dz * dz <= radius * radius && Math.abs(dy) <= Math.max(4, radius);
    }

    /** mm:ss.d */
    public static String format(long ms) {
        long t = Math.max(0, ms) / 100;
        long tenths = t % 10;
        long s = (t / 10) % 60;
        long m = t / 600;
        return String.format("%d:%02d.%d", m, s, tenths);
    }
}
