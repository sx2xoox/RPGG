package gg.resona.npc.logic;

/**
 * Finds a standing spot near a column: the closest column (spiral, up to {@link #RADIUS} blocks) whose surface is
 * walkable ground with two free blocks above. Keeps NPCs off tree crowns, roofs and water.
 */
public final class GroundFinder {

    public static final int RADIUS = 4;

    /** World access for one column: surface height and what stands there. */
    public interface Columns {
        /** Y of the highest motion-blocking non-leaf block. */
        int surface(int x, int z);

        /** True when the block at (x, y, z) is natural ground or floor an NPC can stand on. */
        boolean standable(int x, int y, int z);

        /** True when the block lets a body pass (air, grass, flowers, snow layer). */
        boolean passable(int x, int y, int z);
    }

    /** Spot (x, feetY, z) or null when nothing near is standable. */
    public record Spot(int x, int y, int z) {
    }

    private GroundFinder() {
    }

    public static Spot find(Columns c, int x, int z) {
        for (int r = 0; r <= RADIUS; r++) {
            Spot best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int cx = x + dx, cz = z + dz;
                    int y = c.surface(cx, cz);
                    if (!c.standable(cx, y, cz) || !c.passable(cx, y + 1, cz) || !c.passable(cx, y + 2, cz)) continue;
                    double d = dx * dx + dz * dz;
                    if (d < bestD) {
                        bestD = d;
                        best = new Spot(cx, y + 1, cz);
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }
}
