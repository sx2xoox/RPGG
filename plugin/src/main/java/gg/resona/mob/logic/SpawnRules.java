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
}
