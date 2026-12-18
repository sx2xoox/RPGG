package gg.resona.zone.build.sculpt;

import gg.resona.zone.build.Mat;

/**
 * Chooses the material of one surface block of a sculpture from its part tag and lighting cues: outward normal,
 * enclosure (0 open .. 1 deep crease) and world position. Ramps should run dark → light and be picked by these
 * conditions, never by coin flips (docs/WORLD.md §2.2).
 */
@FunctionalInterface
public interface Skin {

    /** One surface block. */
    final class Cell {
        public int x, y, z;
        public String part;
        /** Unit outward normal. */
        public double nx, ny, nz;
        /** 0 = open, 1 = deep crease / underside. */
        public double enclosure;
        /** Distance of the block centre inside the surface (0 = on it). */
        public double depth;
    }

    /** Material for the cell, or null to leave it empty. */
    Mat pick(Cell c);

    /**
     * Lightness 0..1 from the usual cues: upward normals bright, creases and undersides dark, plus a patch term in
     * [-1, 1] for broad mottling.
     */
    static double light(Cell c, double patch) {
        double l = 0.55 + 0.32 * c.ny - 0.55 * c.enclosure + 0.12 * patch;
        return Math.max(0, Math.min(0.999, l));
    }

    /** Picks from a dark → light ramp by lightness. */
    static Mat ramp(Mat[] ramp, double light) {
        int i = (int) Math.floor(Math.max(0, Math.min(0.999, light)) * ramp.length);
        return ramp[i];
    }
}
