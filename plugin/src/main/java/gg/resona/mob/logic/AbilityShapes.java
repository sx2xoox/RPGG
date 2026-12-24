package gg.resona.mob.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Hit shapes of the boss mechanics built on the ability types (pure): safe-ring pulses, beam spokes that may turn
 * about the caster, zones dropped on several players, and hits split between the players who soak them.
 */
public final class AbilityShapes {

    /** Share of its hit a channelled beam deals on every pulse after the first to a player who stays in it. */
    public static final double BEAM_STAY = 0.12;
    /** Ticks out of the beam after which its next touch hits in full again (the next spoke of a turning wheel). */
    public static final int BEAM_FORGET = 15;
    private AbilityShapes() {
    }

    /**
     * Whether a player at horizontal distance² {@code distSq} from the centre is hit by a pulse of {@code radius}
     * with a safe inner ring of {@code inner} (0 = the whole disc is dangerous).
     */
    public static boolean inRing(double distSq, double inner, double radius) {
        if (distSq > radius * radius) return false;
        return inner <= 0 || distSq >= inner * inner;
    }

    /**
     * {@code count} horizontal unit directions evenly spaced around the caster, the first along (dx, dz).
     * Returns {dx, dz} pairs; a zero aim falls back to +z.
     */
    public static List<double[]> spokes(double dx, double dz, int count) {
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-9) {
            dx = 0;
            dz = 1;
        } else {
            dx /= len;
            dz /= len;
        }
        int n = Math.max(1, count);
        List<double[]> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(Geometry.rotateXZ(dx, dz, 360.0 * i / n));
        return out;
    }

    /** Degrees a sweeping beam turns per tick ({@code degreesPerSecond} / 20). */
    public static double sweepPerTick(double degreesPerSecond) {
        return degreesPerSecond / 20.0;
    }

    /** Damage factor for each of {@code hits} players soaking a shared hit (the whole hit when one stands alone). */
    public static double shareFactor(int hits) {
        return 1.0 / Math.max(1, hits);
    }

    /**
     * Indices of the players that get a ground zone: the primary target first (if any), then the others in the
     * given order, at most {@code count}. {@code primary} = -1 when the cast has no target.
     */
    public static List<Integer> zoneTargets(int players, int primary, int count) {
        List<Integer> out = new ArrayList<>();
        int n = Math.max(1, count);
        if (primary >= 0 && primary < players) out.add(primary);
        for (int i = 0; i < players && out.size() < n; i++) if (i != primary) out.add(i);
        return out;
    }
}
