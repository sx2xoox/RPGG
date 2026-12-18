package gg.resona.zone.build.sculpt;

import gg.resona.zone.build.Mat;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * Turns a {@link Sculpture} into blocks (docs/WORLD.md §7.1): the field is sampled 2×2×2 per block; full blocks,
 * slabs and stairs (straight, inner and outer corners, both halves) are chosen by matching the eight sub-samples, so
 * curved surfaces step at half-block resolution. Only a shell {@code shell} blocks deep is placed (the hidden core
 * stays empty). Thin parts (horn tips, legs of small figures) may fall back to walls.
 */
public final class Voxelizer {

    /** Placed occupancy, for follow-up details (hidden lights, hanging chimes). */
    public static final class Result {
        public final int x0, y0, z0, nx, ny, nz;
        final byte[] kind; // 0 empty, 1 full, 2 partial (slab/stair/wall), 3 hidden core

        Result(int x0, int y0, int z0, int nx, int ny, int nz) {
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
            this.kind = new byte[nx * ny * nz];
        }

        int idx(int x, int y, int z) {
            int i = x - x0, j = y - y0, k = z - z0;
            if (i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz) return -1;
            return (j * nz + k) * nx + i;
        }

        /** Any sculpture block (placed or hidden core). */
        public boolean solid(int x, int y, int z) {
            int i = idx(x, y, z);
            return i >= 0 && kind[i] != 0;
        }

        /** Hidden core (safe spot for a light block). */
        public boolean core(int x, int y, int z) {
            int i = idx(x, y, z);
            return i >= 0 && kind[i] == 3;
        }

        public int placed;
    }

    /**
     * Options: shell depth, parts allowed to become walls, world floor below which nothing is placed, and
     * {@code squareSteep}: on near-vertical surfaces (|normal y| < 0.42) half-block shapes become full blocks or are
     * left empty, so walls of drapery read as clean block faces instead of notched stair crumble; slopes and
     * near-horizontal surfaces keep their stairs and slabs.
     */
    public record Options(double shell, Set<String> thinParts, int minY, boolean squareSteep) {
        public Options(double shell, Set<String> thinParts, int minY) {
            this(shell, thinParts, minY, false);
        }

        public static Options standard() {
            return new Options(2.2, Set.of(), Integer.MIN_VALUE);
        }
    }

    private Voxelizer() {
    }

    public static Result voxelize(Sculpture s, Skin skin, BlockPlan plan, Options opt) {
        double[] b = s.bounds();
        int x0 = (int) Math.floor(b[0]) - 1, y0 = Math.max(opt.minY(), (int) Math.floor(b[1]) - 1), z0 = (int) Math.floor(b[2]) - 1;
        int x1 = (int) Math.ceil(b[3]) + 1, y1 = (int) Math.ceil(b[4]) + 1, z1 = (int) Math.ceil(b[5]) + 1;
        int nx = x1 - x0 + 1, ny = y1 - y0 + 1, nz = z1 - z0 + 1;
        Result r = new Result(x0, y0, z0, nx, ny, nz);
        // 1) sub-samples at half-block resolution
        int sx = nx * 2, sy = ny * 2, sz = nz * 2;
        boolean[] in = new boolean[sx * sy * sz];
        for (int j = 0; j < sy; j++) {
            double y = y0 + 0.25 + 0.5 * j;
            for (int k = 0; k < sz; k++) {
                double z = z0 + 0.25 + 0.5 * k;
                for (int i = 0; i < sx; i++) {
                    double x = x0 + 0.25 + 0.5 * i;
                    in[(j * sz + k) * sx + i] = s.d(x, y, z) < 0;
                }
            }
        }
        // 2) per block bits: bit = i + 2*k + 4*j (i east, k south, j up)
        int[] bits = new int[nx * ny * nz];
        for (int y = 0; y < ny; y++) {
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    int m = 0;
                    for (int j = 0; j < 2; j++) {
                        for (int k = 0; k < 2; k++) {
                            for (int i = 0; i < 2; i++) {
                                if (in[((y * 2 + j) * sz + (z * 2 + k)) * sx + (x * 2 + i)]) m |= 1 << (i + 2 * k + 4 * j);
                            }
                        }
                    }
                    bits[(y * nz + z) * nx + x] = m;
                }
            }
        }
        // 3) shapes and materials
        Skin.Cell cell = new Skin.Cell();
        String[] tag = new String[1];
        for (int y = 0; y < ny; y++) {
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    int idx = (y * nz + z) * nx + x;
                    int m = bits[idx];
                    if (m == 0) continue;
                    int wx = x0 + x, wy = y0 + y, wz = z0 + z;
                    double cx = wx + 0.5, cy = wy + 0.5, cz = wz + 0.5;
                    double d = s.eval(cx, cy, cz, tag);
                    Shape shape = shape(m, opt.thinParts().contains(tag[0]));
                    if (shape == null) continue;
                    if (shape.kind == Shape.FULL && d < -opt.shell() && allFull(bits, x, y, z, nx, ny, nz)) {
                        r.kind[idx] = 3;
                        continue;
                    }
                    fill(cell, s, wx, wy, wz, tag[0], d);
                    if (opt.squareSteep() && (shape.kind == Shape.STAIR || shape.kind == Shape.SLAB)
                            && Math.abs(cell.ny) < 0.42) {
                        if (Integer.bitCount(m) < 4) continue;
                        shape = TEMPLATES[0][1] instanceof Shape full ? full : shape;
                    }
                    Mat mat = skin.pick(cell);
                    if (mat == null) continue;
                    BlockSpec spec = shape.spec(mat);
                    if (spec == null) continue;
                    plan.set(wx, wy, wz, spec);
                    r.kind[idx] = (byte) (shape.kind == Shape.FULL ? 1 : 2);
                    r.placed++;
                }
            }
        }
        return r;
    }

    private static boolean allFull(int[] bits, int x, int y, int z, int nx, int ny, int nz) {
        int[][] n = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] o : n) {
            int a = x + o[0], b = y + o[1], c = z + o[2];
            if (a < 0 || b < 0 || c < 0 || a >= nx || b >= ny || c >= nz) return false;
            if (Integer.bitCount(bits[(b * nz + c) * nx + a]) < 7) return false;
        }
        return true;
    }

    private static void fill(Skin.Cell c, Sculpture s, int x, int y, int z, String part, double d) {
        c.x = x;
        c.y = y;
        c.z = z;
        c.part = part;
        c.depth = -d;
        double px = x + 0.5, py = y + 0.5, pz = z + 0.5, h = 0.6;
        double gx = s.d(px + h, py, pz) - s.d(px - h, py, pz);
        double gy = s.d(px, py + h, pz) - s.d(px, py - h, pz);
        double gz = s.d(px, py, pz + h) - s.d(px, py, pz - h);
        double len = Math.sqrt(gx * gx + gy * gy + gz * gz);
        if (len < 1e-9) {
            c.nx = 0;
            c.ny = 1;
            c.nz = 0;
        } else {
            c.nx = gx / len;
            c.ny = gy / len;
            c.nz = gz / len;
        }
        // enclosure: how much of a ring of probes 2 blocks out along the normal hemisphere is still inside
        int inside = 0, total = 0;
        double[][] probes = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1},
                {0.7, 0.7, 0}, {-0.7, 0.7, 0}, {0, 0.7, 0.7}, {0, 0.7, -0.7}, {0.7, 0, 0.7}, {-0.7, 0, 0.7},
                {0.7, 0, -0.7}, {-0.7, 0, -0.7}};
        for (double[] p : probes) {
            double dot = p[0] * c.nx + p[1] * c.ny + p[2] * c.nz;
            if (dot < -0.2) continue;
            total++;
            if (s.d(px + p[0] * 2.2, py + p[1] * 2.2, pz + p[2] * 2.2) < 0.3) inside++;
        }
        double enc = total == 0 ? 0 : inside / (double) total;
        if (c.ny < -0.5) enc = Math.max(enc, 0.45 + 0.4 * (-c.ny - 0.5));   // undersides read dark
        c.enclosure = Math.min(1, enc);
    }

    // ------------------------------------------------------------------ shape matching

    /** A block shape for a sub-sample mask. */
    static final class Shape {
        static final int FULL = 0, SLAB = 1, STAIR = 2, WALL = 3;
        final int kind;
        final boolean top;
        final Dir facing;
        final String stair;

        Shape(int kind, boolean top, Dir facing, String stair) {
            this.kind = kind;
            this.top = top;
            this.facing = facing;
            this.stair = stair;
        }

        BlockSpec spec(Mat m) {
            switch (kind) {
                case FULL:
                    return m.block();
                case SLAB:
                    return m.hasSlab() ? m.slab(top) : (m.hasStairs() ? m.stairs(Dir.NORTH, top) : m.block());
                case STAIR:
                    if (m.hasStairs()) return m.stairs(facing, top, stair);
                    return m.block();
                default:
                    BlockSpec w = m.wallOrNull();
                    return w != null ? w : m.block();
            }
        }
    }

    private static final int LOWER = 0x0F, UPPER = 0xF0;
    /** Quadrant (i, k) -> bit offset within a layer: i + 2k. 0 NW, 1 NE, 2 SW, 3 SE. */
    private static final Object[][] TEMPLATES = build();

    private static Object[][] build() {
        java.util.List<Object[]> t = new java.util.ArrayList<>();
        t.add(new Object[]{0xFF, new Shape(Shape.FULL, false, Dir.NORTH, "")});
        t.add(new Object[]{LOWER, new Shape(Shape.SLAB, false, Dir.NORTH, "")});
        t.add(new Object[]{UPPER, new Shape(Shape.SLAB, true, Dir.NORTH, "")});
        // quadrant masks within a layer
        int NW = 1, NE = 2, SW = 4, SE = 8;
        Object[][] straight = {{NW | NE, Dir.NORTH}, {SW | SE, Dir.SOUTH}, {NE | SE, Dir.EAST}, {NW | SW, Dir.WEST}};
        Object[][] outer = {{NW, Dir.NORTH, "outer_left"}, {NE, Dir.NORTH, "outer_right"}, {SE, Dir.SOUTH, "outer_left"},
                {SW, Dir.SOUTH, "outer_right"}};
        Object[][] inner = {{NW | NE | SE, Dir.NORTH, "inner_right"}, {NW | NE | SW, Dir.NORTH, "inner_left"},
                {NW | SW | SE, Dir.SOUTH, "inner_right"}, {NE | SW | SE, Dir.SOUTH, "inner_left"}};
        for (int half = 0; half < 2; half++) {
            boolean top = half == 1;
            int base = top ? UPPER : LOWER;
            int shift = top ? 0 : 4; // extension layer
            for (Object[] s : straight) t.add(new Object[]{base | ((int) s[0] << shift), new Shape(Shape.STAIR, top, (Dir) s[1], "straight")});
            for (Object[] s : outer) t.add(new Object[]{base | ((int) s[0] << shift), new Shape(Shape.STAIR, top, (Dir) s[1], (String) s[2])});
            for (Object[] s : inner) t.add(new Object[]{base | ((int) s[0] << shift), new Shape(Shape.STAIR, top, (Dir) s[1], (String) s[2])});
        }
        return t.toArray(new Object[0][]);
    }

    private static final Shape WALL_SHAPE = new Shape(Shape.WALL, false, Dir.NORTH, "");

    static Shape shape(int m, boolean thin) {
        int count = Integer.bitCount(m);
        Shape best = null;
        int bestD = 99;
        for (Object[] t : TEMPLATES) {
            int d = Integer.bitCount(m ^ (int) t[0]);
            if (d < bestD) {
                bestD = d;
                best = (Shape) t[1];
            }
        }
        if (bestD == 0) return best;
        if (count >= 7) return TEMPLATES[0][1] instanceof Shape s ? s : null;
        if (bestD == 1 && count >= 3) return best;
        if (thin && count >= 2) {
            // a vertical sliver through both layers reads as a post
            boolean lower = (m & LOWER) != 0, upper = (m & UPPER) != 0;
            if (lower && upper) return WALL_SHAPE;
        }
        if (count >= 5) return TEMPLATES[0][1] instanceof Shape s ? s : null;
        if (count == 4 && bestD <= 2) return best;
        return null;
    }
}
