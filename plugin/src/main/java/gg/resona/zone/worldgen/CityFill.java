package gg.resona.zone.worldgen;

import gg.resona.zone.build.kit.Trees;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Fills the open ground of Lumen Harbor with a lived-in town: paved lanes, townhouse rows packed along every lane,
 * street lamps, and gardens, wells, carts and trees in what is left (docs/WORLD.md §3.1). The hub disc
 * ({@link HubPlanner}) and the walled ring round it ({@code LumenCity}) share it, so both read as one town.
 *
 * <p>All coordinates are hub-local on a flat ground at y 0. The caller marks what already stands as used; nothing is
 * ever placed on a used column. Every choice is a pure function of the coordinates.
 */
public final class CityFill {

    /** The street that rings the hub disc just outside its rim. */
    public static final double RING = 65.5;
    private static final double RING_HALF = 2.0;
    /** South of this the ground drops to the beaches: no ring street, no houses in the ring. */
    public static final int RING_SOUTH = 32;

    /** Lanes inside the disc: x0, z0, x1, z1, ... (3 wide), from the main streets out to the ring street. */
    private static final int[][] LANES = {
            {-3, -21, -20, -21, -44, -24, -64, -24},      // behind the guild hall to the west ring
            {-24, 27, -40, 27, -64, 29},                  // harbour quay to the west ring
            {24, 27, 40, 27, 64, 29},                     // harbour quay to the east ring
            {30, -19, 66, -19},                           // rift court to the chapel and the east ring
            {-50, -23, -50, -42},                         // up the west side of the mill green
            {38, 27, 38, 17, 36, 3},                      // market road down to the harbour lane, behind the smithy
    };

    private static final String[] LANE = {"COBBLESTONE", "ANDESITE", "STONE_BRICKS", "COBBLESTONE", "MOSSY_COBBLESTONE", "GRAVEL"};

    private final Canvas c;
    private final HubHouses.Lots lots;
    private final Set<Long> used = new HashSet<>();
    private final Set<Long> street = new HashSet<>();
    private final Set<Long> area = new HashSet<>();
    private final int salt;
    private int rows;
    private double rim = Double.MAX_VALUE;

    public CityFill(BlockPlan plan, int cx, int baseY, int cz, int salt) {
        this(new Canvas(plan, cx, baseY, cz), new HubHouses.Lots(), salt);
    }

    CityFill(Canvas c, HubHouses.Lots lots, int salt) {
        this.c = c;
        this.lots = lots;
        this.salt = salt;
    }

    private static long k(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static int h(int x, int z, int s) {
        return HubPlanner.hash(x, z, s);
    }

    /** Whether the column belongs to the ring street. */
    public static boolean ring(int x, int z) {
        return z <= RING_SOUTH && Math.abs(Math.hypot(x, z) - RING) <= RING_HALF;
    }

    /** Whether the column belongs to one of the disc's lanes. */
    static boolean lane(int x, int z) {
        for (int[] l : LANES) {
            for (int i = 0; i + 3 < l.length; i += 2) {
                double dx = l[i + 2] - l[i], dz = l[i + 3] - l[i + 1];
                double t = Math.clamp(((x - l[i]) * dx + (z - l[i + 1]) * dz) / (dx * dx + dz * dz), 0, 1);
                if (Math.hypot(x - l[i] - dx * t, z - l[i + 1] - dz * t) < 1.6) return true;
            }
        }
        return false;
    }

    /** Nothing overhangs past this distance from the centre. */
    void rim(double r) {
        rim = r;
    }

    /** Declares a column as open town ground. */
    public void open(int x, int z) {
        area.add(k(x, z));
    }

    /** Declares a column as street (houses front onto it; paved by {@link #pave} or by the caller). */
    public void street(int x, int z) {
        street.add(k(x, z));
        used.add(k(x, z));
    }

    /** Takes a square of columns out of the open ground. */
    public void use(int x, int z, int r) {
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) used.add(k(x + dx, z + dz));
    }

    public boolean isStreet(int x, int z) {
        return street.contains(k(x, z));
    }

    public boolean free(int x, int z) {
        return area.contains(k(x, z)) && !used.contains(k(x, z));
    }

    private boolean free(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (!free(x, z)) return false;
        return true;
    }

    /** Worn cobble paving with a dressed crown stone now and then; neighbours share a patch, never a checker. */
    public void pave(int x, int z) {
        double p = gg.resona.zone.build.Rand.patch(salt * 77L + 5, x, z, 2.6) * 0.5 + 0.5;
        int i = (int) Math.clamp(p * LANE.length + (h(x, z, 40) - 50) / 90.0, 0, LANE.length - 1);
        c.set(x, 0, z, LANE[i]);
        c.setIfAbsent(x, 1, z, BlockSpec.AIR);
        c.setIfAbsent(x, 2, z, BlockSpec.AIR);
    }

    // ------------------------------------------------------------------ houses

    private static final String[] PLASTER = {"CALCITE", "WHITE_TERRACOTTA", "CALCITE", "LIGHT_BLUE_TERRACOTTA", "WHITE_TERRACOTTA",
            "YELLOW_TERRACOTTA", "PINK_TERRACOTTA", "CALCITE"};
    private static final String[] FRAME = {"STRIPPED_SPRUCE_LOG", "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG"};
    private static final String[] SHUTTER = {"WARPED", "DARK_OAK", "BIRCH", "MANGROVE", "SPRUCE"};

    /**
     * Packs house rows along the streets: three joined houses where they fit, then pairs, then single and small ones,
     * so the frontage closes up and only real gaps stay open.
     */
    public void houses() {
        List<int[]> order = new ArrayList<>();
        for (long a : area) order.add(new int[]{(int) (a >> 32), (int) a});
        // round the town by bearing, so a row grows out of its neighbour's end instead of leaving odd slivers
        order.sort(java.util.Comparator.<int[]>comparingDouble(p -> Math.round(Math.atan2(p[1], p[0]) * 40) / 40.0)
                .thenComparingDouble(p -> Math.hypot(p[0], p[1])).thenComparingInt(p -> p[0]).thenComparingInt(p -> p[1]));
        for (int n = 3; n >= 0; n--) {
            for (int gap = 2; gap <= (n <= 1 ? 5 : 3); gap++) {     // a slanting street leaves single houses a front path
                for (int[] p : order) {
                    if (!free(p[0], p[1])) continue;
                    for (Dir f : Dir.values()) if (row(p[0], p[1], f, n, gap)) break;
                }
            }
        }
    }

    /** Tries a row of {@code n} houses (0 = one small cottage) whose left front corner is at (x, z). */
    private boolean row(int x, int z, Dir facing, int n, int gap) {
        HubHouses.House[] hs = new HubHouses.House[Math.max(1, n)];
        int w = 0, d = 0;
        for (int i = 0; i < hs.length; i++) {
            hs[i] = house(x * 31 + z * 17 + facing.ordinal() * 7 + i * 101, n == 0, i, hs.length);
            w += hs[i].w();
            d = Math.max(d, hs[i].d());
        }
        Canvas rc = c.facing(x, 0, z, facing);
        int ox = c.worldX(0, 0), oz = c.worldZ(0, 0);
        int left = hs[0].chimney() == -1 ? 2 : 1, right = hs[hs.length - 1].chimney() == 1 ? 2 : 1;
        for (int lx = -left; lx < w + right; lx++) {
            for (int lz = -1; lz <= d + 3; lz++) {
                if (!free(rc.worldX(lx, lz) - ox, rc.worldZ(lx, lz) - oz)) return false;
            }
        }
        // every door needs its street
        int off = 0;
        for (HubHouses.House h : hs) {
            boolean ok = false;
            for (int g = 1; g <= gap && !ok; g++) {
                int sx = rc.worldX(off + h.door(), -g) - ox, sz = rc.worldZ(off + h.door(), -g) - oz;
                ok = isStreet(sx, sz);
                if (!ok && !free(sx, sz)) return false;
            }
            if (!ok) return false;
            off += h.w();
        }
        HubHouses.row(c, lots, x, z, facing, hs);
        off = 0;
        for (HubHouses.House h : hs) {
            for (int g = 2; g <= gap; g++) {
                int sx = rc.worldX(off + h.door(), -g) - ox, sz = rc.worldZ(off + h.door(), -g) - oz;
                if (isStreet(sx, sz)) break;
                pave(sx, sz);
                used.add(k(sx, sz));
            }
            off += h.w();
        }
        for (int lx = -left; lx < w + right; lx++) {
            for (int lz = -1; lz <= d + 3; lz++) used.add(k(rc.worldX(lx, lz) - ox, rc.worldZ(lx, lz) - oz));
        }
        rows++;
        return true;
    }

    private HubHouses.House house(int seed, boolean small, int i, int n) {
        int a = h(seed, 3, salt), b = h(seed, 5, salt + 1), e = h(seed, 7, salt + 2), g = h(seed, 11, salt + 3);
        int w = small ? 5 : 5 + a % 4, d = small ? 5 : 6 + b % 3;
        boolean side = n > 1 ? e < 65 : e < 45;
        int floors = small ? 1 : g < 80 ? 2 : 1;
        HubHouses.Roof roof = b < 40 ? HubHouses.Roof.TEAL : b < 68 ? HubHouses.Roof.CLAY : b < 90 ? HubHouses.Roof.SLATE : HubHouses.Roof.SHINGLE;
        int chimney = a < 25 ? 2 : i == 0 && a < 50 ? -1 : i == n - 1 && a < 80 ? 1 : 0;
        int door = 2 + (w >= 7 && g % 2 == 0 ? 1 : 0);
        return new HubHouses.House(w, d, floors, side, !side && w <= 6 ? 2 : 1, PLASTER[(a * 7 + b) % PLASTER.length], e % 3 == 0,
                FRAME[g % FRAME.length], roof, side && g % 3 != 0, chimney, chimney != 0 && e % 7 == 0,
                SHUTTER[(b + g) % SHUTTER.length], 0, door, a % 8);
    }

    public int rows() {
        return rows;
    }

    // ------------------------------------------------------------------ lamps, gardens, street furniture

    /** Lamp posts at the street edges, at least {@code gap} blocks apart. */
    public void lamps(int gap) {
        List<int[]> placed = new ArrayList<>();
        List<long[]> cells = sorted();
        for (long[] q : cells) {
            int x = (int) q[0], z = (int) q[1];
            if (!free(x, z)) continue;
            Dir to = null;
            for (Dir f : Dir.values()) if (isStreet(x + f.dx, z + f.dz)) to = f;
            if (to == null) continue;
            boolean near = false;
            for (int[] p : placed) near |= Math.hypot(p[0] - x, p[1] - z) < gap;
            if (near || !clear(x, z, 6) || !clear(x + to.dx, z + to.dz, 6)) continue;
            c.set(x, 1, z, "STONE_BRICK_WALL");
            for (int y = 2; y <= 4; y++) c.set(x, y, z, "DARK_OAK_FENCE");
            c.set(x + to.dx, 4, z + to.dz, "DARK_OAK_FENCE");
            c.set(x + to.dx, 3, z + to.dz, States.hanging("LANTERN"));
            c.set(x, 5, z, States.slab("DARK_OAK_SLAB", "bottom"));
            used.add(k(x, z));
            placed.add(new int[]{x, z});
        }
    }

    private boolean clear(int x, int z, int h) {
        for (int y = 1; y <= h; y++) {
            BlockSpec b = c.get(x, y, z);
            if (b != null && !b.isAir()) return false;
        }
        return true;
    }

    /** Area cells in a stable shuffled order. */
    private List<long[]> sorted() {
        List<long[]> l = new ArrayList<>();
        for (long a : area) {
            int x = (int) (a >> 32), z = (int) a;
            l.add(new long[]{x, z, gg.resona.zone.build.Rand.mix(a * 31 + salt)});
        }
        l.sort(java.util.Comparator.comparingLong(p -> p[2]));
        return l;
    }

    /** Big plots first, then small dressing, then the worn verge along the paving. */
    public void gardens() {
        List<long[]> cells = sorted();
        int n = 0;
        for (int r = 3; r >= 1; r--) {
            for (long[] q : cells) {
                int x = (int) q[0], z = (int) q[1];
                if (!free(x - r, z - r, x + r, z + r)) continue;
                if (r == 1 && n % 3 == 2) {      // leave some lawn between the small things
                    n++;
                    use(x, z, 1);
                    continue;
                }
                if (r == 3) big(x, z, n++);
                else if (r == 2) medium(x, z, n++);
                else small(x, z, n++);
                use(x, z, r);
            }
        }
        for (long[] q : cells) {
            int x = (int) q[0], z = (int) q[1];
            if (c.get(x, 0, z) != null || c.get(x, 1, z) != null) continue;
            boolean by = false;
            for (Dir f : Dir.values()) by |= isStreet(x + f.dx, z + f.dz);
            if (by && h(x, z, 41) < 55) c.set(x, 0, z, h(x, z, 42) < 50 ? "COARSE_DIRT" : h(x, z, 42) < 80 ? "GRAVEL" : "MOSS_BLOCK");
        }
    }

    /** 7×7: hedged kitchen garden, a paved court with a well, or a shade tree with benches. */
    private void big(int x, int z, int n) {
        switch (n % 4) {
            case 0, 2 -> plot(x, z, 3, n);
            case 1 -> {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) if (Math.hypot(dx, dz) < 3.7) pave(x + dx, z + dz);
                }
                well(x, z);
                for (int s : new int[]{-1, 1}) {
                    c.set(x + 3 * s, 1, z, States.stairs("SPRUCE_STAIRS", s < 0 ? Dir.WEST : Dir.EAST));
                    c.set(x + 3 * s, 1, z + 1, States.stairs("SPRUCE_STAIRS", s < 0 ? Dir.WEST : Dir.EAST));
                }
            }
            default -> {
                tree(x, z, n);
                for (int s : new int[]{-1, 1}) c.set(x + s, 1, z + 2, States.stairs("SPRUCE_STAIRS", Dir.NORTH));
                flowers(x, z, 3, n);
            }
        }
    }

    private void medium(int x, int z, int n) {
        switch (n % 5) {
            case 0 -> plot(x, z, 2, n);
            case 1, 3 -> {
                tree(x, z, n);
                flowers(x, z, 2, n);
            }
            case 2 -> { // washing line between two posts
                for (int s : new int[]{-2, 2}) for (int y = 1; y <= 2; y++) c.set(x + s, y, z, "SPRUCE_FENCE");
                String[] cloth = {"WHITE", "LIGHT_BLUE", "RED", "YELLOW"};
                for (int dx = -2; dx <= 2; dx++) c.set(x + dx, 3, z, "SPRUCE_FENCE");
                for (int dx = -1; dx <= 1; dx++) {
                    c.set(x + dx, 2, z + 1, BlockSpec.of(cloth[Math.floorMod(n + dx, 4)] + "_WALL_BANNER", "facing=south"));
                    c.set(x + dx, 2, z, "SPRUCE_FENCE");
                }
                c.set(x + 1, 1, z - 1, BlockSpec.of("WATER_CAULDRON", "level=3"));
                c.set(x - 1, 1, z - 1, BlockSpec.of("BARREL", "facing=up"));
            }
            default -> { // flower knot in a low stone rim
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int m = Math.max(Math.abs(dx), Math.abs(dz));
                        if (Math.abs(dx) + Math.abs(dz) == 4) continue;
                        if (m == 2) c.set(x + dx, 1, z + dz, States.slab(h(x + dx, z + dz, 43) < 40 ? "MOSSY_STONE_BRICK_SLAB" : "STONE_BRICK_SLAB", "bottom"));
                        else {
                            c.set(x + dx, 0, z + dz, "GRASS_BLOCK");
                            c.set(x + dx, 1, z + dz, FLOWERS[Math.floorMod(n + (dx == 0 || dz == 0 ? 0 : 1), FLOWERS.length)]);
                        }
                    }
                }
                c.set(x, 1, z, "FLOWERING_AZALEA");
            }
        }
    }

    private void small(int x, int z, int n) {
        switch (n % 7) {
            case 0 -> {
                c.set(x, 1, z, BlockSpec.of("BARREL", "facing=up"));
                c.set(x + 1, 1, z, BlockSpec.of("BARREL", "facing=north"));
                c.set(x, 2, z, BlockSpec.of("BARREL", "facing=east"));
                c.set(x, 1, z + 1, "SPRUCE_PLANKS");
            }
            case 1 -> {
                c.set(x, 1, z, BlockSpec.of("AZALEA_LEAVES", "persistent=true"));
                c.set(x + 1, 1, z, BlockSpec.of("FLOWERING_AZALEA_LEAVES", "persistent=true"));
                c.set(x, 1, z + 1, BlockSpec.of("AZALEA_LEAVES", "persistent=true"));
                c.set(x, 2, z, BlockSpec.of("FLOWERING_AZALEA_LEAVES", "persistent=true"));
            }
            case 3 -> {
                for (int dx = -1; dx <= 1; dx++) c.set(x + dx, 1, z, States.axis("SPRUCE_LOG", 'z'));
                c.set(x, 2, z, States.axis("SPRUCE_LOG", 'z'));
                c.set(x + 1, 1, z + 1, States.axis("STRIPPED_SPRUCE_LOG", 'y'));
            }
            case 4 -> {
                c.set(x, 1, z, States.axis("HAY_BLOCK", 'y'));
                c.set(x + 1, 1, z, States.axis("HAY_BLOCK", 'x'));
                c.set(x, 1, z - 1, "COMPOSTER");
            }
            case 6 -> {
                for (int dx = -1; dx <= 1; dx++) c.set(x + dx, 1, z, States.stairs("SPRUCE_STAIRS", Dir.NORTH));
                c.set(x + 1, 1, z + 1, "DECORATED_POT");
            }
            default -> flowers(x, z, 1, n);
        }
    }

    private static final String[] FLOWERS = {"RED_TULIP", "CORNFLOWER", "OXEYE_DAISY", "ALLIUM", "PINK_TULIP", "AZURE_BLUET", "POPPY"};

    private void flowers(int x, int z, int r, int n) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (c.get(x + dx, 1, z + dz) != null || h(x + dx, z + dz, 44) >= 45) continue;
                c.set(x + dx, 0, z + dz, "GRASS_BLOCK");
                c.set(x + dx, 1, z + dz, h(x + dx, z + dz, 45) < 45 ? "SHORT_GRASS" : FLOWERS[Math.floorMod(n + dx / 2, FLOWERS.length)]);
            }
        }
    }

    private void tree(int x, int z, int n) {
        c.set(x, 0, z, "GRASS_BLOCK");
        long s = salt * 1000L + n;
        BlockPlan t = new BlockPlan();       // grown in local coordinates, so the town is the same wherever it stands
        if (n % 3 == 0) Trees.birch(t, x, 0, z, 6, s);
        else if (n % 3 == 1) Trees.oak(t, x, 0, z, 5, s);
        else {
            for (int k = 1; k <= 4; k++) t.set(x, k, z, States.axis("CHERRY_LOG", 'y'));
            Trees.blob(t, x + 0.5, 5.6, z + 0.5, 2.9, 2.0, "CHERRY_LEAVES", s, 0.25);
        }
        t.cells().forEach((key, b) -> {
            int tx = BlockPlan.keyX(key), tz = BlockPlan.keyZ(key);
            if (Math.hypot(tx, tz) <= rim) c.setIfAbsent(tx, BlockPlan.keyY(key), tz, b);
        });
    }

    /** Fenced crop beds round a watered row. */
    private void plot(int x, int z, int r, int n) {
        String[] crops = {"WHEAT", "CARROTS", "POTATOES", "BEETROOTS"};
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                boolean rim = Math.abs(dx) == r || Math.abs(dz) == r;
                if (rim) {
                    boolean gate = dx == 0 && dz == r;
                    c.set(x + dx, 1, z + dz, gate ? BlockSpec.of("SPRUCE_FENCE_GATE", "facing=south,open=false,in_wall=false")
                            : BlockSpec.of("SPRUCE_FENCE"));
                } else if (dx == 0) {
                    c.set(x, 0, z + dz, dz == 0 ? "WATER" : "DIRT_PATH");
                    if (dz == 0) {
                        c.set(x, -1, z, "DIRT");
                        c.set(x, 1, z, States.slab("SPRUCE_SLAB", "bottom"));
                    }
                } else {
                    c.set(x + dx, 0, z + dz, BlockSpec.of("FARMLAND", "moisture=7"));
                    String crop = crops[Math.floorMod(n + dx, crops.length)];
                    c.set(x + dx, 1, z + dz, BlockSpec.of(crop, "age=" + (crop.equals("BEETROOTS") ? 3 : 7)));
                }
            }
        }
    }

    private void well(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean mid = dx == 0 && dz == 0, corner = dx != 0 && dz != 0;
                c.set(x + dx, -1, z + dz, "STONE_BRICKS");
                c.set(x + dx, 0, z + dz, mid ? "WATER" : "MOSSY_STONE_BRICKS");
                if (!mid) c.set(x + dx, 1, z + dz, corner ? "STONE_BRICKS" : "STONE_BRICK_WALL");
                if (corner) for (int y = 2; y <= 3; y++) c.set(x + dx, y, z + dz, "DARK_OAK_FENCE");
                c.set(x + dx, 4, z + dz, mid ? BlockSpec.of("DARK_PRISMARINE") : States.slab("DARK_PRISMARINE_SLAB", "bottom"));
            }
        }
        c.set(x, 5, z, States.slab("DARK_PRISMARINE_SLAB", "bottom"));
        c.set(x, 3, z, States.hanging("LANTERN"));
    }

    /**
     * One garden piece on level ground, for the country settlements: half-size 3 (crop plot, well court, shade tree),
     * 2 (plot, tree, washing line, flower knot) or 1 (barrels, bushes, logs, hay, bench).
     */
    public static void piece(BlockPlan plan, int x, int y, int z, int half, int n) {
        CityFill f = new CityFill(plan, x, y, z, 3);
        if (half == 3) f.big(0, 0, n);
        else if (half == 2) f.medium(0, 0, n);
        else f.small(0, 0, n);
    }

    // ------------------------------------------------------------------ the chapel of the First Toll

    /**
     * Harbour chapel with a bell spire, front facing south at (x, z): a buttressed calcite nave under a steep teal
     * roof, tall coloured windows, and a square tower over the door that carries the town's skyline.
     */
    void chapel(int x, int z) {
        int hw = 4, len = 16;                     // nave x-4..x+4, z-len..z
        String wall = "CALCITE";
        for (int dx = -hw; dx <= hw; dx++) {
            for (int dz = 0; dz <= len; dz++) {
                int zz = z - dz;
                boolean rim = Math.abs(dx) == hw || dz == 0 || dz == len;
                c.set(x + dx, 0, zz, rim ? "STONE_BRICKS" : Math.abs(dx) <= 0 ? "DARK_PRISMARINE" : "POLISHED_ANDESITE");
                c.set(x + dx, -1, zz, "COBBLESTONE");
                for (int y = 1; y <= 7; y++) {
                    BlockSpec b = BlockSpec.AIR;
                    if (rim) {
                        boolean pier = (Math.abs(dx) == hw && dz % 4 == 0) || (Math.abs(dx) == hw && (dz == 0 || dz == len));
                        boolean win = Math.abs(dx) == hw && dz % 4 == 2 && y >= 3 && y <= 6;
                        b = win ? BlockSpec.of(y == 6 ? "LIGHT_BLUE_STAINED_GLASS" : "CYAN_STAINED_GLASS")
                                : BlockSpec.of(pier || y == 1 ? (h(x + dx + y, zz, 46) < 20 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS") : wall);
                        if (y == 7) b = States.axis("DARK_OAK_LOG", Math.abs(dx) == hw ? 'z' : 'x');
                    }
                    c.set(x + dx, y, zz, b);
                }
            }
        }
        // buttresses
        for (int s : new int[]{-1, 1}) {
            for (int dz = 4; dz <= 12; dz += 4) {
                for (int y = 0; y <= 4; y++) c.set(x + s * (hw + 1), y, z - dz, "STONE_BRICKS");
                c.set(x + s * (hw + 1), 5, z - dz, States.stairs("STONE_BRICK_STAIRS", s < 0 ? Dir.EAST : Dir.WEST));
            }
        }
        // roof: 2:1 pitch, ridge along z
        for (int i = 0; i <= hw + 1; i++) {
            int y = 7 + Math.max(0, i * 2 - 1);
            for (int dz = -1; dz <= len + 1; dz++) {
                for (int s : new int[]{-1, 1}) {
                    int dx = s * (hw + 1 - i);
                    if (i == hw + 1) {
                        c.set(x, y - 1, z - dz, "DARK_PRISMARINE");
                        c.set(x, y, z - dz, States.slab("DARK_PRISMARINE_SLAB", "bottom"));
                        continue;
                    }
                    Dir up = s < 0 ? Dir.EAST : Dir.WEST;
                    c.set(x + dx, y, z - dz, States.stairs("DARK_PRISMARINE_STAIRS", up));
                    if (i > 0) c.set(x + dx, y - 1, z - dz, "DARK_PRISMARINE");
                }
            }
            // gables
            if (i > 0 && i <= hw) {
                for (int dz : new int[]{0, len}) {
                    for (int dx = -(hw - i); dx <= hw - i; dx++) {
                        for (int yy = 8; yy <= y + 1; yy++) {
                            if (yy <= 7 + 2 * (hw + 1 - Math.abs(dx)) - 3) c.setIfAbsent(x + dx, yy, z - dz, BlockSpec.of(wall));
                        }
                    }
                }
            }
        }
        // rose window in the back gable
        for (int[] p : new int[][]{{0, 9}, {0, 10}, {-1, 9}, {1, 9}, {0, 8}}) c.set(x + p[0], p[1], z - len, "CYAN_STAINED_GLASS");
        // tower 5×5 over the door
        int top = 19;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = 0; dz <= 4; dz++) {
                boolean rim = Math.abs(dx) == 2 || dz == 0 || dz == 4, corner = Math.abs(dx) == 2 && (dz == 0 || dz == 4);
                for (int y = 1; y <= top; y++) {
                    BlockSpec b;
                    if (!rim) b = y == 13 ? BlockSpec.of("SPRUCE_PLANKS") : BlockSpec.AIR;
                    else if (corner) b = BlockSpec.of(y % 6 == 0 ? "POLISHED_ANDESITE" : h(x + dx * 3 + y, z + dz, 47) < 15 ? "CRACKED_STONE_BRICKS" : "STONE_BRICKS");
                    else if (y >= 14 && y <= 17) b = y == 14 ? BlockSpec.of("STONE_BRICK_WALL") : BlockSpec.AIR;
                    else if (y == 13 || y == 18) b = BlockSpec.of("POLISHED_ANDESITE");
                    else if (dx == 0 && dz == 0 && y >= 8 && y <= 10) b = BlockSpec.of("CYAN_STAINED_GLASS");
                    else b = BlockSpec.of(wall);
                    if (dz == 4 && y <= 5 && Math.abs(dx) <= 1) b = BlockSpec.AIR;   // tower opens into the nave
                    c.set(x + dx, y, z - dz, b);
                }
            }
        }
        c.set(x, 18, z - 2, States.axis("DARK_OAK_LOG", 'x'));
        c.set(x - 1, 18, z - 2, States.axis("DARK_OAK_LOG", 'x'));
        c.set(x + 1, 18, z - 2, States.axis("DARK_OAK_LOG", 'x'));
        c.set(x, 17, z - 2, BlockSpec.of("BELL", "attachment=ceiling,facing=north"));
        for (int s : new int[]{-1, 1}) c.set(x + s, 17, z - 2, States.hanging("LANTERN"));
        // cornice and spire
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -1; dz <= 5; dz++) {
                int m = Math.max(Math.abs(dx), Math.abs(dz - 2));
                if (m == 3) c.set(x + dx, top, z - dz, States.stairs("STONE_BRICK_STAIRS", Dir.of(-dx, dz - 2), "top"));
            }
        }
        for (int i = 0; i < 6; i++) {
            int r = i < 2 ? 2 : i < 4 ? 1 : 0;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int m = Math.max(Math.abs(dx), Math.abs(dz));
                    boolean step = i % 2 == 1 && m == r && r > 0;
                    c.set(x + dx, top + 1 + i, z - 2 + dz, step ? States.stairs("DARK_PRISMARINE_STAIRS",
                            Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? Dir.EAST : Dir.WEST) : (dz < 0 ? Dir.SOUTH : Dir.NORTH))
                            : BlockSpec.of("DARK_PRISMARINE"));
                }
            }
        }
        c.set(x, top + 7, z - 2, "WAXED_OXIDIZED_CHISELED_COPPER");
        c.set(x, top + 8, z - 2, States.upright("WAXED_OXIDIZED_LIGHTNING_ROD"));
        // doors, step, lamps
        c.set(x, 1, z, BlockSpec.of("DARK_OAK_DOOR", "facing=north,half=lower,hinge=left,open=false"));
        c.set(x, 2, z, BlockSpec.of("DARK_OAK_DOOR", "facing=north,half=upper,hinge=left,open=false"));
        c.set(x, 3, z, "CHISELED_STONE_BRICKS");
        for (int s : new int[]{-1, 1}) {
            c.set(x + s, 3, z + 1, "DARK_OAK_FENCE");
            c.set(x + s, 2, z + 1, States.hanging("LANTERN"));
        }
        for (int dx = -1; dx <= 1; dx++) c.set(x + dx, 0, z + 1, "POLISHED_ANDESITE");
        // pews and altar
        for (int dz = 6; dz <= 11; dz += 2) {
            for (int dx : new int[]{-3, -2, 2, 3}) c.set(x + dx, 1, z - dz, States.stairs("DARK_OAK_STAIRS", Dir.SOUTH));
        }
        for (int dx = -1; dx <= 1; dx++) c.set(x + dx, 1, z - 14, dx == 0 ? BlockSpec.of("CHISELED_DEEPSLATE") : BlockSpec.of("POLISHED_DEEPSLATE"));
        c.set(x, 2, z - 14, States.upright("AMETHYST_CLUSTER"));
        for (int s : new int[]{-1, 1}) {
            c.set(x + s, 2, z - 14, BlockSpec.of("CANDLE", "candles=3,lit=true"));
            c.set(x + 3 * s, 6, z - 8, States.hanging("LANTERN"));
            c.set(x + 3 * s, 7, z - 8, "DARK_OAK_PLANKS");
            c.set(x + 3 * s, 6, z - 13, States.hanging("LANTERN"));
            c.set(x + 3 * s, 7, z - 13, "DARK_OAK_PLANKS");
        }
        lots.boxes.add(new int[]{x - hw - 1, z - len - 1, x + hw + 1, z + 1});
    }
}
