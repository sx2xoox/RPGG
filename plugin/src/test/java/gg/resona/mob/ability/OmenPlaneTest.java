package gg.resona.mob.ability;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How a drawn warning settles on the ground. */
class OmenPlaneTest {

    private static final double[] X = {0, 3, 0, -3, 0, 2, -2}, Z = {0, 0, 3, 0, -3, 2, -2};

    private static double[] ground(double gx, double gz) {
        double[] h = new double[X.length];
        for (int i = 0; i < h.length; i++) h[i] = 64 + gx * X[i] + gz * Z[i];
        return h;
    }

    @Test
    void flatGroundKeepsItLevelJustAboveTheFloor() {
        Omens.Plane p = Omens.Plane.fit(X, Z, ground(0, 0), 70);
        assertEquals(64 + Omens.Plane.GAP, p.y(), 1e-9);
        assertEquals(0, p.gx(), 1e-9);
        assertEquals(0, p.gz(), 1e-9);
    }

    @Test
    void itLeansWithAHillsideButNeverStandsUp() {
        Omens.Plane p = Omens.Plane.fit(X, Z, ground(0.2, -0.1), 70);
        assertEquals(0.2, p.gx(), 1e-9);
        assertEquals(-0.1, p.gz(), 1e-9);
        Omens.Plane cliff = Omens.Plane.fit(X, Z, ground(2, 0), 70);
        assertEquals(Omens.Plane.MAX_SLOPE, Math.hypot(cliff.gx(), cliff.gz()), 1e-9);
    }

    @Test
    void aBumpLiftsItALittleAndHolesAreIgnored() {
        double[] h = ground(0, 0);
        h[1] += 1;
        double y = Omens.Plane.fit(X, Z, h, 70).y();
        assertTrue(y > 64.2 && y < 65, "lifted by " + (y - 64));
        double[] gap = ground(0, 0);
        gap[2] = Double.NaN;
        assertEquals(64 + Omens.Plane.GAP, Omens.Plane.fit(X, Z, gap, 70).y(), 1e-9);
        double[] none = new double[X.length];
        java.util.Arrays.fill(none, Double.NaN);
        assertEquals(70 + Omens.Plane.GAP, Omens.Plane.fit(X, Z, none, 70).y(), 1e-9);
    }
}
