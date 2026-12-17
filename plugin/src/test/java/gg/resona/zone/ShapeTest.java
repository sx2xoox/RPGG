package gg.resona.zone;

import gg.resona.zone.model.CuboidShape;
import gg.resona.zone.model.CylinderShape;
import gg.resona.zone.model.PolygonShape;
import gg.resona.zone.model.RingShape;
import gg.resona.zone.model.Shape;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapeTest {

    @Test
    void ringIsHalfOpenAndIgnoresHeightForColumns() {
        RingShape r = new RingShape(0, 0, 80, 400, -64, 320);
        assertFalse(r.containsColumn(0, 0));
        assertFalse(r.containsColumn(79.9, 0));
        assertTrue(r.containsColumn(80, 0));
        assertTrue(r.containsColumn(0, -399.9));
        assertFalse(r.containsColumn(400, 0));
        assertTrue(r.containsColumn(200, 200));
        assertTrue(r.contains(100, -64, 0));
        assertFalse(r.contains(100, 320, 0));
        assertFalse(r.contains(100, -65, 0));
    }

    @Test
    void adjacentRingsPartitionTheirBoundary() {
        RingShape inner = new RingShape(0, 0, 0, 80, -64, 320);
        RingShape outer = new RingShape(0, 0, 80, 400, -64, 320);
        for (double x : new double[]{79.99, 80, 80.01}) {
            assertTrue(inner.containsColumn(x, 0) ^ outer.containsColumn(x, 0), "exactly one ring owns x=" + x);
        }
    }

    @Test
    void unboundedRingHasInfiniteAreaAndBounds() {
        RingShape r = new RingShape(0, 0, 2800, Double.POSITIVE_INFINITY, -64, 320);
        assertEquals(Double.POSITIVE_INFINITY, r.area());
        assertFalse(r.bounds().finite());
        assertTrue(r.containsColumn(1_000_000, 0));
        assertFalse(r.containsColumn(2799, 0));
        assertTrue(r.bounds().intersectsChunk(10_000, -10_000));
    }

    @Test
    void ringProgressRunsInnerToOuter() {
        RingShape r = new RingShape(0, 0, 100, 300, -64, 320);
        assertEquals(0.0, r.progress(100, 0), 1e-9);
        assertEquals(0.5, r.progress(0, 200), 1e-9);
        assertEquals(1.0, r.progress(300, 0), 1e-9);
        assertEquals(0.0, r.progress(0, 0), 1e-9, "clamped inside the hole");
    }

    @Test
    void ringRejectsInvertedRadii() {
        assertThrows(IllegalArgumentException.class, () -> new RingShape(0, 0, 400, 80, -64, 320));
    }

    @Test
    void cuboidOfBlocksIncludesBothCornerBlocks() {
        CuboidShape c = CuboidShape.ofBlocks(-46, -64, 8, -24, 319, 24);
        assertTrue(c.containsColumn(-46, 8));
        assertTrue(c.containsColumn(-23.01, 24.99));
        assertFalse(c.containsColumn(-23, 10));
        assertFalse(c.containsColumn(-47, 10));
        assertTrue(c.contains(-30, 319.5, 10));
        assertFalse(c.contains(-30, 320, 10));
        assertEquals(23 * 17, c.area(), 1e-9);
        CuboidShape swapped = CuboidShape.ofBlocks(-24, 319, 24, -46, -64, 8);
        assertEquals(c, swapped);
    }

    @Test
    void cylinderContainmentAndArea() {
        CylinderShape c = new CylinderShape(30, -27, 9, -64, 320);
        assertTrue(c.containsColumn(30, -27));
        assertTrue(c.containsColumn(38.99, -27));
        assertFalse(c.containsColumn(39, -27), "the rim is outside, like a ring's outer edge");
        assertFalse(c.containsColumn(37, -20));
        assertEquals(Math.PI * 81, c.area(), 1e-9);
    }

    @Test
    void polygonEvenOddRuleHandlesConcaveShapes() {
        // An "L": the notch at (15, 15) is outside.
        PolygonShape l = new PolygonShape(new double[]{0, 20, 20, 10, 10, 0}, new double[]{0, 0, 10, 10, 20, 20}, -64, 320);
        assertTrue(l.containsColumn(5, 5));
        assertTrue(l.containsColumn(15, 5));
        assertTrue(l.containsColumn(5, 15));
        assertFalse(l.containsColumn(15, 15));
        assertFalse(l.containsColumn(-1, 5));
        assertEquals(300, l.area(), 1e-9);
        double[] c = l.center();
        assertTrue(l.containsColumn(c[0], c[1]), "center must lie inside even for concave polygons");
    }

    @Test
    void polygonNeedsThreeVertices() {
        assertThrows(IllegalArgumentException.class, () -> new PolygonShape(new double[]{0, 1}, new double[]{0, 1}, 0, 1));
    }

    @Test
    void samplesAndCentersLieInside() {
        List<Shape> shapes = List.of(
                new RingShape(0, 0, 80, 400, -64, 320),
                new RingShape(500, -300, 0, 40, -64, 320),
                CuboidShape.ofBlocks(-10, 0, -10, 10, 100, 30),
                new CylinderShape(5, 5, 12, 0, 100),
                new PolygonShape(new double[]{0, 20, 20, 10, 10, 0}, new double[]{0, 0, 10, 10, 20, 20}, 0, 100));
        SplittableRandom rng = new SplittableRandom(7);
        for (Shape s : shapes) {
            double[] c = s.center();
            assertTrue(s.containsColumn(c[0], c[1]), "center of " + s.describe());
            int inside = 0;
            for (int i = 0; i < 400; i++) {
                double[] p = s.sample(rng);
                if (s.containsColumn(p[0], p[1])) inside++;
                Shape.Bounds b = s.bounds();
                assertTrue(p[0] >= b.minX() && p[0] <= b.maxX() && p[1] >= b.minZ() && p[1] <= b.maxZ(), s.describe());
            }
            assertTrue(inside >= 380, s.describe() + " samples inside: " + inside);
        }
    }

    @Test
    void boundsChunkIntersection() {
        CylinderShape c = new CylinderShape(0, 0, 8, 0, 1);
        assertTrue(c.bounds().intersectsChunk(0, 0));
        assertTrue(c.bounds().intersectsChunk(-1, -1));
        assertFalse(c.bounds().intersectsChunk(1, 0));
        assertFalse(c.bounds().intersectsChunk(-2, 0));
    }
}
