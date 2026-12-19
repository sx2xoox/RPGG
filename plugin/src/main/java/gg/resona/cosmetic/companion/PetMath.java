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

    /** Hover pets bob ±this many blocks around their hover height (display transform, client-interpolated). */
    public static final double BOB_AMPLITUDE = 0.12;
    /** Ticks from the top of a bob to the bottom (a full bob is twice this, about 2.8 s). */
    public static final int BOB_HALF_TICKS = 28;

    /**
     * Whether a pet's entity needs a teleport this follow tick: it moved, its height changed (owner climbed, ground
     * changed) or it turned. Bobbing and breathing are transforms and never count, so a pet beside a still owner sends
     * no movement packets.
     */
    public static boolean needsTeleport(double movedDist, double dy, float dYaw) {
        float turn = dYaw % 360;
        if (turn >= 180) turn -= 360;
        if (turn < -180) turn += 360;
        return movedDist > 0.02 || Math.abs(dy) > 0.01 || Math.abs(turn) > 2;
    }

    /** Hop arc while moving: 0 at both ends of a hop of {@code period} ticks, {@code height} at the top. */
    public static double hop(long tick, int period, double height) {
        double t = (tick % period) / (double) period;
        return Math.sin(t * Math.PI) * height;
    }
}
