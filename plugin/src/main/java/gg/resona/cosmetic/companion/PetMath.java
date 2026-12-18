package gg.resona.cosmetic.companion;

/** Pure follow math of pets (no Bukkit), unit tested. */
public final class PetMath {

    /** Farther than this from the owner (blocks): jump straight to the owner's side. */
    public static final double SNAP_DISTANCE = 12.0;

    private PetMath() {
    }

    /**
     * Point beside the owner: {@code side} to the owner's right (negative = left) and {@code forward} ahead
     * (negative = behind). Minecraft yaw: 0 faces +Z, 90 faces −X.
     *
     * @return {x, z}
     */
    public static double[] anchor(double ox, double oz, float yawDeg, double side, double forward) {
        double yaw = Math.toRadians(yawDeg);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = -fz;
        double rz = fx;
        return new double[]{ox + rx * side + fx * forward, oz + rz * side + fz * forward};
    }

    /**
     * One follow step from {@code (x,z)} toward {@code (tx,tz)}: at least {@code speed} blocks, faster when far behind
     * (35 % of the gap) so a sprinting owner is not lost.
     *
     * @return {x, z, moved distance}
     */
    public static double[] step(double x, double z, double tx, double tz, double speed) {
        double dx = tx - x;
        double dz = tz - z;
        double d = Math.hypot(dx, dz);
        if (d < 0.08) return new double[]{x, z, 0};
        double len = Math.min(d, Math.max(speed, d * 0.35));
        return new double[]{x + dx / d * len, z + dz / d * len, len};
    }

    /** Yaw (degrees) looking along {@code (dx,dz)}. */
    public static float yaw(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Hover height offset: a slow bob of ±{@code amp} blocks. */
    public static double bob(long tick, double amp) {
        return Math.sin(tick / 9.0) * amp;
    }

    /** Hop arc while moving: 0 at both ends of a hop of {@code period} ticks, {@code height} at the top. */
    public static double hop(long tick, int period, double height) {
        double t = (tick % period) / (double) period;
        return Math.sin(t * Math.PI) * height;
    }
}
