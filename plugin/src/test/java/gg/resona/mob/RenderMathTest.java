package gg.resona.mob;

import gg.resona.mob.logic.Geometry;
import gg.resona.mob.logic.GlyphLine;
import gg.resona.mob.logic.LeapArc;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Nameplate glyph layout, leap trajectories and telegraph hit tests. */
class RenderMathTest {

    /** Glyph width = n + 1 for "<prefix>n" runs (pixel run + 1 px advance), 47 for the frame. */
    private static int width(String glyph) {
        if (glyph.equals("frame")) return 47;
        return Integer.parseInt(glyph.replaceAll("\\D", "")) + 1;
    }

    private static int advance(List<GlyphLine.Op> ops) {
        int x = 0;
        for (GlyphLine.Op op : ops) x += op.glyph() == null ? op.shift() : width(op.glyph());
        return x;
    }

    @Test
    void barRunsDecomposeIntoBinaryGlyphs() {
        GlyphLine line = new GlyphLine(RenderMathTest::width);
        line.place(0, "frame");
        line.runs(3, 27, "hp_", new int[]{32, 16, 8, 4, 2, 1});
        List<GlyphLine.Op> ops = line.finish(47);
        List<String> glyphs = ops.stream().filter(o -> o.glyph() != null).map(GlyphLine.Op::glyph).toList();
        assertEquals(List.of("frame", "hp_16", "hp_8", "hp_2", "hp_1"), glyphs);
        assertEquals(47, advance(ops), "line ends exactly at the frame width");
        // Consecutive shifts are merged, zero shifts dropped.
        for (int i = 1; i < ops.size(); i++) {
            assertFalse(ops.get(i).glyph() == null && ops.get(i - 1).glyph() == null);
        }
        assertTrue(ops.stream().noneMatch(o -> o.glyph() == null && o.shift() == 0));
    }

    @Test
    void barPixelsKeepSlivers() {
        assertEquals(0, GlyphLine.barPixels(0, 40));
        assertEquals(0, GlyphLine.barPixels(Double.NaN, 40));
        assertEquals(1, GlyphLine.barPixels(0.001, 40), "a living mob always shows a sliver");
        assertEquals(20, GlyphLine.barPixels(0.5, 40));
        assertEquals(40, GlyphLine.barPixels(1.2, 40));
    }

    @Test
    void leapLandsWhereAimed() {
        for (int ticks : new int[]{10, 18, 30}) {
            double vx = LeapArc.horizontalSpeed(12, ticks);
            double x = 0, v = vx;
            for (int i = 0; i < ticks; i++) {
                x += v;
                v *= LeapArc.DRAG_XZ;
            }
            assertEquals(12, x, 1e-6, "horizontal " + ticks);
            for (double dy : new double[]{-3, 0, 4}) {
                double vy = LeapArc.verticalSpeed(dy, ticks);
                assertEquals(dy, LeapArc.heightAfter(vy, ticks), 1e-6, "vertical " + ticks + " " + dy);
            }
        }
        assertEquals(0, LeapArc.horizontalSpeed(5, 0));
    }

    @Test
    void telegraphShapes() {
        assertEquals(1, Geometry.distSqToSegment(5, 1, 0, 0, 0, 0, 10, 0, 0), 1e-9);
        assertEquals(4, Geometry.distSqToSegment(-2, 0, 0, 0, 0, 0, 10, 0, 0), 1e-9, "clamped to the start");
        assertEquals(9, Geometry.distSqToSegment(3, 0, 0, 0, 0, 0, 0, 0, 0), 1e-9, "degenerate segment");
        assertTrue(Geometry.inCylinder(2, 64.5, 0, 0, 64, 0, 3, 2));
        assertFalse(Geometry.inCylinder(2, 67, 0, 0, 64, 0, 3, 2), "above the zone");
        assertFalse(Geometry.inCylinder(4, 64, 0, 0, 64, 0, 3, 2), "outside the radius");
        double[] r = Geometry.rotateXZ(1, 0, 90);
        assertEquals(0, r[0], 1e-9);
        assertEquals(1, r[1], 1e-9);
    }
}
