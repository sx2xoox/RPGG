package gg.resona.mob.logic;

import gg.resona.mob.model.AttackStyle;
import gg.resona.mob.model.Gait;
import org.bukkit.Location;

import java.util.List;

/** Pure numbers of the gaits (paces, run-up, swing times). */
public final class GaitMath {
    private GaitMath() {
    }

    /** Ticks of one step (LUMBER) or one contraction (SURGE); the body pose uses the same clock. */
    public static final int LUMBER_PERIOD = 18, SURGE_PERIOD = 26;

    /** Speed factor within one stride at tick {@code t}; averages 1. */
    public static double pace(Gait g, long t) {
        return switch (g) {
            case LUMBER -> 1 + 0.35 * Math.sin(2 * Math.PI * t / LUMBER_PERIOD);
            case SURGE -> 1 + 0.7 * Math.sin(2 * Math.PI * t / SURGE_PERIOD);
            default -> 1;
        };
    }

    /** Speed factor of a run-up after {@code ticks} of running: 0.8 to 1.45 over two seconds. */
    public static double runUp(long ticks) {
        return 0.8 + 0.65 * Math.clamp(ticks / 40.0, 0, 1);
    }

    /** Ticks between the start of a basic attack and its blow or shot; always well inside the interval. */
    public static int windup(AttackStyle style, boolean boss, int interval) {
        int w = switch (style) {
            case MELEE -> boss ? 8 : 5;
            case RANGED -> 12;
            case CASTER -> 8;
        };
        return Math.max(1, Math.min(w, interval / 2));
    }

    /** Turns {@code from} toward {@code to} by at most {@code max} degrees. */
    public static float turn(float from, float to, float max) {
        float d = (to - from) % 360;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return from + Math.clamp(d, -max, max);
    }

    /** The farthest path point within {@code reach} blocks of {@code at} (horizontally); null for no usable point. */
    public static Location ahead(List<Location> points, Location at, double reach) {
        Location best = null;
        for (Location p : points) {
            double dx = p.getX() - at.getX(), dz = p.getZ() - at.getZ(), d = dx * dx + dz * dz;
            if (d > reach * reach) break;
            if (d > 0.5) best = p;
        }
        return best;
    }
}
