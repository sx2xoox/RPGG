package gg.resona.zone.worldgen;

/**
 * Parametric gabled building used by the hub (guild hall, bank, smithy): stone base course, framed walls with
 * symmetric posts and centered windows, a door in the middle of the front, a stair roof with overhang whose ridge runs
 * along x, filled gables, and chandeliers. Front is the south (+z) or north (−z) long side.
 */
final class Buildings {

    private Buildings() {
    }

    /** Material set of a building. */
    record Style(String floor, String base, String post, String beam, String infill, String window, String roofStairs,
                 String roofBlock, String roofSlab, String door, String lantern) {
    }

    static final Style TIMBER = new Style("SPRUCE_PLANKS", "STONE_BRICKS", "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "CALCITE",
            "GLASS_PANE", "DARK_PRISMARINE_STAIRS", "DARK_PRISMARINE", "DARK_PRISMARINE_SLAB", "SPRUCE_DOOR", "LANTERN");

    static final Style CIVIC = new Style("POLISHED_ANDESITE", "STONE_BRICKS", "STONE_BRICKS", "STONE_BRICKS",
            "POLISHED_ANDESITE", "LIGHT_BLUE_STAINED_GLASS_PANE", "DEEPSLATE_TILE_STAIRS", "DEEPSLATE_TILES",
            "DEEPSLATE_TILE_SLAB", "DARK_OAK_DOOR", "LANTERN");

    static final Style FORGE = new Style("STONE_BRICKS", "COBBLESTONE", "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "STONE_BRICKS",
            "GLASS_PANE", "DEEPSLATE_TILE_STAIRS", "DEEPSLATE_TILES", "DEEPSLATE_TILE_SLAB", "SPRUCE_DOOR", "LANTERN");

    /**
     * Builds the shell. Coordinates are canvas-local, y = 0 is the ground surface (floor level).
     *
     * @param frontSouth true when the front (door) side is z1, else z0
     * @param wallTop    highest wall block y (top plate is wallTop + 1)
     * @param bay        target spacing of frame posts
     * @param openFront  front side has posts only (market shed / smithy)
     * @return roof ridge height (y of the highest roof row)
     */
    static int build(Canvas c, int x0, int z0, int x1, int z1, boolean frontSouth, int wallTop, int bay, boolean openFront,
                     Style s) {
        int frontZ = frontSouth ? z1 : z0;
        int cx2 = x0 + x1; // twice the center x
        // Floor and base course.
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                c.set(x, 0, z, edge ? s.base() : s.floor());
                for (int y = 1; y <= wallTop + 1; y++) c.set(x, y, z, BlockSpec.AIR);
            }
        }
        int[] postsX = posts(x0, x1, bay);
        int[] postsZ = posts(z0, z1, bay);
        // Long sides (front/back) along x.
        for (int side = 0; side < 2; side++) {
            int z = side == 0 ? z0 : z1;
            boolean front = z == frontZ;
            for (int x = x0; x <= x1; x++) {
                boolean post = contains(postsX, x);
                if (front && openFront && !post) continue;
                for (int y = 1; y <= wallTop; y++) {
                    if (post) c.set(x, y, z, States.along(s.post(), 'y'));
                    else if (y == 1) c.set(x, y, z, s.base());
                    else c.set(x, y, z, s.infill());
                }
            }
            if (!(front && openFront)) windows(c, postsX, z, true, wallTop, front ? door(x0, x1) : null, s);
        }
        // Short sides (gables) along z.
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? x0 : x1;
            for (int z = z0 + 1; z < z1; z++) {
                boolean post = contains(postsZ, z);
                if (openFront && z == frontZ) continue;
                for (int y = 1; y <= wallTop; y++) {
                    if (post) c.set(x, y, z, States.along(s.post(), 'y'));
                    else if (y == 1) c.set(x, y, z, s.base());
                    else c.set(x, y, z, s.infill());
                }
            }
            windows(c, postsZ, x, false, wallTop, null, s);
        }
        // Top plate beams.
        for (int x = x0; x <= x1; x++) {
            c.set(x, wallTop + 1, z0, States.along(s.beam(), 'x'));
            c.set(x, wallTop + 1, z1, States.along(s.beam(), 'x'));
        }
        for (int z = z0; z <= z1; z++) {
            c.set(x0, wallTop + 1, z, States.along(s.beam(), 'z'));
            c.set(x1, wallTop + 1, z, States.along(s.beam(), 'z'));
        }
        // Door.
        if (!openFront) {
            int[] d = door(x0, x1);
            Dir out = frontSouth ? Dir.SOUTH : Dir.NORTH;
            for (int i = 0; i < d.length; i++) {
                int x = d[i];
                String hinge = d.length == 2 ? (i == 0 ? "left" : "right") : "left";
                if (!frontSouth && d.length == 2) hinge = i == 0 ? "right" : "left";
                c.set(x, 1, frontZ, BlockSpec.of(s.door(), "facing=" + out.opposite().id() + ",half=lower,hinge=" + hinge + ",open=false"));
                c.set(x, 2, frontZ, BlockSpec.of(s.door(), "facing=" + out.opposite().id() + ",half=upper,hinge=" + hinge + ",open=false"));
                c.set(x, 0, frontZ, s.floor());
            }
        }
        // Roof: rows from z0-1 to z1+1, rising one block per row toward the ridge.
        int rz0 = z0 - 1, rz1 = z1 + 1;
        int rows = rz1 - rz0 + 1;
        int ridge = wallTop + 1 + (rows - 1) / 2;
        for (int z = rz0; z <= rz1; z++) {
            int i = Math.min(z - rz0, rz1 - z);
            int y = wallTop + 1 + i;
            boolean center = rows % 2 == 1 && z - rz0 == rz1 - z;
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                if (center) {
                    c.set(x, y, z, s.roofBlock());
                    c.set(x, y + 1, z, States.slab(s.roofSlab(), "bottom"));
                } else {
                    c.set(x, y, z, States.stairs(s.roofStairs(), z - rz0 < rz1 - z ? Dir.SOUTH : Dir.NORTH));
                }
            }
            // Gable fill under the roof row.
            if (z >= z0 && z <= z1) {
                for (int yy = wallTop + 2; yy < y; yy++) {
                    for (int x : new int[]{x0, x1}) c.set(x, yy, z, s.infill());
                }
            }
        }
        // Gable post and round window at the middle of each gable.
        int midZ2 = z0 + z1;
        for (int x : new int[]{x0, x1}) {
            if (midZ2 % 2 == 0) {
                int mz = midZ2 / 2;
                for (int yy = wallTop + 2; yy < ridge; yy++) c.set(x, yy, mz, States.along(s.post(), 'y'));
                if (ridge - 1 >= wallTop + 3) c.set(x, wallTop + 3, mz, s.window());
            }
        }
        // Chandeliers along the ridge.
        if (midZ2 % 2 == 0) {
            int mz = midZ2 / 2;
            int span = x1 - x0;
            int n = Math.max(1, span / 7);
            for (int k = 0; k < n; k++) {
                int lx = x0 + (int) Math.round((k + 1) * span / (double) (n + 1));
                for (int yy = wallTop; yy < ridge; yy++) c.set(lx, yy, mz, States.axis("IRON_CHAIN", 'y'));
                c.set(lx, wallTop - 1, mz, States.hanging(s.lantern()));
            }
        }
        return ridge;
    }

    /** Door columns centered on the front: 1 wide for odd widths, 2 wide for even widths. */
    static int[] door(int x0, int x1) {
        int w = x1 - x0 + 1;
        int mid = (x0 + x1) / 2;
        return w % 2 == 1 ? new int[]{mid} : new int[]{mid, mid + 1};
    }

    /** Symmetric post positions from a to b (inclusive ends) about {@code bay} apart. */
    static int[] posts(int a, int b, int bay) {
        int len = b - a;
        int n = Math.max(1, Math.round(len / (float) bay));
        int[] out = new int[n + 1];
        for (int i = 0; i <= n; i++) out[i] = a + Math.round(i * len / (float) n);
        // Keep symmetric: mirror the first half onto the second.
        for (int i = 0; i <= n / 2; i++) out[n - i] = a + b - out[i];
        return out;
    }

    private static boolean contains(int[] a, int v) {
        for (int x : a) if (x == v) return true;
        return false;
    }

    /** Centered windows in each bay; along x when {@code alongX} (fixed z = {@code fixed}), else along z. */
    private static void windows(Canvas c, int[] posts, int fixed, boolean alongX, int wallTop, int[] doorCols, Buildings.Style s) {
        for (int i = 0; i + 1 < posts.length; i++) {
            int a = posts[i] + 1, b = posts[i + 1] - 1;
            int w = b - a + 1;
            if (w < 1) continue;
            if (doorCols != null && overlaps(a, b, doorCols)) continue;
            int ww = w >= 5 ? (w % 2 == 1 ? 3 : 2) : (w % 2 == 1 ? 1 : 2);
            if (w <= 2) ww = w == 2 ? 2 : 1;
            int start = a + (w - ww) / 2;
            int top = Math.min(wallTop - 1, 4);
            for (int k = start; k < start + ww; k++) {
                for (int y = 2; y <= top; y++) {
                    if (alongX) c.set(k, y, fixed, s.window());
                    else c.set(fixed, y, k, s.window());
                }
            }
        }
    }

    private static boolean overlaps(int a, int b, int[] cols) {
        for (int x : cols) if (x >= a && x <= b) return true;
        return false;
    }
}
