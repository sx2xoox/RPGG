package gg.resona.zone.build.dunes;

import gg.resona.zone.build.kit.Infill;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Adobe;
import gg.resona.zone.build.kit.Arches;
import gg.resona.zone.build.kit.Canopy;
import gg.resona.zone.build.kit.Desert;
import gg.resona.zone.build.kit.Domes;
import gg.resona.zone.build.kit.Palms;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * 오아시스 대상단 숙소 (Oasis Caravanserai), the Glass Dunes town (docs/WORLD.md §3.4).
 *
 * <p>The Consortium's caravanserai is a 41×41 courtyard block on the oasis plateau (Y 76): a ring of two-storey
 * lodging rooms behind pointed arcades round a 21×21 courtyard with a four-channel fountain and palms, four wind
 * towers at the corners (24 blocks, the town's accent seen from the dunes), and a great iwan gate on the west front —
 * chiseled sandstone, a red ring and a gold band — opening on the caravan square and its waystone. Smaller gates lead
 * north to the escort training yard, east to the caravan road and south to the palm gardens on the lake shore.
 *
 * <p>Round it: the bazaar (striped stalls round the square and down the bazaar street to the lake, rugs, jar heaps,
 * incense), eight flat-roofed houses that never repeat (domes, wind towers, set-back upper rooms, roof terraces),
 * the glass-domed Consortium warehouse east of the road, a camel pen with troughs, and lamps along every street.
 * The caravan road (dunes_north) is led round the east side of the block.
 */
public final class OasisCaravanserai implements SitePlanner {

    public static final String SITE = "oasis_caravanserai";

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return 8;
    }

    @Override
    public int priority() {
        return 10;
    }

    // main block: outer faces x X0..X1, z Z0..Z1; ring of rooms / gallery / arcade, courtyard inside
    static final int X0 = 942, Z0 = -412, N = 41, X1 = X0 + N - 1, Z1 = Z0 + N - 1;
    static final int CX = X0 + N / 2, CZ = Z0 + N / 2;          // 962, -392
    static final int ARC = 9;                                    // arcade line (ring depth 10)
    static final int ROOM_WALL = 5;
    static final int TOWER = 24;

    static final Desert.Finish F = Desert.SANDSTONE;
    static final Mat CUT = Mat.of("CUT_SANDSTONE"), SMOOTH = Mat.of("SMOOTH_SANDSTONE"), RED = Mat.of("SMOOTH_RED_SANDSTONE"),
            BAND = Mat.of("CUT_RED_SANDSTONE"), CHISEL = Mat.of("CHISELED_SANDSTONE", null, null, null),
            GOLD = Mat.of("GOLD_BLOCK", null, null, null), SAND = Mat.of("SANDSTONE");

    /** The caravan road led round the east side of the block (x, z pairs, south → north). */
    static final double[] ROAD = {961, -334, 968, -344, 978, -354, 989, -364, 993, -378, 994, -394, 993, -410, 990, -426,
            985, -440, 983, -452};
    /** The bazaar street from the lake tip up to the caravan square. */
    static final double[] BAZAAR = {961, -336, 954, -345, 947, -354, 941, -362, 935, -369, 928, -376};

    private record Lot(String id, int x0, int z0, int w, int d, int stories, Dir door, Desert.Finish finish, Adobe.Crown crown,
                       int stair, String shutter, Adobe.Fit fit, int tx, int tz) {
    }

    private static final Lot[] LOTS = {
            new Lot("weaver", 895, -390, 10, 9, 2, Dir.EAST, Desert.CLAY, Adobe.Crown.UPPER, 1, "CRIMSON", Adobe.Fit.WEAVER, 918, -386),
            new Lot("domehouse", 896, -405, 9, 9, 1, Dir.EAST, Desert.WHITEWASH, Adobe.Crown.DOME, 0, "WARPED", Adobe.Fit.HOME, 918, -401),
            new Lot("office", 913, -427, 10, 9, 2, Dir.SOUTH, Desert.SANDSTONE, Adobe.Crown.WIND, -1, "DARK_OAK", Adobe.Fit.OFFICE, 918, -404),
            new Lot("store", 926, -426, 9, 8, 1, Dir.SOUTH, Desert.MUD, Adobe.Crown.TERRACE, 1, null, Adobe.Fit.STORE, 930, -404),
            new Lot("potter", 917, -366, 9, 8, 1, Dir.EAST, Desert.WHITEWASH, Adobe.Crown.TERRACE, -1, "WARPED", Adobe.Fit.SHOP, 939, -363),
            new Lot("spice", 999, -433, 9, 9, 2, Dir.WEST, Desert.CLAY, Adobe.Crown.DOME, 0, "CRIMSON", Adobe.Fit.SHOP, 991, -428),
            new Lot("drover", 949, -465, 10, 9, 2, Dir.SOUTH, Desert.MUD, Adobe.Crown.UPPER, 1, null, Adobe.Fit.HOME, 954, -452),
            new Lot("stable", 964, -464, 9, 8, 1, Dir.SOUTH, Desert.SANDSTONE, Adobe.Crown.WIND, -1, "DARK_OAK", Adobe.Fit.STORE, 968, -452),
    };

    private int[] way;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int G = ctx.y > 0 ? ctx.y : g.top(CX, CZ);
        way = ctx.waystone("dunes_oasis");
        if (way == null) way = new int[]{930, -380};
        plan.sweep(BlockPlan.SweepOp.circle(CX + 0.5, CZ + 30.5, 100, G - 10, G + 30, 6));

        serai(plan, g, G, salt);
        houses(plan, g, salt);
        warehouse(plan, g, 998, -401, salt + 900);
        trainingYard(plan, g, G, salt + 700);
        bazaar(plan, g, G, salt + 500);
        camelPen(plan, g, salt + 800);
        gardens(plan, g, G, salt + 600);
        streets(plan, g, G, salt + 400);
        infill(plan, g, salt + 1100);
        flora(plan, g, salt + 1000);

        // the shrine owns its clearing: drop anything planned within r 10.5 of the waystone
        List<Long> drop = new ArrayList<>();
        for (long k : plan.cells().keySet()) {
            double dx = BlockPlan.keyX(k) + 0.5 - (way[0] + 0.5), dz = BlockPlan.keyZ(k) + 0.5 - (way[1] + 0.5);
            if (dx * dx + dz * dz <= 10.5 * 10.5) drop.add(k);
        }
        for (long k : drop) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        plan.connect();
        return plan;
    }

    // =================================================================== the caravanserai

    /** Ring depth of a cell (0 = outer wall), or -1 outside the block. */
    static int depth(int x, int z) {
        if (x < X0 || x > X1 || z < Z0 || z > Z1) return -1;
        return Math.min(Math.min(x - X0, X1 - x), Math.min(z - Z0, Z1 - z));
    }

    /** Position along the side a ring cell belongs to (0 at the side's west/north end) and that side's outward dir. */
    static Dir side(int x, int z) {
        int dn = z - Z0, ds = Z1 - z, dw = x - X0, de = X1 - x;
        int m = Math.min(Math.min(dn, ds), Math.min(dw, de));
        if (m == dn) return Dir.NORTH;
        if (m == ds) return Dir.SOUTH;
        if (m == dw) return Dir.WEST;
        return Dir.EAST;
    }

    static int along(int x, int z, Dir side) {
        return side == Dir.NORTH || side == Dir.SOUTH ? x - X0 : z - Z0;
    }

    private void serai(BlockPlan plan, Ground g, int G, long salt) {
        int F2 = G + 6, ROOF = G + 12;
        // ---- foundation and floors
        for (int x = X0 - 3; x <= X1 + 3; x++) {
            for (int z = Z0 - 3; z <= Z1 + 3; z++) {
                int gt = g.top(x, z);
                int e = depth(x, z);
                if (e < 0) {
                    // apron: a sandstone footing ring round the block, sand drifts settle on it later
                    for (int y = Math.min(gt + 1, G - 3); y < G; y++) plan.set(x, y, z, SAND.block());
                    plan.set(x, G, z, Rand.patch(salt + 1, x, z, 3) > 0.15 ? SMOOTH.block() : SAND.block());
                    for (int y = G + 1; y <= G + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                    continue;
                }
                for (int y = Math.min(gt + 1, G - 3); y < G; y++) plan.set(x, y, z, SAND.block());
                if (e <= ARC) for (int y = G + 1; y <= ROOF + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                plan.set(x, G, z, e > ARC ? courtyardFloor(x, z) : e > ROOM_WALL ? galleryFloor(x, z) : BlockSpec.of(
                        Rand.patch(salt + 2, x, z, 2.5) > 0.2 ? "PACKED_MUD" : "SMOOTH_SANDSTONE"));
            }
        }
        // ---- ring masonry
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                int e = depth(x, z);
                if (e < 0 || e > ARC) continue;
                Dir sd = side(x, z);
                int a = along(x, z, sd);
                boolean cornerBlock = (x - X0 <= 4 || X1 - x <= 4) && (z - Z0 <= 4 || Z1 - z <= 4);
                boolean divider = e >= 1 && e <= 4 && (a - ROOM_WALL) % 6 == 0 && a >= ROOM_WALL && a <= N - 1 - ROOM_WALL;
                if (e == 0 || cornerBlock) {
                    for (int y = G + 1; y <= ROOF; y++) {
                        double h = (y - G) / 12.0;
                        BlockSpec b = y == F2 ? BAND.block() : y == ROOF ? SMOOTH.block()
                                : Desert.wall(F, x, y, z, h, 0, salt + 3).block();
                        plan.set(x, y, z, b);
                    }
                } else if (divider || e == ROOM_WALL) {
                    for (int y = G + 1; y <= ROOF; y++) {
                        plan.set(x, y, z, y == F2 ? (e == ROOM_WALL ? BAND.block() : CUT.block())
                                : Desert.wall(F, x, y, z, 0.55 + 0.4 * (y - G) / 12.0, 0.25, salt + 4).block());
                    }
                } else if (e <= 4) {
                    // rooms: beams and boards between floors, roof deck
                    boolean beam = (a % 2 == 0);
                    Dir run = sd == Dir.NORTH || sd == Dir.SOUTH ? Dir.NORTH : Dir.EAST;
                    plan.set(x, F2, z, beam ? BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=" + (run == Dir.NORTH ? "z" : "x"))
                            : BlockSpec.of("JUNGLE_PLANKS"));
                    plan.set(x, ROOF, z, roofDeck(x, z, salt));
                } else if (e < ARC) {
                    // gallery: a vaulted look — upside-down stairs under the ceiling along the arcade side
                    plan.set(x, F2, z, SMOOTH.block());
                    plan.set(x, ROOF, z, roofDeck(x, z, salt));
                } else {
                    // arcade line: solid until the openings are cut
                    for (int y = G + 1; y <= ROOF; y++) {
                        plan.set(x, y, z, y == F2 ? BAND.block() : y == ROOF ? SMOOTH.block()
                                : Desert.wall(F, x, y, z, 0.7 + 0.3 * (y - G) / 12.0, 0, salt + 5).block());
                    }
                }
            }
        }
        // ---- arcades: five pointed bays a side on both storeys, balustrade upstairs, cornices into the courtyard
        for (Dir out : Dir.values()) {
            Dir back = out;                         // from the courtyard into the gallery
            Dir run = out == Dir.NORTH || out == Dir.SOUTH ? Dir.EAST : Dir.SOUTH;
            int lx = out == Dir.WEST ? X0 + ARC : out == Dir.EAST ? X1 - ARC : X0 + ARC + 1;
            int lz = out == Dir.NORTH ? Z0 + ARC : out == Dir.SOUTH ? Z1 - ARC : Z0 + ARC + 1;
            for (int b = 0; b < 5; b++) {
                int s = 1 + b * 4;
                int bx = lx + run.dx * s, bz = lz + run.dz * s;
                Arches.opening(plan, bx, G + 1, bz, run, 3, 4, Arches.Profile.POINTED, SMOOTH);
                Arches.opening(plan, bx, G + 7, bz, run, 3, 4, Arches.Profile.POINTED, SMOOTH);
                for (int i = 0; i < 3; i++) {
                    plan.set(bx + run.dx * i, G + 7, bz + run.dz * i, BlockSpec.of("SANDSTONE_WALL"));
                    // gallery lanterns over each bay
                    if (i == 1) {
                        Desert.hangLantern(plan, bx + run.dx + back.dx, F2, bz + run.dz + back.dz, 0);
                        Desert.hangLantern(plan, bx + run.dx + back.dx, ROOF, bz + run.dz + back.dz, 0);
                    }
                }
                // a gold-tipped keystone over the middle bay
                if (b == 2) plan.set(bx + run.dx, G + 5, bz + run.dz, CHISEL.block());
            }
            // cornices on the courtyard face at both floor lines, a low parapet on the roof edge
            for (int i = 0; i < N - 2 * ARC; i++) {
                int x = (out == Dir.WEST ? X0 + ARC : out == Dir.EAST ? X1 - ARC : X0 + ARC + i) - out.dx;
                int z = (out == Dir.NORTH ? Z0 + ARC : out == Dir.SOUTH ? Z1 - ARC : Z0 + ARC + i) - out.dz;
                if (depth(x, z) <= ARC) continue;
                plan.set(x, F2, z, CUT.stairs(out, true));
                plan.set(x, ROOF, z, CUT.stairs(out, true));
                plan.set(x + out.dx, ROOF + 1, z + out.dz, BlockSpec.of("SANDSTONE_WALL"));
            }
        }
        // ---- rooms: doors on both floors, a window either side, furniture
        for (Dir out : Dir.values()) {
            for (int r = 0; r < 5; r++) {
                int a = ROOM_WALL + 3 + r * 6;
                boolean gate = r == 2;
                int wx = cellX(out, a, ROOM_WALL), wz = cellZ(out, a, ROOM_WALL);
                Dir in = out.opposite();
                if (!gate) {
                    for (int st = 0; st < 2; st++) {
                        int y = G + 1 + st * 6;
                        String hinge = ((r + st) & 1) == 0 ? "left" : "right";
                        plan.set(wx, y, wz, BlockSpec.of("JUNGLE_DOOR", "facing=" + in.id() + ",half=lower,hinge=" + hinge + ",open=false"));
                        plan.set(wx, y + 1, wz, BlockSpec.of("JUNGLE_DOOR", "facing=" + in.id() + ",half=upper,hinge=" + hinge + ",open=false"));
                        plan.set(wx, y + 2, wz, CUT.block());
                        Dir run = out.cw(1);
                        for (int sgn : new int[]{-2, 2}) {
                            int px = wx + run.dx * sgn, pz = wz + run.dz * sgn;
                            plan.set(px, y + 1, pz, BlockSpec.of("JUNGLE_TRAPDOOR", "facing=" + in.id() + ",half=bottom,open=true"));
                            plan.set(px, y + 2, pz, BlockSpec.of("JUNGLE_TRAPDOOR", "facing=" + in.id() + ",half=bottom,open=true"));
                        }
                        furnishRoom(plan, out, a, y, salt + r * 31 + st * 7 + out.ordinal() * 131, st);
                    }
                }
                // outer face: slit windows below, barred windows above, buttress-like pilasters at the dividers
                int ox = cellX(out, a, 0), oz = cellZ(out, a, 0);
                if (!gate) {
                    plan.set(ox, G + 3, oz, BlockSpec.of("IRON_BARS"));
                    plan.set(ox, G + 8, oz, BlockSpec.of("IRON_BARS"));
                    plan.set(ox, G + 9, oz, BlockSpec.of("IRON_BARS"));
                    plan.set(ox + out.dx, G + 7, oz + out.dz, SMOOTH.stairs(in, true));
                    plan.set(ox + out.dx, G + 10, oz + out.dz, SMOOTH.slab(false));
                }
            }
            for (int k = 0; k <= 5; k++) {
                int a = ROOM_WALL + k * 6;
                if (Math.abs(a - N / 2) <= (out == Dir.WEST ? 7 : 3)) continue;
                int px = cellX(out, a, 0) + out.dx, pz = cellZ(out, a, 0) + out.dz;
                for (int y = G + 1; y <= G + 11; y++) {
                    plan.set(px, y, pz, y == G + 1 ? SAND.block() : y == G + 6 ? BAND.block()
                            : Desert.wall(F, px, y, pz, (y - G) / 12.0, 0.1, salt + 6).block());
                }
                plan.set(px, G + 12, pz, SMOOTH.slab(false));
                plan.set(px + out.dx, G + 1, pz + out.dz, SAND.stairs(out.opposite(), false));
            }
        }
        // ---- roof parapet with stepped merlons and spouts
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                if (depth(x, z) != 0) continue;
                plan.set(x, ROOF + 1, z, CUT.block());
                int k = x - X0 + z - Z0;
                if (k % 3 == 0) {
                    plan.set(x, ROOF + 2, z, CUT.block());
                    plan.set(x, ROOF + 3, z, SMOOTH.slab(false));
                } else if (k % 3 == 1) {
                    plan.set(x, ROOF + 2, z, SMOOTH.slab(false));
                }
                Dir sd = side(x, z);
                int a = along(x, z, sd);
                if (a % 6 == 0 && a > 4 && a < N - 4) {
                    plan.set(x + sd.dx, ROOF, z + sd.dz, BlockSpec.of("JUNGLE_TRAPDOOR", "facing=" + sd.id() + ",half=top,open=false"));
                }
            }
        }
        // ---- stairs to the upper gallery (north-west and south-east corners)
        galleryStair(plan, G, X0 + 7, Z0 + 8, Dir.EAST, Dir.NORTH);
        galleryStair(plan, G, X1 - 7, Z1 - 8, Dir.WEST, Dir.SOUTH);
        // ---- gates
        westGate(plan, G, salt + 20);
        for (Dir out : new Dir[]{Dir.NORTH, Dir.EAST, Dir.SOUTH}) sideGate(plan, G, out, salt + 30 + out.ordinal());
        // ---- corner wind towers
        int[][] corners = {{X0, Z0}, {X1, Z0}, {X0, Z1}, {X1, Z1}};
        for (int i = 0; i < 4; i++) cornerTower(plan, g, corners[i][0], corners[i][1], G, G + TOWER, salt + 40 + i);
        // ---- courtyard (open to the sky: clear what the terrain left only where nothing is planned)
        courtyard(plan, G, salt + 50);
        for (int x = X0 + ARC + 1; x <= X1 - ARC - 1; x++) {
            for (int z = Z0 + ARC + 1; z <= Z1 - ARC - 1; z++) for (int y = G + 1; y <= ROOF + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
        }
        // ---- roof pavilions (chhatri) at the inner corners of the roof: posts, a slab canopy, a stepped cap
        for (int[] c : new int[][]{{X0 + 7, Z0 + 7}, {X1 - 7, Z0 + 7}, {X0 + 7, Z1 - 7}, {X1 - 7, Z1 - 7}}) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = c[0] + dx, z = c[1] + dz;
                    boolean post = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                    for (int y = ROOF + 1; y <= ROOF + 3; y++) plan.set(x, y, z, post ? BlockSpec.of("SANDSTONE_WALL") : BlockSpec.AIR);
                    plan.set(x, ROOF + 4, z, post ? SMOOTH.slab(false) : CUT.block());
                }
            }
            for (Dir d : Dir.values()) plan.set(c[0] + d.dx * 2, ROOF + 4, c[1] + d.dz * 2, CUT.stairs(d.opposite(), true));
            plan.set(c[0], ROOF + 5, c[1], SMOOTH.block());
            plan.set(c[0], ROOF + 6, c[1], GOLD.block());
            Desert.hangLantern(plan, c[0], ROOF + 4, c[1], 0);
            Desert.cushion(plan, c[0] + 1, ROOF, c[1], salt + c[0]);
        }
        // ---- a row of small plaster domes over the upper rooms (two a side, between the gate and the corner pavilions)
        for (Dir out : Dir.values()) {
            for (int a : new int[]{14, 26}) {
                double dx, dz;
                if (out == Dir.NORTH || out == Dir.SOUTH) {
                    dx = cellX(out, a, 2) + 0.5;
                    dz = Math.min(cellZ(out, a, 2), cellZ(out, a, 3)) + 1;
                } else {
                    dx = Math.min(cellX(out, a, 2), cellX(out, a, 3)) + 1;
                    dz = cellZ(out, a, 2) + 0.5;
                }
                Domes.build(plan, dx, ROOF + 1, dz, 2.05, 2.7, Domes.Profile.HEMI, 1.2,
                        Domes.plaster(dx, dz, new Mat[]{Mat.of("CUT_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE")}, 0, CUT, salt + a + out.ordinal()));
                plan.set((int) Math.floor(dx), ROOF + 4, (int) Math.floor(dz), BlockSpec.of("SANDSTONE_WALL"));
            }
        }
        // ---- sand drifted against the outer walls (lee side: east and south)
        Desert.drift(plan, g, X0 + 6, Z1 + 4, Dir.SOUTH, Dir.EAST, 12, 2, salt + 60);
        Desert.drift(plan, g, X1 + 4, Z0 + 26, Dir.EAST, Dir.SOUTH, 9, 2, salt + 61);
        Desert.drift(plan, g, X0 + 28, Z0 - 4, Dir.NORTH, Dir.EAST, 8, 1, salt + 62);
        plan.anchor(new BlockPlan.Anchor("caravanserai.gate", X0 - 3.5, G + 1, CZ + 0.5, 90, 0));
        plan.anchor(new BlockPlan.Anchor("caravanserai.court", CX + 0.5, G + 1, CZ + 4.5, 180, 0));
        // beside the west / north water channels, not on them (v4 put both NPCs over the channel water)
        plan.anchor(new BlockPlan.Anchor("innkeeper", X0 + 12.5, G + 1, CZ + 2.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("quartermaster", CX + 2.5, G + 1, Z0 + 12.5, 0, 0));
    }

    static int cellX(Dir out, int a, int e) {
        return switch (out) {
            case NORTH, SOUTH -> X0 + a;
            case WEST -> X0 + e;
            case EAST -> X1 - e;
        };
    }

    static int cellZ(Dir out, int a, int e) {
        return switch (out) {
            case WEST, EAST -> Z0 + a;
            case NORTH -> Z0 + e;
            case SOUTH -> Z1 - e;
        };
    }

    private static BlockSpec roofDeck(int x, int z, long salt) {
        return Rand.patch(salt + 7, x, z, 3.5) > 0.25 ? SMOOTH.block() : SAND.block();
    }

    private static BlockSpec galleryFloor(int x, int z) {
        return ((x + z) & 1) == 0 ? BlockSpec.of("SMOOTH_SANDSTONE") : BlockSpec.of("CUT_SANDSTONE");
    }

    /** Courtyard paving: smooth sandstone field, cut sandstone lines on a 4-grid, terracotta stars at crossings. */
    private static BlockSpec courtyardFloor(int x, int z) {
        int dx = Math.abs(x - CX), dz = Math.abs(z - CZ);
        if (dx % 5 == 0 && dz % 5 == 0) return BlockSpec.of("ORANGE_GLAZED_TERRACOTTA", "facing=" + (((x + z) & 1) == 0 ? "north" : "east"));
        if (dx % 5 == 0 || dz % 5 == 0) return BlockSpec.of("CUT_SANDSTONE");
        return BlockSpec.of("SMOOTH_SANDSTONE");
    }

    private static void galleryStair(BlockPlan plan, int G, int x, int z, Dir climb, Dir rail) {
        for (int k = 0; k < 5; k++) {
            int bx = x + climb.dx * k, bz = z + climb.dz * k;
            int y = G + 1 + k;
            plan.set(bx, y, bz, SMOOTH.stairs(climb, false));
            for (int yy = G + 1; yy < y; yy++) plan.set(bx, yy, bz, CUT.block());
            for (int yy = y + 1; yy <= y + 3; yy++) plan.set(bx, yy, bz, BlockSpec.AIR);
        }
        // railing along the stairwell on the upper gallery
        for (int k = 2; k < 5; k++) {
            int bx = x + climb.dx * k + rail.dx, bz = z + climb.dz * k + rail.dz;
            plan.set(bx, G + 7, bz, BlockSpec.of("SANDSTONE_WALL"));
        }
    }

    private void westGate(BlockPlan plan, int G, long salt) {
        // the iwan: 13 wide, 17 high, proud of the wall; stepped pointed rings, a red head ring, a gold band
        int z0 = CZ - 7, fw = 15, fh = 21;
        Arches.iwan(plan, X0, G + 1, z0, Dir.SOUTH, Dir.WEST, fw, fh, 5, 9, 4, SMOOTH, CUT, RED, GOLD);
        // chiseled pilasters on the frame edges and a gold band across under the coping
        for (int y = G + 1; y <= G + fh - 1; y++) {
            plan.set(X0 - 1, y, z0, y == G + 1 ? SAND.block() : CHISEL.block());
            plan.set(X0 - 1, y, z0 + fw - 1, y == G + 1 ? SAND.block() : CHISEL.block());
        }
        for (int z = z0 + 1; z <= z0 + fw - 2; z++) {
            plan.set(X0 - 1, G + fh - 3, z, CHISEL.block());
            plan.set(X0 - 1, G + fh - 2, z, GOLD.block());
            plan.set(X0 - 1, G + fh - 1, z, CHISEL.block());
        }
        // crenellated crest over the frame
        for (int z = z0; z <= z0 + fw - 1; z++) {
            if ((z - z0) % 2 == 0) {
                plan.set(X0 - 1, G + fh + 1, z, CUT.block());
                plan.set(X0 - 1, G + fh + 2, z, SMOOTH.slab(false));
                plan.set(X0, G + fh + 1, z, CUT.block());
            }
        }
        // guldasta: slender turrets standing proud at the frame corners, banded, a lantern cage and a gold knop on top
        for (int z : new int[]{z0, z0 + fw - 1}) {
            int x = X0 - 2;
            for (int y = G + 1; y <= G + fh + 3; y++) {
                plan.set(x, y, z, y == G + 1 ? SAND.block() : (y - G) % 5 == 0 ? BAND.block() : y > G + fh ? CHISEL.block() : CUT.block());
            }
            plan.set(x, G + fh + 4, z, BlockSpec.of("SANDSTONE_WALL"));
            plan.set(x, G + fh + 5, z, BlockSpec.of("LANTERN", "hanging=false"));
            plan.set(x, G + fh + 6, z, SMOOTH.slab(false));
            plan.set(x, G + fh + 7, z, GOLD.block());
            plan.set(x - 1, G + 1, z, SAND.stairs(Dir.EAST, false));
        }
        plan.set(X0 - 1, G + fh + 3, CZ, GOLD.block());
        plan.set(X0 - 1, G + fh + 4, CZ, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false"));
        // a turquoise-tiled dome over the gate hall behind the iwan
        double dcx = X0 + 6.5, dcz = CZ + 0.5;
        Domes.drum(plan, dcx, G + 13, dcz, 4.2, 3, 8, CUT, BAND, BlockSpec.of("IRON_BARS"));
        Domes.build(plan, dcx, G + 16, dcz, 4.2, 5.5, Domes.Profile.POINTED, 1.4,
                Domes.plaster(dcx, dcz, new Mat[]{Mat.of("DARK_PRISMARINE"), Mat.of("PRISMARINE_BRICKS"), Mat.of("PRISMARINE_BRICKS")}, 8, SMOOTH, salt + 7));
        Domes.finial(plan, (int) Math.floor(dcx), G + 16 + 6, (int) Math.floor(dcz), true);
        // the passage: a pointed vault 5 wide and 8 high through the rooms, then the gallery height into the court
        for (int x = X0 + 2; x <= X0 + ROOM_WALL; x++) {
            for (int z = CZ - 3; z <= CZ + 3; z++) for (int y = G + 1; y <= G + 10; y++) plan.set(x, y, z, Desert.wall(F, x, y, z, 0.8, 0.3, salt).block());
            Arches.opening(plan, x, G + 1, CZ - 2, Dir.SOUTH, 5, 8, Arches.Profile.POINTED, x == X0 + ROOM_WALL ? CUT : SMOOTH);
        }
        for (int x = X0 + 1; x <= X0 + ROOM_WALL; x++) {
            for (int z = CZ - 2; z <= CZ + 2; z++) plan.set(x, G, z, BlockSpec.of(z == CZ ? "CUT_SANDSTONE" : "SMOOTH_SANDSTONE"));
        }
        // gate doors folded back against the passage walls (open spruce trapdoors as iron-studded leaves)
        for (int y = G + 1; y <= G + 5; y++) {
            plan.set(X0 + 2, y, CZ - 2, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=south,half=bottom,open=true"));
            plan.set(X0 + 2, y, CZ + 2, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=north,half=bottom,open=true"));
        }
        Desert.hangLantern(plan, X0 + 3, G + 9, CZ, 1);
        Desert.hangLantern(plan, X0 - 1, G + 11, CZ, 2);
        // banners of the Consortium either side of the gate and lamp posts on the square
        for (int dz : new int[]{-5, 5}) {
            plan.set(X0 - 2, G + 7, CZ + dz, BlockSpec.of("ORANGE_WALL_BANNER", "facing=west"));
            Desert.lampPost(plan, X0 - 4, G, CZ + dz + (dz > 0 ? 2 : -2), salt + dz);
        }
        // steps down from the threshold
        for (int z = CZ - 3; z <= CZ + 3; z++) plan.set(X0 - 2, G, z, CUT.block());
    }

    private void sideGate(BlockPlan plan, int G, Dir out, long salt) {
        Dir run = out.cw(1);
        int a = N / 2;
        // a framed round-arched gate 3 wide, 5 high through the rooms; frame 7 wide and 9 high, one block proud
        for (int e = 0; e <= ROOM_WALL; e++) {
            int x = cellX(out, a, e), z = cellZ(out, a, e);
            for (int k = -2; k <= 2; k++) {
                int bx = x + run.dx * k, bz = z + run.dz * k;
                for (int y = G + 1; y <= G + 7; y++) plan.set(bx, y, bz, Desert.wall(F, bx, y, bz, 0.8, 0.3, salt).block());
                plan.set(bx, G, bz, BlockSpec.of(k == 0 ? "CUT_SANDSTONE" : "SMOOTH_SANDSTONE"));
            }
            int sx = x - run.dx, sz = z - run.dz;
            Arches.opening(plan, out.dx < 0 || out.dz < 0 ? sx : sx, G + 1, sz, run, 3, 5, Arches.Profile.ROUND, CUT);
        }
        int fx = cellX(out, a, 0) + out.dx, fz = cellZ(out, a, 0) + out.dz;
        for (int k = -3; k <= 3; k++) {
            int bx = fx + run.dx * k, bz = fz + run.dz * k;
            for (int y = G + 1; y <= G + 9; y++) {
                boolean edge = Math.abs(k) == 3 || y == G + 9;
                boolean open = Math.abs(k) <= 1 && y <= G + 5 || (Math.abs(k) <= 1 && y == G + 6 && k == 0);
                if (open) {
                    plan.set(bx, y, bz, BlockSpec.AIR);
                    continue;
                }
                plan.set(bx, y, bz, edge ? CUT.block() : y == G + 7 ? BAND.block() : SMOOTH.block());
            }
            plan.set(bx, G + 10, bz, SMOOTH.slab(false));
        }
        Arches.opening(plan, fx - run.dx, G + 1, fz - run.dz, run, 3, 5, Arches.Profile.ROUND, RED);
        plan.set(fx, G + 8, fz, GOLD.block());
        Desert.hangLantern(plan, cellX(out, a, 2), G + 6, cellZ(out, a, 2), 0);
    }

    /**
     * A corner wind tower 5×5 on (cx, cz) from the ground to {@code top}: battered foot, red string courses at the
     * floor lines, louvred vent slots near the head on all four faces, a stepped cornice, merlons and a gold finial.
     */
    private void cornerTower(BlockPlan plan, Ground g, int cx, int cz, int G, int top, long salt) {
        int vent0 = top - 6, vent1 = top - 2;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx, z = cz + dz;
                int gt = g.top(x, z);
                for (int y = Math.min(gt + 1, G - 3); y <= G; y++) plan.set(x, y, z, SAND.block());
                boolean face = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                boolean mid = face && !corner && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1);
                boolean inner = !face && !(dx == 0 && dz == 0);
                for (int y = G + 1; y <= top; y++) {
                    BlockSpec b;
                    boolean vent = y >= vent0 && y <= vent1;
                    if (dx == 0 && dz == 0) b = vent || y > vent1 ? BlockSpec.AIR : SMOOTH.block();
                    else if (face && vent && mid) b = BlockSpec.AIR;
                    else if (inner && vent && (dx == 0 || dz == 0)) b = BlockSpec.of("JUNGLE_FENCE");
                    else if (inner && (vent || y > vent1)) b = BlockSpec.AIR;
                    else if (y == G + 6 || y == G + 12 || y == top - 8) b = BAND.block();
                    else if (y == top) b = CUT.block();
                    else b = Desert.wall(F, x, y, z, Math.min(1, (y - G) / (double) (top - G)), corner ? 0 : 0.05, salt).block();
                    plan.set(x, y, z, b);
                }
                // pointed heads over the slots
                if (face && mid && (Math.abs(dx) == 1 || Math.abs(dz) == 1)) {
                    Dir o = Math.abs(dx) == 2 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                    Dir toward = Math.abs(dx) == 2 ? (dz > 0 ? Dir.SOUTH : Dir.NORTH) : (dx > 0 ? Dir.EAST : Dir.WEST);
                    plan.set(x, vent1, z, CUT.stairs(toward, true));
                }
            }
        }
        // battered foot: a ring of stairs and a second, wider step of slabs
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != 3) continue;
                int x = cx + dx, z = cz + dz;
                if (depth(x, z) >= 0) continue;
                Dir o = Math.abs(dx) == 3 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                if (Math.abs(dx) == 3 && Math.abs(dz) == 3) plan.set(x, G + 1, z, SAND.slab(false));
                else plan.set(x, G + 1, z, SAND.stairs(o.opposite(), false));
                plan.set(x, G + 2, z, BlockSpec.AIR);
            }
        }
        // cornice: upside-down stairs one ring out, then the crown
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != 3) continue;
                Dir o = Math.abs(dx) == 3 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                int x = cx + dx, z = cz + dz;
                if (Math.abs(dx) == 3 && Math.abs(dz) == 3) plan.set(x, top, z, CUT.slab(true));
                else plan.set(x, top, z, CUT.stairs(o.opposite(), true));
                if ((Math.abs(dx) == 3 && Math.abs(dz) % 2 == 1) || (Math.abs(dz) == 3 && Math.abs(dx) % 2 == 1)) {
                    plan.set(x, top + 1, z, SMOOTH.block());
                    plan.set(x, top + 2, z, SMOOTH.slab(false));
                } else {
                    plan.set(x, top + 1, z, SMOOTH.slab(false));
                }
            }
        }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) plan.set(cx + dx, top + 1, cz + dz, SMOOTH.slab(false));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) plan.set(cx + dx, top + 1, cz + dz, SMOOTH.block());
        plan.set(cx, top + 2, cz, SMOOTH.block());
        plan.set(cx, top + 3, cz, CUT.slab(false));
        Domes.finial(plan, cx, top + 3, cz, false);
        // a lantern in each vent slot so the towers read at night (light 15 at the slot)
        plan.set(cx, vent0, cz, BlockSpec.of("LANTERN", "hanging=false"));
    }

    private void furnishRoom(BlockPlan plan, Dir out, int a, int y, long salt, int storey) {
        // room interior spans along a-2..a+2, depth e 1..4; door at (a, e=5)
        int kind = (int) (Rand.u(salt, 1) * 4);
        int lx0 = Math.min(cellX(out, a - 2, 1), cellX(out, a + 2, 4)), lx1 = Math.max(cellX(out, a - 2, 1), cellX(out, a + 2, 4));
        int lz0 = Math.min(cellZ(out, a - 2, 1), cellZ(out, a + 2, 4)), lz1 = Math.max(cellZ(out, a - 2, 1), cellZ(out, a + 2, 4));
        Desert.rug(plan, lx0 + 1, lz0 + 1, lx1 - 1, lz1 - 1, y, salt + 2);
        Desert.hangLantern(plan, cellX(out, a, 2), y + 5, cellZ(out, a, 2), 0);
        Dir in = out.opposite();
        Dir run = out.cw(1);
        // along the back (outer) wall
        for (int k = -2; k <= 2; k++) {
            int x = cellX(out, a + k, 1), z = cellZ(out, a + k, 1);
            switch (kind) {
                case 0 -> { // lodging: two beds head to the outer wall, cushions between
                    if (Math.abs(k) == 2) {
                        String bed = Rand.u(salt + 3, k) < 0.5 ? "ORANGE_BED" : "CYAN_BED";
                        plan.set(x, y, z, BlockSpec.of(bed, "facing=" + out.id() + ",part=head,occupied=false"));
                        plan.set(x + in.dx, y, z + in.dz, BlockSpec.of(bed, "facing=" + out.id() + ",part=foot,occupied=false"));
                    } else if (k == 0) {
                        plan.set(x, y, z, BlockSpec.of("JUNGLE_SHELF", "facing=" + in.id()));
                    } else {
                        Desert.cushion(plan, x, y - 1, z, salt + k);
                    }
                }
                case 1 -> { // traders' store: cargo heaps
                    if (k != 0 || Rand.u(salt, 4) < 0.5) Desert.cargo(plan, x, y - 1, z, in, salt + 10 + k);
                }
                case 2 -> { // majlis: cushions round the walls, a low table
                    Desert.cushion(plan, x, y - 1, z, salt + 20 + k);
                    if (k == 0) plan.set(x + in.dx * 2, y, z + in.dz * 2, BlockSpec.of("JUNGLE_TRAPDOOR", "facing=north,half=top,open=false"));
                }
                default -> { // tack room: saddles hung (leather = brown wool), hay, barrels
                    plan.set(x, y, z, Math.abs(k) == 2 ? BlockSpec.of("HAY_BLOCK", "axis=y")
                            : k == 0 ? BlockSpec.of("BARREL", "facing=up,open=false") : BlockSpec.of("BROWN_WOOL"));
                    if (k == 1) plan.set(x, y + 1, z, BlockSpec.of("JUNGLE_SHELF", "facing=" + in.id()));
                }
            }
        }
        // jars by the door
        int jx = cellX(out, a + 2, 4), jz = cellZ(out, a + 2, 4);
        if (Rand.u(salt, 5) < 0.7) plan.set(jx, y, jz, BlockSpec.of("DECORATED_POT", "facing=" + run.id()));
    }

    private void courtyard(BlockPlan plan, int G, long salt) {
        int r0 = N / 2 - ARC - 1;   // 10: courtyard half-size
        // four water channels (chahar bagh) from the basin toward the arcades, stopping short of the gallery
        for (Dir d : Dir.values()) {
            for (int k = 5; k <= r0 - 2; k++) {
                int x = CX + d.dx * k, z = CZ + d.dz * k;
                plan.set(x, G, z, BlockSpec.of("WATER", "level=0"));
                plan.set(x, G - 1, z, BlockSpec.of("SMOOTH_SANDSTONE"));
                Dir s = d.cw(1);
                plan.set(x + s.dx, G, z + s.dz, BlockSpec.of("CUT_SANDSTONE"));
                plan.set(x - s.dx, G, z - s.dz, BlockSpec.of("CUT_SANDSTONE"));
            }
            int ex = CX + d.dx * (r0 - 1), ez = CZ + d.dz * (r0 - 1);
            plan.set(ex, G, ez, BlockSpec.of("CHISELED_SANDSTONE"));
        }
        // octagonal basin r 3.5 sunk one block, a rim of smooth sandstone, a column and an upper bowl
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double q = Math.abs(dx) + Math.abs(dz) * 1.0;
                double oct = Math.max(Math.max(Math.abs(dx), Math.abs(dz)), (Math.abs(dx) + Math.abs(dz)) / 1.41);
                int x = CX + dx, z = CZ + dz;
                if (oct <= 3.0) {
                    plan.set(x, G, z, BlockSpec.of("WATER", "level=0"));
                    plan.set(x, G - 1, z, BlockSpec.of("SMOOTH_SANDSTONE"));
                } else if (oct <= 4.0) {
                    plan.set(x, G, z, BlockSpec.of("SMOOTH_SANDSTONE"));
                    plan.set(x, G + 1, z, SMOOTH.slab(false));
                }
            }
        }
        // upper bowl (client v3: a flat 3×3 cap read as a table): a stepped 5-wide octagonal bowl on the column — its
        // underside flares out in upside-down stairs, a low slab rim holds a ring of water round a lantern finial
        for (int y = G; y <= G + 1; y++) plan.set(CX, y, CZ, CHISEL.block());
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax == 2 && az == 2) continue;
                int x = CX + dx, z = CZ + dz;
                if (ax <= 1 && az <= 1) {
                    plan.set(x, G + 2, z, CUT.block());
                    if (ax == 0 && az == 0) continue;
                    plan.set(x, G + 3, z, BlockSpec.of("WATER", "level=0"));
                } else {
                    Dir out = ax == 2 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                    plan.set(x, G + 2, z, ax + az == 2 ? CUT.stairs(out.opposite(), true) : CUT.slab(true));
                    plan.set(x, G + 3, z, SMOOTH.slab(false));
                }
            }
        }
        plan.set(CX, G + 3, CZ, CHISEL.block());
        plan.set(CX, G + 4, CZ, BlockSpec.of("SANDSTONE_WALL"));
        plan.set(CX, G + 5, CZ, BlockSpec.of("LANTERN", "hanging=false"));
        // four planted quadrants: raised beds with a palm, ferns and cactus flowers, benches facing the basin
        for (int qx : new int[]{-1, 1}) {
            for (int qz : new int[]{-1, 1}) {
                int bx = CX + qx * 6, bz = CZ + qz * 6;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int x = bx + dx, z = bz + dz;
                        boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                        if (edge) {
                            plan.set(x, G + 1, z, SMOOTH.slab(false));
                        } else {
                            plan.set(x, G, z, BlockSpec.of("GRASS_BLOCK"));
                            plan.set(x, G + 1, z, BlockSpec.of("GRASS_BLOCK"));
                            if (dx != 0 || dz != 0) {
                                double r = Rand.u(salt + 1, x, z);
                                plan.set(x, G + 2, z, r < 0.35 ? BlockSpec.of("FERN") : r < 0.55 ? BlockSpec.of("WILDFLOWERS", "facing=north,flower_amount=3")
                                        : r < 0.7 ? BlockSpec.of("SHORT_GRASS") : BlockSpec.AIR);
                            }
                        }
                    }
                }
                Palms.palm(plan, bx, G + 1, bz, 8 + (int) (Rand.u(salt + 2, qx, qz) * 3), 45 + 90 * (qx > 0 ? (qz > 0 ? 0 : 3) : (qz > 0 ? 1 : 2)),
                        1.5, salt + 3 + qx * 7 + qz);
                Dir face = qz < 0 ? Dir.SOUTH : Dir.NORTH;
                Props.bench(plan, bx - 1, G + 1, bz - qz * 3, face, Dir.EAST, 3, "JUNGLE");
            }
        }
        // lanterns on posts at the four channel ends and rugs laid out to air in the gallery corners
        for (int qx : new int[]{-1, 1}) {
            for (int qz : new int[]{-1, 1}) {
                Desert.lampPost(plan, CX + qx * 9, G, CZ + qz * 9, salt + 9);
            }
        }
        Desert.jars(plan, X0 + ARC + 2, G, Z0 + ARC + 2, salt + 11);
        Desert.jars(plan, X1 - ARC - 2, G, Z1 - ARC - 2, salt + 12);
        Desert.cargo(plan, X1 - ARC - 1, G, Z0 + ARC + 2, Dir.SOUTH, salt + 13);
        Desert.cargo(plan, X0 + ARC + 1, G, Z1 - ARC - 3, Dir.NORTH, salt + 14);
    }

    // =================================================================== houses

    private void houses(BlockPlan plan, Ground g, long salt) {
        for (Lot l : LOTS) {
            long ls = Rand.seed(l.id()) ^ salt;
            int G = median(g, l.x0(), l.z0(), l.x0() + l.w() - 1, l.z0() + l.d() - 1);
            String wood = l.fit() == Adobe.Fit.OFFICE ? "DARK_OAK" : "JUNGLE";
            Adobe.Built b = Adobe.build(plan, g, new Adobe.Spec(l.x0(), l.z0(), l.w(), l.d(), G, l.stories(), l.door(), -1,
                    l.finish(), l.crown(), l.stair(), wood, l.shutter(), l.fit(), ls));
            plan.anchor(new BlockPlan.Anchor("door." + l.id(), b.frontX() + 0.5, G + 1, b.frontZ() + 0.5, l.door().opposite().yaw(), 0));
            // sand drift on the windward (west) wall and a jar heap by the door
            Desert.drift(plan, g, l.x0() - 1, l.z0() + 1, Dir.WEST, Dir.SOUTH, l.d() - 2, 1, ls + 3);
            Dir side = l.door().cw(1);
            int jx = b.frontX() + side.dx * 3, jz = b.frontZ() + side.dz * 3;
            Desert.jars(plan, jx, g.top(jx, jz), jz, ls + 4);
            // a short walk from the door to its street
            Paths.lay(plan, g, new double[]{b.frontX() + 0.5, b.frontZ() + 0.5, b.frontX() + 0.5 + l.door().dx * 2,
                    b.frontZ() + 0.5 + l.door().dz * 2, l.tx() + 0.5, l.tz() + 0.5}, 2.0, Desert.STREET, ls + 5);
        }
    }

    /** The caravan town round the block: flat-roofed homes along the streets, palms, jars, troughs and shaded rugs between. */
    private void infill(BlockPlan plan, Ground g, long salt) {
        Infill f = new Infill(plan, g, CX - 6, CZ - 4, 82, way, salt, (x, z) -> depth(x, z) < 0 && Math.hypot(x - CX + 6, z - CZ + 4) < 82
                && (x < X0 - 3 || x > X1 + 3 || z < Z0 - 3 || z > Z1 + 3));
        Desert.Finish[] fin = {Desert.WHITEWASH, Desert.MUD, Desert.CLAY, Desert.SANDSTONE, Desert.WHITEWASH, Desert.RED};
        Adobe.Crown[] crowns = {Adobe.Crown.TERRACE, Adobe.Crown.UPPER, Adobe.Crown.DOME, Adobe.Crown.TERRACE, Adobe.Crown.WIND};
        Adobe.Fit[] fits = {Adobe.Fit.HOME, Adobe.Fit.HOME, Adobe.Fit.WEAVER, Adobe.Fit.HOME, Adobe.Fit.STORE};
        String[] shutters = {"WARPED", "CRIMSON", "DARK_OAK", null};
        f.houses(14, new int[][]{{9, 9}, {10, 8}, {8, 8}, {9, 8}}, 2, 2, 2, "SANDSTONE",
                (pts, s) -> Paths.lay(plan, g, pts, 2.0, Desert.STREET, s), (x0, z0, w, d, G, door, i, s) -> {
                    Adobe.Crown crown = w == d || crowns[i % 5] != Adobe.Crown.DOME ? crowns[i % 5] : Adobe.Crown.TERRACE;
                    Adobe.Built b = Adobe.build(plan, g, new Adobe.Spec(x0, z0, w, d, G, i % 3 == 1 ? 2 : 1, door, -1, fin[i % fin.length],
                            crown, crown == Adobe.Crown.TERRACE || crown == Adobe.Crown.UPPER ? (i % 2 == 0 ? 1 : -1) : 0,
                            "JUNGLE", shutters[i % 4], fits[i % 5], s));
                    return new int[]{b.frontX(), b.frontZ()};
                });
        f.scatter(8, 3, 11, 12, 1, (x, y, z, i, s) -> {       // a rug under a striped awning, cushions and jars
            for (int dx : new int[]{-2, 2}) {
                for (int dz : new int[]{-2, 2}) for (int k = 1; k <= 3; k++) plan.set(x + dx, y + k, z + dz, BlockSpec.of("JUNGLE_FENCE"));
            }
            String a = Desert.RUGS[i % Desert.RUGS.length] + "_WOOL";
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) plan.set(x + dx, y + 4, z + dz, BlockSpec.of(Math.floorMod(dx, 2) == 0 ? a : "WHITE_WOOL"));
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    plan.set(x + dx, y, z + dz, BlockSpec.of("SMOOTH_SANDSTONE"));
                    int t = g.top(x + dx, z + dz);
                    for (int k = y + 1; k <= t; k++) plan.set(x + dx, k, z + dz, BlockSpec.AIR);
                }
            }
            Desert.rug(plan, x - 1, z - 1, x + 1, z + 1, y + 1, s);
            Desert.hangLantern(plan, x, y + 4, z, 1);
        });
        f.scatter(24, 2, 8, 22, 1, (x, y, z, i, s) -> Palms.palm(plan, x, y, z, 6 + i % 5, Rand.u(s, 1) * 360, 0.6 + Rand.u(s, 2) * 1.6, s));
        f.scatter(26, 1, 6, 9, 0, (x, y, z, i, s) -> {
            switch (i % 5) {
                case 0, 3 -> Desert.jars(plan, x, y, z, s);
                case 1 -> Desert.cargo(plan, x, y, z, i % 2 == 0 ? Dir.EAST : Dir.SOUTH, s);
                case 2 -> Palms.young(plan, x, y, z, s);
                default -> Desert.trough(plan, x, y, z, Dir.EAST, 2);
            }
        });
        f.scatter(10, 1, 14, 3, 0, (x, y, z, i, s) -> Desert.lampPost(plan, x, y, z, s));
    }

    static int median(Ground g, int x0, int z0, int x1, int z1) {
        List<Integer> h = new ArrayList<>();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) h.add(g.top(x, z));
        h.sort(Integer::compare);
        return h.get(h.size() / 2);
    }

    // =================================================================== glass dome warehouse

    /**
     * The Consortium warehouse: a 15×15 sandstone hall with blind arcades, a glazed dome (white / light blue / cyan
     * bands between sandstone ribs, gold at the springing) on an octagonal drum, a west door to the road.
     */
    private void warehouse(BlockPlan plan, Ground g, int x0, int z0, long salt) {
        int w = 15, x1 = x0 + w - 1, z1 = z0 + w - 1;
        int G = median(g, x0, z0, x1, z1);
        int top = G + 8;
        double cx = x0 + w / 2.0, cz = z0 + w / 2.0;
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                int gt = g.top(x, z);
                for (int y = Math.min(gt + 1, G - 2); y < G; y++) plan.set(x, y, z, SAND.block());
                plan.set(x, G, z, SMOOTH.block());
                for (int y = G + 1; y <= top + 12; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                for (int y = G + 1; y <= top; y++) {
                    if (!edge) {
                        plan.set(x, y, z, y == top ? (Math.hypot(x + 0.5 - cx, z + 0.5 - cz) < 4.4 ? BlockSpec.AIR : SMOOTH.block()) : BlockSpec.AIR);
                        continue;
                    }
                    plan.set(x, y, z, y == top ? CUT.block() : y == G + 6 ? BAND.block() : corner ? CUT.block()
                            : Desert.wall(F, x, y, z, (y - G) / 8.0, 0, salt).block());
                }
                if (!edge) plan.set(x, G, z, ((x + z) & 1) == 0 ? CUT.block() : SMOOTH.block());
            }
        }
        // blind pointed arcades on the four faces (recessed half a block: trapdoor-free, cut one deep into the wall
        // and backed by the inner course)
        for (Dir out : Dir.values()) {
            Dir run = out == Dir.NORTH || out == Dir.SOUTH ? Dir.EAST : Dir.SOUTH;
            int lx = out == Dir.WEST ? x0 : out == Dir.EAST ? x1 : x0 + 2;
            int lz = out == Dir.NORTH ? z0 : out == Dir.SOUTH ? z1 : z0 + 2;
            for (int b = 0; b < 3; b++) {
                int bx = lx + run.dx * (b * 4), bz = lz + run.dz * (b * 4);
                boolean door = out == Dir.WEST && b == 1;
                Arches.opening(plan, bx, G + 1, bz, run, 3, 5, Arches.Profile.POINTED, RED);
                for (int i = 0; i < 3; i++) {
                    int x = bx + run.dx * i, z = bz + run.dz * i;
                    if (door) continue;
                    // the back of the niche: glass high up, plaster below
                    int ix = x - out.dx, iz = z - out.dz;
                    for (int y = G + 1; y <= G + 4; y++) plan.set(ix, y, iz, y >= G + 3 ? BlockSpec.of("LIGHT_BLUE_STAINED_GLASS_PANE")
                            : Desert.wall(F, ix, y, iz, 0.5, 0.4, salt + 1).block());
                    plan.set(x, G + 1, z, SMOOTH.slab(false));
                }
            }
        }
        // the door: double jungle doors in the middle west niche
        int dz = z0 + 7;
        for (int z = dz - 1; z <= dz + 1; z++) {
            for (int y = G + 1; y <= G + 4; y++) plan.set(x0 + 1, y, z, Desert.wall(F, x0 + 1, y, z, 0.6, 0.3, salt + 2).block());
        }
        plan.set(x0 + 1, G + 1, dz, BlockSpec.of("JUNGLE_DOOR", "facing=east,half=lower,hinge=left,open=false"));
        plan.set(x0 + 1, G + 2, dz, BlockSpec.of("JUNGLE_DOOR", "facing=east,half=upper,hinge=left,open=false"));
        plan.set(x0 + 1, G + 3, dz, GOLD.block());
        // parapet
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!(x == x0 || x == x1 || z == z0 || z == z1)) continue;
                plan.set(x, top + 1, z, ((x + z) % 2 == 0) ? SMOOTH.block() : SMOOTH.slab(false));
            }
        }
        // drum and dome
        Domes.drum(plan, cx, top + 1, cz, 5.6, 3, 8, CUT, BAND, BlockSpec.of("CYAN_STAINED_GLASS"));
        Domes.build(plan, cx, top + 4, cz, 5.6, 6.5, Domes.Profile.POINTED, 1.3, Domes.glass(cx, top + 4, cz, 6.5, 8));
        Domes.finial(plan, (int) Math.floor(cx), top + 4 + 7, (int) Math.floor(cz), true);
        // inside: crates of glass in rows, scales, a clerk's desk, light from the dome
        for (int x = x0 + 2; x <= x1 - 2; x += 3) {
            for (int z = z0 + 2; z <= z1 - 2; z++) {
                if (Math.abs(z - dz) <= 1 || z == z0 + 2 && x == x0 + 2) continue;
                if ((x - x0) % 6 == 2 && z % 4 != 0) Desert.cargo(plan, x, G, z, Dir.EAST, salt + x * 31 + z);
            }
        }
        for (int z = z0 + 3; z <= z1 - 3; z += 2) {
            plan.set(x1 - 1, G + 1, z, BlockSpec.of(z % 4 == 1 ? "LIGHT_BLUE_STAINED_GLASS" : "WHITE_STAINED_GLASS"));
            plan.set(x1 - 1, G + 2, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up,waterlogged=false"));
        }
        plan.set(x0 + 2, G + 1, dz + 3, BlockSpec.of("LECTERN", "facing=west"));
        plan.set(x0 + 2, G + 1, dz - 3, BlockSpec.of("CARTOGRAPHY_TABLE"));
        Desert.hangLantern(plan, (int) Math.floor(cx), top + 3, (int) Math.floor(cz), 3);
        // the hall was black at night under the one dome lantern: four more hang from the ceiling ring over the aisles
        for (int sx : new int[]{x0 + 3, x1 - 3}) for (int sz : new int[]{z0 + 3, z1 - 3}) Desert.hangLantern(plan, sx, top, sz, 2);
        plan.anchor(new BlockPlan.Anchor("warehouse.clerk", x0 + 3.5, G + 1, dz + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("warehouse.door", x0 - 1.5, G + 1, dz + 0.5, 90, 0));
    }

    // =================================================================== escort training yard

    private void trainingYard(BlockPlan plan, Ground g, int G, long salt) {
        int x0 = 944, z0 = -448, x1 = 978, z1 = -420;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int y = g.top(x, z);
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                boolean gap = (z == z1 && Math.abs(x - CX) <= 2) || (x == x0 && Math.abs(z + 434) <= 1) || (x == x1 && Math.abs(z + 434) <= 1);
                if (edge && !gap) {
                    boolean post = ((x - x0) % 5 == 0 && (z == z0 || z == z1)) || ((z - z0) % 5 == 0 && (x == x0 || x == x1));
                    plan.set(x, y + 1, z, post ? BlockSpec.of("SANDSTONE_WALL") : BlockSpec.of("JUNGLE_FENCE"));
                    if (post) plan.set(x, y + 2, z, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
                } else if (!edge) {
                    // raked sand with a few packed patches where the escorts drill
                    double p = Rand.patch(salt + 1, x, z, 4);
                    plan.set(x, y, z, BlockSpec.of(p > 0.45 ? "COARSE_DIRT" : "SAND"));
                    plan.set(x, y + 1, z, BlockSpec.AIR);
                }
            }
        }
        // sparring ring of sandstone slabs
        int rx = 966, rz = -432;
        for (int x = rx - 6; x <= rx + 6; x++) {
            for (int z = rz - 6; z <= rz + 6; z++) {
                double q = Math.hypot(x - rx, z - rz);
                if (q > 5.5 && q <= 6.4) plan.set(x, g.top(x, z) + 1, z, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
            }
        }
        // whip target posts in a row along the west half: a log post, a hay bale body, a target head, fence arms
        for (int i = 0; i < 5; i++) {
            int x = 949 + i * 3, z = -427 - (i % 2) * 2;
            int y = g.top(x, z);
            plan.set(x, y + 1, z, BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=y"));
            plan.set(x, y + 2, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
            plan.set(x, y + 3, z, BlockSpec.of("TARGET"));
            plan.set(x - 1, y + 2, z, BlockSpec.of("JUNGLE_FENCE"));
            plan.set(x + 1, y + 2, z, BlockSpec.of("JUNGLE_FENCE"));
            plan.set(x, y + 4, z, BlockSpec.of(Rand.pick(salt + 2, i, Desert.RUGS) + "_CARPET"));
        }
        // a high whip-reach rig: a tall frame with targets hung at three heights
        int fx = 952, fz = -441;
        int fy = g.top(fx, fz);
        for (int y = fy + 1; y <= fy + 6; y++) {
            plan.set(fx, y, fz, BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=y"));
            plan.set(fx + 6, y, fz, BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=y"));
        }
        for (int x = fx; x <= fx + 6; x++) plan.set(x, fy + 7, fz, BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=x"));
        for (int i = 1; i <= 3; i++) {
            int x = fx + i * 2 - 1;
            int len = 1 + i;
            for (int k = 1; k <= len; k++) plan.set(x, fy + 7 - k, fz, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(x, fy + 6 - len, fz, BlockSpec.of("TARGET"));
        }
        // shade along the west fence: posts, a striped sail, benches, water jars, a weapon rack (grindstone, barrels)
        String[] col = Canopy.stripes(salt, 3);
        for (int z = z0 + 3; z <= z1 - 3; z += 6) {
            int y = g.top(x0 + 3, z);
            for (int yy = y + 1; yy <= y + 3; yy++) plan.set(x0 + 3, yy, z, BlockSpec.of("JUNGLE_FENCE"));
        }
        Canopy.sail(plan, x0 + 1, z0 + 3, x0 + 1, z1 - 3, g.top(x0 + 2, z0 + 10) + 4, 4, col);
        Props.bench(plan, x0 + 1, g.top(x0 + 1, z0 + 8) + 1, z0 + 8, Dir.EAST, Dir.SOUTH, 4, "JUNGLE");
        Props.bench(plan, x0 + 1, g.top(x0 + 1, z0 + 16) + 1, z0 + 16, Dir.EAST, Dir.SOUTH, 4, "JUNGLE");
        Desert.jars(plan, x0 + 2, g.top(x0 + 2, z0 + 14), z0 + 14, salt + 4);
        int wx = x1 - 3, wz = z0 + 2;
        int wy = g.top(wx, wz);
        plan.set(wx, wy + 1, wz, BlockSpec.of("GRINDSTONE", "face=floor,facing=south"));
        Props.barrel(plan, wx - 1, wy + 1, wz, true, Dir.SOUTH);
        Props.barrel(plan, wx + 1, wy + 1, wz, false, Dir.EAST);
        plan.set(wx - 1, wy + 2, wz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false"));
        Desert.lampPost(plan, x0 + 6, g.top(x0 + 6, z1 - 2), z1 - 2, salt + 5);
        Desert.lampPost(plan, x1 - 2, g.top(x1 - 2, z1 - 2), z1 - 2, salt + 6);
        Desert.lampPost(plan, x1 - 2, g.top(x1 - 2, z0 + 6), z0 + 6, salt + 7);
        // the drill wagon: an old caravan wagon the escorts practise guarding (hooped, striped cloth, lashed crates)
        drillWagon(plan, g, 970, -443, salt + 8);
        // the yard gate onto the north lane: two banner posts in Consortium colours
        for (int sgn : new int[]{-1, 1}) {
            int bx = CX + sgn * 3, bz = z1, by = g.top(bx, bz);
            for (int y = by + 1; y <= by + 4; y++) plan.set(bx, y, bz, BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=y"));
            plan.set(bx, by + 5, bz, GOLD.block());
            plan.set(bx, by + 4, bz + 1, BlockSpec.of("ORANGE_WALL_BANNER", "facing=south"));
        }
        plan.anchor(new BlockPlan.Anchor("trainer", rx + 0.5, g.top(rx, rz) + 1, rz + 0.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("training_yard", 956.5, g.top(956, -430) + 1, -430.5, 0, 0));
    }

    /** A wagon bed (6 long, 3 wide) along x with trapdoor wheels, three awning hoops with striped cloth and lashed crates. */
    private void drillWagon(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z);
        for (int i = 0; i < 6; i++) {
            for (int s = -1; s <= 1; s++) {
                plan.set(x + i, y + 1, z + s, BlockSpec.of(s == 0 ? "SPRUCE_PLANKS" : "STRIPPED_SPRUCE_LOG", s == 0 ? "" : "axis=x"));
                if (s != 0 && i != 0 && i != 5) plan.set(x + i, y + 2, z + s, BlockSpec.of("SPRUCE_TRAPDOOR",
                        "facing=" + (s < 0 ? "south" : "north") + ",half=bottom,open=true"));
            }
        }
        for (int i : new int[]{1, 4}) {
            plan.set(x + i, y + 1, z - 2, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=north,half=bottom,open=true"));
            plan.set(x + i, y + 1, z + 2, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=south,half=bottom,open=true"));
        }
        String[] col = Canopy.stripes(salt, 1);
        for (int i : new int[]{1, 3, 5}) {
            for (int s = -1; s <= 1; s += 2) for (int k = 2; k <= 3; k++) plan.set(x + i, y + k, z + s, BlockSpec.of("JUNGLE_FENCE"));
        }
        for (int i = 1; i <= 5; i++) {
            String c = col[i & 1];
            plan.set(x + i, y + 4, z - 1, BlockSpec.of(c + "_WOOL"));
            plan.set(x + i, y + 4, z + 1, BlockSpec.of(c + "_WOOL"));
            plan.set(x + i, y + 5, z, BlockSpec.of(c + "_WOOL"));
        }
        plan.set(x + 2, y + 2, z, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(x + 3, y + 2, z, BlockSpec.of("CHEST", "facing=south,type=single,waterlogged=false"));
        plan.set(x + 4, y + 2, z, BlockSpec.of("HAY_BLOCK", "axis=x"));
        // shaft and yoke lying in the sand in front
        plan.set(x - 1, y + 1, z, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x - 2, y + 1, z, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
    }

    // =================================================================== bazaar

    private void bazaar(BlockPlan plan, Ground g, int G, long salt) {
        int n = 0;
        // north edge of the square: stalls facing south
        for (int x : new int[]{939, 926, 913}) {
            int[] c = Canopy.stall(plan, x, g.top(x - 2, -407), -406, Dir.SOUTH, 4, Canopy.stripes(salt, n), salt + n * 17);
            plan.anchor(new BlockPlan.Anchor("merchant." + n, c[0] + 0.5, g.top(c[0], c[1]) + 1, c[1] - 0.5, 0, 0));
            n++;
        }
        // west edge: stalls facing east
        for (int z : new int[]{-396}) {
            int[] c = Canopy.stall(plan, 914, g.top(913, z + 2), z, Dir.EAST, 4, Canopy.stripes(salt, n), salt + n * 17);
            plan.anchor(new BlockPlan.Anchor("merchant." + n, c[0] + 0.5, g.top(c[0], c[1]) + 1, c[1] + 0.5, -90, 0));
            n++;
        }
        // down the bazaar street: stalls stepping with the slope on both sides
        int[][] street = {{944, -363, 1}, {950, -355, 1}, {936, -360, 0}, {943, -350, 0}, {957, -345, 1}};
        for (int[] s : street) {
            Dir front = s[2] == 1 ? Dir.WEST : Dir.EAST;
            int[] c = Canopy.stall(plan, s[0], g.top(s[0], s[1]), s[1], front, 3, Canopy.stripes(salt, n), salt + n * 17);
            plan.anchor(new BlockPlan.Anchor("merchant." + n, c[0] + 0.5, g.top(c[0], c[1]) + 1, c[1] + 0.5, front.opposite().yaw(), 0));
            n++;
        }
        // rugs hung to air on a line between two poles, incense braziers (smoke from campfires under a slab — at most two)
        int lx = 918, lz = -378;
        for (int z = lz - 6; z <= lz + 6; z += 12) {
            int y = g.top(lx, z);
            for (int yy = y + 1; yy <= y + 4; yy++) plan.set(lx, yy, z, BlockSpec.of("JUNGLE_FENCE"));
        }
        for (int z = lz - 5; z <= lz + 5; z++) {
            int y = g.top(lx, lz - 6) + 4;
            plan.set(lx, y, z, BlockSpec.of("JUNGLE_FENCE"));
            if (z != lz - 5 && z != lz + 5) {
                String c = Rand.pick(salt + 40, z, Desert.RUGS);
                plan.set(lx, y - 1, z, BlockSpec.of(c + "_WOOL"));
                if ((z & 1) == 0) plan.set(lx, y - 2, z, BlockSpec.of(c + "_WOOL"));
            }
        }
        for (int[] p : new int[][]{{927, -404}, {948, -358}}) {
            int y = g.top(p[0], p[1]);
            plan.set(p[0], y, p[1], BlockSpec.of("CAMPFIRE", "lit=true,signal_fire=false,facing=north,waterlogged=false"));
            plan.set(p[0], y + 1, p[1], BlockSpec.of("SANDSTONE_WALL"));
            plan.set(p[0], y + 2, p[1], BlockSpec.of("FLOWER_POT"));
            for (Dir d : Dir.values()) plan.setIfAbsent(p[0] + d.dx, y, p[1] + d.dz, BlockSpec.of("SMOOTH_SANDSTONE"));
        }
        // carpets laid on the ground in front of the stalls and heaps of jars
        Desert.rug(plan, 921, -403, 925, -401, g.top(923, -402) + 1, salt + 41);
        Desert.rug(plan, 917, -398, 919, -395, g.top(918, -396) + 1, salt + 42);
        Desert.jars(plan, 912, g.top(912, -404), -404, salt + 43);
        Desert.jars(plan, 940, g.top(940, -404), -404, salt + 44);
        Desert.jars(plan, 939, g.top(939, -366), -366, salt + 45);
        Desert.cargo(plan, 913, g.top(913, -380), -380, Dir.SOUTH, salt + 46);
        // the square's paving (v5: v4's even random flags read from the air as one blank pale field): flags that wear
        // through to sand toward the square's edges, a red-sandstone ring round the shrine clearing (it echoes the red
        // bands of the towers) with chiseled studs on the eight winds, and a processional band of smooth flags from the
        // ring to the iwan gate
        double gx = 938.5, gz = -391.5;
        for (int x = 912; x <= 940; x++) {
            for (int z = -405; z <= -368; z++) {
                int top = g.top(x, z);
                if (plan.get(x, top, z) != null) continue;
                double dw = Math.hypot(x + 0.5 - (way[0] + 0.5), z + 0.5 - (way[1] + 0.5));
                // the ring is two wide: v6's one-wide ring stepped diagonally and read from the air as orange dashes
                if (dw >= 11 && dw < 12.8) {
                    double a = Math.atan2(z - way[1], x - way[0]), wind = Math.abs(Math.IEEEremainder(a, Math.PI / 4));
                    plan.set(x, top, z, BlockSpec.of(wind * dw < 1.1 ? "CHISELED_RED_SANDSTONE" : "SMOOTH_RED_SANDSTONE"));
                    continue;
                }
                // processional band: distance from the segment ring → gate
                double ux = gx - way[0], uz = gz - way[1], len = Math.hypot(ux, uz);
                double t = ((x + 0.5 - way[0]) * ux + (z + 0.5 - way[1]) * uz) / (len * len);
                double off = Math.abs((x + 0.5 - way[0]) * uz - (z + 0.5 - way[1]) * ux) / len;
                if (dw >= 12.8 && t <= 1.05 && off <= 2.6) {
                    plan.set(x, top, z, BlockSpec.of(off > 1.6 ? "CUT_SANDSTONE" : "SMOOTH_SANDSTONE"));
                    continue;
                }
                int edge = Math.min(Math.min(x - 912, 940 - x), Math.min(z + 405, -368 - z));
                double p = Rand.patch(salt + 47, x, z, 3.0) - 0.55 * (1 - Math.min(edge, 7) / 7.0);
                if (p > -0.2) plan.set(x, top, z, BlockSpec.of(p > 0.4 ? "SMOOTH_SANDSTONE" : p > 0.1 ? "CUT_SANDSTONE" : "SANDSTONE"));
            }
        }
    }

    // =================================================================== camel pen

    private void camelPen(BlockPlan plan, Ground g, long salt) {
        int x0 = 998, z0 = -382, x1 = 1011, z1 = -368;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                int y = g.top(x, z);
                if (edge) {
                    boolean gate = x == x0 && Math.abs(z - (z0 + 7)) <= 1;
                    if (gate) {
                        if (z == z0 + 7) plan.set(x, y + 1, z, BlockSpec.of("JUNGLE_FENCE_GATE", "facing=west,open=false,in_wall=false,powered=false"));
                        else plan.set(x, y + 1, z, BlockSpec.of("JUNGLE_FENCE_GATE", "facing=west,open=false,in_wall=false,powered=false"));
                        continue;
                    }
                    boolean post = (x - x0) % 4 == 0 && (z == z0 || z == z1) || (z - z0) % 4 == 0 && (x == x0 || x == x1);
                    plan.set(x, y + 1, z, post ? BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=y") : BlockSpec.of("JUNGLE_FENCE"));
                } else {
                    double p = Rand.patch(salt + 1, x, z, 3);
                    plan.set(x, y, z, BlockSpec.of(p > 0.3 ? "COARSE_DIRT" : p > -0.2 ? "SAND" : "PACKED_MUD"));
                }
            }
        }
        int ty = g.top(x0 + 3, z0 + 3);
        Desert.trough(plan, x0 + 3, ty, z0 + 3, Dir.EAST, 5);
        Props.hayPile(plan, x1 - 3, g.top(x1 - 3, z1 - 3) + 1, z1 - 3, 2, salt + 2);
        // a lean-to shade of jungle slabs on posts along the east fence
        for (int z = z0 + 2; z <= z1 - 2; z++) {
            int y = g.top(x1 - 1, z) + 4;
            plan.set(x1 - 1, y, z, BlockSpec.of("JUNGLE_SLAB", "type=bottom"));
            plan.set(x1 - 2, y, z, BlockSpec.of("JUNGLE_SLAB", "type=bottom"));
            plan.set(x1 - 3, y - 1, z, BlockSpec.of("JUNGLE_SLAB", "type=top"));
            if ((z - z0) % 4 == 2) for (int yy = g.top(x1 - 3, z) + 1; yy < y - 1; yy++) plan.set(x1 - 3, yy, z, BlockSpec.of("JUNGLE_FENCE"));
            if (z == z0 + 5 || z == z1 - 5) plan.set(x1 - 2, y - 1, z, BlockSpec.of("LANTERN", "hanging=true"));
        }
        Desert.lampPost(plan, x0 - 2, g.top(x0 - 2, z0 + 3), z0 + 3, salt + 3);
        plan.anchor(new BlockPlan.Anchor("camel_pen", (x0 + x1) / 2.0 + 0.5, g.top((x0 + x1) / 2, (z0 + z1) / 2) + 1, (z0 + z1) / 2.0 + 0.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("drover", x0 - 1.5, g.top(x0 - 2, z0 + 7) + 1, z0 + 7.5, -90, 0));
    }

    // =================================================================== palm gardens on the shore

    private void gardens(BlockPlan plan, Ground g, int G, long salt) {
        // a grove between the block's south wall and the lake: palms of every age, reeds and cane at the water
        int[][] palms = {{955, -362, 10}, {965, -366, 9}, {970, -360, 12}, {976, -366, 8}, {981, -363, 11}, {958, -352, 8},
                {966, -350, 11}, {975, -347, 9}, {986, -348, 10}, {992, -356, 7}, {999, -350, 9}, {950, -344, 9}};
        for (int i = 0; i < palms.length; i++) {
            int[] p = palms[i];
            int x = p[0], z = p[1];
            if (g.wet(x, z) || plan.get(x, g.top(x, z), z) != null) continue;
            int y = g.top(x, z);
            plan.set(x, y, z, BlockSpec.of("GRASS_BLOCK"));
            Palms.palm(plan, x, y, z, p[2], Rand.u(salt, i) * 360, 1 + Rand.u(salt + 1, i) * 2.5, salt + i * 13);
        }
        for (int i = 0; i < 6; i++) {
            int x = 952 + (int) (Rand.u(salt + 2, i) * 46), z = -364 + (int) (Rand.u(salt + 3, i) * 22);
            if (g.wet(x, z) || plan.get(x, g.top(x, z) + 1, z) != null) continue;
            Palms.young(plan, x, g.top(x, z), z, salt + 40 + i);
        }
        // understorey: grass, ferns, dry grass on the margin, cane and reeds where the ground meets the water
        for (int x = 946; x <= 1012; x++) {
            for (int z = -370; z <= -330; z++) {
                if (depth(x, z) >= 0) continue;
                int y = g.top(x, z);
                if (g.wet(x, z) || plan.get(x, y + 1, z) != null || plan.get(x, y, z) != null) continue;
                boolean shore = false;
                for (Dir d : Dir.values()) if (g.wet(x + d.dx, z + d.dz)) shore = true;
                double r = Rand.u(salt + 5, x, z);
                if (shore) {
                    if (r < 0.45) {
                        int h = 2 + (int) (Rand.u(salt + 6, x, z) * 2);
                        for (int k = 1; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of("SUGAR_CANE"));
                    } else if (r < 0.6) {
                        plan.set(x, y + 1, z, BlockSpec.of("TALL_GRASS", "half=lower"));
                        plan.set(x, y + 2, z, BlockSpec.of("TALL_GRASS", "half=upper"));
                    }
                    continue;
                }
                double p = Rand.patch(salt + 7, x, z, 5);
                if (r < 0.18 + 0.15 * p) plan.set(x, y + 1, z, BlockSpec.of(p > 0 ? "SHORT_GRASS" : "SHORT_DRY_GRASS"));
                else if (r < 0.22) plan.set(x, y + 1, z, BlockSpec.of("FERN"));
                else if (r < 0.235) plan.set(x, y + 1, z, BlockSpec.of("FIREFLY_BUSH"));
            }
        }
        // lily pads off the shore
        for (int x = 950; x <= 1010; x++) {
            for (int z = -345; z <= -320; z++) {
                if (!g.wet(x, z) || Rand.u(salt + 8, x, z) > 0.04) continue;
                plan.set(x, g.water(x, z) + 1, z, BlockSpec.of("LILY_PAD"));
            }
        }
        // the south gate walk through the grove to a pier and a pergola seat on the shore
        Paths.lay(plan, g, new double[]{CX + 0.5, Z1 + 3.5, CX + 0.5, -358.5, 968.5, -346.5, 972.5, -340.5}, 2.4, Desert.GARDEN, salt + 9);
        int px = 972, pz = -339;
        int deck = Math.max(g.water(972, -334) + 1, g.top(px, pz));
        for (int z = pz; z <= pz + 7; z++) {
            for (int x = px - 1; x <= px + 1; x++) {
                if (!g.wet(x, z) && g.top(x, z) >= deck) continue;
                plan.set(x, deck, z, BlockSpec.of("JUNGLE_PLANKS"));
                if (Math.abs(x - px) == 1 && (z - pz) % 3 == 0) {
                    for (int y = deck - 1; y > g.top(x, z); y--) plan.set(x, y, z, BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=y"));
                    plan.set(x, deck + 1, z, BlockSpec.of("JUNGLE_FENCE"));
                }
            }
        }
        Desert.hangLantern(plan, px + 1, deck + 3, pz + 6, 0);
        plan.set(px + 1, deck + 1, pz + 6, BlockSpec.of("JUNGLE_FENCE"));
        plan.set(px + 1, deck + 2, pz + 6, BlockSpec.of("JUNGLE_FENCE"));
        plan.set(px + 1, deck + 3, pz + 6, BlockSpec.of("JUNGLE_FENCE"));
        plan.set(px + 1, deck + 4, pz + 6, BlockSpec.of("JUNGLE_SLAB", "type=bottom"));
        plan.anchor(new BlockPlan.Anchor("pier", px + 0.5, deck + 1, pz + 4.5, 180, 0));
        // a shaded seat (pergola) where the walk meets the shore
        int sx = 975, sz = -356;
        int sy = g.top(sx, sz);
        for (int[] c : new int[][]{{0, 0}, {4, 0}, {0, 3}, {4, 3}}) {
            for (int y = sy + 1; y <= sy + 3; y++) plan.set(sx + c[0], y, sz + c[1], BlockSpec.of("SANDSTONE_WALL"));
        }
        for (int x = sx; x <= sx + 4; x++) {
            for (int z = sz; z <= sz + 3; z++) {
                plan.set(x, sy + 4, z, (x == sx || x == sx + 4 || z == sz || z == sz + 3) ? SMOOTH.slab(false)
                        : BlockSpec.of("AZALEA_LEAVES", "persistent=true"));
            }
        }
        Props.bench(plan, sx + 1, sy + 1, sz + 1, Dir.SOUTH, Dir.EAST, 3, "JUNGLE");
    }

    // =================================================================== town flora

    /**
     * Palms in the square and along the streets where nothing is planned, then the sand between: drifts of dry grass
     * and dead bush thickening toward the town edge, a few cacti well away from walls. Never on a street.
     */
    private void flora(BlockPlan plan, Ground g, long salt) {
        int[][] palms = {{924, -392, 9}, {936, -411, 8}, {909, -374, 10}, {948, -369, 7}, {987, -404, 9}, {986, -382, 8},
                {996, -414, 10}, {940, -440, 9}, {1015, -392, 8}, {905, -412, 7}, {975, -458, 8}, {1000, -446, 9}};
        for (int i = 0; i < palms.length; i++) {
            int[] p = palms[i];
            if (!free(plan, g, p[0], p[1], 1)) continue;
            int y = g.top(p[0], p[1]);
            Palms.palm(plan, p[0], y, p[1], p[2], Rand.u(salt, i) * 360, 0.8 + Rand.u(salt + 1, i) * 1.8, salt + i * 7);
            for (Dir d : Dir.values()) if (free(plan, g, p[0] + d.dx, p[1] + d.dz, 0)) plan.set(p[0] + d.dx, y, p[1] + d.dz, BlockSpec.of("COARSE_DIRT"));
        }
        for (int x = CX - 80; x <= CX + 80; x++) {
            for (int z = CZ - 80; z <= CZ + 70; z++) {
                double d = Math.hypot(x - CX, (z - CZ) * 1.1);
                if (d > 80 || depth(x, z) >= -1 || g.wet(x, z)) continue;
                if (!free(plan, g, x, z, 0)) continue;
                double p = Rand.patch(salt + 2, x, z, 6) * 0.5 + 0.5;
                double edge = Math.min(1, Math.max(0, (d - 30) / 40));
                double r = Rand.u(salt + 3, x, z);
                int y = g.top(x, z);
                double share = (0.03 + 0.12 * edge) * (0.4 + p);
                if (r < share * 0.55) plan.set(x, y + 1, z, BlockSpec.of("SHORT_DRY_GRASS"));
                else if (r < share * 0.8) plan.set(x, y + 1, z, BlockSpec.of("DEAD_BUSH"));
                else if (r < share * 0.95) plan.set(x, y + 1, z, BlockSpec.of("TALL_DRY_GRASS"));
                else if (r < share && edge > 0.5 && free(plan, g, x, z, 2)) {
                    int h = 1 + (int) (Rand.u(salt + 4, x, z) * 3);
                    for (int k = 1; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of("CACTUS", "age=0"));
                    if (Rand.u(salt + 5, x, z) < 0.4) plan.set(x, y + h + 1, z, BlockSpec.of("CACTUS_FLOWER"));
                }
            }
        }
    }

    /** No plan cell at or above the ground top within {@code r} (Chebyshev) of (x, z). */
    private static boolean free(BlockPlan plan, Ground g, int x, int z, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int y = g.top(x + dx, z + dz);
                for (int k = 0; k <= 3; k++) if (plan.get(x + dx, y + k, z + dz) != null) return false;
            }
        }
        return true;
    }

    // =================================================================== streets and lamps

    static final double[] SQUARE_RING = {928, -376, 920, -388, 922, -400, 935, -408, 946, -410};
    static final double[] NORTH_LANE = {939, -410, 940, -416, 950, -418, 962, -416, 975, -416, 986, -420};
    static final double[] YARD_LANE = {945, -452, 960, -453, 975, -452, 984, -451};

    private void streets(BlockPlan plan, Ground g, int G, long salt) {
        Paths.lay(plan, g, ROAD, 5.0, Desert.STREET, salt + 1);
        Paths.lay(plan, g, BAZAAR, 4.0, Desert.STREET, salt + 2);
        Paths.lay(plan, g, SQUARE_RING, 3.4, Desert.STREET, salt + 3);
        Paths.lay(plan, g, NORTH_LANE, 3.0, Desert.STREET, salt + 4);
        Paths.lay(plan, g, new double[]{CX + 0.5, Z0 - 2.5, CX + 0.5, -420.5}, 3.0, Desert.STREET, salt + 5);
        Paths.lay(plan, g, new double[]{X1 + 3.5, CZ + 0.5, 994, CZ + 0.5}, 3.0, Desert.STREET, salt + 6);
        Paths.lay(plan, g, YARD_LANE, 3.0, Desert.STREET, salt + 7);
        // lamps every ~12 blocks beside the road and the bazaar street (light 8+ on the walk at night)
        double[][] lines = {ROAD, BAZAAR, NORTH_LANE};
        int li = 0;
        for (double[] line : lines) {
            double acc = 6;
            for (int i = 0; i + 3 < line.length; i += 2) {
                double ax = line[i], az = line[i + 1], bx = line[i + 2], bz = line[i + 3];
                double len = Math.hypot(bx - ax, bz - az);
                double ux = (bx - ax) / len, uz = (bz - az) / len;
                while (acc < len) {
                    double px = ax + ux * acc - uz * 3.2, pz = az + uz * acc + ux * 3.2;
                    int x = (int) Math.floor(px), z = (int) Math.floor(pz);
                    int y = g.top(x, z);
                    if (!g.wet(x, z) && plan.get(x, y + 1, z) == null && plan.get(x, y, z) == null && depth(x, z) < 0) {
                        Desert.lampPost(plan, x, y, z, salt + li);
                        plan.set(x, y, z, SMOOTH.block());
                    }
                    li++;
                    acc += 12;
                }
                acc -= len;
            }
        }
        // the town edge: a sign-arch where the caravan road leaves north
        int ax = 983, az = -452;
        int ay = g.top(ax, az);
        for (int dx : new int[]{-4, 4}) {
            for (int y = ay + 1; y <= ay + 6; y++) plan.set(ax + dx, y, az, y == ay + 6 ? CUT.block() : Desert.wall(F, ax + dx, y, az, (y - ay) / 6.0, 0, salt).block());
            plan.set(ax + dx, ay + 7, az, SMOOTH.slab(false));
        }
        for (int dx = -3; dx <= 3; dx++) {
            plan.set(ax + dx, ay + 6, az, Math.abs(dx) == 3 ? CUT.stairs(dx < 0 ? Dir.EAST : Dir.WEST, true) : CUT.block());
            plan.set(ax + dx, ay + 7, az, dx == 0 ? GOLD.block() : SMOOTH.slab(false));
            if (Math.abs(dx) == 1) plan.set(ax + dx, ay + 5, az, BlockSpec.of("ORANGE_WALL_BANNER", "facing=north"));
        }
        Desert.hangLantern(plan, ax, ay + 6, az, 1);
        plan.anchor(new BlockPlan.Anchor("gate_north", ax + 0.5, ay + 1, az - 1.5, 180, 0));
    }
}
