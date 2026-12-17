package gg.resona.clazz.engine;

import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure sample points (offsets from an anchor) for particle shapes. Directions are unit vectors; arcs and
 * lines follow the aim, rings and spirals lie on the horizontal plane.
 */
public final class ShapePoints {
    private ShapePoints() {
    }

    public static List<Vector> ring(double radius, int points) {
        int n = Math.max(1, points);
        List<Vector> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            out.add(new Vector(Math.cos(a) * radius, 0, Math.sin(a) * radius));
        }
        return out;
    }

    /** Horizontal arc of {@code angleDeg} centred on {@code facing} (y ignored). */
    public static List<Vector> arc(double radius, double angleDeg, int points, Vector facing) {
        int n = Math.max(2, points);
        Vector f = Geometry.flatten(facing);
        double start = -angleDeg / 2.0;
        List<Vector> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double deg = start + angleDeg * i / (n - 1);
            out.add(Geometry.rotateY(f, deg).multiply(radius));
        }
        return out;
    }

    /** Evenly spaced points from 0 to {@code length} along {@code dir}. */
    public static List<Vector> line(double length, int points, Vector dir) {
        int n = Math.max(2, points);
        double dl = dir.length();
        Vector u = dl < 1e-9 ? new Vector(0, 0, 1) : dir.clone().multiply(1.0 / dl);
        List<Vector> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(u.clone().multiply(length * i / (n - 1)));
        return out;
    }

    /** Rising helix around the anchor. */
    public static List<Vector> spiral(double radius, double height, double turns, int points) {
        int n = Math.max(2, points);
        List<Vector> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double t = (double) i / (n - 1);
            double a = 2 * Math.PI * turns * t;
            out.add(new Vector(Math.cos(a) * radius, height * t, Math.sin(a) * radius));
        }
        return out;
    }

    /** Fibonacci sphere. */
    public static List<Vector> sphere(double radius, int points) {
        int n = Math.max(1, points);
        List<Vector> out = new ArrayList<>(n);
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < n; i++) {
            double y = n == 1 ? 0 : 1 - 2.0 * i / (n - 1);
            double r = Math.sqrt(Math.max(0, 1 - y * y));
            double a = golden * i;
            out.add(new Vector(Math.cos(a) * r * radius, y * radius, Math.sin(a) * r * radius));
        }
        return out;
    }
}
