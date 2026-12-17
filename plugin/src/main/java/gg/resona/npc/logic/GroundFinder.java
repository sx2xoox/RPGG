package gg.resona.npc.logic;

/**
 * Finds a standing spot near a column: the closest column (spiral, up to {@link #RADIUS} blocks) whose surface is
 * walkable ground with two free blocks above. Keeps NPCs off tree crowns, roofs and water.
 *
 * <p>With a reference height (hub anchor, waystone floor) the column is searched from {@link #UP} blocks above it
 * down to {@link #DOWN} blocks below, so NPCs stand on the plaza next to a tower and not on its roof (when nothing in
 * that window fits, the topmost surface search runs instead). Without one the topmost surface is used.
 */
public final class GroundFinder {

    public static final int RADIUS = 4;
    /** Search window around a reference height. */
    public static final int UP = 3, DOWN = 8;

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
        return find(c, x, z, null);
    }

    /** As {@link #find(Columns, int, int)}, searching each column near {@code refY} (block the reference stands on + 1) when given. */
    public static Spot find(Columns c, int x, int z, Integer refY) {
        for (int r = 0; r <= RADIUS; r++) {
            Spot best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int cx = x + dx, cz = z + dz;
                    int y = refY == null ? c.surface(cx, cz) : near(c, cx, cz, refY);
                    if (y == Integer.MIN_VALUE || !fits(c, cx, y, cz)) continue;
                    double d = dx * dx + dz * dz;
                    if (d < bestD) {
                        bestD = d;
                        best = new Spot(cx, y + 1, cz);
                    }
                }
            }
            if (best != null) return best;
        }
        return refY != null ? find(c, x, z, null) : null;
    }

    private static boolean fits(Columns c, int x, int y, int z) {
        return c.standable(x, y, z) && c.passable(x, y + 1, z) && c.passable(x, y + 2, z);
    }

    /** Highest fitting ground block in [refY - 1 - DOWN, refY - 1 + UP], MIN_VALUE when none. */
    private static int near(Columns c, int x, int z, int refY) {
        for (int y = refY - 1 + UP; y >= refY - 1 - DOWN; y--) {
            if (fits(c, x, y, z)) return y;
        }
        return Integer.MIN_VALUE;
    }
}
