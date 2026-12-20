package gg.resona.clazz.engine;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Filled effect forms: the judged area must read as a surface with a clear boundary. */
class ShapePointsTest {

    private static final Vector SOUTH = new Vector(0, 0, 1);

    @Test
    void sectorFillsTheFanAndStartsWithTheRim() {
        List<Vector> pts = ShapePoints.sector(4.5, 120, SOUTH, 0.75, 0.5);
        assertTrue(pts.size() > 60, "sector is a filled fan, not an outline: " + pts.size());
        // rim first (budget truncation keeps the boundary), every point inside the cone
        double maxR = pts.stream().mapToDouble(v -> Math.hypot(v.getX(), v.getZ())).max().orElse(0);
        assertEquals(4.5, maxR, 0.01);
        assertEquals(4.5, Math.hypot(pts.get(0).getX(), pts.get(0).getZ()), 0.01);
        for (Vector v : pts) {
            double r = Math.hypot(v.getX(), v.getZ());
            assertTrue(r <= 4.51, "outside radius: " + v);
            if (r > 0.5) {
                double cos = v.getZ() / r;
                assertTrue(cos >= Math.cos(Math.toRadians(61)), "outside cone: " + v);
            }
        }
        // interior rings exist (fill), not only the rim
        assertTrue(pts.stream().anyMatch(v -> Math.hypot(v.getX(), v.getZ()) < 2.0));
    }

    @Test
    void discFillsAndStartsWithTheRim() {
        List<Vector> pts = ShapePoints.disc(4, 0.8, 0.55);
        assertTrue(pts.size() > 80);
        assertEquals(4, Math.hypot(pts.get(0).getX(), pts.get(0).getZ()), 0.01);
        assertTrue(pts.stream().allMatch(v -> Math.hypot(v.getX(), v.getZ()) <= 4.01));
        assertTrue(pts.stream().anyMatch(v -> Math.hypot(v.getX(), v.getZ()) < 1.5));
    }

    @Test
    void laneHasBothEdgesChevronsAndEndCap() {
        List<Vector> pts = ShapePoints.lane(12, 3, SOUTH, 0.45, 1.8);
        assertTrue(pts.stream().anyMatch(v -> Math.abs(v.getX() - 1.5) < 0.01 && v.getZ() > 11));
        assertTrue(pts.stream().anyMatch(v -> Math.abs(v.getX() + 1.5) < 0.01 && v.getZ() > 11));
        assertTrue(pts.stream().allMatch(v -> Math.abs(v.getX()) <= 1.51 && v.getZ() >= -0.01 && v.getZ() <= 12.01));
        // chevron tips on the centre line
        assertTrue(pts.stream().anyMatch(v -> Math.abs(v.getX()) < 0.01 && v.getZ() > 1 && v.getZ() < 11));
    }

    @Test
    void slashBandSpansTheWindowAtThreeRadii() {
        List<Vector> pts = ShapePoints.slashBand(4, -60, 10, SOUTH, 0.3);
        assertTrue(pts.size() > 30);
        double maxR = pts.stream().mapToDouble(v -> Math.hypot(v.getX(), v.getZ())).max().orElse(0);
        assertEquals(4, maxR, 0.01);
        assertTrue(pts.stream().anyMatch(v -> Math.hypot(v.getX(), v.getZ()) < 3.0), "inner band present");
        // heights stagger across the band so it reads as a tilted blade path
        assertTrue(pts.stream().mapToDouble(Vector::getY).max().orElse(0) > 0.2);
        assertTrue(pts.stream().mapToDouble(Vector::getY).min().orElse(0) < -0.1);
    }

    @Test
    void pillarStacksRingsToItsHeight() {
        List<Vector> pts = ShapePoints.pillar(1.4, 5, 0.42);
        assertTrue(pts.size() > 60);
        assertEquals(5, pts.stream().mapToDouble(Vector::getY).max().orElse(0), 0.01);
        assertTrue(pts.stream().allMatch(v -> Math.hypot(v.getX(), v.getZ()) <= 1.41));
    }

    @Test
    void outlineDensityHasASpacingFloor() {
        // a 4.5-radius 120-degree arc is ~9.4 blocks: at 0.3 spacing that is 31 motes, not the old 7-22
        assertTrue(FxPlayer.outlinePoints(9.4, 7) >= 30);
        assertEquals(40, FxPlayer.outlinePoints(3, 40), "authored density above the floor is kept");
        assertTrue(FxPlayer.outlinePoints(100, 10) <= 220, "density is capped for performance");
    }
}
