package gg.resona.profession.gather;

import gg.resona.profession.model.NodeDef;

import java.util.List;

/**
 * Pure, thread-safe node selection shared by the async chunk scan and the click check so both always agree.
 * A block is a node of the first candidate whose cumulative density covers the block's position hash.
 */
public final class NodeSelector {

    private NodeSelector() {
    }

    /** Uniform [0, 1) from block coordinates and a world salt (SplitMix64 finaliser). */
    public static double hash(long salt, int x, int y, int z) {
        long h = salt ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h = h ^ (h >>> 31);
        return (h >>> 11) * 0x1.0p-53;
    }

    /**
     * The node def for a block, or null.
     *
     * @param candidates defs of this zone whose {@code blocks} contain the block type, in content order
     * @param occluding  tells whether a neighbour position (dx, dy, dz) is occluding; only queried for exposed defs
     */
    public static NodeDef select(List<NodeDef> candidates, long salt, int x, int y, int z, Neighbours occluding) {
        if (candidates == null || candidates.isEmpty()) return null;
        double h = hash(salt, x, y, z);
        double acc = 0;
        for (NodeDef d : candidates) {
            if (!d.inHeight(y)) continue;
            acc += d.density();
            if (h < acc) return !d.exposed() || exposed(x, z, occluding) ? d : null;
        }
        return null;
    }

    /** Neighbour lookup relative to the block. */
    @FunctionalInterface
    public interface Neighbours {
        /** Null when unknown (outside the scanned chunk); unknown neighbours never count as open. */
        Boolean occluding(int dx, int dy, int dz);
    }

    /**
     * True when a neighbour is open. Horizontal neighbours across the chunk border are ignored so the scan (which
     * sees one chunk) and the click check agree.
     */
    public static boolean exposed(int x, int z, Neighbours n) {
        int lx = x & 15, lz = z & 15;
        if (Boolean.FALSE.equals(n.occluding(0, 1, 0))) return true;
        if (Boolean.FALSE.equals(n.occluding(0, -1, 0))) return true;
        if (lx > 0 && Boolean.FALSE.equals(n.occluding(-1, 0, 0))) return true;
        if (lx < 15 && Boolean.FALSE.equals(n.occluding(1, 0, 0))) return true;
        if (lz > 0 && Boolean.FALSE.equals(n.occluding(0, 0, -1))) return true;
        return lz < 15 && Boolean.FALSE.equals(n.occluding(0, 0, 1));
    }
}
