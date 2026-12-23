package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Infill;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Scaffold;
import gg.resona.zone.build.kit.Stilts;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 매달린 마을 (The Hanging Village), the expedition base on the Y-74 ledge of the Hollow Deep's south-west wall
 * (docs/WORLD.md §3.7, §6): a miners' and guides' camp that grew onto a shelf of rock above the abyss.
 *
 * <ul>
 *   <li><b>The rim plaza</b> round the deep_rim waystone at the back of the shelf: deepslate flags, a ring of soul
 *   lamps, benches, the expedition notice board and the moth banner poles.</li>
 *   <li><b>The miners' guild hall</b> dug half into the back wall (a notch cut in the rock, a retaining wall round it),
 *   two storeys of dark timber over tuff, a deepslate portal, an ore track running out to the spoil heap.</li>
 *   <li><b>The expedition chief's tent</b> on a timber platform cantilevered out over the inner lip on stilts, knee
 *   braces and chain stays from two masts — the best view of the Lantern Moth in the crater.</li>
 *   <li><b>The guides' training ground</b> on the north lip: a rail along the edge, balance beams, a climbing frame
 *   and practice chains hanging over the drop.</li>
 *   <li><b>Shacks</b> clinging to the wall and the lip — under the head stair, on stilts over the drop, stacked up the
 *   back slope with scaffold walks — each different in size, roof and boards.</li>
 *   <li><b>The cage lift</b>: a lattice tower standing on the Y-6 ledge, 80 blocks of dark timber with a winch house,
 *   a jib with a hanging cage, and a chained gantry bridge back to the village lip.</li>
 *   <li>Lanes between them and to both stair heads (the Priests' Stair plan builds the stairs).</li>
 * </ul>
 *
 * Coordinates are absolute (the shelf is a fixed part of the crater model: disc at (-100, -930) r 30, Y 74; the lip
 * runs north-west → east on the abyss side, the back wall rises south-west to the crest).
 */
public final class HangingVillage implements SitePlanner {

    public static final String SITE = "hanging_village";
    public static final int VERSION = 2;

    /** Shelf top (ground block) and the rim waystone. */
    static final int F = 74;
    static final int WX = -120, WZ = -912;

    /** Lift tower (x0, z0, width) on ledge 6 and its gantry along -x back to the lip. */
    static final int LX0 = -56, LZ0 = -953, LW = 5, LTOP = 86;

    private static final Scaffold.Style T = DeepKit.TIMBER;

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return VERSION;
    }

    @Override
    public int priority() {
        return 10;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0x4A11;
        int[] ws = ctx.waystone("deep_rim");
        int wx = ws == null ? WX : ws[0], wz = ws == null ? WZ : ws[1];

        guildHall(plan, g, salt + 100);
        chiefTent(plan, g, salt + 200);
        training(plan, g, salt + 300);
        liftTower(plan, g, salt + 400);

        // shacks: (x0, z0, w, d, door, variant)
        shack(plan, g, -112, -904, 6, 5, Dir.NORTH, 0, salt + 501);   // under the head stair, outside the shrine clearing
        shack(plan, g, -106, -906, 6, 6, Dir.NORTH, 1, salt + 502);
        shack(plan, g, -80, -923, 7, 6, Dir.WEST, 2, salt + 503);     // over the east lip on stilts
        shack(plan, g, -93, -961, 6, 6, Dir.SOUTH, 3, salt + 504);    // over the north lip
        shack(plan, g, -125, -957, 6, 5, Dir.SOUTH, 4, salt + 505);   // over the north-west drop above the stair
        shack(plan, g, -104, -946, 8, 6, Dir.SOUTH, 5, salt + 506);   // the guides' lodge
        backSlopeShacks(plan, g, salt + 600);

        plaza(plan, g, wx, wz, salt + 700);
        lanes(plan, g, wx, wz, salt + 800);
        lipLanterns(plan, g, salt + 900);
        market(plan, g, salt + 1000);
        storeYard(plan, g, salt + 1100);
        watchPost(plan, g, -134, -948, salt + 1200);
        infill(plan, g, wx, wz, salt + 1400);
        trample(plan, g, salt + 1300);

        plan.anchor(new BlockPlan.Anchor("plaza", wx + 0.5, F + 1, wz + 6.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("view", -66.5, F + 1, -926.5, -135, 12));
        DeepKit.coldLights(plan);
        return plan;
    }

    // ------------------------------------------------------------------ plaza

    /**
     * Flags of tiles and polished deepslate round the waystone (flush with the ground: the shrine clearing stays
     * open), soul lamps on a ring at r 12, two benches facing the abyss, the notice board and two banner poles.
     */
    private void plaza(BlockPlan plan, Ground g, int wx, int wz, long salt) {
        for (int dx = -15; dx <= 15; dx++) {
            for (int dz = -15; dz <= 15; dz++) {
                double r = Math.hypot(dx, dz) + 1.6 * Rand.patch(salt, wx + dx, 0, wz + dz, 3.0);
                if (r > 14.5) continue;
                int x = wx + dx, z = wz + dz, y = g.top(x, z);
                if (y < F - 1 || y > F + 1 || plan.get(x, y, z) != null) continue;
                double p = Rand.patch(salt + 1, x, 0, z, 1.7);
                String m = r < 3.5 ? "POLISHED_DEEPSLATE" : p > 0.35 ? "DEEPSLATE_TILES" : p > -0.2 ? "COBBLED_DEEPSLATE"
                        : p > -0.55 ? "POLISHED_DEEPSLATE" : "TUFF";
                if (r > 12.5 && p < 0) m = "GRAVEL";
                plan.set(x, y, z, BlockSpec.of(m));
            }
        }
        // lamp ring (outside the clearing), gaps where the lanes leave
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45 + 22.5);
            int x = wx + (int) Math.round(Math.cos(a) * 12), z = wz + (int) Math.round(Math.sin(a) * 12);
            DeepKit.lampPost(plan, x, g.top(x, z), z, 2 + (i % 2));
        }
        // benches facing the lip (north-east) and the notice board
        Props.bench(plan, wx + 9, g.top(wx + 9, wz - 7) + 1, wz - 7, Dir.NORTH, Dir.EAST, 3, "DARK_OAK");
        Props.bench(plan, wx - 3, g.top(wx - 3, wz - 11) + 1, wz - 11, Dir.NORTH, Dir.EAST, 3, "DARK_OAK");
        noticeBoard(plan, g, wx - 11, wz + 4, salt);
        Camp.bannerPole(plan, wx + 11, g.top(wx + 11, wz + 2), wz + 2, 7, "CYAN", 6, "DARK_OAK");
        Camp.bannerPole(plan, wx + 2, g.top(wx + 2, wz + 12), wz + 12, 6, "CYAN", 6, "DARK_OAK");
    }

    /** Expedition notice board: two posts, a plank board with papers (item frames are entities: banners instead). */
    private void noticeBoard(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z) + 1;
        for (int i = 0; i < 4; i++) {
            plan.set(x, y + i, z - 2, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            plan.set(x, y + i, z + 2, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        }
        for (int dz = -1; dz <= 1; dz++) {
            plan.set(x, y + 1, z + dz, BlockSpec.of("SPRUCE_PLANKS"));
            plan.set(x, y + 2, z + dz, BlockSpec.of("SPRUCE_PLANKS"));
            plan.set(x + 1, y + 2, z + dz, BlockSpec.of(dz == 0 ? "WHITE_WALL_BANNER" : dz < 0 ? "LIGHT_GRAY_WALL_BANNER" : "CYAN_WALL_BANNER",
                    "facing=east"));
        }
        for (int dz = -2; dz <= 2; dz++) plan.set(x, y + 4, z + dz, Mat.of("DARK_OAK_PLANKS").slab(false));
        plan.set(x, y + 3, z, BlockSpec.of("DARK_OAK_PLANKS"));
        plan.set(x + 1, y + 3, z, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
        plan.set(x + 1, y + 4, z, BlockSpec.of("DARK_OAK_FENCE"));
    }

    // ------------------------------------------------------------------ guild hall

    /**
     * The miners' guild hall: a notch cut into the back wall, a retaining wall of dressed deepslate round its three
     * rock sides, and a two-storey hall of dark timber over a tuff ground storey standing in it; a deepslate portal on
     * the door, an ore track out of the yard to a spoil heap and a crane.
     */
    private void guildHall(BlockPlan plan, Ground g, long salt) {
        int x0 = -147, z0 = -937, w = 12, d = 10, x1 = x0 + w - 1, z1 = z0 + d - 1;
        // cut the notch (two blocks round the hall) and wall it
        int top = F + 14;
        for (int x = x0 - 2; x <= x1 + 2; x++) {
            for (int z = z0 - 2; z <= z1 + 2; z++) {
                int gy = g.top(x, z);
                boolean ring = x < x0 - 0 || z < z0 || z > z1 || x > x1;
                boolean outer = x == x0 - 2 || z == z0 - 2 || z == z1 + 2;
                if (x > x1) {
                    // the yard in front: just level it
                    for (int y = F + 1; y <= gy; y++) plan.set(x, y, z, BlockSpec.AIR);
                    if (gy < F) for (int y = gy + 1; y <= F; y++) plan.set(x, y, z, BlockSpec.of("COBBLED_DEEPSLATE"));
                    continue;
                }
                if (ring && outer && gy > F) {
                    for (int y = F; y <= gy; y++) plan.set(x, y, z, BlockSpec.of(DeepKit.masonry(salt, x, y, z, F + 2, gy)));
                    if (gy - F >= 2) plan.set(x, gy + 1, z, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
                } else {
                    for (int y = F + 1; y <= Math.min(gy, top); y++) plan.set(x, y, z, BlockSpec.AIR);
                    if (ring) plan.set(x, F, z, BlockSpec.of(DeepKit.rubble(salt, x, F, z).equals("SMOOTH_BASALT") ? "GRAVEL" : "COBBLED_DEEPSLATE"));
                }
            }
        }
        House.Built h = House.build(plan, new House.Spec(x0, z0, w, d, F, 2, Dir.EAST, DeepKit.slate(Mat.of("DARK_OAK_PLANKS"), salt),
                Mat.of("TUFF_BRICKS"), "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "SPRUCE_PLANKS", true, -1, House.Fit.SHOP, salt, DeepKit.TRIM));
        // deepslate portal round the door: two polished pillars and a chiseled lintel, a soul lantern under it
        int dx = x1 + 1, dz = (z0 + z1) / 2;
        for (int s = -2; s <= 2; s += 4) {
            for (int y = F + 1; y <= F + 4; y++) plan.set(dx, y, dz + s, BlockSpec.of(y == F + 4 ? "CHISELED_DEEPSLATE" : "POLISHED_DEEPSLATE"));
            plan.set(dx, F, dz + s, BlockSpec.of("DEEPSLATE_BRICKS"));
        }
        for (int s = -2; s <= 2; s++) plan.set(dx, F + 5, dz + s, s == 0 ? BlockSpec.of("CHISELED_DEEPSLATE") : DeepKit.DEEP_TILE.slab(false));
        for (int s = -1; s <= 1; s++) plan.set(dx, F + 4, dz + s, DeepKit.DEEP_BRICK.stairs(Dir.WEST, true));
        plan.set(dx + 1, F + 4, dz, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
        plan.set(dx + 1, F + 5, dz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        DeepKit.mothMark(plan, x1 + 1, F + 7, dz, Dir.SOUTH, Dir.EAST);
        // the ore track: rails out of the yard to the spoil heap and crane by the lip
        int rz = dz + 3;
        for (int x = x1 + 2; x <= x1 + 16; x++) {
            int y = g.top(x, rz);
            if (y != F) continue;
            plan.set(x, F, rz, BlockSpec.of("GRAVEL"));
            plan.set(x, F + 1, rz, BlockSpec.of("RAIL", "shape=east_west"));
        }
        // the cart at the end of the track (a barrel and ore on a timber bed), and the heap
        int ex = x1 + 17;
        plan.set(ex, F + 1, rz, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=west,half=top,open=false"));
        plan.set(ex, F + 2, rz, BlockSpec.of("RAW_IRON_BLOCK"));
        plan.set(ex + 1, F + 1, rz, BlockSpec.of("SPRUCE_FENCE"));
        heap(plan, g, ex + 3, rz + 2, 3.5, salt + 9);
        Props.barrel(plan, x1 + 2, F + 1, z0, true, Dir.EAST);
        Props.barrel(plan, x1 + 3, F + 1, z0, true, Dir.EAST);
        Props.barrel(plan, x1 + 2, F + 2, z0, true, Dir.EAST);
        plan.set(x1 + 2, F + 1, z0 + 1, BlockSpec.of("GRINDSTONE", "face=floor,facing=east"));
        plan.set(x1 + 2, F + 1, z1, BlockSpec.of("ANVIL", "facing=north"));
        plan.anchor(new BlockPlan.Anchor("guild", (x0 + x1) / 2.0 + 0.5, F + 1, dz + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("door.guild", h.frontX() + 0.5, F + 1, h.frontZ() + 0.5, -90, 0));
    }

    /** A spoil heap of ore-flecked rubble (a low mound). */
    private void heap(BlockPlan plan, Ground g, int cx, int cz, double r, long salt) {
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++) {
            for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.hypot(dx, dz) + Rand.patch(salt, cx + dx, 0, cz + dz, 1.5);
                if (d > r) continue;
                int x = cx + dx, z = cz + dz, gy = g.top(x, z);
                if (gy < F - 1) continue;
                int h = (int) Math.round((r - d) * 0.7);
                for (int y = gy + 1; y <= gy + h; y++) {
                    double u = Rand.u(salt, x * 31 + y, z);
                    String m = u > 0.93 ? "DEEPSLATE_IRON_ORE" : u > 0.88 ? "DEEPSLATE_COPPER_ORE" : u > 0.84 ? "DEEPSLATE_COAL_ORE"
                            : DeepKit.rubble(salt, x, y, z);
                    plan.set(x, y, z, BlockSpec.of(m));
                }
                if (h >= 0 && Rand.u(salt + 3, x, z) > 0.7) plan.setIfAbsent(x, gy + h + 1, z, BlockSpec.of("GRAVEL"));
            }
        }
    }

    // ------------------------------------------------------------------ chief's tent

    /**
     * A plank platform cantilevered out over the east lip: stilts down the cliff with knee braces, two masts on the
     * shelf with chain stays to the outer corners, a bell tent with the expedition's map table, a spyglass post and
     * banners at the outer rail.
     */
    private void chiefTent(BlockPlan plan, Ground g, long salt) {
        int x0 = -74, z0 = -936, x1 = -62, z1 = -924;
        Scaffold.deck(plan, x0, z0, x1, z1, F, T, true, salt);
        // entry gap on the shelf side
        for (int z = -932; z <= -928; z++) plan.set(x0, F + 1, z, BlockSpec.AIR);
        // stilts down the cliff on a 4-grid, braced
        for (int x = x0; x <= x1; x += 4) {
            for (int z = z0; z <= z1; z += 4) {
                int gy = g.top(x, z);
                if (gy >= F - 1) continue;
                Scaffold.groundPost(plan, g, x, z, F - 1, T.post(), "COBBLED_DEEPSLATE");
                if (x == x1 || z == z0 || z == z1) {
                    Dir in = x == x1 ? Dir.WEST : z == z0 ? Dir.SOUTH : Dir.NORTH;
                    if (x == x1) Scaffold.knee(plan, x - 1, F, z, Dir.WEST, Math.min(4, F - gy - 2), T);
                    else Scaffold.knee(plan, x + in.dx, F, z + in.dz, in, Math.min(3, F - gy - 2), T);
                }
                // cross-ties every 8 blocks down the stilts
                for (int y = F - 8; y > gy + 2; y -= 8) {
                    if (x + 4 <= x1 && g.top(x + 4, z) < y) Scaffold.beam(plan, x + 1, y, z, x + 3, z, T.beam());
                    if (z + 4 <= z1 && g.top(x, z + 4) < y) Scaffold.beam(plan, x, y, z + 1, x, z + 3, T.beam());
                }
            }
        }
        // masts on the shelf and chain stays to the outer corners
        for (int mz : new int[]{z0 - 1, z1 + 1}) {
            int mx = x0 - 3, gy = g.top(mx, mz);
            Scaffold.post(plan, mx, mz, gy + 1, F + 15, T.post());
            plan.set(mx, gy, mz, BlockSpec.of("COBBLED_DEEPSLATE"));
            plan.set(mx, F + 16, mz, BlockSpec.of("DARK_OAK_FENCE"));
            int oz = mz < z0 ? z0 : z1;
            Scaffold.stay(plan, mx + 0.5, F + 15.5, mz + 0.5, x1 + 0.5, F + 1.5, oz + 0.5);
            Scaffold.stay(plan, mx + 0.5, F + 14.5, mz + 0.5, (x0 + x1) / 2.0 + 0.5, F + 1.5, oz + 0.5);
            plan.set(mx, F + 17, mz, BlockSpec.of("CYAN_BANNER", "rotation=4"));
        }
        // the tent (bell tent of grey canvas), its lantern swapped for a soul lantern
        int tx = -68, tz = -930;
        Camp.roundTent(plan, tx, F, tz, 4.3, true, Dir.WEST, Camp.CANVAS_GREY, "DARK_OAK", salt + 1);
        plan.set(tx + 1, F + 3, tz, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
        plan.set(tx - 1, F + 1, tz + 2, BlockSpec.of("CARTOGRAPHY_TABLE"));
        plan.set(tx, F + 1, tz + 2, BlockSpec.of("LECTERN", "facing=north,has_book=false,powered=false"));
        plan.set(tx + 2, F + 1, tz - 2, BlockSpec.of("CHEST", "facing=west,type=single,waterlogged=false"));
        plan.set(tx + 2, F + 1, tz + 1, BlockSpec.of("BARREL", "facing=up,open=false"));
        // outer rail: spyglass post (a lightning rod on a fence), two hanging soul lanterns
        plan.set(x1, F + 2, -927, BlockSpec.of("LIGHTNING_ROD", "facing=east,powered=false,waterlogged=false"));
        Scaffold.hangLantern(plan, x1, F + 5, z0 + 2, 1, DeepKit.SOUL_LANTERN);
        plan.set(x1, F + 2, z0 + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x1, F + 3, z0 + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x1, F + 4, z0 + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x1, F + 5, z0 + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x1, F + 5, z1 - 2, BlockSpec.of("DARK_OAK_FENCE"));
        for (int y = F + 2; y <= F + 4; y++) plan.set(x1, y, z1 - 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x1, F + 6, z0 + 2, BlockSpec.of(DeepKit.SOUL_LANTERN));
        plan.set(x1, F + 6, z1 - 2, BlockSpec.of(DeepKit.SOUL_LANTERN));
        plan.anchor(new BlockPlan.Anchor("chief", tx + 0.5, F + 1, tz + 0.5, -90, 0));
    }

    // ------------------------------------------------------------------ guides' training ground

    /**
     * Along the north lip: a fence rail at the edge with chain handholds, balance beams on stumps, a climbing frame
     * (a small lattice with hanging chains) and a cantilever arm with practice chains over the drop.
     */
    private void training(BlockPlan plan, Ground g, long salt) {
        // rail along the lip: walk the lip cells (shelf cells with a neighbour 3+ lower to the north or east)
        for (int x = -116; x <= -96; x++) {
            for (int z = -962; z <= -948; z++) {
                int y = g.top(x, z);
                if (y != F) continue;
                boolean lip = g.top(x, z - 1) < F - 2 || g.top(x - 1, z) < F - 2 && x < -110;
                if (!lip || plan.get(x, F + 1, z) != null) continue;
                plan.set(x, F + 1, z, BlockSpec.of(Math.floorMod(x + z, 4) == 0 ? "DARK_OAK_LOG" : "DARK_OAK_FENCE"));
                if (Math.floorMod(x + z, 4) == 0) {
                    plan.set(x, F + 2, z, BlockSpec.of("DARK_OAK_FENCE"));
                    if (Math.floorMod(x, 8) == 0) plan.set(x, F + 3, z, BlockSpec.of(DeepKit.SOUL_LANTERN));
                }
            }
        }
        // balance beams: stripped logs on stumps, at three heights
        int[][] beams = {{-114, -952, 5, 1}, {-112, -949, 6, 2}, {-108, -953, 4, 1}};
        for (int[] b : beams) {
            int y = F + b[3];
            for (int i = 0; i < b[2]; i++) plan.set(b[0] + i, y, b[1], BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
            for (int yy = F + 1; yy < y; yy++) {
                plan.set(b[0], yy, b[1], BlockSpec.of("SPRUCE_LOG", "axis=y"));
                plan.set(b[0] + b[2] - 1, yy, b[1], BlockSpec.of("SPRUCE_LOG", "axis=y"));
            }
        }
        // climbing frame: a 4-wide lattice 7 tall with chains on the open face
        int fx = -104, fz = -956;
        Scaffold.tower(plan, fx, fz, 4, F + 1, F + 7, 3, Dir.SOUTH, DeepKit.PINE, salt);
        Scaffold.deck(plan, fx, fz, fx + 3, fz + 3, F + 8, DeepKit.PINE, true, salt + 1);
        for (int x = fx + 1; x <= fx + 2; x++) Scaffold.chain(plan, x, fz - 1, F + 2, F + 7);
        // cantilever arm over the drop with practice chains hanging into it
        int ax = -100, az = -959;
        Scaffold.post(plan, ax, az, F + 1, F + 6, T.post());
        for (int i = 1; i <= 6; i++) plan.set(ax, F + 6, az - i, BlockSpec.of(T.beam(), "axis=z"));
        Scaffold.knee(plan, ax, F + 6, az - 1, Dir.SOUTH, 3, T);
        for (int i = 3; i <= 6; i += 3) {
            int cz = az - i, gy = g.top(ax, cz);
            Scaffold.chain(plan, ax, cz, Math.max(gy + 2, F - 14), F + 5);
        }
        plan.anchor(new BlockPlan.Anchor("guide", -106.5, F + 1, -950.5, 180, 0));
    }

    // ------------------------------------------------------------------ cage lift

    /**
     * The lift: a 5-wide lattice tower from the Y-6 ledge to {@link #LTOP}, a winch house on top, a jib with a cage on
     * its chain hanging over the drop, and a 3-wide gantry at shelf level running back west to the lip, hung from the
     * tower top by chain stays.
     */
    private void liftTower(BlockPlan plan, Ground g, long salt) {
        int x1 = LX0 + LW - 1, z1 = LZ0 + LW - 1;
        int base = Integer.MAX_VALUE;
        for (int x = LX0; x <= x1; x++) for (int z = LZ0; z <= z1; z++) base = Math.min(base, g.top(x, z));
        // footing: a deepslate plinth under the tower
        for (int x = LX0 - 1; x <= x1 + 1; x++) {
            for (int z = LZ0 - 1; z <= z1 + 1; z++) {
                int gy = g.top(x, z);
                for (int y = base - 1; y <= base + 1; y++) {
                    if (y > gy && y > base) continue;
                    plan.set(x, y, z, BlockSpec.of(y == base + 1 ? "POLISHED_DEEPSLATE" : DeepKit.masonry(salt, x, y, z, base + 1, base + 1)));
                }
                for (int y = base + 2; y <= gy; y++) plan.set(x, y, z, BlockSpec.AIR);
            }
        }
        Scaffold.tower(plan, LX0, LZ0, LW, base + 2, LTOP, 4, Dir.NORTH, T, salt);
        // winch house: deck, four posts, a slate roof, the winch (a stripped log drum) and chain spool
        Scaffold.deck(plan, LX0 - 1, LZ0 - 1, x1 + 1, z1 + 1, LTOP + 1, T, false, salt + 1);
        for (int[] c : new int[][]{{LX0 - 1, LZ0 - 1}, {x1 + 1, LZ0 - 1}, {LX0 - 1, z1 + 1}, {x1 + 1, z1 + 1}}) {
            Scaffold.post(plan, c[0], c[1], LTOP + 2, LTOP + 4, T.post());
        }
        Roofs.gable(plan, LX0 - 1, LZ0 - 1, x1 + 1, z1 + 1, LTOP + 4, true, 1, DeepKit.slate(Mat.of("DARK_OAK_PLANKS"), salt), salt + 2);
        for (int x = LX0; x <= x1; x++) plan.set(x, LTOP + 2, LZ0 + 2, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
        plan.set(LX0 + 2, LTOP + 3, LZ0 + 2, BlockSpec.of("IRON_CHAIN", "axis=x"));
        plan.set(LX0 + 1, LTOP + 3, LZ0 + 1, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
        // the jib east and the cage on its chain
        int jy = LTOP + 1;
        for (int i = 1; i <= 5; i++) plan.set(x1 + 1 + i, jy, LZ0 + 2, BlockSpec.of(T.beam(), "axis=x"));
        Scaffold.knee(plan, x1 + 2, jy, LZ0 + 2, Dir.WEST, 2, T);
        int cx = x1 + 5, cz = LZ0 + 2, cageY = 44;
        Scaffold.chain(plan, cx, cz, cageY + 4, jy - 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                plan.set(cx + dx, cageY, cz + dz, BlockSpec.of("DARK_OAK_PLANKS"));
                plan.set(cx + dx, cageY + 3, cz + dz, Mat.of("DARK_OAK_PLANKS").slab(false));
                if (dx != 0 || dz != 0) {
                    plan.set(cx + dx, cageY + 1, cz + dz, BlockSpec.of("IRON_BARS"));
                    plan.set(cx + dx, cageY + 2, cz + dz, BlockSpec.of("IRON_BARS"));
                }
            }
        }
        plan.set(cx, cageY + 2, cz, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
        plan.set(cx, cageY + 3, cz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        // the gantry: 3 wide at shelf level from the tower's west face back to the lip
        int gz0 = LZ0 + 1, gz1 = LZ0 + 3;
        int gx1 = LX0 - 1, gx0 = gx1;
        while (gx0 > LX0 - 40 && g.top(gx0 - 1, LZ0 + 2) < F - 1) gx0--;
        gx0 -= 1;
        for (int x = gx0; x <= gx1; x++) {
            for (int z = gz0; z <= gz1; z++) {
                plan.set(x, F, z, Scaffold.plank(T, salt, x, F, z));
                if (z != LZ0 + 2) plan.set(x, F - 1, z, BlockSpec.of(T.beam(), "axis=x"));
                if (z != LZ0 + 2 && g.top(x, z) < F) plan.set(x, F + 1, z, BlockSpec.of(T.pole()));
                for (int y = F + 2; y <= F + 4; y++) if (plan.get(x, y, z) == null && g.top(x, z) < y) plan.set(x, y, z, BlockSpec.AIR);
            }
            if (Math.floorMod(x - gx1, 6) == 0 && x > gx0 + 2) {
                Scaffold.stay(plan, LX0 + 0.5, LTOP - 1.5, LZ0 + 0.5, x + 0.5, F + 1.5, gz0 + 0.5);
                Scaffold.stay(plan, LX0 + 0.5, LTOP - 1.5, z1 + 0.5, x + 0.5, F + 1.5, gz1 + 0.5);
            }
        }
        // a gap in the tower lattice where the gantry enters, a plank landing inside at shelf level
        for (int z = gz0; z <= gz1; z++) {
            for (int y = F + 1; y <= F + 3; y++) plan.set(LX0, y, z, BlockSpec.AIR);
        }
        for (int x = LX0 + 1; x <= x1 - 1; x++) for (int z = LZ0 + 1; z <= z1 - 1; z++) plan.set(x, F, z, Scaffold.plank(T, salt, x, F, z));
        plan.set(LX0 + 2, F, LZ0 + 1, BlockSpec.of("LADDER", "facing=south"));
        // lamps on the tower at every other ring
        for (int y = base + 10; y < LTOP; y += 16) {
            plan.set(x1 + 1, y, z1, BlockSpec.of(DeepKit.SOUL_LANTERN));
            plan.set(LX0 - 1, y + 8, LZ0, BlockSpec.of(DeepKit.SOUL_LANTERN));
        }
        plan.anchor(new BlockPlan.Anchor("lift_top", gx0 + 2.5, F + 1, LZ0 + 2.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("lift_bottom", LX0 + 2.5, base + 2, LZ0 - 1.5, 180, 0));
    }

    // ------------------------------------------------------------------ shacks

    /**
     * A miners' shack: one of six fits and finishes (boards / slate roof, plank / tuff / log walls), on piles where the
     * ground falls away under it (the lip), with knee braces, a stove pipe, and an outdoor clutter of barrels.
     */
    private void shack(BlockPlan plan, Ground g, int x0, int z0, int w, int d, Dir door, int variant, long salt) {
        int x1 = x0 + w - 1, z1 = z0 + d - 1;
        int lowest = Integer.MAX_VALUE;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) lowest = Math.min(lowest, g.top(x, z));
        Roofs.Cover roof = switch (variant % 3) {
            case 0 -> DeepKit.boards(Mat.of("SPRUCE_PLANKS"), salt);
            case 1 -> DeepKit.slate(Mat.of("DARK_OAK_PLANKS"), salt);
            default -> Roofs.shingle("SPRUCE", Mat.of("STRIPPED_SPRUCE_LOG"));
        };
        Mat wall = switch (variant) {
            case 0 -> Mat.of("SPRUCE_PLANKS");
            case 1 -> Mat.of("TUFF_BRICKS");
            case 2 -> Mat.of("STRIPPED_DARK_OAK_LOG");
            case 3 -> Mat.of("DARK_OAK_PLANKS");
            case 4 -> Mat.of("STRIPPED_SPRUCE_LOG");
            default -> Mat.of("PACKED_MUD");
        };
        House.Fit fit = variant == 5 ? House.Fit.CHIEF : variant % 2 == 0 ? House.Fit.SHELTER : House.Fit.HOME;
        String post = variant % 2 == 0 ? "DARK_OAK_LOG" : "SPRUCE_LOG";
        String beam = variant % 2 == 0 ? "STRIPPED_DARK_OAK_LOG" : "STRIPPED_SPRUCE_LOG";
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, F, 1, door, roof, wall, post, beam, "SPRUCE_PLANKS",
                false, -1, fit, salt, DeepKit.TRIM));
        if (lowest < F - 2) {
            Stilts.raise(plan, g, x0, z0, x1, z1, F, "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "DARK_OAK", false, salt);
            // knee braces under the overhanging sides
            for (int x = x0; x <= x1; x += Math.max(1, w - 1)) {
                for (int z = z0; z <= z1; z += Math.max(1, d - 1)) {
                    if (g.top(x, z) > F - 4) continue;
                    Dir in = Dir.of(Math.signum((x0 + x1) / 2.0 - x), 0);
                    Scaffold.knee(plan, x + in.dx, F - 1, z, in, 2, T);
                }
            }
        } else {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    for (int y = g.top(x, z) + 1; y < F - 2; y++) plan.set(x, y, z, BlockSpec.of("COBBLED_DEEPSLATE"));
                }
            }
        }
        // stove pipe at a back corner: deepslate wall stack with an iron cap
        Dir back = door.opposite();
        int px = back == Dir.EAST ? x1 + 1 : back == Dir.WEST ? x0 - 1 : x0 + 1;
        int pz = back == Dir.SOUTH ? z1 + 1 : back == Dir.NORTH ? z0 - 1 : z0 + 1;
        int roofTop = b.ridgeY();
        for (int y = F + 2; y <= roofTop + 1; y++) plan.set(px, y, pz, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
        plan.set(px, F + 1, pz, BlockSpec.of("COBBLED_DEEPSLATE"));
        plan.set(px, roofTop + 2, pz, BlockSpec.of("IRON_BARS"));
        if (g.top(px, pz) < F) for (int y = g.top(px, pz) + 1; y <= F; y++) plan.set(px, y, pz, BlockSpec.of("COBBLED_DEEPSLATE"));
        // clutter by the door
        Dir side = door.cw(1);
        int fx = b.frontX() + side.dx * 2, fz = b.frontZ() + side.dz * 2;
        if (g.top(fx, fz) == F && plan.get(fx, F + 1, fz) == null) {
            Props.barrel(plan, fx, F + 1, fz, Rand.u(salt, 1, 2) > 0.5, side);
            if (Rand.u(salt, 3, 4) > 0.4) plan.setIfAbsent(fx + side.dx, F + 1, fz + side.dz, BlockSpec.of("BARREL", "facing=up,open=false"));
        }
        plan.anchor(new BlockPlan.Anchor("door.shack" + variant, b.frontX() + 0.5, F + 1, b.frontZ() + 0.5, Props.yaw(door.dx, door.dz), 0));
    }

    /**
     * Two shacks stacked up the back slope west of the hall's notch, on stilts at the front, joined to the shelf by a
     * scaffold walk with stairs.
     */
    private void backSlopeShacks(BlockPlan plan, Ground g, long salt) {
        int[][] s = {{-155, -952, 6, 5, F + 9}, {-158, -944, 5, 6, F + 15}};
        int prevX = -146, prevZ = -950, prevY = F;
        for (int i = 0; i < s.length; i++) {
            int x0 = s[i][0], z0 = s[i][1], w = s[i][2], d = s[i][3], fl = s[i][4];
            int x1 = x0 + w - 1, z1 = z0 + d - 1;
            // cut into the slope behind, piles in front
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int gy = g.top(x, z);
                    for (int y = fl + 1; y <= gy; y++) plan.set(x, y, z, BlockSpec.AIR);
                }
            }
            Roofs.Cover roof = i == 0 ? DeepKit.boards(Mat.of("SPRUCE_PLANKS"), salt + i) : DeepKit.slate(Mat.of("SPRUCE_PLANKS"), salt + i);
            House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, fl, 1, Dir.EAST, roof, Mat.of(i == 0 ? "SPRUCE_PLANKS" : "TUFF_BRICKS"),
                    "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "SPRUCE_PLANKS", false, -1, House.Fit.SHELTER, salt + i, DeepKit.TRIM));
            Stilts.raise(plan, g, x0, z0, x1, z1, fl, "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "DARK_OAK", false, salt + i);
            // porch deck in front of the door and a stair walk down to the previous level
            int px = x1 + 1;
            Scaffold.deck(plan, px, z0, px + 2, z1, fl, T, false, salt + 10 + i);
            for (int z = z0; z <= z1; z++) Scaffold.groundPost(plan, g, px + 2, z, fl - 1, T.post(), "COBBLED_DEEPSLATE");
            walk(plan, g, px + 1, z0 - (i == 0 ? 0 : 0), fl, prevX, prevZ, prevY, salt + 20 + i);
            prevX = px + 1;
            prevZ = z1;
            prevY = fl;
            plan.anchor(new BlockPlan.Anchor("door.slope" + i, b.frontX() + 0.5, fl + 1, b.frontZ() + 0.5, -90, 0));
        }
    }

    /** A scaffold stair walk (2 wide, plank treads on beams, posts to the ground, a pole rail) between two points. */
    private void walk(BlockPlan plan, Ground g, int ax, int az, int ay, int bx, int bz, int by, long salt) {
        int n = Math.max(Math.abs(ay - by), (int) Math.ceil(Math.hypot(bx - ax, bz - az)));
        if (n <= 0) return;
        int px = Integer.MIN_VALUE, pz = 0;
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n;
            int x = (int) Math.round(ax + (bx - ax) * t), z = (int) Math.round(az + (bz - az) * t);
            int y = (int) Math.round(ay + (by - ay) * t);
            if (x == px && z == pz) continue;
            Dir along = Dir.of(bx - ax, bz - az);
            Dir across = along.cw(1);
            for (int k = 0; k <= 1; k++) {
                int cx = x + across.dx * k, cz = z + across.dz * k;
                boolean stepDown = by < ay;
                plan.set(cx, y, cz, Mat.of(T.planks()).stairs(stepDown ? along.opposite() : along, false));
                for (int yy = y + 1; yy <= y + 3; yy++) if (g.top(cx, cz) < yy && plan.get(cx, yy, cz) == null) plan.set(cx, yy, cz, BlockSpec.AIR);
                if (g.top(cx, cz) < y - 1) plan.setIfAbsent(cx, y - 1, cz, BlockSpec.of(T.beam(), "axis=" + (along.dx != 0 ? "x" : "z")));
            }
            if (i % 3 == 0) {
                int rx = x - across.dx, rz = z - across.dz;
                Scaffold.groundPost(plan, g, rx, rz, y, T.post(), null);
                plan.setIfAbsent(rx, y + 1, rz, BlockSpec.of(T.pole()));
            }
            px = x;
            pz = z;
        }
    }

    // ------------------------------------------------------------------ lanes and lights

    /** Lanes from the plaza to each corner of the village and to both stair heads. */
    private void lanes(BlockPlan plan, Ground g, int wx, int wz, long salt) {
        double[][] ways = {
                {wx + 8, wz + 7, -104, -896, -96, -891},               // head stair foot (south-east)
                {wx - 6, wz - 9, -127, -936, -131, -953},              // descent head (north-west)
                {wx - 9, wz - 7, -132, -929},                          // guild yard
                {wx + 9, wz - 7, -92, -926, -76, -930},                // chief's platform
                {-92, -926, -86, -940, -82, -951},                     // lift gantry
                {wx + 3, wz - 11, -110, -936, -103, -950},             // training ground and lodge
                {-92, -926, -80, -919}};                               // east lip shack
        int k = 0;
        for (double[] w : ways) {
            Paths.lay(plan, g, w, k < 2 ? 3.2 : 2.4, DeepKit.LANE, salt + k++);
        }
        // miner lamps along the main lanes
        int[][] lamps = {{-108, -903, 0}, {-126, -940, 1}, {-90, -923, 2}, {-85, -944, 3}, {-112, -934, 0}};
        for (int[] l : lamps) {
            int y = g.top(l[0], l[1]) + 1;
            if (plan.get(l[0], y, l[1]) != null || plan.get(l[0], y - 1, l[1]) != null && plan.get(l[0], y - 1, l[1]).material().contains("STAIRS")) continue;
            DeepKit.minerLamp(plan, l[0], y, l[1], 4, Dir.values()[l[2]]);
        }
    }

    /**
     * A line of soul lanterns along the east lip on chain stays between posts — the village's night silhouette seen
     * from the floor of the crater.
     */
    private void lipLanterns(BlockPlan plan, Ground g, long salt) {
        int[][] posts = {{-84, -952}, {-77, -945}, {-74, -938}, {-76, -920}, {-79, -912}, {-84, -906}};
        for (int i = 0; i < posts.length; i++) {
            int x = posts[i][0], z = posts[i][1], y = g.top(x, z);
            if (plan.get(x, y + 1, z) != null) continue;
            Scaffold.post(plan, x, z, y + 1, y + 5, T.post());
            plan.set(x, y + 6, z, BlockSpec.of("DARK_OAK_FENCE"));
            if (i + 1 < posts.length) {
                int nx = posts[i + 1][0], nz = posts[i + 1][1], ny = g.top(nx, nz);
                Scaffold.stay(plan, x + 0.5, y + 5.5, z + 0.5, nx + 0.5, ny + 5.5, nz + 0.5);
                int mx = (x + nx) / 2, mz = (z + nz) / 2, my = (y + ny) / 2 + 5;
                Scaffold.hangLantern(plan, mx, my, mz, 1, DeepKit.SOUL_LANTERN);
            }
        }
    }

    // ------------------------------------------------------------------ market, stores, watch post, wear

    /**
     * Three traders' stalls along the lane between the plaza and the chief's platform: timber frames with board awnings
     * (each a different cloth), counters of barrels and slabs, goods on them.
     */
    private void market(BlockPlan plan, Ground g, long salt) {
        int[][] stalls = {{-106, -927, 0}, {-100, -922, 1}, {-96, -933, 2}};
        String[] cloth = {"CYAN_WOOL", "LIGHT_GRAY_WOOL", "BROWN_WOOL"};
        for (int[] st : stalls) {
            int x = st[0], z = st[1], y = g.top(x, z);
            if (y != F) continue;
            int k = st[2];
            Dir face = k == 2 ? Dir.NORTH : Dir.SOUTH;   // counter faces the lane
            Dir along = Dir.EAST;
            // four posts, awning sloping to the front
            for (int i = 0; i <= 3; i += 3) {
                for (int j = 0; j <= 2; j += 2) {
                    int px = x + i, pz = z + face.dz * j;
                    Scaffold.post(plan, px, pz, F + 1, F + (j == 0 ? 3 : 4), "STRIPPED_SPRUCE_LOG");
                }
            }
            for (int i = -1; i <= 4; i++) {
                plan.set(x + i, F + 4, z, BlockSpec.of(cloth[k].replace("_WOOL", "_CARPET")));
                plan.set(x + i, F + 4, z + face.dz, BlockSpec.of(cloth[k]));
                plan.set(x + i, F + 5, z + face.dz * 2, BlockSpec.of(cloth[k]));
                plan.set(x + i, F + 5, z + face.dz * 3, BlockSpec.of(cloth[k].replace("_WOOL", "_CARPET")));
            }
            // counter at the front: slabs on barrels; goods
            for (int i = 0; i <= 3; i++) {
                int cx = x + i, cz = z;
                plan.set(cx, F + 1, cz, i == 0 || i == 3 ? BlockSpec.of("BARREL", "facing=up,open=false") : Mat.of("SPRUCE_PLANKS").slab(true));
            }
            String[] ware = k == 0 ? new String[]{"SOUL_LANTERN", "IRON_CHAIN", "SOUL_LANTERN"}
                    : k == 1 ? new String[]{"DEEPSLATE_IRON_ORE", "RAW_COPPER_BLOCK", "COAL_BLOCK"}
                    : new String[]{"DECORATED_POT", "FLOWER_POT", "BROWN_MUSHROOM_BLOCK"};
            for (int i = 1; i <= 2; i++) {
                String m = ware[(i + k) % ware.length];
                BlockSpec b = m.equals("IRON_CHAIN") ? BlockSpec.of(m, "axis=x") : m.equals("DECORATED_POT") ? BlockSpec.of(m, "facing=south")
                        : BlockSpec.of(m);
                if (m.endsWith("BLOCK") || m.endsWith("ORE")) continue;   // ore heaps go behind, below the awning
                plan.set(x + i, F + 2, z, b);
            }
            if (k == 1) {
                plan.set(x + 1, F + 1, z + face.dz * 2, BlockSpec.of("DEEPSLATE_IRON_ORE"));
                plan.set(x + 2, F + 1, z + face.dz * 2, BlockSpec.of("RAW_COPPER_BLOCK"));
                plan.set(x + 1, F + 2, z + face.dz * 2, BlockSpec.of("COAL_BLOCK"));
            }
            plan.set(x + 3, F + 3, z - face.dz, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
            plan.set(x + 3, F + 3, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        }
    }

    /**
     * Stores at the gantry head: crates (barrels and planks under trapdoor lids), a rope-and-chain coil, a hand cart
     * and a lean-to roof against the lift's landing.
     */
    private void storeYard(BlockPlan plan, Ground g, long salt) {
        int x0 = -90, z0 = -950;
        int[][] crates = {{0, 0, 2}, {1, 0, 1}, {0, 1, 1}, {3, -1, 1}, {4, 2, 2}, {2, 3, 1}};
        for (int[] c : crates) {
            int x = x0 + c[0], z = z0 + c[1], y = g.top(x, z);
            if (y != F || plan.get(x, F + 1, z) != null) continue;
            for (int i = 1; i <= c[2]; i++) {
                double u = Rand.u(salt, x * 7 + i, z);
                plan.set(x, F + i, z, u > 0.5 ? BlockSpec.of("BARREL", "facing=" + (u > 0.75 ? "up" : "east") + ",open=false")
                        : BlockSpec.of("SPRUCE_PLANKS"));
            }
            plan.setIfAbsent(x, F + c[2] + 1, z, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=north,half=bottom,open=false"));
        }
        Props.cart(plan, x0 - 3, F + 1, z0 + 4, Dir.NORTH, false);
        plan.set(x0 - 3, F + 2, z0 + 4, BlockSpec.of("BARREL", "facing=up,open=false"));
        // chain coil: a stack of chain lying on a slab
        plan.set(x0 + 2, F + 1, z0 - 2, Mat.of("SPRUCE_PLANKS").slab(false));
        plan.set(x0 + 3, F + 1, z0 - 2, BlockSpec.of("IRON_CHAIN", "axis=x"));
        plan.set(x0 + 3, F + 1, z0 - 3, BlockSpec.of("IRON_CHAIN", "axis=z"));
    }

    /** A watch post on the north-west lip: a little lattice tower with a lookout deck, roof and soul lantern. */
    private void watchPost(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z);
        Scaffold.tower(plan, x, z, 4, y + 1, y + 9, 3, Dir.EAST, T, salt);
        Scaffold.deck(plan, x - 1, z - 1, x + 4, z + 4, y + 10, T, true, salt + 1);
        for (int[] c : new int[][]{{x - 1, z - 1}, {x + 4, z - 1}, {x - 1, z + 4}, {x + 4, z + 4}}) {
            Scaffold.post(plan, c[0], c[1], y + 11, y + 12, T.post());
        }
        Roofs.gable(plan, x - 1, z - 1, x + 4, z + 4, y + 12, false, 1, DeepKit.boards(Mat.of("SPRUCE_PLANKS"), salt), salt + 2);
        plan.set(x + 1, y + 12, z + 1, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
        plan.set(x + 4, y + 11, z + 1, BlockSpec.of("LIGHTNING_ROD", "facing=north,powered=false,waterlogged=false"));
        for (int i = 0; i < 4; i++) {
            int gx = x + (i & 1) * 3, gz = z + (i >> 1) * 3;
            Scaffold.groundPost(plan, g, gx, gz, y, T.post(), "COBBLED_DEEPSLATE");
        }
    }

    /**
     * What the expedition added as it grew: more bunkhouses along the lanes, sleeping tents, ore heaps, stores and
     * miner lamps on the rock that lay bare between the plaza and the lip.
     */
    private void infill(BlockPlan plan, Ground g, int wx, int wz, long salt) {
        Infill f = new Infill(plan, g, -104, -928, 40, new int[]{wx, wz}, salt,
                (x, z) -> Math.abs(g.top(x, z) - F) <= 1 && Math.hypot(x + 104, z + 928) < 40);
        // the heads of both stairs belong to other plans
        f.use(-96, -891, 9);
        f.use(-131, -953, 9);
        String[] walls = {"TUFF_BRICKS", "SPRUCE_PLANKS", "PACKED_MUD", "DARK_OAK_PLANKS"};
        f.houses(7, new int[][]{{7, 6}, {8, 6}, {6, 6}, {9, 7}}, 1, 1, 1, "COBBLED_DEEPSLATE",
                (pts, s) -> Paths.lay(plan, g, pts, 2.0, DeepKit.LANE, s), (x0, z0, w, d, G, door, i, s) -> {
                    Roofs.Cover roof = i % 2 == 0 ? DeepKit.slate(Mat.of("DARK_OAK_PLANKS"), s) : DeepKit.boards(Mat.of("SPRUCE_PLANKS"), s);
                    House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, i % 3 == 1 ? 2 : 1, door, roof, Mat.of(walls[i % walls.length]),
                            "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "SPRUCE_PLANKS", false, -1,
                            i % 2 == 0 ? House.Fit.SHELTER : House.Fit.HOME, s, DeepKit.TRIM));
                    return new int[]{b.frontX(), b.frontZ()};
                });
        f.scatter(3, 4, 12, 16, 1, (x, y, z, i, s) -> Camp.roundTent(plan, x, y, z, 2.8, false, Dir.values()[i % 4], Camp.CANVAS_GREY, "DARK_OAK", s));
        f.scatter(7, 1, 9, 12, 1, (x, y, z, i, s) -> DeepKit.minerLamp(plan, x, y + 1, z, 4, Dir.values()[i % 4]));
        f.scatter(16, 2, 6, 12, 0, (x, y, z, i, s) -> {
            switch (i % 4) {
                case 0 -> Props.stack(plan, x, y + 1, z, Dir.EAST, s);
                case 1 -> {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            double u = Rand.u(s, dx + 5, dz + 5);
                            if (dx != 0 && dz != 0 && u < 0.5) continue;
                            plan.set(x + dx, y + 1, z + dz, BlockSpec.of(u > 0.8 ? "RAW_COPPER_BLOCK" : u > 0.6 ? "DEEPSLATE_IRON_ORE" : "COBBLED_DEEPSLATE"));
                        }
                    }
                    plan.set(x, y + 2, z, BlockSpec.of("AMETHYST_BLOCK"));
                }
                case 2 -> Props.cart(plan, x, y + 1, z, Dir.EAST, false);
                default -> Props.firewood(plan, x - 1, y + 1, z, Dir.EAST, 3, s);
            }
        });
    }

    /**
     * Wear: the shelf's grass trodden to coarse and rooted dirt, gravel and moss where people walk and work (a broad
     * patch; untouched grass survives at the back and the edges), and deepslate pebbles (buttons) here and there.
     */
    private void trample(BlockPlan plan, Ground g, long salt) {
        for (int x = -150; x <= -60; x++) {
            for (int z = -962; z <= -892; z++) {
                int y = g.top(x, z);
                if (y < F - 1 || y > F + 2) continue;
                if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) continue;
                if (Math.hypot(x - WX, z - WZ) < 15.5) continue;
                double edge = Math.hypot(x + 100, z + 930) / 34.0;          // 0 centre → 1 rim of the shelf
                double p = Rand.patch(salt, x, 0, z, 4.0) - edge * 0.55 + 0.25;
                if (p < 0) continue;
                double q = Rand.patch(salt + 1, x, 0, z, 1.3);
                String m = p > 0.45 ? (q > 0.2 ? "COARSE_DIRT" : q > -0.3 ? "ROOTED_DIRT" : "GRAVEL")
                        : (q > 0.35 ? "MOSS_BLOCK" : q > -0.2 ? "COARSE_DIRT" : "PODZOL");
                plan.set(x, y, z, BlockSpec.of(m));
                if (m.equals("MOSS_BLOCK") && Rand.u(salt + 2, x, z) > 0.6) plan.set(x, y + 1, z, BlockSpec.of("MOSS_CARPET"));
                else if (Rand.u(salt + 3, x, z) > 0.985) plan.set(x, y + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_BUTTON", "face=floor,facing=north,powered=false"));
            }
        }
    }
}
