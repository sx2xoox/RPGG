package gg.resona.clazz.engine;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeometryTest {

    private static final Vector O = new Vector(0, 64, 0);
    private static final Vector NORTH = new Vector(0, 0, -1);

    private static Vector at(double x, double y, double z) {
        return new Vector(x, 64 + y, z);
    }

    @Test
    void circleUsesHorizontalDistancePaddingAndHeightBand() {
        assertTrue(Geometry.inCircle(O, at(3, 0, 0), 3, 2.5, 0));
        assertFalse(Geometry.inCircle(O, at(3.2, 0, 0), 3, 2.5, 0));
        assertTrue(Geometry.inCircle(O, at(3.2, 0, 0), 3, 2.5, 0.3));
        assertTrue(Geometry.inCircle(O, at(2, 0, 2), 3, 2.5, 0));
        assertFalse(Geometry.inCircle(O, at(2.2, 0, 2.2), 3, 2.5, 0));
        assertTrue(Geometry.inCircle(O, at(0, 2.5, 0), 3, 2.5, 0));
        assertFalse(Geometry.inCircle(O, at(0, 2.6, 0), 3, 2.5, 0));
    }

    @Test
    void coneRespectsAngleRadiusAndApex() {
        // 90 degree cone facing north (-Z)
        assertTrue(Geometry.inCone(O, NORTH, at(0, 0, -4), 5, 90, 2.5, 0));
        assertTrue(Geometry.inCone(O, NORTH, at(2.9, 0, -3), 5, 90, 2.5, 0));
        assertFalse(Geometry.inCone(O, NORTH, at(3.5, 0, -3), 5, 90, 2.5, 0));
        assertFalse(Geometry.inCone(O, NORTH, at(0, 0, 4), 5, 90, 2.5, 0));
        assertFalse(Geometry.inCone(O, NORTH, at(0, 0, -5.5), 5, 90, 2.5, 0));
        // a target touching the apex always counts, even behind
        assertTrue(Geometry.inCone(O, NORTH, at(0, 0, 0.4), 5, 90, 2.5, 0));
        // padding widens the angle for large bodies
        assertTrue(Geometry.inCone(O, NORTH, at(3.5, 0, -3), 5, 90, 2.5, 1.0));
        // 360 degrees is a circle
        assertTrue(Geometry.inCone(O, NORTH, at(0, 0, 4), 5, 360, 2.5, 0));
        // vertical aim is ignored
        assertTrue(Geometry.inCone(O, new Vector(0, -0.9, -0.1), at(0, 0, -4), 5, 60, 2.5, 0));
    }

    @Test
    void lineIsASegmentWithWidth() {
        Vector start = at(0, 1, 0);
        assertTrue(Geometry.inLine(start, NORTH, at(0, 1, -9.9), 10, 2, 0));
        assertFalse(Geometry.inLine(start, NORTH, at(0, 1, -10.5), 10, 2, 0));
        assertTrue(Geometry.inLine(start, NORTH, at(0.9, 1, -5), 10, 2, 0));
        assertFalse(Geometry.inLine(start, NORTH, at(1.2, 1, -5), 10, 2, 0));
        assertTrue(Geometry.inLine(start, NORTH, at(1.2, 1, -5), 10, 2, 0.3));
        assertFalse(Geometry.inLine(start, NORTH, at(0, 1, 2), 10, 2, 0));
        // pitched lines follow the aim in 3D
        Vector down = new Vector(0, -1, -1);
        assertTrue(Geometry.inLine(start, down, at(0, -3, -4), 10, 1, 0));
        assertFalse(Geometry.inLine(start, down, at(0, 1, -4), 10, 1, 0));
        assertFalse(Geometry.inLine(start, new Vector(), at(0, 1, -1), 10, 2, 0));
    }

    @Test
    void flatLineIgnoresPitchAndUsesHeightBand() {
        // looking 40 degrees down: the strip still runs level along the ground
        Vector down = new Vector(0, -Math.sin(Math.toRadians(40)), -Math.cos(Math.toRadians(40)));
        assertTrue(Geometry.inFlatLine(O, down, at(0, 0, -9), 10, 2.5, 2.5, 0));
        assertFalse(Geometry.inLine(O, down, at(0, 0, -9), 10, 2.5, 0), "a 3D segment would dive into the floor");
        assertTrue(Geometry.inFlatLine(O, NORTH, at(1.2, 0, -5), 10, 2.5, 2.5, 0));
        assertFalse(Geometry.inFlatLine(O, NORTH, at(1.4, 0, -5), 10, 2.5, 2.5, 0));
        assertTrue(Geometry.inFlatLine(O, NORTH, at(1.4, 0, -5), 10, 2.5, 2.5, 0.3));
        assertFalse(Geometry.inFlatLine(O, NORTH, at(0, 0, -10.5), 10, 2.5, 2.5, 0));
        assertFalse(Geometry.inFlatLine(O, NORTH, at(0, 0, 1), 10, 2.5, 2.5, 0));
        assertTrue(Geometry.inFlatLine(O, NORTH, at(0, 2.4, -4), 10, 2.5, 2.5, 0));
        assertFalse(Geometry.inFlatLine(O, NORTH, at(0, 2.6, -4), 10, 2.5, 2.5, 0));
        // straight down still has a usable facing (falls back to +Z)
        assertTrue(Geometry.inFlatLine(O, new Vector(0, -1, 0), at(0, 0, 3), 10, 2.5, 2.5, 0));
    }

    @Test
    void directionHelpers() {
        Vector south = Geometry.horizontal(0);
        assertEquals(0, south.getX(), 1e-9);
        assertEquals(1, south.getZ(), 1e-9);
        Vector west = Geometry.horizontal(90);
        assertEquals(-1, west.getX(), 1e-9);
        Vector flat = Geometry.flatten(new Vector(3, 7, 4));
        assertEquals(0, flat.getY(), 1e-9);
        assertEquals(1, flat.length(), 1e-9);
        assertEquals(new Vector(0, 0, 1), Geometry.flatten(new Vector(0, 1, 0)));
        Vector r = Geometry.rotateY(new Vector(0, 0, 1), 90);
        assertEquals(1, r.getX(), 1e-9);
        assertEquals(0, r.getZ(), 1e-9);
    }

    @Test
    void ballisticLandsOnTarget() {
        Vector from = new Vector(0, 64, 0);
        Vector to = new Vector(8, 64, 6);
        int ticks = 14;
        double g = 0.08;
        Vector v = Geometry.ballistic(from, to, ticks, g);
        Vector pos = from.clone();
        Vector vel = v.clone();
        for (int i = 0; i < ticks; i++) {
            pos.add(vel);
            vel.setY(vel.getY() - g);
        }
        assertEquals(8, pos.getX(), 1e-9);
        assertEquals(6, pos.getZ(), 1e-9);
        assertEquals(64, pos.getY(), g * ticks);
    }

    @Test
    void shapePoints() {
        List<Vector> ring = ShapePoints.ring(2, 16);
        assertEquals(16, ring.size());
        for (Vector v : ring) assertEquals(2, v.length(), 1e-9);
        List<Vector> arc = ShapePoints.arc(3, 90, 7, NORTH);
        assertEquals(7, arc.size());
        assertEquals(0, arc.get(3).getX(), 1e-9);
        assertEquals(-3, arc.get(3).getZ(), 1e-9);
        for (Vector v : arc) assertTrue(v.getZ() < 0);
        List<Vector> line = ShapePoints.line(10, 11, new Vector(0, 0, 2));
        assertEquals(10, line.getLast().getZ(), 1e-9);
        assertEquals(1, line.get(1).getZ(), 1e-9);
        List<Vector> spiral = ShapePoints.spiral(1, 3, 2, 20);
        assertEquals(3, spiral.getLast().getY(), 1e-9);
        for (Vector v : ShapePoints.sphere(2, 30)) assertEquals(2, v.length(), 1e-9);
    }
}
