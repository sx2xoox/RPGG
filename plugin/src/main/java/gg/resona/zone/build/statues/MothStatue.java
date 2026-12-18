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
 * 등불나방 (The Lantern Moth), the Hollow Deep mascot (docs/WORLD.md §3.7), built from the user's concept drawing
 * ({@code docs/world/statues/concept_7_moth.png}, PLAN.md §3.7).
 *
 * <p>A huge moth with its wings spread flat toward the Hanging Village sits on top of a dark gothic tower that wraps
 * the rock spire on the crater floor. Four teal eyespots (dark rim → glowing ring → white heart), wing membranes
 * mottled teal (dark prismarine, warped wart, prismarine) with tuff veins standing out from the root, a violet fringe
 * along the outer edges, hind wings drawn down into tails. A furry pale body (diorite, tuff in the shade of the
 * segments), two big teal eyes under glass, feathered antennae rising in a V, six jointed legs gripping the tower's
 * cornice. The tower: three narrowing tiers of deepslate brick (grimy blackstone below), corner buttresses with
 * pinnacles, lancet windows of cyan glass lit from inside, battlements, ochre lamp dots; round it small rock pillars
 * crowned with teal crystals. Every light is cold: the deep is always night.
 *
 * <p>The tower is laid on the world grid with a corner toward the village (the layout facing 135 is diagonal); the moth
 * is sculpted in the facing frame: u forward (toward the village), v up, w to the moth's right; origin on the tower top.
 */
public final class MothStatue implements SitePlanner {

    public static final String SITE = "lantern_moth";
    /** Bump when the output changes (StructureService rebuilds in place). */
    public static final int VERSION = 1;

    /** Tower tiers {half size, top above the tower foot}; total 29 (foot −41 → top −12). */
    static final int[][] TIERS = {{7, 14}, {5, 23}, {4, 29}};
    /** The moth is sculpted at this scale (local units → blocks): wingspan ≈ 56. */
    static final double SCALE = 1.4;
    static final double DIHEDRAL = Math.toRadians(12);
    /** Forewing / hindwing outlines (right wing, (w, v) local), eyespot centres and radii. */
    static final double[][] FORE = {{1.2, 3.2}, {2.4, 8.0}, {6.3, 12.5}, {11.6, 15.8}, {17.5, 17.8}, {21.7, 18.2}, {23.9, 16.6},
            {24.1, 13.0}, {21.7, 9.0}, {16.9, 6.4}, {11.0, 4.8}, {5.7, 3.6}};
    static final double[][] HIND = {{1.2, 2.6}, {6.9, 3.8}, {12.2, 3.0}, {16.3, 0.2}, {17.7, -3.8}, {15.6, -7.6}, {12.3, -9.6},
            {10.6, -12.0}, {10.4, -18.5}, {8.8, -20.0}, {7.1, -17.8}, {6.4, -11.2}, {3.8, -6.0}, {1.4, -1.2}};
    static final double[] EYE_F = {14.6, 11.4, 3.9}, EYE_H = {11.1, -2.8, 3.3};
    static final double[] FORE_ROOT = {1.4, 5.6}, HIND_ROOT = {1.4, 1.0};

    static final Mat[] MEMBRANE = {Mat.of("DARK_PRISMARINE"), Mat.of("WARPED_WART_BLOCK", null, null, null), Mat.of("PRISMARINE")};
    static final Mat[] FUR = {Mat.of("TUFF"), Mat.of("DIORITE"), Mat.of("POLISHED_DIORITE")};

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
        Ground g = ctx.ground;
        int cx = ctx.cx(), cz = ctx.cz();
        long salt = ctx.seed ^ 0x307E;
        int foot = Integer.MAX_VALUE;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 9 && r < 12) foot = Math.min(foot, g.top(cx + dx, cz + dz));
            }
        }
        int top = foot + TIERS[TIERS.length - 1][1];
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 32, foot - 4, top + 40, 4));

        tower(plan, g, cx, cz, foot, salt);
        crystals(plan, g, cx, cz, foot, salt + 50);

        Frame f = new Frame(cx + 0.5, top + 1, cz + 0.5, ctx.site.facing(), 0, SCALE);
        Sculpture s = new Sculpture();
        wings(s, f);
        body(s, f, salt);
        Skin skin = c -> pick(c, f, salt);
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan,
                new Voxelizer.Options(1.6, Set.of("wing", "fringe", "leg", "antenna", "claw"), foot + 4));
        details(plan, vox, f, salt);
        floor(plan, g, cx, cz, foot, salt + 80);
        anchors(plan, g, f);
        return plan;
    }

    // ------------------------------------------------------------------ tower

    /**
     * Three tiers on the world grid round the spire, each with corner buttresses stepping in, lancet windows on every
     * face (cyan glass, a hidden light behind), a battlemented ledge, ochre lamp dots; a plinth of polished blackstone
     * bricks at the foot.
     */
    private static void tower(BlockPlan plan, Ground g, int cx, int cz, int foot, long salt) {
        int prevTop = foot;
        for (int t = 0; t < TIERS.length; t++) {
            int h = TIERS[t][0], y1 = foot + TIERS[t][1];
            int y0 = t == 0 ? foot - 3 : prevTop - 1;
            for (int dx = -h; dx <= h; dx++) {
                for (int dz = -h; dz <= h; dz++) {
                    int x = cx + dx, z = cz + dz;
                    boolean edge = Math.abs(dx) == h || Math.abs(dz) == h;
                    for (int y = y0; y <= y1; y++) {
                        if (!edge && y < y1) {
                            plan.set(x, y, z, BlockSpec.of("DEEPSLATE"));
                            continue;
                        }
                        plan.set(x, y, z, BlockSpec.of(wall(salt, x, y, z, foot, y1)));
                    }
                }
            }
            // corner buttresses: a pier on each corner stepping in as it rises, capped with a pinnacle
            for (int c = 0; c < 4; c++) {
                int sx = (c & 1) == 0 ? -1 : 1, sz = (c & 2) == 0 ? -1 : 1;
                for (int y = y0; y <= y1 + 1; y++) {
                    int out = y < y0 + (y1 - y0) * 0.45 ? 2 : y < y1 - 1 ? 1 : 0;
                    for (int k = 0; k <= out; k++) {
                        int x = cx + sx * (h + k), z = cz + sz * (h + k);
                        plan.set(x, y, z, BlockSpec.of(k == out && y >= y1 ? "CHISELED_DEEPSLATE" : wall(salt + 1, x, y, z, foot, y1)));
                        if (k > 0) {
                            plan.set(x - sx, y, z, BlockSpec.of(wall(salt + 2, x - sx, y, z, foot, y1)));
                            plan.set(x, y, z - sz, BlockSpec.of(wall(salt + 2, x, y, z - sz, foot, y1)));
                        }
                    }
                }
                int px = cx + sx * h, pz = cz + sz * h;
                plan.set(px, y1 + 2, pz, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
                plan.set(px, y1 + 3, pz, BlockSpec.of(t == TIERS.length - 1 ? "POLISHED_DEEPSLATE_WALL" : "DEEPSLATE_TILE_WALL"));
            }
            // battlements round the ledge of the lower tiers (outside the next tier)
            if (t < TIERS.length - 1) {
                for (int dx = -h; dx <= h; dx++) {
                    for (int dz = -h; dz <= h; dz++) {
                        if (Math.abs(dx) != h && Math.abs(dz) != h) continue;
                        if (Math.abs(dx) == h && Math.abs(dz) == h) continue;
                        int along = Math.abs(dx) == h ? dz : dx;
                        plan.set(cx + dx, y1 + 1, cz + dz, Math.floorMod(along, 2) == 0 ? BlockSpec.of("DEEPSLATE_BRICK_WALL")
                                : Mat.of("DEEPSLATE_BRICKS").slab(false));
                    }
                }
            } else {
                // the top: a polished platform with an overhanging cornice (upside-down stairs) the moth grips
                for (int dx = -h - 1; dx <= h + 1; dx++) {
                    for (int dz = -h - 1; dz <= h + 1; dz++) {
                        boolean rim = Math.abs(dx) == h + 1 || Math.abs(dz) == h + 1;
                        if (rim && Math.abs(dx) == h + 1 && Math.abs(dz) == h + 1) continue;
                        if (rim) {
                            Dir in = Math.abs(dx) == h + 1 ? (dx > 0 ? Dir.WEST : Dir.EAST) : (dz > 0 ? Dir.NORTH : Dir.SOUTH);
                            plan.set(cx + dx, y1, cz + dz, Mat.of("POLISHED_DEEPSLATE").stairs(in, true));
                        } else {
                            plan.set(cx + dx, y1, cz + dz, BlockSpec.of(Math.abs(dx) + Math.abs(dz) < 2 ? "CHISELED_DEEPSLATE" : "POLISHED_DEEPSLATE"));
                        }
                    }
                }
            }
            // string courses: upside-down tile stairs standing out of every face under the ledge and above the foot
            for (int by : new int[]{y0 + 2, y1 - 2}) {
                if (t > 0 && by == y0 + 2) continue;
                for (Dir d : Dir.values()) {
                    Dir along = d.cw(1);
                    for (int k = -h + 1; k <= h - 1; k++) {
                        int x = cx + d.dx * (h + 1) + along.dx * k, z = cz + d.dz * (h + 1) + along.dz * k;
                        if (plan.get(x, by, z) == null) plan.set(x, by, z, Mat.of("DEEPSLATE_TILES").stairs(d.opposite(), true));
                    }
                }
            }
            // lancet windows: middle of every face, pointed heads
            int wy0 = y0 + Math.max(4, (y1 - y0) / 3), wh = t == 0 ? 6 : t == 1 ? 4 : 3;
            for (Dir d : Dir.values()) {
                int fx = cx + d.dx * h, fz = cz + d.dz * h;
                Dir along = d.cw(1);
                int half = t == 2 ? 0 : 1;   // 2 wide (0 and +1) or 1 wide on the top tier
                for (int k = 0; k <= half; k++) {
                    int x = fx + along.dx * k, z = fz + along.dz * k;
                    for (int y = wy0; y < wy0 + wh; y++) plan.set(x, y, z, BlockSpec.of("CYAN_STAINED_GLASS_PANE"));
                    plan.set(x - d.dx, wy0 + 1, z - d.dz, BlockSpec.of("LIGHT", "level=10,waterlogged=false"));
                    if (half == 1) {
                        plan.set(x, wy0 + wh, z, Mat.of("DEEPSLATE_BRICKS").stairs(k == 0 ? along.opposite() : along, true));
                    }
                }
                plan.set(fx, wy0 + wh + half, fz, BlockSpec.of("CHISELED_DEEPSLATE"));
                plan.set(fx + d.dx, wy0 - 1, fz + d.dz, Mat.of("POLISHED_DEEPSLATE").slab(true));
                // ochre lamp dots either side of the window head
                if (t < 2) {
                    int ox = fx - along.dx * 2, oz = fz - along.dz * 2;
                    plan.set(ox, wy0 + wh - 1, oz, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
                    plan.set(fx + along.dx * 3, wy0 + 1, fz + along.dz * 3, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
                    if (t == 0) {
                        plan.set(fx - along.dx * 4, wy0 + 6, fz - along.dz * 4, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
                        plan.set(fx + along.dx * 4, wy0 - 2, fz + along.dz * 4, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
                    }
                }
            }
            prevTop = y1;
        }
        // plinth: a stepped course of polished blackstone bricks round the foot
        int h = TIERS[0][0] + 1;
        for (int dx = -h - 1; dx <= h + 1; dx++) {
            for (int dz = -h - 1; dz <= h + 1; dz++) {
                boolean ring1 = Math.max(Math.abs(dx), Math.abs(dz)) <= h;
                int x = cx + dx, z = cz + dz;
                if (plan.get(x, foot + 1, z) != null) continue;
                plan.set(x, foot, z, BlockSpec.of("POLISHED_BLACKSTONE_BRICKS"));
                if (ring1) plan.set(x, foot + 1, z, Mat.of("POLISHED_BLACKSTONE_BRICKS").slab(false));
                for (int y = g.top(x, z) + 1; y < foot; y++) plan.set(x, y, z, BlockSpec.of("COBBLED_DEEPSLATE"));
            }
        }
    }

    /** Tower wall stone: grimy blackstone low down, deepslate bricks with tile patches higher, cracks in the shade. */
    static String wall(long salt, int x, int y, int z, int foot, int tierTop) {
        double p = Rand.patch(salt, x, y, z, 2.2);
        double grime = (y - foot) / 12.0 + 0.4 * p;
        if (grime < 0.35) return p > 0.2 ? "POLISHED_BLACKSTONE_BRICKS" : "CRACKED_POLISHED_BLACKSTONE_BRICKS";
        if (y == tierTop) return "POLISHED_DEEPSLATE";
        if (y == tierTop - 1) return p > -0.3 ? "TUFF_BRICKS" : "POLISHED_TUFF";
        double q = Rand.patch(salt + 9, x, y, z, 4.0);
        if (q > 0.35) return p > 0 ? "POLISHED_BLACKSTONE_BRICKS" : "CRACKED_POLISHED_BLACKSTONE_BRICKS";
        if (p > 0.5) return "DEEPSLATE_TILES";
        if (p < -0.5) return "CRACKED_DEEPSLATE_BRICKS";
        return "DEEPSLATE_BRICKS";
    }

    // ------------------------------------------------------------------ crystals

    /** Six small rock pillars round the tower (r 11–16), each crowned with one to three teal crystals. */
    private static void crystals(BlockPlan plan, Ground g, int cx, int cz, int foot, long salt) {
        Sculpture s = new Sculpture();
        int n = 6;
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(i * 60 + 15 + Rand.u(salt, i) * 25);
            double r = 11.5 + Rand.u(salt + 1, i) * 4.5;
            double x = cx + 0.5 + Math.cos(a) * r, z = cz + 0.5 + Math.sin(a) * r;
            int gy = g.top((int) Math.floor(x), (int) Math.floor(z));
            double h = 3 + Rand.u(salt + 2, i) * 6;
            Rocks.addColumn(s, "rock", x, z, gy - 1, gy + h, 1.9 + Rand.u(salt + 3, i) * 0.7, 1.2, salt + 10 + i, 0);
            int k = 1 + (int) (Rand.u(salt + 4, i) * 3);
            for (int j = 0; j < k; j++) {
                double ta = Rand.u(salt + 5, i * 7 + j) * Math.PI * 2, tilt = 0.15 + Rand.u(salt + 6, i * 7 + j) * 0.45;
                double L = 3 + Rand.u(salt + 7, i * 7 + j) * 4 - j;
                double[] p0 = {x + Math.cos(ta) * 0.6, gy + h - 0.5, z + Math.sin(ta) * 0.6};
                double[] p1 = {p0[0] + Math.cos(ta) * Math.sin(tilt) * L, p0[1] + Math.cos(tilt) * L, p0[2] + Math.sin(ta) * Math.sin(tilt) * L};
                double rr = 0.9 + 0.25 * (L - 2);
                s.add("crystal", Forms.crystal(p0, p1, rr, 0.6, ta), new double[]{Math.min(p0[0], p1[0]) - 3, p0[1] - 2, Math.min(p0[2], p1[2]) - 3,
                        Math.max(p0[0], p1[0]) + 3, p1[1] + 2, Math.max(p0[2], p1[2]) + 3}, 0);
                if (L > 4) plan.set((int) Math.floor((p0[0] + p1[0]) / 2), (int) Math.floor((p0[1] + p1[1]) / 2),
                        (int) Math.floor((p0[2] + p1[2]) / 2), BlockSpec.of("SEA_LANTERN"));
            }
        }
        Mat[] rock = {Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE"), Mat.of("POLISHED_BLACKSTONE"), Mat.of("TUFF")};
        Skin skin = c -> {
            if (c.part.equals("crystal")) return c.depth > 0.6 ? Mat.of("SEA_LANTERN", null, null, null)
                    : Mat.of(c.ny < -0.3 ? "PRISMARINE" : "CYAN_STAINED_GLASS", null, null, null);
            return Skin.ramp(rock, Skin.light(c, Rand.patch(salt + 20, c.x, c.y, c.z, 2)));
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), foot - 2));
    }

    // ------------------------------------------------------------------ wings

    /** Signed distance to a 2D polygon (negative inside). */
    static double poly(double[][] p, double x, double y) {
        double d = Double.MAX_VALUE;
        boolean in = false;
        for (int i = 0, j = p.length - 1; i < p.length; j = i++) {
            double ax = p[j][0], ay = p[j][1], bx = p[i][0], by = p[i][1];
            double ex = bx - ax, ey = by - ay, wx = x - ax, wy = y - ay;
            double t = Math.max(0, Math.min(1, (wx * ex + wy * ey) / (ex * ex + ey * ey)));
            double dx = wx - ex * t, dy = wy - ey * t;
            d = Math.min(d, dx * dx + dy * dy);
            if ((ay > y) != (by > y) && x < ax + (y - ay) / (by - ay) * (bx - ax)) in = !in;
        }
        return (in ? -1 : 1) * Math.sqrt(d);
    }

    /** Wing set back with the dihedral: u offset of a point on a wing at span w. */
    static double back(double w) {
        return -Math.abs(w) * Math.tan(DIHEDRAL) - 0.004 * w * w;
    }

    /**
     * The four wings as extruded membranes (1.6 thick) in the w-v plane, set back by the dihedral, each rounded off by
     * 0.8; the eyespots bulge one block forward. Hind wings sit 1.2 behind the fore wings.
     */
    private static void wings(Sculpture s, Frame f) {
        for (int side = -1; side <= 1; side += 2) {
            int sd = side;
            for (int k = 0; k < 2; k++) {
                double[][] outline = k == 0 ? FORE : HIND;
                double du = k == 0 ? 0 : -1.2;
                Sdf wing = (u, v, w) -> {
                    double ww = w * sd;
                    if (ww < 0.4) return 9;
                    double d2 = poly(outline, ww, v) + 0.8;
                    double du0 = u - (back(ww) + du);
                    return Math.max(d2, Math.abs(du0) - 0.8);
                };
                s.add("wing", f.wrap(wing), f.bounds(-6, k == 0 ? 1 : -23, side > 0 ? 0 : -27, 2, k == 0 ? 25 : 6, side > 0 ? 27 : 0), 0);
                double[] e = k == 0 ? EYE_F : EYE_H;
                double eu = back(e[0]) + du + 0.9;
                double ew = e[0] * side, ev = e[1], er = e[2];
                Sdf eye = (u, v, w) -> Math.max(Math.hypot(w - ew, v - ev) - er, Math.abs(u - eu) - 0.6);
                s.add("eyespot", f.wrap(eye), f.bounds(eu - 2, ev - er - 1, ew - er - 1, eu + 2, ev + er + 1, ew + er + 1), 0);
            }
        }
    }

    // ------------------------------------------------------------------ body

    /** Thorax, head, abdomen, fur collar, eyes, antennae, legs. */
    private static void body(Sculpture s, Frame f, long salt) {
        // thorax: a furry ball; abdomen: four segments down and back onto the tower top; head forward and up
        add(s, f, "fur", Sdfs.lumps(Sdfs.ellipsoid(0.6, 5.4, 0, 2.6, 2.9, 2.5), salt + 1, 0.6, 1.6), -3, 1.5, -4, 4, 9.5, 4, 0);
        add(s, f, "fur", Sdfs.lumps(Forms.torus(new double[]{0.9, 7.2, 0}, new double[]{0.35, 0.94, 0}, 2.0, 1.0), salt + 2, 0.7, 1.2),
                -3, 4.5, -4, 4.5, 10, 4, 0.6);
        double[][] seg = {{-0.8, 3.0, 2.2}, {-1.6, 1.6, 2.0}, {-2.3, 0.4, 1.7}, {-2.9, -0.6, 1.3}};
        for (int i = 0; i < seg.length; i++) {
            double[] q = seg[i];
            add(s, f, "abdomen" + (i % 2), Sdfs.ellipsoid(q[0], q[1], 0, q[2] * 0.8, q[2] * 0.75, q[2]), q[0] - 3, q[1] - 3, -3, q[0] + 3, q[1] + 3, 3, 0.5);
        }
        add(s, f, "head", Sdfs.ellipsoid(2.2, 8.6, 0, 1.7, 1.8, 1.9), -0.5, 6, -3, 5, 11.5, 3, 0.7);
        for (int side = -1; side <= 1; side += 2) {
            add(s, f, "eye", Sdfs.sphere(3.3, 8.9, side * 1.45, 1.05), 1.5, 7, side * 1.45 - 2, 5.5, 11, side * 1.45 + 2, 0);
            // antenna: an arc up and out from the top of the head
            double[][] pts = {{2.4, 10.0, side * 0.7}, {2.9, 12.6, side * 1.8}, {3.3, 15.2, side * 3.5}, {3.4, 17.6, side * 5.6}};
            StatueKit.Sweep ant = new StatueKit.Sweep(pts, 8, StatueKit.v(1, 0, 0), 0.6, t -> 0.55, 2);
            s.add("antenna", f.wrap(ant), f.bounds(ant.box[0], ant.box[1], ant.box[2], ant.box[3], ant.box[4], ant.box[5]), 0);
            // six legs: from the thorax out and down to the cornice, knee raised
            double[][][] legs = {
                    {{1.6, 4.0, side * 1.4}, {3.2, 3.4, side * 2.4}, {3.5, 0.5, side * 2.0}},
                    {{0.4, 3.6, side * 1.8}, {1.2, 3.6, side * 3.6}, {0.9, 0.5, side * 3.5}},
                    {{-0.8, 3.4, side * 1.7}, {-1.8, 3.4, side * 3.4}, {-2.4, 0.5, side * 3.4}}};
            for (double[][] leg : legs) {
                StatueKit.Sweep l = new StatueKit.Sweep(leg, 6, StatueKit.v(0, 1, 0), 0.7, t -> 0.62 - 0.05 * t, 2);
                s.add("leg", f.wrap(l), f.bounds(l.box[0], l.box[1], l.box[2], l.box[3], l.box[4], l.box[5]), 0);
                double[] tip = leg[2];
                add(s, f, "claw", Sdfs.capsule(tip[0], tip[1], tip[2], tip[0] + Math.signum(tip[0]) * 0.6, tip[1] - 1.3, tip[2] + Math.signum(tip[2]) * 0.5, 0.45),
                        tip[0] - 2, tip[1] - 3, tip[2] - 2, tip[0] + 2, tip[1] + 1, tip[2] + 2, 0);
            }
        }
    }

    private static void add(Sculpture s, Frame f, String part, Sdf sdf, double u0, double v0, double w0, double u1, double v1, double w1,
                            double blend) {
        s.add(part, f.wrap(sdf), f.bounds(u0, v0, w0, u1, v1, w1), blend);
    }

    // ------------------------------------------------------------------ skin

    private static Mat pick(Skin.Cell c, Frame f, long salt) {
        double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
        double u = l[0], v = l[1], w = l[2];
        switch (c.part) {
            case "eyespot", "wing" -> {
                double aw = Math.abs(w);
                boolean fore = poly(FORE, aw, v) < poly(HIND, aw, v) || v > 5;
                double[] e = fore ? EYE_F : EYE_H;
                double er = Math.hypot(aw - e[0], v - e[1]);
                if (er < e[2]) {
                    if (er < e[2] * 0.33) return Mat.of("PEARLESCENT_FROGLIGHT", null, null, null);
                    if (er < e[2] - 0.95) return Mat.of("SEA_LANTERN", null, null, null);
                    return Mat.of("DEEPSLATE_TILES", null, null, null);
                }
                if (c.part.equals("eyespot")) return Mat.of("DEEPSLATE_TILES", null, null, null);
                double[][] outline = fore ? FORE : HIND;
                double edge = -poly(outline, aw, v);           // distance inside the outline
                double[] root = fore ? FORE_ROOT : HIND_ROOT;
                double rr = Math.hypot(aw - root[0], v - root[1]);
                if (edge < 1.1 && rr > 3) return Mat.of(edge < 0.45 ? "AMETHYST_BLOCK" : "PURPLE_TERRACOTTA", null, null, null);
                if (rr < 2.6) return Mat.of("TUFF", null, null, null);
                // veins: rays from the root
                double ang = Math.atan2(v - root[1], aw - root[0]);
                int nv = 6;
                double a0 = fore ? -0.35 : -1.75, a1 = fore ? 1.35 : 0.6;
                for (int i = 0; i < nv; i++) {
                    double va = a0 + (a1 - a0) * (i + 0.5) / nv;
                    if (Math.abs(Math.IEEEremainder(ang - va, Math.PI * 2)) * rr < 0.55 && rr < 15) {
                        return Mat.of(i % 2 == 0 ? "TUFF_BRICKS" : "POLISHED_TUFF", null, null, null);
                    }
                }
                double p = Rand.patch(salt + 3, aw, v, 0, 3.6) + 0.25 * Rand.patch(salt + 4, aw, v, 0, 1.3);
                return p > 0.35 ? MEMBRANE[2] : p > -0.15 ? MEMBRANE[0] : MEMBRANE[1];
            }
            case "fur" -> {
                double p = Rand.patch(salt + 5, c.x, c.y, c.z, 1.4);
                return Skin.ramp(FUR, Skin.light(c, p) + 0.1);
            }
            case "abdomen0" -> {
                return Mat.of(c.ny > 0.4 ? "POLISHED_DIORITE" : "DIORITE");
            }
            case "abdomen1" -> {
                return Mat.of(c.ny > 0.6 ? "POLISHED_TUFF" : "TUFF");
            }
            case "head" -> {
                return Skin.ramp(FUR, Skin.light(c, Rand.patch(salt + 6, c.x, c.y, c.z, 1.2)));
            }
            case "eye" -> {
                return c.depth < 0.5 ? Mat.of("CYAN_STAINED_GLASS", null, null, null) : Mat.of("SEA_LANTERN", null, null, null);
            }
            case "antenna" -> {
                return Mat.of("POLISHED_DEEPSLATE");
            }
            case "leg" -> {
                return Mat.of(Rand.u(salt + 7, c.x, c.y, c.z) > 0.5 ? "POLISHED_DEEPSLATE" : "COBBLED_DEEPSLATE");
            }
            case "claw" -> {
                return Mat.of("POLISHED_BLACKSTONE");
            }
            default -> {
                return Mat.of("DEEPSLATE");
            }
        }
    }

    // ------------------------------------------------------------------ details

    /**
     * Feather barbs on the antennae (chains sticking out either side every block or so), the eye glass, hidden lights
     * under the wings (light 12), and the tips of the forewing fringe in purpur steps.
     */
    private static void details(BlockPlan plan, Voxelizer.Result vox, Frame f, long salt) {
        for (int side = -1; side <= 1; side += 2) {
            for (double t = 0.35; t <= 0.95; t += 0.12) {
                double v = 10 + t * 7.6, w = side * (0.7 + t * t * 4.9), u = 2.4 + t * 1.0;
                for (int k = -1; k <= 1; k += 2) {
                    double[] p = f.world(u, v + 0.3, w + k * 0.9);
                    int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
                    if (!vox.solid(x, y, z) && plan.get(x, y, z) == null) plan.set(x, y, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
                }
            }
        }
        // hidden lights behind each wing (the membranes glow from below at night)
        for (int side = -1; side <= 1; side += 2) {
            for (double[] q : new double[][]{{9, 11}, {15, 14}, {8, -3}, {4, 7}}) {
                double[] p = f.world(back(q[0]) - 1.8, q[1], side * q[0]);
                int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
                if (!vox.solid(x, y, z) && plan.get(x, y, z) == null) plan.set(x, y, z, BlockSpec.of("LIGHT", "level=12,waterlogged=false"));
            }
        }
    }

    // ------------------------------------------------------------------ floor

    /** Sculk blots and tuff round the tower foot, a miners' soul lantern on either side. */
    private static void floor(BlockPlan plan, Ground g, int cx, int cz, int foot, long salt) {
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 22; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < 9.5 || r > 22) continue;
                int x = cx + dx, z = cz + dz, y = g.top(x, z);
                if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) continue;
                double p = Rand.patch(salt, x, 0, z, 3.0) - (r - 9.5) / 18.0;
                if (p > 0.25) plan.set(x, y, z, BlockSpec.of("SCULK"));
                else if (p > 0.05) plan.set(x, y, z, BlockSpec.of(Rand.u(salt + 1, x, z) > 0.5 ? "TUFF" : "COBBLED_DEEPSLATE"));
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            int x = cx + s * 11, z = cz + s * 11, y = g.top(x, z);
            if (plan.get(x, y + 1, z) != null) continue;
            plan.set(x, y + 1, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
            plan.set(x, y + 2, z, BlockSpec.of("SOUL_LANTERN"));
        }
    }

    // ------------------------------------------------------------------ anchors

    static double[] target(Frame f) {
        return f.world(0, 8, 0);
    }

    private static void anchors(BlockPlan plan, Ground g, Frame f) {
        double[] t = target(f);
        StatueKit.anchor(plan, g, "view1", -70, 41, -985, t);
        StatueKit.anchor(plan, g, "view2", 81, Double.NaN, -1111, t);
        StatueKit.anchor(plan, g, "view3", -76, 75, -940, t);
        // the drawing view: straight in front (u), a little below the moth (pitch −8), 65 away
        double[] d = f.world(80 / SCALE, 0, 0);
        double dy = Math.max(g.top((int) Math.floor(d[0]), (int) Math.floor(d[2])) + 1.5, t[1] - 11 - 1.62);
        StatueKit.anchor(plan, g, "drawing", d[0], dy, d[2], f.world(0, 4, 0));
        double[] ef = f.world(back(EYE_F[0]) + 9, EYE_F[1], EYE_F[0] + 4);
        StatueKit.anchor(plan, g, "close_a", ef[0], ef[1] - 1.62, ef[2], f.world(back(EYE_F[0]), EYE_F[1], EYE_F[0]));
        double[] hd = f.world(10, 11, 3);
        StatueKit.anchor(plan, g, "close_b", hd[0], hd[1] - 1.62, hd[2], f.world(2.5, 10, 0));
        double[] ft = f.world(9, 1, 6);
        StatueKit.anchor(plan, g, "close_c", ft[0], ft[1] - 1.62, ft[2], f.world(3, 1, 2));
        double[] tw = f.world(26, -20, 8);
        StatueKit.anchor(plan, g, "close_d", tw[0], Math.max(tw[1] - 1.62, g.top((int) Math.floor(tw[0]), (int) Math.floor(tw[2])) + 1), tw[2],
                f.world(0, -18, 0));
    }
}
