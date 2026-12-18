package gg.resona.zone.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic description of a structure in absolute block coordinates: explicit cells, terrain passes that level
 * the site, and named anchor points. Pure data; {@link BuildQueue} applies it to a world.
 */
public final class BlockPlan {

    /** A named point (NPC spot, spawn, ...) in absolute coordinates. */
    public record Anchor(String name, double x, double y, double z, float yaw, float pitch) {
    }

    /**
     * Levels a site before cells are placed: inside the area, every block above {@code baseY} up to {@code baseY + clearUp}
     * becomes air, {@code baseY} gets {@code surface}, the next {@code subDepth} blocks below get {@code subsurface} where
     * they are not solid, and holes further down (air/liquid) are filled with {@code filler} for at most {@code maxFill} blocks.
     * Cells of the plan always win over terrain.
     */
    public record TerrainOp(boolean circle, int x0, int z0, int x1, int z1, double cx, double cz, double radius, int baseY,
                            int clearUp, BlockSpec surface, BlockSpec subsurface, int subDepth, BlockSpec filler, int maxFill) {

        public static TerrainOp circle(double cx, double cz, double radius, int baseY, int clearUp, BlockSpec surface,
                                       BlockSpec subsurface, int subDepth, BlockSpec filler, int maxFill) {
            int r = (int) Math.ceil(radius);
            return new TerrainOp(true, (int) Math.floor(cx) - r, (int) Math.floor(cz) - r, (int) Math.floor(cx) + r,
                    (int) Math.floor(cz) + r, cx, cz, radius, baseY, clearUp, surface, subsurface, subDepth, filler, maxFill);
        }

        public static TerrainOp rect(int x0, int z0, int x1, int z1, int baseY, int clearUp, BlockSpec surface,
                                     BlockSpec subsurface, int subDepth, BlockSpec filler, int maxFill) {
            return new TerrainOp(false, Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1), 0, 0, 0,
                    baseY, clearUp, surface, subsurface, subDepth, filler, maxFill);
        }

        public boolean contains(int x, int z) {
            if (x < x0 || x > x1 || z < z0 || z > z1) return false;
            if (!circle) return true;
            double dx = x - cx, dz = z - cz;
            return dx * dx + dz * dz <= radius * radius;
        }
    }

    /**
     * Removes vegetation (logs, leaves, grass, flowers, vines) above the ground inside the area before anything else is
     * placed, so trees that vanilla decoration grew on a site do not poke through a build. Whole trees touching the
     * area are removed by a flood fill limited to {@code reach} blocks beyond it (no floating leaf clumps).
     */
    public record SweepOp(boolean circle, int x0, int z0, int x1, int z1, double cx, double cz, double radius,
                          int yMin, int yMax, int reach) {

        public static SweepOp circle(double cx, double cz, double radius, int yMin, int yMax, int reach) {
            int r = (int) Math.ceil(radius);
            return new SweepOp(true, (int) Math.floor(cx) - r, (int) Math.floor(cz) - r, (int) Math.floor(cx) + r,
                    (int) Math.floor(cz) + r, cx, cz, radius, yMin, yMax, reach);
        }

        public static SweepOp rect(int x0, int z0, int x1, int z1, int yMin, int yMax, int reach) {
            return new SweepOp(false, Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1), 0, 0, 0,
                    yMin, yMax, reach);
        }

        public boolean contains(int x, int z) {
            if (x < x0 || x > x1 || z < z0 || z > z1) return false;
            if (!circle) return true;
            double dx = x - cx, dz = z - cz;
            return dx * dx + dz * dz <= radius * radius;
        }
    }

    /** Supplies the original generated block at a position (terrain restore before a rebuild). */
    @FunctionalInterface
    public interface Restorer {
        /** Block spec of the untouched generated world at (x, y, z). */
        BlockSpec at(int x, int y, int z);
    }

    /** Which columns of a restore box to put back (the previous build's own footprint). */
    @FunctionalInterface
    public interface ColumnFilter {
        boolean has(int x, int z);
    }

    /**
     * Puts the generated terrain back in a box (the previous build's footprint) before a changed plan is applied:
     * every block from {@code y0} to {@code y1} becomes what the chunk generator produced there — only in the columns
     * {@code columns} accepts (null = every column of the box), so a big, sparse site's box never wipes what other
     * builders (the hub town, shrines, other sites) put inside it.
     */
    public record RestoreOp(int x0, int z0, int x1, int z1, int y0, int y1, Restorer source, ColumnFilter columns) {
        public RestoreOp(int x0, int z0, int x1, int z1, int y0, int y1, Restorer source) {
            this(x0, z0, x1, z1, y0, y1, source, null);
        }

        public boolean covers(int x, int z) {
            return columns == null || columns.has(x, z);
        }
    }

    private final Map<Long, BlockSpec> cells = new LinkedHashMap<>();
    private final List<TerrainOp> terrain = new ArrayList<>();
    private final List<SweepOp> sweeps = new ArrayList<>();
    private final List<RestoreOp> restores = new ArrayList<>();
    private final Map<String, Anchor> anchors = new LinkedHashMap<>();

    public static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    public static int keyX(long k) {
        return (int) (k >> 38);
    }

    public static int keyZ(long k) {
        return (int) ((k << 26) >> 38);
    }

    public static int keyY(long k) {
        return (int) ((k << 52) >> 52);
    }

    public void set(int x, int y, int z, BlockSpec spec) {
        cells.put(key(x, y, z), spec);
    }

    public BlockSpec get(int x, int y, int z) {
        return cells.get(key(x, y, z));
    }

    public void remove(int x, int y, int z) {
        cells.remove(key(x, y, z));
    }

    public Map<Long, BlockSpec> cells() {
        return Collections.unmodifiableMap(cells);
    }

    public void terrain(TerrainOp op) {
        terrain.add(op);
    }

    public List<TerrainOp> terrain() {
        return Collections.unmodifiableList(terrain);
    }

    public void sweep(SweepOp op) {
        sweeps.add(op);
    }

    public List<SweepOp> sweeps() {
        return Collections.unmodifiableList(sweeps);
    }

    public void restore(RestoreOp op) {
        restores.add(op);
    }

    public List<RestoreOp> restores() {
        return Collections.unmodifiableList(restores);
    }

    /** Places {@code spec} only where the plan has nothing yet. */
    public void setIfAbsent(int x, int y, int z, BlockSpec spec) {
        cells.putIfAbsent(key(x, y, z), spec);
    }

    public int size() {
        return cells.size();
    }

    /** Inclusive vertical range {minY, maxY} of the cells; null when empty. */
    public int[] yRange() {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (long k : cells.keySet()) {
            int y = keyY(k);
            lo = Math.min(lo, y);
            hi = Math.max(hi, y);
        }
        return lo == Integer.MAX_VALUE ? null : new int[]{lo, hi};
    }

    public void anchor(Anchor a) {
        anchors.put(a.name(), a);
    }

    public Map<String, Anchor> anchors() {
        return Collections.unmodifiableMap(anchors);
    }

    /** Inclusive horizontal bounds {minX, minZ, maxX, maxZ} of cells and terrain; null when empty. */
    public int[] bounds() {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (long k : cells.keySet()) {
            int x = keyX(k), z = keyZ(k);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }
        for (TerrainOp t : terrain) {
            minX = Math.min(minX, t.x0());
            maxX = Math.max(maxX, t.x1());
            minZ = Math.min(minZ, t.z0());
            maxZ = Math.max(maxZ, t.z1());
        }
        for (SweepOp t : sweeps) {
            minX = Math.min(minX, t.x0() - t.reach());
            maxX = Math.max(maxX, t.x1() + t.reach());
            minZ = Math.min(minZ, t.z0() - t.reach());
            maxZ = Math.max(maxZ, t.z1() + t.reach());
        }
        for (RestoreOp t : restores) {
            minX = Math.min(minX, t.x0());
            maxX = Math.max(maxX, t.x1());
            minZ = Math.min(minZ, t.z0());
            maxZ = Math.max(maxZ, t.z1());
        }
        return minX == Integer.MAX_VALUE ? null : new int[]{minX, minZ, maxX, maxZ};
    }

    /**
     * Computes connection states for fences, walls, panes/bars and fence gates' neighbors from the plan's own cells,
     * because blocks are placed without physics. Call once after all cells are set.
     */
    public void connect() {
        Map<Long, BlockSpec> updates = new LinkedHashMap<>();
        for (Map.Entry<Long, BlockSpec> e : cells.entrySet()) {
            BlockSpec b = e.getValue();
            if (!b.isFence() && !b.isWall() && !b.isPane()) continue;
            long k = e.getKey();
            int x = keyX(k), y = keyY(k), z = keyZ(k);
            Map<String, String> p = b.props();
            boolean[] conn = new boolean[4];
            for (Dir d : Dir.values()) {
                BlockSpec n = cells.get(key(x + d.dx, y, z + d.dz));
                conn[d.ordinal()] = n != null && connects(b, n, d);
            }
            if (b.isFence() || b.isPane()) {
                for (Dir d : Dir.values()) p.put(d.id(), Boolean.toString(conn[d.ordinal()]));
            } else {
                for (Dir d : Dir.values()) p.put(d.id(), conn[d.ordinal()] ? "low" : "none");
                boolean straightNS = conn[0] && conn[2] && !conn[1] && !conn[3];
                boolean straightEW = conn[1] && conn[3] && !conn[0] && !conn[2];
                BlockSpec above = cells.get(key(x, y + 1, z));
                boolean post = !(straightNS || straightEW) || (above != null && !above.isAir() && !above.isWall());
                p.put("up", Boolean.toString(post));
            }
            updates.put(k, b.withProps(p));
        }
        cells.putAll(updates);
    }

    /** Whether {@code self} attaches toward neighbor {@code n} lying in direction {@code d}. */
    private static boolean connects(BlockSpec self, BlockSpec n, Dir d) {
        if (n.isFenceGate()) {
            String f = n.prop("facing");
            if (f == null) return false;
            Dir gf = Dir.parse(f);
            // A gate facing north/south spans east-west and attaches on its east/west sides.
            return (gf == Dir.NORTH || gf == Dir.SOUTH) == (d == Dir.EAST || d == Dir.WEST);
        }
        if (self.isFence()) {
            if (n.isFence()) return self.material().startsWith("NETHER_BRICK") == n.material().startsWith("NETHER_BRICK");
            return n.isFullSolid();
        }
        if (self.isWall()) return n.isWall() || n.isPane() || n.isFullSolid();
        // panes and bars
        return n.isPane() || n.isWall() || n.isFullSolid();
    }
}
