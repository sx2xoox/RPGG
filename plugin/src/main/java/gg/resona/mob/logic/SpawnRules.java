package gg.resona.mob.logic;

/**
 * Placement rules for natural spawns (pure): mobs never pop in right next to a player and preferably not inside
 * anyone's view.
 */
public final class SpawnRules {
    private SpawnRules() {
    }

    /** A player's eye position and normalized look direction. */
    public record Viewer(double x, double y, double z, double dx, double dy, double dz) {
    }

    /**
     * @param minDistance  hard minimum distance to every viewer
     * @param viewDistance spawns farther than this are fine even in view
     * @param cosHalfFov   cosine of half the view cone (0.5 = 60° half-angle)
     * @param allowInView  last-resort attempt: ignore the view cone
     */
    public static boolean acceptable(double x, double y, double z, Iterable<Viewer> viewers,
                                     double minDistance, double viewDistance, double cosHalfFov, boolean allowInView) {
        double min2 = minDistance * minDistance;
        double view2 = viewDistance * viewDistance;
        for (Viewer v : viewers) {
            double ox = x - v.x(), oy = y - v.y(), oz = z - v.z();
            double d2 = ox * ox + oy * oy + oz * oz;
            if (d2 < min2) return false;
            if (allowInView || d2 >= view2) continue;
            double d = Math.sqrt(d2);
            double dot = (ox * v.dx() + oy * v.dy() + oz * v.dz()) / d;
            if (dot >= cosHalfFov) return false;
        }
        return true;
    }

    /**
     * Whether a player would notice a mob at horizontal offset (dx, dz) disappear.
     *
     * @param lx      look direction x (z likewise), not necessarily normalized
     * @param range2  squared range inside which a mob is never removed
     * @param tracked the player's client has the mob loaded
     */
    public static boolean seesRemoval(double dx, double dz, double lx, double lz, double range2, boolean tracked) {
        double d2 = dx * dx + dz * dz;
        if (d2 <= range2) return true;
        if (!tracked) return false;
        double l = Math.hypot(lx, lz);
        if (l < 0.2) return true; // looking almost straight up or down: turning back takes a moment, wait
        return (dx * lx + dz * lz) / (Math.sqrt(d2) * l) > -0.2;
    }
}
