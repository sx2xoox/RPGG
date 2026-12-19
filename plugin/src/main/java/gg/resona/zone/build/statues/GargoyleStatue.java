package gg.resona.zone.build.statues;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 쉿 하는 가고일 (The Hushing Gargoyle), the Fallen Belfry mascot (docs/WORLD.md §3.8), built from the user's concept
 * drawing ({@code docs/world/statues/concept_8_gargoyle.png}, PLAN.md §3.8).
 *
 * <p>A dark stone gargoyle crouches on top of a gothic spire on the cathedral island's west lawn, one finger held to its
 * lips. Bat wings raised high and wide (bone arm, three finger bones, membranes with a scalloped trailing edge, gold
 * veins), big pointed ears, small swept-back horns tipped with raw gold, crying-obsidian eyes, gold veins all over the
 * blackstone skin. The right elbow rests on the right knee and the fist comes up to the face; the index finger is a
 * one-block column standing on the middle of the lips (the long-range read). The left hand grips the left knee, the
 * toes hook over the cornice. The tail drops off the back of the platform and winds a turn and a quarter down round the
 * spire, a block clear of the wall, propped on three corbels, ending in an arrowhead.
 *
 * <p>The spire is laid on the world grid with a corner toward the statue's facing (141 ≈ the south-west diagonal):
 * three tiers of deepslate brick (20 high), corner buttresses with gold-tipped pinnacles, a pointed portal with a
 * two-ring archivolt and a gable on each of the two front faces opening into a small candle-lit chapel, lancets with
 * pearlescent froglight behind iron bars, a gold band under the top cornice. The gargoyle is sculpted in the facing
 * frame (u forward, v up, w to its right; origin on the platform surface).
 */
public final class GargoyleStatue implements SitePlanner {

    public static final String SITE = "hushing_gargoyle";
    /** Bump when the output changes (StructureService rebuilds in place). */
    public static final int VERSION = 3;

    /** Tiers {half size, top above the spire foot}. */
    static final int[][] TIERS = {{7, 11}, {6, 17}, {5, 20}};
    /** Pointed portal: half width of the opening by height above the floor (index = dy - 1). */
    static final int[] PORTAL = {2, 2, 2, 2, 2, 2, 1, 1, 0};
    /** Right wing bones (local u, v, w): shoulder, elbow, wrist, then the finger tips leading → trailing. */
    static final double[] SHOULDER = {-1.9, 11.4, 2.6}, ELBOW = {-3.6, 16.6, 7.4}, WRIST = {-3.2, 22.4, 10.6};
    static final double[][] TIPS = {{-1.0, 27.6, 13.6}, {-4.0, 20.2, 15.6}, {-4.6, 13.2, 14.6}, {-4.0, 7.0, 10.8}};
    /** Where the membrane meets the flank, below the shoulder blade. */
    static final double[] FLANK = {-2.4, 6.2, 2.4};
    /** Tail helix half-size round the spire (superellipse, blocks) and its drop. */
    static final double TAIL_H = 8.6;
    /** The gargoyle is sculpted at this scale (local units → blocks): head ≈ 6.3, wingspan ≈ 36. */
    static final double SCALE = 1.15;

    static final Mat[] SKIN = {Mat.of("DEEPSLATE_TILES"), Mat.of("POLISHED_BLACKSTONE_BRICKS"), Mat.of("POLISHED_BLACKSTONE"), Mat.of("POLISHED_BLACKSTONE")};
    /** Membranes in plain full blocks (no stairs: thin sheets notch badly): dark patch, field, worn patch. */
    static final Mat[] MEMBRANE = {Mat.of("DEEPSLATE_TILES", null, null, null), Mat.of("POLISHED_BLACKSTONE_BRICKS", null, null, null),
            Mat.of("BLACKSTONE", null, null, null)};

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
        return 20;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        int cx = ctx.cx(), cz = ctx.cz();
        long salt = ctx.seed ^ 0x6A26;
        int foot = Integer.MAX_VALUE;
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 6 && r < 9.5) foot = Math.min(foot, g.top(cx + dx, cz + dz));
            }
        }
        int top = foot + TIERS[TIERS.length - 1][1];
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 30, foot + 1, top + 34, 3));

        spire(plan, g, cx, cz, foot, salt);
        chapel(plan, cx, cz, foot, salt + 30);

        Frame f = new Frame(cx + 0.5, top + 1, cz + 0.5, ctx.site.facing(), 0, SCALE);
        Sculpture s = new Sculpture();
        body(s, f, salt);
        wings(s, f);
        StatueKit.Sweep tail = tail(s, f, cx, cz, top);
        Skin skin = c -> pick(c, f, salt);
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan,
                new Voxelizer.Options(2.2, Set.of("finger", "horn", "claw"), foot + 1, true));
        details(plan, vox, f, tail, cx, cz, top, salt);
        lawn(plan, g, cx, cz, foot, salt + 60);
        anchors(plan, g, f, cx, cz, foot);
        return plan;
    }

    // ------------------------------------------------------------------ spire

    /** Tier half size at a height (above the top: the platform). */
    static int half(int dy) {
        for (int[] t : TIERS) if (dy <= t[1]) return t[0];
        return TIERS[TIERS.length - 1][0];
    }

    /** True on the two front faces (west, south: the corner toward facing 141). */
    static boolean front(Dir d) {
        return d == Dir.WEST || d == Dir.SOUTH;
    }

    private static void spire(BlockPlan plan, Ground g, int cx, int cz, int foot, long salt) {
        int prevTop = foot;
        for (int t = 0; t < TIERS.length; t++) {
            int h = TIERS[t][0], y1 = foot + TIERS[t][1];
            int y0 = t == 0 ? foot - 3 : prevTop + 1;
            for (int dx = -h; dx <= h; dx++) {
                for (int dz = -h; dz <= h; dz++) {
                    int x = cx + dx, z = cz + dz;
                    int ring = h - Math.max(Math.abs(dx), Math.abs(dz));
                    for (int y = y0; y <= y1; y++) {
                        // the chapel inside the bottom tier stays hollow (walls two thick)
                        if (t == 0 && ring >= 2 && y > foot && y < y1 - 1) continue;
                        if (ring > 0 && y < y1 && !(t == 0 && y <= foot)) {
                            if (ring == 1 || (t == 0 && (y >= y1 - 1 || y == foot))) plan.set(x, y, z, BlockSpec.of("DEEPSLATE"));
                            continue;
                        }
                        plan.set(x, y, z, BlockSpec.of(wall(salt, x, y, z, foot, y1)));
                    }
                }
            }
            // corner buttresses stepping in, with a pinnacle on the lower two tiers
            for (int c = 0; c < 4; c++) {
                int sx = (c & 1) == 0 ? -1 : 1, sz = (c & 2) == 0 ? -1 : 1;
                for (int y = y0; y <= y1; y++) {
                    int out = t == 2 ? 0 : t == 1 ? (y < y1 - 1 ? 1 : 0) : y < y0 + (y1 - y0) * 0.5 ? 2 : y < y1 - 1 ? 1 : 0;
                    for (int k = 1; k <= out; k++) {
                        int x = cx + sx * (h + k), z = cz + sz * (h + k);
                        plan.set(x, y, z, BlockSpec.of(wall(salt + 1, x, y, z, foot, y1)));
                        plan.set(x - sx, y, z, BlockSpec.of(wall(salt + 2, x - sx, y, z, foot, y1)));
                        plan.set(x, y, z - sz, BlockSpec.of(wall(salt + 2, x, y, z - sz, foot, y1)));
                        // offset caps where the buttress steps in
                        int outNext = t == 1 ? (y + 1 < y1 - 1 ? 1 : 0) : y + 1 < y0 + (y1 - y0) * 0.5 ? 2 : y + 1 < y1 - 1 ? 1 : 0;
                        if (k > outNext && y < y1) plan.set(x, y + 1, z, Mat.of("DEEPSLATE_BRICKS").slab(false));
                    }
                }
                if (t < 2) {
                    int px = cx + sx * h, pz = cz + sz * h;
                    int py = y1 + 1;
                    plan.set(px, py, pz, BlockSpec.of("CHISELED_DEEPSLATE"));
                    int tall = t == 0 ? 4 : 2;
                    for (int k = 1; k <= tall; k++) plan.set(px, py + k, pz, BlockSpec.of(k == tall ? "POLISHED_DEEPSLATE_WALL" : "DEEPSLATE_BRICK_WALL"));
                    plan.set(px, py + tall + 1, pz, BlockSpec.of(t == 0 ? "GOLD_BLOCK" : "POLISHED_BLACKSTONE_BUTTON", t == 0 ? "" : "face=floor,facing=north,powered=false"));
                    // crockets: little stairs stuck to the pinnacle shaft
                    for (Dir d : Dir.values()) {
                        if (d.dx != 0 && d.dx != sx) continue;
                        if (d.dz != 0 && d.dz != sz) continue;
                        plan.setIfAbsent(px + d.dx, py + 1, pz + d.dz, Mat.of("POLISHED_DEEPSLATE").stairs(d.opposite(), false));
                    }
                }
            }
            // battlements on the ledges of the lower tiers
            if (t < TIERS.length - 1) {
                for (int dx = -h; dx <= h; dx++) {
                    for (int dz = -h; dz <= h; dz++) {
                        if (Math.abs(dx) != h && Math.abs(dz) != h) continue;
                        if (Math.abs(dx) == h && Math.abs(dz) == h) continue;
                        int along = Math.abs(dx) == h ? dz : dx;
                        plan.setIfAbsent(cx + dx, y1 + 1, cz + dz, Math.floorMod(along, 2) == 0 ? BlockSpec.of("DEEPSLATE_BRICK_WALL")
                                : Mat.of("DEEPSLATE_BRICKS").slab(false));
                    }
                }
            }
            // string course under each ledge (upside-down tile stairs)
            for (Dir d : Dir.values()) {
                Dir along = d.cw(1);
                for (int k = -h + 1; k <= h - 1; k++) {
                    int x = cx + d.dx * (h + 1) + along.dx * k, z = cz + d.dz * (h + 1) + along.dz * k;
                    plan.setIfAbsent(x, y1 - 1, z, Mat.of("DEEPSLATE_TILES").stairs(d.opposite(), true));
                }
            }
            lancets(plan, cx, cz, h, t, y0, y1);
            pilasters(plan, cx, cz, h, t, foot, y0, y1);
            prevTop = y1;
        }
        // the top: polished platform, an overhanging cornice the toes hook over, a gold band below it
        int h = TIERS[2][0], yt = foot + TIERS[2][1];
        for (int dx = -h - 1; dx <= h + 1; dx++) {
            for (int dz = -h - 1; dz <= h + 1; dz++) {
                boolean rim = Math.abs(dx) == h + 1 || Math.abs(dz) == h + 1;
                int x = cx + dx, z = cz + dz;
                if (rim) {
                    if (Math.abs(dx) == h + 1 && Math.abs(dz) == h + 1) {
                        plan.set(x, yt, z, BlockSpec.of("CHISELED_DEEPSLATE"));
                        continue;
                    }
                    Dir in = Math.abs(dx) == h + 1 ? (dx > 0 ? Dir.WEST : Dir.EAST) : (dz > 0 ? Dir.NORTH : Dir.SOUTH);
                    plan.set(x, yt, z, Mat.of("POLISHED_DEEPSLATE").stairs(in, true));
                } else {
                    plan.set(x, yt, z, BlockSpec.of((Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? "DEEPSLATE_TILES" : "POLISHED_DEEPSLATE"));
                    if (Math.abs(dx) == h || Math.abs(dz) == h) {
                        boolean gold = Math.abs(dx) == h && Math.abs(dz) == h || dx == 0 || dz == 0;
                        plan.set(x, yt - 1, z, BlockSpec.of(gold ? "GOLD_BLOCK" : "POLISHED_DEEPSLATE"));
                    }
                }
            }
        }
        // gold band at the head of the middle tier and gold studs on the lower tier's string course
        int h1 = TIERS[1][0], y1 = foot + TIERS[1][1];
        for (int dx = -h1; dx <= h1; dx++) {
            for (int dz = -h1; dz <= h1; dz++) {
                if (Math.abs(dx) != h1 && Math.abs(dz) != h1) continue;
                if (Math.abs(dx) == h1 && Math.abs(dz) == h1) plan.set(cx + dx, y1 - 2, cz + dz, BlockSpec.of("GOLD_BLOCK"));
            }
        }
        // plinth: a stepped course of polished blackstone round the foot, cobbled deepslate down to the ground
        int h0 = TIERS[0][0] + 2;
        for (int dx = -h0 - 1; dx <= h0 + 1; dx++) {
            for (int dz = -h0 - 1; dz <= h0 + 1; dz++) {
                int x = cx + dx, z = cz + dz;
                if (plan.get(x, foot + 1, z) != null) continue;
                boolean inner = Math.max(Math.abs(dx), Math.abs(dz)) <= h0;
                plan.set(x, foot, z, BlockSpec.of(inner ? "POLISHED_BLACKSTONE_BRICKS" : "POLISHED_BLACKSTONE"));
                if (inner && Math.max(Math.abs(dx), Math.abs(dz)) == h0) plan.set(x, foot + 1, z, Mat.of("POLISHED_BLACKSTONE_BRICKS").slab(false));
                for (int y = g.top(x, z) + 1; y < foot; y++) plan.set(x, y, z, BlockSpec.of("COBBLED_DEEPSLATE"));
            }
        }
        for (Dir d : Dir.values()) if (front(d)) portal(plan, cx, cz, d, foot);
    }

    /**
     * Vertical rhythm on the two lower tiers: shallow pilasters a block proud between the openings (bottom tier at ±5,
     * middle tier at ±4), each with a chamfered foot, a tuff capital under the string course and a small pinnacle
     * standing on the ledge above.
     */
    private static void pilasters(BlockPlan plan, int cx, int cz, int h, int t, int foot, int y0, int y1) {
        if (t > 1) return;
        int k0 = t == 0 ? 5 : 4;
        int ya = t == 0 ? foot + 1 : y0;
        for (Dir d : Dir.values()) {
            Dir along = d.cw(1);
            for (int k : new int[]{-k0, k0}) {
                int x = cx + d.dx * (h + 1) + along.dx * k, z = cz + d.dz * (h + 1) + along.dz * k;
                for (int y = ya; y <= y1 - 2; y++) {
                    BlockSpec b = y == ya ? Mat.of("POLISHED_DEEPSLATE").stairs(d.opposite(), false)
                            : y == y1 - 2 ? BlockSpec.of("CHISELED_TUFF") : BlockSpec.of("POLISHED_DEEPSLATE");
                    plan.setIfAbsent(x, y, z, b);
                }
                plan.setIfAbsent(x - d.dx, y1 + 1, z - d.dz, BlockSpec.of("DEEPSLATE_BRICK_WALL"));
                plan.setIfAbsent(x - d.dx, y1 + 2, z - d.dz, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
            }
        }
    }

    /** Spire wall stone: grimy blackstone at the foot, deepslate bricks with tile patches higher, gilded cracks. */
    static String wall(long salt, int x, int y, int z, int foot, int tierTop) {
        double p = Rand.patch(salt, x, y, z, 2.4);
        double vein = Math.abs(Rand.patch(salt + 77, x * 0.8, y * 1.6, z * 0.8, 5.0));
        if (vein < 0.035) return "GILDED_BLACKSTONE";
        double grime = (y - foot) / 7.0 + 0.4 * p;
        if (grime < 0.35) return p > 0.15 ? "POLISHED_BLACKSTONE_BRICKS" : "CRACKED_POLISHED_BLACKSTONE_BRICKS";
        if (y == tierTop) return "POLISHED_DEEPSLATE";
        if (y == tierTop - 2) return p > -0.3 ? "TUFF_BRICKS" : "POLISHED_TUFF";
        if (p > 0.5) return "DEEPSLATE_TILES";
        if (p < -0.5) return "CRACKED_DEEPSLATE_BRICKS";
        return "DEEPSLATE_BRICKS";
    }

    /** Lancets: iron bars with a pearlescent froglight behind on the upper tiers, open bars into the chapel below. */
    private static void lancets(BlockPlan plan, int cx, int cz, int h, int t, int y0, int y1) {
        for (Dir d : Dir.values()) {
            if (t == 0 && front(d)) continue;          // the portals
            Dir along = d.cw(1);
            int wy0 = t == 0 ? y0 + 7 : y0 + 1, wh = t == 0 ? 5 : t == 1 ? 3 : 1;
            int[] ks = t == 2 ? new int[]{0} : new int[]{-2, 2};
            for (int k : ks) {
                int fx = cx + d.dx * h + along.dx * k, fz = cz + d.dz * h + along.dz * k;
                for (int y = wy0; y < wy0 + wh; y++) {
                    plan.set(fx, y, fz, BlockSpec.of("IRON_BARS"));
                    if (t == 0) plan.set(fx - d.dx, y, fz - d.dz, BlockSpec.of("IRON_BARS"));
                    else if (y == wy0 + wh / 2) plan.set(fx - d.dx, y, fz - d.dz, BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
                }
                if (wh > 1) plan.set(fx, wy0 + wh, fz, BlockSpec.of("CHISELED_DEEPSLATE"));
                plan.setIfAbsent(fx + d.dx, wy0 - 1, fz + d.dz, Mat.of("POLISHED_DEEPSLATE").slab(true));
                if (t == 2) {
                    plan.setIfAbsent(fx + d.dx, wy0 + 1, fz + d.dz, Mat.of("POLISHED_DEEPSLATE").stairs(d.opposite(), true));
                }
            }
        }
    }

    /**
     * A pointed portal through the two-thick wall of the bottom tier on face {@code d}: the opening, an inner ring of
     * chiseled deepslate / polished tuff on the wall face, a second ring standing a block proud (colonnettes below,
     * stepped voussoirs above), and a gable (wimperg) climbing past the ledge to a gold finial.
     */
    private static void portal(BlockPlan plan, int cx, int cz, Dir d, int foot) {
        int h = TIERS[0][0];
        Dir along = d.cw(1);
        int ox = cx + d.dx * h, oz = cz + d.dz * h;
        for (int k = -4; k <= 4; k++) {
            for (int dy = 1; dy <= 11; dy++) {
                int y = foot + dy;
                int x = ox + along.dx * k, z = oz + along.dz * k;
                if (open(k, dy)) {
                    for (int j = 0; j <= 1; j++) plan.set(x - d.dx * j, y, z - d.dz * j, BlockSpec.AIR);
                    continue;
                }
                if (near(k, dy)) {
                    plan.set(x, y, z, BlockSpec.of((dy + Math.abs(k)) % 2 == 0 ? "CHISELED_DEEPSLATE" : "POLISHED_TUFF"));
                    // the outer ring, a block proud
                    int px = x + d.dx, pz = z + d.dz;
                    if (dy <= 6 && Math.abs(k) == 3) plan.set(px, y, pz, BlockSpec.of(dy == 6 ? "CHISELED_TUFF" : "POLISHED_TUFF_WALL"));
                    else if (dy > 6) plan.set(px, y, pz, Mat.of("POLISHED_DEEPSLATE").stairs(k == 0 ? d.opposite() : k < 0 ? along : along.opposite(), true));
                }
            }
        }
        // threshold
        for (int k = -2; k <= 2; k++) {
            int x = ox + along.dx * k + d.dx, z = oz + along.dz * k + d.dz;
            plan.set(x, foot, z, BlockSpec.of("POLISHED_BLACKSTONE"));
            plan.set(x, foot + 1, z, BlockSpec.AIR);
        }
        // the gable: a stepped triangle a block proud above the arch, past the ledge, a gold finial on top
        for (int dy = 11; dy <= 15; dy++) {
            int hw = 15 - dy;
            for (int k = -hw; k <= hw; k++) {
                int x = ox + along.dx * k + d.dx, z = oz + along.dz * k + d.dz, y = foot + dy;
                if (Math.abs(k) == hw && hw > 0) plan.set(x, y, z, Mat.of("POLISHED_DEEPSLATE").stairs(k < 0 ? along : along.opposite(), false));
                else plan.set(x, y, z, BlockSpec.of(k == 0 && dy == 12 ? "GOLD_BLOCK" : "TUFF_BRICKS"));
                for (int j = 0; j <= 1; j++) plan.setIfAbsent(x - d.dx * (j + 1), y, z - d.dz * (j + 1), BlockSpec.of("DEEPSLATE_BRICKS"));
            }
        }
        int gx = ox + d.dx, gz = oz + d.dz;
        plan.set(gx, foot + 16, gz, BlockSpec.of("DEEPSLATE_BRICK_WALL"));
        plan.set(gx, foot + 17, gz, BlockSpec.of("GOLD_BLOCK"));
        // a hidden light in the porch (level 9) so the arch reads at night
        plan.set(ox - d.dx * 2, foot + 7, oz - d.dz * 2, BlockSpec.of("LIGHT", "level=9,waterlogged=false"));
    }

    static boolean open(int k, int dy) {
        return dy >= 1 && dy <= PORTAL.length && Math.abs(k) <= PORTAL[dy - 1];
    }

    static boolean near(int k, int dy) {
        if (open(k, dy) || dy < 1) return false;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (open(k + a, dy + b)) return true;
        return false;
    }

    /**
     * The chapel inside the bottom tier (11 × 11, 8 high): a patterned floor, a stone altar with candles under the
     * back corner, candle stands, a chain chandelier, rib stairs under the ceiling, hidden lights.
     */
    private static void chapel(BlockPlan plan, int cx, int cz, int foot, long salt) {
        int r = TIERS[0][0] - 2, yc = foot + TIERS[0][1] - 2;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int x = cx + dx, z = cz + dz;
                int m = Math.max(Math.abs(dx), Math.abs(dz));
                String fl = dx == 0 || dz == 0 ? "POLISHED_BLACKSTONE_BRICKS" : m == r ? "DEEPSLATE_TILES"
                        : (dx + dz) % 2 == 0 ? "POLISHED_DEEPSLATE" : "DEEPSLATE_TILES";
                if (m <= 1) fl = "CHISELED_POLISHED_BLACKSTONE";
                plan.set(x, foot, z, BlockSpec.of(fl));
                // ribs: upside-down stairs along the ceiling edges and the diagonals
                if (m == r || Math.abs(dx) == Math.abs(dz)) {
                    Dir in = m == r ? (Math.abs(dx) == r ? (dx > 0 ? Dir.WEST : Dir.EAST) : (dz > 0 ? Dir.NORTH : Dir.SOUTH))
                            : (dx > 0 ? Dir.WEST : Dir.EAST);
                    if (m > 0) plan.set(x, yc - 1, z, Mat.of("POLISHED_DEEPSLATE").stairs(in, true));
                }
            }
        }
        // altar in the back corner (north-east, opposite the portals)
        int ax = cx + r - 1, az = cz - r + 1;
        plan.set(ax, foot + 1, az, BlockSpec.of("CHISELED_POLISHED_BLACKSTONE"));
        plan.set(ax - 1, foot + 1, az, Mat.of("POLISHED_BLACKSTONE").stairs(Dir.EAST, false));
        plan.set(ax, foot + 1, az + 1, Mat.of("POLISHED_BLACKSTONE").stairs(Dir.NORTH, false));
        plan.set(ax, foot + 2, az, BlockSpec.of("CANDLE", "candles=4,lit=true,waterlogged=false"));
        plan.set(ax + 1, foot + 1, az - 1, BlockSpec.of("GOLD_BLOCK"));
        plan.set(ax + 1, foot + 2, az - 1, BlockSpec.of("PURPLE_CANDLE", "candles=3,lit=true,waterlogged=false"));
        // candle stands in the four mid-wall bays
        for (Dir d : Dir.values()) {
            int x = cx + d.dx * r, z = cz + d.dz * r;
            if (front(d)) {
                Dir along = d.cw(1);
                x += along.dx * 4;
                z += along.dz * 4;
            }
            plan.set(x, foot + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
            plan.set(x, foot + 2, z, BlockSpec.of(Rand.u(salt, x, z) > 0.5 ? "CANDLE" : "BLACK_CANDLE", "candles=2,lit=true,waterlogged=false"));
        }
        // chandelier
        for (int y = yc - 3; y < yc; y++) plan.set(cx, y, cz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(cx, yc - 4, cz, BlockSpec.of("LANTERN", "hanging=true,waterlogged=false"));
        plan.set(cx + 2, yc - 2, cz + 2, BlockSpec.of("LIGHT", "level=10,waterlogged=false"));
        plan.set(cx - 2, yc - 2, cz - 2, BlockSpec.of("LIGHT", "level=10,waterlogged=false"));
    }

    // ------------------------------------------------------------------ body

    private static void add(Sculpture s, Frame f, String part, Sdf sdf, double[] c, double r, double blend) {
        s.add(part, f.wrap(sdf), f.bounds(c[0] - r, c[1] - r, c[2] - r, c[0] + r, c[1] + r, c[2] + r), blend);
    }

    private static void sweep(Sculpture s, Frame f, String part, StatueKit.Sweep sw, double blend) {
        s.add(part, f.wrap(sw), f.bounds(sw.box[0], sw.box[1], sw.box[2], sw.box[3], sw.box[4], sw.box[5]), blend);
    }

    /** Haunches, hunched torso, neck, head, ears, horns, legs, feet, the two arms. */
    private static void body(Sculpture s, Frame f, long salt) {
        double[] up = StatueKit.v(0, 1, 0);
        // haunches and belly, the torso leaning forward with the shoulders hunched up
        add(s, f, "skin", StatueKit.block(StatueKit.v(-1.3, 3.2, 0), 2.9, 2.6, 3.6, 2.2), StatueKit.v(-1.3, 3.2, 0), 5, 0);
        add(s, f, "skin", StatueKit.block(StatueKit.v(0.3, 6.4, 0), StatueKit.v(0.35, 1, 0), StatueKit.v(1, 0, 0), 3.0, 2.3, 3.1, 2.2),
                StatueKit.v(0.3, 6.4, 0), 5, 1.2);
        add(s, f, "skin", StatueKit.block(StatueKit.v(-0.1, 9.6, 0), StatueKit.v(0.45, 1, 0), StatueKit.v(1, 0, 0), 2.8, 2.6, 3.7, 2.4),
                StatueKit.v(-0.1, 9.6, 0), 6, 1.4);
        for (int side = -1; side <= 1; side += 2) {
            add(s, f, "skin", Sdfs.ellipsoid(-1.7, 11.0, side * 2.3, 1.7, 1.9, 1.6), StatueKit.v(-1.7, 11.0, side * 2.3), 3, 1.0);
        }
        // neck and head: skull, short muzzle, chin, brow
        sweep(s, f, "skin", new StatueKit.Sweep(new double[][]{{0.2, 10.8, 0}, {1.3, 12.6, 0}, {2.3, 14.3, 0}}, 6, up, 2.0, t -> 1.9 - 0.15 * t, 2), 1.0);
        add(s, f, "skin", Sdfs.ellipsoid(2.4, 16.4, 0, 2.7, 2.8, 2.6), StatueKit.v(2.4, 16.4, 0), 4, 0.8);
        add(s, f, "skin", Sdfs.ellipsoid(4.4, 15.2, 0, 1.5, 1.3, 1.6), StatueKit.v(4.4, 15.2, 0), 3, 0.8);
        add(s, f, "skin", Sdfs.ellipsoid(3.8, 14.0, 0, 1.3, 0.9, 1.3), StatueKit.v(3.8, 14.0, 0), 3, 0.6);
        add(s, f, "skin", Sdfs.capsule(4.0, 17.3, -1.6, 4.0, 17.3, 1.6, 0.75), StatueKit.v(4.0, 17.3, 0), 3, 0.5);
        for (int side = -1; side <= 1; side += 2) {
            // big pointed ears out to the side and up
            double[] e0 = {1.9, 17.6, side * 2.2}, e1 = {1.1, 21.8, side * 5.8};
            s.add("ear", f.wrap(Sdfs.intersect(Sdfs.cone(e0[0], e0[1], e0[2], e1[0], e1[1], e1[2], 1.5, 0.15),
                    (u, v, w) -> Math.abs(u - 1.5 - (v - 17.6) * -0.15) - 0.6)), f.bounds(-1.0, 16, Math.min(side * 1.5, side * 7), 4.0, 23, Math.max(side * 1.5, side * 7)), 0.4);
            // small horns swept back
            sweep(s, f, "horn", new StatueKit.Sweep(new double[][]{{1.9, 18.8, side * 1.1}, {0.8, 20.2, side * 1.5}, {-0.8, 20.8, side * 1.8}, {-2.1, 20.5, side * 2.0}},
                    6, up, 0.8, t -> 0.75 - 0.14 * t, 2), 0.3);
            // thigh up to the raised knee, shin down to the ankle, the foot on the cornice, three toes with claws
            double[] hip = {-0.6, 3.2, side * 2.8}, knee = {2.9, 7.4, side * 4.7}, ankle = {3.4, 1.4, side * 4.3};
            sweep(s, f, "skin", new StatueKit.Sweep(new double[][]{hip, StatueKit.lerp(hip, knee, 0.5), knee}, 6, up, 2.0, t -> 1.95 - 0.07 * t, 2), 1.0);
            add(s, f, "skin", Sdfs.sphere(knee[0], knee[1], knee[2], 1.7), knee, 3, 0.5);
            sweep(s, f, "skin", new StatueKit.Sweep(new double[][]{knee, StatueKit.lerp(knee, ankle, 0.5), ankle}, 6, up, 1.5, t -> 1.45 - 0.06 * t, 2), 0.6);
            add(s, f, "skin", Sdfs.ellipsoid(4.3, 0.9, side * 4.2, 1.9, 0.9, 1.4), StatueKit.v(4.3, 0.9, side * 4.2), 3, 0.7);
            for (int k = -1; k <= 1; k++) {
                double w0 = side * 4.2 + k * 0.85;
                sweep(s, f, "claw", new StatueKit.Sweep(new double[][]{{5.1, 1.0, w0}, {6.2, 0.8, w0 + k * 0.25}, {6.9, -0.2, w0 + k * 0.3}, {7.0, -1.1, w0 + k * 0.3}},
                        6, up, 0.6, t -> 0.55 - 0.1 * t, 2), 0.2);
            }
            // upper arm from the shoulder
            double[] sh = {0.3, 10.8, side * 3.5};
            if (side > 0) {
                // the hushing arm: elbow on the right knee, forearm up, fist under the chin
                double[] el = {3.2, 9.5, 4.3}, wr = {5.2, 12.6, 1.2};
                sweep(s, f, "skin", new StatueKit.Sweep(new double[][]{sh, StatueKit.lerp(sh, el, 0.5), el}, 6, up, 1.5, t -> 1.4 - 0.05 * t, 2), 0.8);
                sweep(s, f, "skin", new StatueKit.Sweep(new double[][]{el, StatueKit.lerp(el, wr, 0.5), wr}, 6, up, 1.3, t -> 1.2 - 0.06 * t, 2), 0.5);
                add(s, f, "skin", StatueKit.block(StatueKit.v(5.5, 13.5, 0.4), StatueKit.v(0.2, 1, -0.3), StatueKit.v(1, 0, 0), 1.1, 0.9, 1.0, 2.5),
                        StatueKit.v(5.5, 13.5, 0.4), 3, 0.4);
            } else {
                // the left arm hangs to the knee, the hand gripping it, claws over the kneecap
                double[] el = {0.6, 7.0, -5.6}, wr = {2.8, 8.8, -5.4};
                sweep(s, f, "skin", new StatueKit.Sweep(new double[][]{sh, StatueKit.lerp(sh, el, 0.5), el}, 6, up, 1.5, t -> 1.4 - 0.05 * t, 2), 0.8);
                sweep(s, f, "skin", new StatueKit.Sweep(new double[][]{el, StatueKit.lerp(el, wr, 0.5), wr}, 6, up, 1.3, t -> 1.2 - 0.06 * t, 2), 0.5);
                add(s, f, "skin", Sdfs.ellipsoid(3.5, 9.1, -4.9, 1.1, 0.9, 1.2), StatueKit.v(3.5, 9.1, -4.9), 3, 0.4);
                for (int k = -1; k <= 1; k++) {
                    double w0 = -4.9 + k * 0.7;
                    sweep(s, f, "claw", new StatueKit.Sweep(new double[][]{{4.2, 9.2, w0}, {4.8, 8.6, w0}, {4.9, 7.7, w0}}, 5, up, 0.5, t -> 0.45, 2), 0.2);
                }
            }
        }
    }

    // ------------------------------------------------------------------ wings

    /**
     * Each wing: humerus and forearm (thick tubes with knuckles), four finger bones from the wrist (the leading one
     * hooking forward at the tip), membranes stretched between the bones and down to the flank (thin rounded
     * triangles), scalloped between the finger tips, and a thumb claw on the wrist.
     */
    private static void wings(Sculpture s, Frame f) {
        double[] up = StatueKit.v(1, 0, 0);
        for (int side = -1; side <= 1; side += 2) {
            double[] sh = m(SHOULDER, side), el = m(ELBOW, side), wr = m(WRIST, side), fl = m(FLANK, side);
            double[][] tips = new double[TIPS.length][];
            for (int i = 0; i < TIPS.length; i++) tips[i] = m(TIPS[i], side);
            sweep(s, f, "bone", new StatueKit.Sweep(new double[][]{sh, StatueKit.lerp(sh, el, 0.5), el}, 6, up, 1.5, t -> 1.35 - 0.04 * t, 2), 0.8);
            sweep(s, f, "bone", new StatueKit.Sweep(new double[][]{el, StatueKit.lerp(el, wr, 0.5), wr}, 6, up, 1.2, t -> 1.1 - 0.04 * t, 2), 0.3);
            add(s, f, "bone", Sdfs.sphere(el[0], el[1], el[2], 1.5), el, 2.5, 0.3);
            add(s, f, "bone", Sdfs.sphere(wr[0], wr[1], wr[2], 1.25), wr, 2.5, 0.3);
            // thumb claw on the wrist, hooked forward
            sweep(s, f, "claw", new StatueKit.Sweep(new double[][]{wr, StatueKit.add(wr, StatueKit.v(1.3, 1.2, side * 0.4), 1), StatueKit.add(wr, StatueKit.v(2.2, 0.6, side * 0.5), 1)},
                    5, StatueKit.v(0, 1, 0), 0.6, t -> 0.55 - 0.12 * t, 2), 0.2);
            for (int i = 0; i < tips.length; i++) {
                double[] tp = tips[i];
                double[] mid = StatueKit.lerp(wr, tp, 0.55);
                mid = StatueKit.add(mid, StatueKit.v(i == 0 ? 0.6 : -0.4, 0, 0), 1);    // a slight bow in each bone
                double[][] pts = i == 0
                        ? new double[][]{wr, mid, tp, StatueKit.add(tp, StatueKit.v(1.6, -0.3, side * 0.3), 1)}
                        : new double[][]{wr, mid, tp};
                double r0 = i == 0 ? 0.75 : 0.62;
                sweep(s, f, "finger", new StatueKit.Sweep(pts, 6, up, r0, t -> Math.max(0.42, r0 - 0.022 * t), 2), 0.2);
            }
            // membranes: wrist fans between the fingers, and the arm web down to the flank
            for (int i = 0; i + 1 < tips.length; i++) {
                membrane(s, f, wr, tips[i], tips[i + 1]);
            }
            membrane(s, f, wr, tips[tips.length - 1], el);
            membraneTri(s, f, el, tips[tips.length - 1], fl, null);
            membraneTri(s, f, sh, el, fl, null);
        }
    }

    static double[] m(double[] p, int side) {
        return new double[]{p[0], p[1], p[2] * side};
    }

    /** A membrane panel wrist → tip a → tip b, scalloped along a–b. */
    private static void membrane(Sculpture s, Frame f, double[] wr, double[] a, double[] b) {
        membraneTri(s, f, wr, a, b, new double[][]{a, b});
    }

    private static void membraneTri(Sculpture s, Frame f, double[] p, double[] a, double[] b, double[][] scallop) {
        Sdf tri = Forms.triangle(p, a, b, 0.7);
        Sdf sdf = tri;
        if (scallop != null) {
            double[] mid = StatueKit.lerp(scallop[0], scallop[1], 0.5);
            double rr = StatueKit.dist(scallop[0], scallop[1]) * 0.5;
            double[] out = StatueKit.unit(StatueKit.sub(mid, p));
            double[] c = StatueKit.add(mid, out, rr * 0.38);
            sdf = (u, v, w) -> Math.max(tri.d(u, v, w), rr - Math.sqrt(StatueKit.sq(u - c[0]) + StatueKit.sq(v - c[1]) + StatueKit.sq(w - c[2])));
        }
        double[] lo = {Math.min(p[0], Math.min(a[0], b[0])) - 1.5, Math.min(p[1], Math.min(a[1], b[1])) - 1.5, Math.min(p[2], Math.min(a[2], b[2])) - 1.5};
        double[] hi = {Math.max(p[0], Math.max(a[0], b[0])) + 1.5, Math.max(p[1], Math.max(a[1], b[1])) + 1.5, Math.max(p[2], Math.max(a[2], b[2])) + 1.5};
        s.add("membrane", f.wrap(sdf), f.bounds(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), 0);
    }

    // ------------------------------------------------------------------ tail

    /**
     * From the rump back over the cornice, then a turn and a quarter down round the spire on a rounded-square helix a
     * block clear of the middle tier, thinning to an arrowhead. Built in world coordinates (the spire is on the grid)
     * and handed to the sculpture through an identity frame.
     */
    private static StatueKit.Sweep tail(Sculpture s, Frame f, int cx, int cz, int top) {
        java.util.List<double[]> pts = new java.util.ArrayList<>();
        double ox = cx + 0.5, oz = cz + 0.5;
        pts.add(f.world(-2.8, 2.6, -0.6));
        pts.add(f.world(-5.2, 1.6, -1.6));
        // helix start: behind the spire (opposite the facing), sweeping toward the statue's left and round the front
        double[] hd = f.heading();
        double a0 = Math.atan2(-hd[1], -hd[0]) - 0.25;
        double turns = 1.2, drop0 = -1.6, drop1 = -9.6;
        int n = 14;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double a = a0 - t * turns * Math.PI * 2;
            double c = Math.cos(a), sn = Math.sin(a);
            double k = 1 / Math.pow(Math.pow(Math.abs(c), 4) + Math.pow(Math.abs(sn), 4), 0.25);
            double r = TAIL_H * k;
            pts.add(new double[]{ox + c * r, top + 1 + drop0 + (drop1 - drop0) * t, oz + sn * r});
        }
        StatueKit.Sweep sw = new StatueKit.Sweep(pts.toArray(new double[0][]), 5, StatueKit.v(0, 1, 0), 1.5,
                t -> Math.max(0.55, 1.45 - t * 0.021), 2);
        s.add("tail", sw, sw.box, 0.6);
        // arrowhead: a flat rounded triangle past the end, pointing on along the helix
        double[] end = pts.get(pts.size() - 1), prev = pts.get(pts.size() - 2);
        double[] dir = StatueKit.unit(StatueKit.sub(end, prev));
        double[] side = StatueKit.unit(StatueKit.cross(dir, StatueKit.v(0, 1, 0)));
        double[] tip = StatueKit.add(end, dir, 3.2);
        double[] b1 = StatueKit.add(StatueKit.add(end, dir, 0.4), side, 1.5), b2 = StatueKit.add(StatueKit.add(end, dir, 0.4), side, -1.5);
        Sdf head = Forms.triangle(tip, b1, b2, 0.5);
        s.add("tail", head, new double[]{Math.min(tip[0], Math.min(b1[0], b2[0])) - 2, end[1] - 2, Math.min(tip[2], Math.min(b1[2], b2[2])) - 2,
                Math.max(tip[0], Math.max(b1[0], b2[0])) + 2, end[1] + 2, Math.max(tip[2], Math.max(b1[2], b2[2])) + 2}, 0);
        return sw;
    }

    // ------------------------------------------------------------------ skin

    private static Mat pick(Skin.Cell c, Frame f, long salt) {
        double vein = Math.abs(Rand.patch(salt + 11, c.x * 0.9, c.y * 0.7, c.z * 0.9, 4.5));
        double vein2 = Math.abs(Rand.patch(salt + 12, c.x * 1.3, c.y, c.z * 1.3, 7.0));
        boolean gold = vein < 0.02 || (vein2 < 0.012 && c.ny > -0.2);
        switch (c.part) {
            case "skin", "tail" -> {
                if (gold) return Mat.of(vein < 0.008 ? "GOLD_BLOCK" : "GILDED_BLACKSTONE", null, null, null);
                return Skin.ramp(SKIN, Skin.light(c, Rand.patch(salt + 14, c.x, c.y, c.z, 2.0)) + 0.08);
            }
            case "membrane" -> {
                // no gold in the membrane: in the client the gilded specks read as rust noise across the wing
                double p = Rand.patch(salt + 15, c.x, c.y, c.z, 3.0);
                return p > 0.45 ? MEMBRANE[2] : p < -0.45 ? MEMBRANE[0] : MEMBRANE[1];
            }
            case "bone", "finger" -> {
                if (vein < 0.015) return Mat.of("GILDED_BLACKSTONE", null, null, null);
                return Mat.of(c.ny > -0.5 ? "POLISHED_DEEPSLATE" : "DEEPSLATE_TILES", null, null, null);
            }
            case "horn" -> {
                double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
                return Mat.of(l[0] < -1.6 ? "RAW_GOLD_BLOCK" : "POLISHED_BLACKSTONE", null, null, null);
            }
            case "ear" -> {
                return Skin.ramp(SKIN, Skin.light(c, 0) + 0.1);
            }
            case "claw" -> {
                return Mat.of(gold ? "GILDED_BLACKSTONE" : "POLISHED_BLACKSTONE");
            }
            default -> {
                return Mat.of("BLACKSTONE");
            }
        }
    }

    // ------------------------------------------------------------------ details

    /**
     * The read at every scale: crying-obsidian eyes under a stair brow, the hushing finger as a one-block column on the
     * middle of the lips, a mouth line, corbels propping the tail off the spire wall, hidden lights behind the wings
     * (the membranes catch them at night) and in the hollow of the body.
     */
    private static void details(BlockPlan plan, Voxelizer.Result vox, Frame f, StatueKit.Sweep tail, int cx, int cz, int top, long salt) {
        // eyes and brow
        for (int side = -1; side <= 1; side += 2) {
            // the eye: the first solid cell met walking in from in front of the face
            int[] hit = firstSolid(vox, f, 7.0, 16.5, side * 1.15, -1, 0, 0, 5);
            if (hit != null) {
                plan.set(hit[0], hit[1], hit[2], BlockSpec.of("CRYING_OBSIDIAN"));
                int bx = hit[0], by = hit[1] + 1, bz = hit[2];
                double[] hd = f.heading();
                Dir face = Dir.of(-hd[0], -hd[1]);
                plan.set(bx, by, bz, Mat.of("POLISHED_BLACKSTONE").stairs(face, true));
            }
        }
        // the finger: a vertical column on the lips' midline, a block proud of the muzzle
        int[] lip = firstSolid(vox, f, 8.0, 14.9, 0, -1, 0, 0, 6);
        double[] fp = lip != null ? new double[]{lip[0] + 0.5, lip[1] + 0.5, lip[2] + 0.5} : f.world(5.9, 14.9, 0);
        double[] hd = f.heading();
        int fx = (int) Math.floor(fp[0] + hd[0] * 1.0), fz = (int) Math.floor(fp[2] + hd[1] * 1.0);
        int fy = (int) Math.floor(f.world(0, 14.2, 0)[1]);
        // a shade lighter than the face (polished deepslate, like the wing bones) so it reads across the dark muzzle
        for (int y = fy; y <= fy + 3; y++) plan.set(fx, y, fz, BlockSpec.of(y == fy + 3 ? "POLISHED_DEEPSLATE_WALL" : "POLISHED_DEEPSLATE"));
        plan.set(fx, fy - 1, fz, BlockSpec.of("POLISHED_DEEPSLATE"));      // the knuckle on the fist
        // the mouth line either side of the finger
        Dir face = Dir.of(-hd[0], -hd[1]);
        if (lip != null) {
            double[] sideV = {-hd[1], hd[0]};
            for (int k = -2; k <= 2; k++) {
                if (k == 0) continue;
                int mx = (int) Math.floor(lip[0] + 0.5 + sideV[0] * k), mz = (int) Math.floor(lip[2] + 0.5 + sideV[1] * k);
                if (vox.solid(mx, lip[1], mz)) plan.set(mx, lip[1], mz, Mat.of("DEEPSLATE_TILES").stairs(face, true));
            }
        }
        // corbels: three brackets from the spire wall up under the tail
        for (double t : new double[]{0.38, 0.62, 0.86}) {
            double[] p = tail.point(tail.length * t);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[2]), y = (int) Math.floor(p[1]) - 2;
            double dx = cx + 0.5 - p[0], dz = cz + 0.5 - p[2];
            Dir in = Dir.of(dx, dz);
            for (int k = 0; k <= 2; k++) {
                int bx = x + in.dx * k, bz = z + in.dz * k;
                if (vox.solid(bx, y, bz)) continue;
                plan.setIfAbsent(bx, y, bz, k == 0 ? Mat.of("POLISHED_DEEPSLATE").stairs(in, true) : BlockSpec.of("DEEPSLATE_BRICKS"));
            }
        }
        // hidden lights: behind each wing, inside the chest, under the chin
        for (int side = -1; side <= 1; side += 2) {
            for (double[] q : new double[][]{{-6.5, 18, 9}, {-6.8, 12, 11}, {-5.5, 22, 12}}) {
                int[] c = cell(f, q[0], q[1], side * q[2]);
                if (!vox.solid(c[0], c[1], c[2]) && plan.get(c[0], c[1], c[2]) == null) plan.set(c[0], c[1], c[2], BlockSpec.of("LIGHT", "level=11,waterlogged=false"));
            }
        }
        int[] chest = cell(f, 0, 8.5, 0);
        if (vox.core(chest[0], chest[1], chest[2])) plan.set(chest[0], chest[1], chest[2], BlockSpec.of("LIGHT", "level=9,waterlogged=false"));
        // the region is held at dusk (time 12800) and the statue stands against the bright west sky: light the face, the
        // hushing finger and the knees from the front so the pose reads from the approach instead of a black cut-out
        for (double[] q : new double[][]{{10.5, 16.5, 0}, {9.5, 14.0, 2.5}, {9.5, 14.0, -2.5}, {8.5, 8.5, 4.5}, {8.5, 8.5, -4.5}}) {
            int[] c = cell(f, q[0], q[1], q[2]);
            if (!vox.solid(c[0], c[1], c[2]) && plan.get(c[0], c[1], c[2]) == null) plan.set(c[0], c[1], c[2], BlockSpec.of("LIGHT", "level=13,waterlogged=false"));
        }
        int[] chin = cell(f, 6.5, 12.0, 0);
        if (!vox.solid(chin[0], chin[1], chin[2]) && plan.get(chin[0], chin[1], chin[2]) == null) {
            plan.set(chin[0], chin[1], chin[2], BlockSpec.of("LIGHT", "level=9,waterlogged=false"));
        }
    }

    static int[] cell(Frame f, double u, double v, double w) {
        double[] p = f.world(u, v, w);
        return new int[]{(int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2])};
    }

    /** Walks from (u, v, w) along (du, dv, dw) in half-unit steps; first solid voxel cell, or null. */
    static int[] firstSolid(Voxelizer.Result vox, Frame f, double u, double v, double w, double du, double dv, double dw, double len) {
        for (double t = 0; t <= len; t += 0.25) {
            int[] c = cell(f, u + du * t, v + dv * t, w + dw * t);
            if (vox.solid(c[0], c[1], c[2])) return c;
        }
        return null;
    }

    // ------------------------------------------------------------------ lawn

    /**
     * Round the foot (r 9–30): fallen masonry (rough stone lumps half sunk), purple and white flowers in the grass, a
     * paved way from each portal out to r 30 (the cathedral's walk picks up there), two candle stones by the portals.
     */
    private static void lawn(BlockPlan plan, Ground g, int cx, int cz, int foot, long salt) {
        // paved ways out of the two portals
        for (Dir d : Dir.values()) {
            if (!front(d)) continue;
            Dir along = d.cw(1);
            for (int k = TIERS[0][0] + 2; k <= 30; k++) {
                double wob = Math.sin(k * 0.31 + (d == Dir.WEST ? 0 : 1.7)) * 1.2;
                for (int j = -2; j <= 2; j++) {
                    int x = cx + d.dx * k + along.dx * (int) Math.round(j + wob), z = cz + d.dz * k + along.dz * (int) Math.round(j + wob);
                    int y = g.top(x, z);
                    if (y < foot - 8) continue;
                    if (plan.get(x, y + 1, z) != null) continue;
                    double p = Rand.u(salt, x, z);
                    if (Math.abs(j) == 2 && p > 0.55) continue;
                    String m = p < 0.45 ? "POLISHED_BLACKSTONE_BRICKS" : p < 0.7 ? "CRACKED_POLISHED_BLACKSTONE_BRICKS" : p < 0.88 ? "TUFF_BRICKS" : "MOSS_BLOCK";
                    plan.set(x, y, z, BlockSpec.of(m));
                }
            }
            // candle stones by the portal
            for (int s = -1; s <= 1; s += 2) {
                int x = cx + d.dx * (TIERS[0][0] + 3) + along.dx * 4 * s, z = cz + d.dz * (TIERS[0][0] + 3) + along.dz * 4 * s;
                int y = g.top(x, z);
                plan.set(x, y + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
                plan.set(x, y + 2, z, BlockSpec.of("CANDLE", "candles=3,lit=true,waterlogged=false"));
            }
        }
        // fallen masonry: a few sunk blocks of the cathedral's stone
        Sculpture s = new Sculpture();
        for (int i = 0; i < 7; i++) {
            double a = Rand.u(salt + 1, i) * Math.PI * 2, r = 12 + Rand.u(salt + 2, i) * 15;
            double x = cx + 0.5 + Math.cos(a) * r, z = cz + 0.5 + Math.sin(a) * r;
            // keep off the paved ways (the front quarter: west and south)
            if (Math.cos(a) < -0.6 || Math.sin(a) > 0.6) continue;
            int gy = g.top((int) Math.floor(x), (int) Math.floor(z));
            double rr = 1.3 + Rand.u(salt + 3, i) * 1.4;
            Rocks.add(s, "rock", x, gy + 0.3, z, rr * 1.3, rr * 0.8, rr, salt + 10 + i, 1.0);
        }
        Mat[] stone = {Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE_BRICKS"), Mat.of("CRACKED_DEEPSLATE_BRICKS"), Mat.of("TUFF_BRICKS")};
        Skin skin = c -> Rand.patch(salt + 20, c.x, c.y, c.z, 2.0) > 0.45 && c.ny > 0.5 ? Mat.of("MOSS_BLOCK", null, null, null)
                : Skin.ramp(stone, Skin.light(c, Rand.patch(salt + 21, c.x, c.y, c.z, 1.5)));
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), foot - 6));
        // flowers in the grass
        for (int dx = -28; dx <= 28; dx++) {
            for (int dz = -28; dz <= 28; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < 10 || r > 28) continue;
                int x = cx + dx, z = cz + dz, y = g.top(x, z);
                if (y < foot - 8 || plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) continue;
                double p = Rand.patch(salt + 30, x, 0, z, 4.0);
                double u = Rand.u(salt + 31, x, z);
                if (p > 0.35 && u < 0.28) plan.set(x, y + 1, z, BlockSpec.of(u < 0.1 ? "ALLIUM" : u < 0.18 ? "LILY_OF_THE_VALLEY" : "SHORT_GRASS"));
            }
        }
    }

    // ------------------------------------------------------------------ anchors

    static double[] target(Frame f) {
        return f.world(0, 13, 0);
    }

    private static void anchors(BlockPlan plan, Ground g, Frame f, int cx, int cz, int foot) {
        double[] t = target(f);
        double fa = Math.toRadians(141);
        // V1 toward the chain bridge (front, ~103), V2 the cathedral's west terrace side (bearing 231), V3 the rubble islet (170)
        view(plan, g, "view1", cx, cz, fa, 103, foot + 1, t);
        view(plan, g, "view2", cx, cz, Math.toRadians(231), 60, foot + 1, t);
        view(plan, g, "view3", cx, cz, Math.toRadians(131), 170, foot - 2, t);
        // the drawing view: offset +20°, from below (pitch about −12), ~50 away
        double da = fa + Math.toRadians(20);
        double dx = cx + 0.5 + Math.cos(da) * 50, dz = cz + 0.5 + Math.sin(da) * 50;
        double dy = g.top((int) Math.floor(dx), (int) Math.floor(dz)) + 1;
        if (dy < foot - 20) dy = foot + 1;
        StatueKit.anchor(plan, g, "drawing", dx, dy, dz, f.world(0, 4, 0));
        double[] face = f.world(9, 16, 2);
        StatueKit.anchor(plan, g, "close_a", face[0], face[1] - 1.62, face[2], f.world(3.5, 15.5, 0));
        double[] wing = f.world(4, 22, 14);
        StatueKit.anchor(plan, g, "close_b", wing[0], wing[1] - 1.62, wing[2], f.world(-3.5, 18, 11));
        double[] tl = f.world(10, -6, -7);
        StatueKit.anchor(plan, g, "close_c", tl[0], tl[1] - 1.62, tl[2], f.world(0, -5, -5));
        double[] sp = f.world(16, -19, 3);
        StatueKit.anchor(plan, g, "close_d", sp[0], Math.max(sp[1] - 1.62, g.top((int) Math.floor(sp[0]), (int) Math.floor(sp[2])) + 1), sp[2],
                f.world(6, -12, 0));
    }

    private static void view(BlockPlan plan, Ground g, String name, int cx, int cz, double a, double d, int fallbackY, double[] t) {
        double x = cx + 0.5 + Math.cos(a) * d, z = cz + 0.5 + Math.sin(a) * d;
        int top = g.top((int) Math.floor(x), (int) Math.floor(z));
        double fy = top > fallbackY - 30 && top < fallbackY + 30 ? top + 1 : fallbackY;
        StatueKit.anchor(plan, g, name, x, fy, z, t);
    }
}
