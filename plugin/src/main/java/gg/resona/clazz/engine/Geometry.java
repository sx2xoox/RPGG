package gg.resona.clazz.engine;

import org.bukkit.util.Vector;

/**
 * Pure area-membership tests used by skill targeting. Coordinates are world positions of the
 * target's feet; {@code pad} widens the test by the target's half width so large monsters are hit
 * when their body (not just their centre) is inside. Cones and circles test horizontal distance and
 * accept a vertical band of {@code height} above and below the apex.
 */
public final class Geometry {
    private Geometry() {
    }

    /** Horizontal distance check with vertical tolerance. */
    public static boolean inCircle(Vector center, Vector point, double radius, double height, double pad) {
        double dx = point.getX() - center.getX();
        double dz = point.getZ() - center.getZ();
        double r = radius + pad;
        if (dx * dx + dz * dz > r * r) return false;
        return Math.abs(point.getY() - center.getY()) <= height;
    }

    /**
     * Horizontal cone from {@code apex} facing {@code dir} (y ignored), full angle {@code angleDeg}.
     * Targets standing inside the apex (within {@code pad + 0.5}) always count.
     */
    public static boolean inCone(Vector apex, Vector dir, Vector point, double radius, double angleDeg, double height, double pad) {
        double dx = point.getX() - apex.getX();
        double dz = point.getZ() - apex.getZ();
        double dist2 = dx * dx + dz * dz;
        double r = radius + pad;
        if (dist2 > r * r) return false;
        if (Math.abs(point.getY() - apex.getY()) > height) return false;
        double dist = Math.sqrt(dist2);
        if (dist <= pad + 0.5) return true;
        double fx = dir.getX(), fz = dir.getZ();
        double fl = Math.sqrt(fx * fx + fz * fz);
        if (fl < 1e-9) return true;
        double cos = (dx * fx + dz * fz) / (dist * fl);
        // Widen the half-angle by the angular size of the target's padding at this distance.
        double half = Math.toRadians(Math.clamp(angleDeg, 0, 360) / 2.0) + Math.atan2(pad, dist);
        if (half >= Math.PI) return true;
        return cos >= Math.cos(half);
    }

    /**
     * Segment of {@code length} from {@code start} along {@code dir} (3D), with full width {@code width}.
     * The target's point is projected onto the segment; the perpendicular distance must be within
     * half the width plus padding.
     */
    public static boolean inLine(Vector start, Vector dir, Vector point, double length, double width, double pad) {
        double dl = dir.length();
        if (dl < 1e-9) return false;
        double ux = dir.getX() / dl, uy = dir.getY() / dl, uz = dir.getZ() / dl;
        double px = point.getX() - start.getX(), py = point.getY() - start.getY(), pz = point.getZ() - start.getZ();
        double t = px * ux + py * uy + pz * uz;
        if (t < -pad || t > length + pad) return false;
        double cx = px - ux * t, cy = py - uy * t, cz = pz - uz * t;
        double half = width / 2.0 + pad;
        return cx * cx + cy * cy + cz * cz <= half * half;
    }

    /**
     * Horizontal strip of {@code length} from {@code start} along {@code dir} (y ignored), full width
     * {@code width}, accepting targets within {@code height} above or below {@code start}. Skill lines
     * (ground cracks, waves, beams) use this so looking down or up does not bend the strip into the
     * floor or the sky.
     */
    public static boolean inFlatLine(Vector start, Vector dir, Vector point, double length, double width, double height, double pad) {
        if (Math.abs(point.getY() - start.getY()) > height) return false;
        Vector f = flatten(dir);
        double px = point.getX() - start.getX(), pz = point.getZ() - start.getZ();
        double t = px * f.getX() + pz * f.getZ();
        if (t < -pad || t > length + pad) return false;
        double cx = px - f.getX() * t, cz = pz - f.getZ() * t;
        double half = width / 2.0 + pad;
        return cx * cx + cz * cz <= half * half;
    }

    /** Unit horizontal direction from yaw (degrees, Minecraft convention). */
    public static Vector horizontal(float yawDeg) {
        double yaw = Math.toRadians(yawDeg);
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** Copy of {@code v} with y removed and normalized; falls back to +Z for vertical vectors. */
    public static Vector flatten(Vector v) {
        Vector f = new Vector(v.getX(), 0, v.getZ());
        double l = f.length();
        return l < 1e-9 ? new Vector(0, 0, 1) : f.multiply(1.0 / l);
    }

    /** Rotates {@code v} around the Y axis by {@code degrees} (counter-clockwise seen from above). */
    public static Vector rotateY(Vector v, double degrees) {
        double r = Math.toRadians(degrees);
        double c = Math.cos(r), s = Math.sin(r);
        return new Vector(v.getX() * c + v.getZ() * s, v.getY(), -v.getX() * s + v.getZ() * c);
    }

    /**
     * Initial velocity (blocks/tick) for a ballistic jump from {@code from} to {@code to} in {@code ticks}
     * under {@code gravity} per tick² (air drag ignored; the caller re-checks the landing).
     */
    public static Vector ballistic(Vector from, Vector to, int ticks, double gravity) {
        int t = Math.max(1, ticks);
        double vx = (to.getX() - from.getX()) / t;
        double vz = (to.getZ() - from.getZ()) / t;
        double vy = (to.getY() - from.getY()) / t + 0.5 * gravity * t;
        return new Vector(vx, vy, vz);
    }
}
