package gg.resona.mob.logic;

/** Small vector helpers for telegraph hit tests (pure). */
public final class Geometry {
    private Geometry() {
    }

    /** Squared distance from point P to segment AB. */
    public static double distSqToSegment(double px, double py, double pz,
                                         double ax, double ay, double az, double bx, double by, double bz) {
        double abx = bx - ax, aby = by - ay, abz = bz - az;
        double apx = px - ax, apy = py - ay, apz = pz - az;
        double len2 = abx * abx + aby * aby + abz * abz;
        double t = len2 <= 1e-12 ? 0 : Math.clamp((apx * abx + apy * aby + apz * abz) / len2, 0, 1);
        double cx = ax + abx * t - px, cy = ay + aby * t - py, cz = az + abz * t - pz;
        return cx * cx + cy * cy + cz * cz;
    }

    /** Horizontal (XZ) distance squared. */
    public static double distSqXZ(double ax, double az, double bx, double bz) {
        double dx = ax - bx, dz = az - bz;
        return dx * dx + dz * dz;
    }

    /** True if P is inside a vertical cylinder of {@code radius} and {@code height} standing on (cx, cy, cz). */
    public static boolean inCylinder(double px, double py, double pz, double cx, double cy, double cz, double radius, double height) {
        if (py < cy - 1.0 || py > cy + height) return false;
        return distSqXZ(px, pz, cx, cz) <= radius * radius;
    }

    /** Rotates the XZ direction (dx, dz) by {@code degrees}: {dx', dz'}. */
    public static double[] rotateXZ(double dx, double dz, double degrees) {
        double r = Math.toRadians(degrees);
        double c = Math.cos(r), s = Math.sin(r);
        return new double[]{dx * c - dz * s, dx * s + dz * c};
    }
}
