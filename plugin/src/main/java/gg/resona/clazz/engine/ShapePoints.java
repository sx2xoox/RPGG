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

    /** Points along a horizontal ray from {@code from} to {@code to} blocks along {@code dir} (unit, y ignored). */
    public static List<Vector> ray(double from, double to, int points, Vector dir) {
        int n = Math.max(2, points);
        Vector f = Geometry.flatten(dir);
        List<Vector> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(f.clone().multiply(from + (to - from) * i / (n - 1)));
        return out;
    }

    /**
     * Filled ground fan: concentric arcs every {@code ringStep} blocks plus both edge rays, so a cone
     * area reads as a surface, not an outline. {@code spacing} is the target distance between motes.
     */
    public static List<Vector> sector(double radius, double angleDeg, Vector facing, double ringStep, double spacing) {
        // rim and edges first: a particle budget truncates the tail, and the boundary matters most
        List<Vector> out = new ArrayList<>();
        int outer = Math.max(4, (int) Math.round(Math.toRadians(angleDeg) * radius / (spacing * 0.8)));
        out.addAll(arc(radius, angleDeg, outer, facing));
        Vector f = Geometry.flatten(facing);
        int rayPts = Math.max(2, (int) Math.round(radius / spacing));
        out.addAll(ray(0.4, radius, rayPts, Geometry.rotateY(f, -angleDeg / 2)));
        out.addAll(ray(0.4, radius, rayPts, Geometry.rotateY(f, angleDeg / 2)));
        double step = Math.max(0.3, ringStep);
        for (double r = radius - step; r > 0.25; r -= step) {
            int n = Math.max(3, (int) Math.round(Math.toRadians(angleDeg) * r / spacing));
            out.addAll(arc(r, angleDeg, n, facing));
        }
        return out;
    }

    /** Filled ground disc: concentric rings every {@code ringStep} blocks plus the rim. */
    public static List<Vector> disc(double radius, double ringStep, double spacing) {
        List<Vector> out = new ArrayList<>();
        out.addAll(ring(radius, Math.max(8, (int) Math.round(2 * Math.PI * radius / (spacing * 0.8)))));
        double step = Math.max(0.35, ringStep);
        for (double r = radius - step; r > 0.25; r -= step) {
            out.addAll(ring(r, Math.max(6, (int) Math.round(2 * Math.PI * r / spacing))));
        }
        return out;
    }

    /**
     * Ground lane of a straight strike: two edge rails {@code width/2} to each side plus chevron ticks
     * pointing along {@code facing} every {@code chevronStep} blocks.
     */
    public static List<Vector> lane(double length, double width, Vector facing, double spacing, double chevronStep) {
        Vector f = Geometry.flatten(facing);
        Vector side = new Vector(-f.getZ(), 0, f.getX()).multiply(width / 2);
        int n = Math.max(2, (int) Math.round(length / spacing));
        List<Vector> out = new ArrayList<>();
        for (Vector v : ray(0, length, n, f)) {
            out.add(v.clone().add(side));
            out.add(v.clone().subtract(side));
        }
        // end cap
        for (int i = 1; i < 4; i++) {
            out.add(f.clone().multiply(length).add(side.clone().multiply(1 - i * 0.5)));
        }
        if (chevronStep > 0) {
            for (double d = chevronStep; d < length - 0.2; d += chevronStep) {
                Vector tip = f.clone().multiply(d);
                out.add(tip.clone().subtract(f.clone().multiply(0.35)).add(side.clone().multiply(0.55)));
                out.add(tip.clone().subtract(f.clone().multiply(0.35)).subtract(side.clone().multiply(0.55)));
                out.add(tip);
            }
        }
        return out;
    }

    /**
     * One frame of a sweeping slash band: arcs at three radii spanning the angular window
     * [{@code fromDeg}, {@code toDeg}] relative to {@code facing}, the outer arc highest. The renderer
     * plays successive windows over a few ticks so the band visibly travels across the swing.
     */
    public static List<Vector> slashBand(double radius, double fromDeg, double toDeg, Vector facing, double spacing) {
        List<Vector> out = new ArrayList<>();
        double span = Math.max(1, toDeg - fromDeg);
        double[][] bands = {{1.0, 0.30}, {0.84, 0.05}, {0.68, -0.20}};
        for (double[] b : bands) {
            double r = radius * b[0];
            int n = Math.max(3, (int) Math.round(Math.toRadians(span) * r / spacing));
            Vector f = Geometry.rotateY(Geometry.flatten(facing), (fromDeg + toDeg) / 2);
            for (Vector v : arc(r, span, n, f)) out.add(v.add(new Vector(0, b[1], 0)));
        }
        return out;
    }

    /** Stacked rings of a vertical pillar from y=0 to {@code height}, plus a sparse core column. */
    public static List<Vector> pillar(double radius, double height, double spacing) {
        List<Vector> out = new ArrayList<>();
        int levels = Math.max(2, (int) Math.round(height / 0.55));
        for (int i = 0; i <= levels; i++) {
            double y = height * i / levels;
            double r = radius * (1 - 0.25 * i / levels);
            for (Vector v : ring(r, Math.max(6, (int) Math.round(2 * Math.PI * r / spacing)))) {
                out.add(v.add(new Vector(0, y, 0)));
            }
            out.add(new Vector(0, y, 0));
        }
        return out;
    }

    /** Short inward ticks around a ring (compass marks), so a circle's edge reads even between motes. */
    public static List<Vector> ringTicks(double radius, int ticks, double tickLength) {
        List<Vector> out = new ArrayList<>();
        for (int i = 0; i < ticks; i++) {
            double a = 2 * Math.PI * i / ticks;
            Vector d = new Vector(Math.cos(a), 0, Math.sin(a));
            out.add(d.clone().multiply(radius));
            out.add(d.clone().multiply(radius - tickLength));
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
