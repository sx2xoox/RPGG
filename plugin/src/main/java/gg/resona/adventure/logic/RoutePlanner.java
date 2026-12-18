package gg.resona.adventure.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Caravan route: walks from a start column in a heading, one block per step, keeping to dry ground whose height
 * changes by at most {@code maxStep} between steps; when blocked it tries headings up to ±60° away, preferring the
 * one closest to the original heading. Pure (the world is read through {@link Terrain}).
 */
public final class RoutePlanner {

    public interface Terrain {
        /** Feet height of the column, or {@code Integer.MIN_VALUE} when it is water/lava/unsafe or not allowed. */
        int ground(int x, int z);
    }

    public record Point(double x, int y, double z) {
    }

    private static final double[] TURNS = {0, 15, -15, 30, -30, 45, -45, 60, -60};

    private RoutePlanner() {
    }

    /** Route of at most {@code length} points (the start included); shorter if the walk got stuck. */
    public static List<Point> plan(Terrain t, double x0, double z0, double headingDeg, int length, int maxStep) {
        List<Point> out = new ArrayList<>();
        int y0 = t.ground((int) Math.floor(x0), (int) Math.floor(z0));
        if (y0 == Integer.MIN_VALUE) return out;
        out.add(new Point(x0, y0, z0));
        double x = x0, z = z0, h = headingDeg;
        int y = y0;
        for (int i = 1; i < length; i++) {
            boolean moved = false;
            for (double turn : TURNS) {
                double a = Math.toRadians(h + turn);
                double nx = x + Math.cos(a), nz = z + Math.sin(a);
                int ny = t.ground((int) Math.floor(nx), (int) Math.floor(nz));
                if (ny == Integer.MIN_VALUE || Math.abs(ny - y) > maxStep) continue;
                x = nx;
                z = nz;
                y = ny;
                h = h + turn * 0.5; // drift toward the free direction but keep the general heading
                out.add(new Point(x, y, z));
                moved = true;
                break;
            }
            if (!moved) break;
        }
        return out;
    }
}
