package gg.resona.npc.logic;

/** Head-tracking math (degrees, Minecraft convention: yaw 0 = +z / south, 90 = -x / west; pitch + = down). */
public final class LookMath {

    private LookMath() {
    }

    /** Yaw that looks from (x, z) toward (tx, tz). */
    public static float yawTo(double x, double z, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
    }

    /** Pitch that looks from eye height ey toward target eye height ty at horizontal distance. */
    public static float pitchTo(double ey, double ty, double horizontal) {
        return (float) -Math.toDegrees(Math.atan2(ty - ey, Math.max(1e-6, horizontal)));
    }

    /** Wraps to (-180, 180]. */
    public static float wrap(float deg) {
        float d = deg % 360f;
        if (d > 180f) d -= 360f;
        if (d <= -180f) d += 360f;
        return d;
    }

    /** Moves {@code from} toward {@code to} by at most {@code maxStep} degrees along the shorter arc. */
    public static float step(float from, float to, float maxStep) {
        float diff = wrap(to - from);
        if (Math.abs(diff) <= maxStep) return wrap(to);
        return wrap(from + Math.copySign(maxStep, diff));
    }

    /** Limits a head yaw to {@code limit} degrees either side of the body yaw. */
    public static float clampAround(float yaw, float center, float limit) {
        float diff = wrap(yaw - center);
        if (diff > limit) return wrap(center + limit);
        if (diff < -limit) return wrap(center - limit);
        return wrap(yaw);
    }
}
