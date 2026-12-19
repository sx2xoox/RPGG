package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cathedral;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.SkyBridges;
import gg.resona.zone.build.statues.StatueKit;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 세르반의 대성당 (Serban's Cathedral), the Fallen Belfry's boss arena (docs/WORLD.md §3.8): the ruined nave of the
 * great cathedral on its island, taken over by the Order of Silence.
 *
 * <p>The nave runs west → east (facade toward the arrival from the south-west, apse toward Velkar's spire): 56 long, 24
 * wide inside, walls 22 high with ragged tops. A stepped pointed portal under a rose window of violet and magenta glass,
 * corner turrets with pinnacles; seven bays a side of lancets between stepped buttresses, and outside them free piers
 * that throw flying buttresses onto the walls; clustered piers down both aisles (some snapped, their drums on the
 * floor) leave the middle open for the fight; three transverse ribs still span the nave. The Order's additions: a violet
 * runner down the aisle, violet banners on every standing pier and between the windows, Archbishop Serban's dais in the
 * apse (blackstone steps veined with gold, crying obsidian, soul lanterns), hidden light behind the glass.
 *
 * <p>Also here: the chain bridge from rubble_b onto the island's south-west rim, the walk from it past (never inside)
 * the Hushing Gargoyle's r 32 to the porch, and the west terrace — a balustraded overlook on the rim that sees the
 * gargoyle side-on against the sunset (statue view V2).
 */
public final class SerbansCathedral implements SitePlanner {

    public static final String SITE = "serbans_cathedral";
    public static final int VERSION = 2;
    static final String ISLE = "cathedral";
    static final double[] GARGOYLE = {1400.5, -1909.5};
    static final double STATUE_CLEAR = 32.5;

    static final int L = 56, W = 12, H = 22, BAY = 7;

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
        return 15;
    }

    static boolean statueClear(int x, int z) {
        return Math.hypot(x + 0.5 - GARGOYLE[0], z + 0.5 - GARGOYLE[1]) < STATUE_CLEAR;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        Sky sky = new Sky(ctx.model);
        long salt = ctx.seed ^ 0x5E4B;
        int cx = ctx.cx(), cz = ctx.cz();
        // floor: the median island top under the nave, plus one
        int[] tops = new int[64];
        int n = 0;
        for (int a = 0; a <= L; a += 8) {
            for (int s = -W; s <= W; s += 6) {
                int t = sky.top(cx - L / 2 + a, cz + s);
                if (t != Sky.NONE && n < tops.length) tops[n++] = t;
            }
        }
        java.util.Arrays.sort(tops, 0, n);
        int fy = tops[n / 2] + 1;

        Cathedral.Axis ax = new Cathedral.Axis(cx - L / 2, cz, Dir.EAST);
        Cathedral.Style st = new Cathedral.Style(Cathedral.BELFRY.wall(), Cathedral.BELFRY.foot(), Cathedral.BELFRY.cracked(),
                Cathedral.BELFRY.trim(), Cathedral.BELFRY.dress(), Cathedral.BELFRY.pier(), Cathedral.BELFRY.floor(),
                Mat.of("POLISHED_BLACKSTONE_BRICKS"), Cathedral.CULT.glass(), Cathedral.BELFRY.finial(), "IRON_BARS");
        Cathedral.Nave nave = new Cathedral.Nave();
        nave.axis = ax;
        nave.floorY = fy;
        nave.length = L;
        nave.halfW = W;
        nave.height = H;
        nave.bay = BAY;
        nave.ruin = 0.35;
        nave.roseR = 6.5;
        nave.roseGlow = false;
        nave.portalW = 7;
        nave.portalH = 11;
        nave.ribsAt = new int[]{2, 3, 6};
        nave.style = st;
        nave.salt = salt + 1;
        nave.keepOut = SerbansCathedral::statueClear;
        Cathedral.NaveBuilt built = Cathedral.nave(plan, g, nave);

        flyers(plan, g, ax, fy, st, salt + 10);
        order(plan, ax, fy, st, salt + 20);
        for (int[] l : built.lights()) plan.setIfAbsent(l[0], l[1], l[2], BlockSpec.of("LIGHT", "level=11,waterlogged=false"));
        // light behind the rose window, inside the nave
        plan.set(ax.x(1, 0), fy + 11 + 7, ax.z(1, 0), BlockSpec.of("LIGHT", "level=13,waterlogged=false"));

        // the way in: chain bridge from rubble_b, the walk to the porch round the gargoyle
        Links.Built in = Links.link(plan, sky, g, "rubble_b", ISLE, "chain", 3, 3, salt + 30);
        SkyBridges.Span last = in.spans().get(in.spans().size() - 1);
        double[] foot = last.b;
        double px = ax.x(-5, 0) + 0.5, pz = ax.z(-5, 0) + 0.5;
        double[] via = around(foot[0], foot[2], px, pz);
        LastLanding.path(plan, g, sky, new double[]{foot[0], foot[2], via[0], via[1], px, pz}, 3.5, salt + 31);
        LastLanding.path(plan, g, sky, new double[]{px, pz, px - 6, pz + 14, 1361, -1953}, 2.5, salt + 32);
        int[] terrace = terrace(plan, g, sky, st, salt + 40);
        stripStatueRing(plan);

        // anchors: boss on the dais front, entry at the portal, views
        int ba = L + 3;                                              // on the top step of the dais
        plan.anchor(new BlockPlan.Anchor("boss", ax.x(ba, 0) + 0.5, fy + 4, ax.z(ba, 0) + 0.5, Dir.WEST.yaw(), 0));
        plan.anchor(new BlockPlan.Anchor("entry", ax.x(3, 0) + 0.5, fy + 1, ax.z(3, 0) + 0.5, Dir.EAST.yaw(), 0));
        plan.anchor(new BlockPlan.Anchor("nave", ax.x(L / 2, 0) + 0.5, fy + 1, ax.z(L / 2, 0) + 0.5, Dir.EAST.yaw(), -10));
        plan.anchor(new BlockPlan.Anchor("porch", px, fy + 1, pz, Dir.EAST.yaw(), -20));
        double vx = ax.x(-40, 0) - 20, vz = ax.z(-40, 0) + 46;
        plan.anchor(new BlockPlan.Anchor("view", foot[0], foot[1], foot[2], StatueKit.yaw(foot[0], foot[2], ax.x(L / 2, 0), ax.z(L / 2, 0)),
                StatueKit.pitch(foot[0], foot[1] + 1.62, foot[2], ax.x(L / 2, 0), fy + 16, ax.z(L / 2, 0))));
        double mx = (last.a[0] + last.b[0]) / 2, mz = (last.a[2] + last.b[2]) / 2;
        plan.anchor(new BlockPlan.Anchor("view_bridge", mx, (last.a[1] + last.b[1]) / 2 + 1, mz, StatueKit.yaw(mx, mz, ax.x(L / 2, 0), ax.z(L / 2, 0)), -4));
        plan.anchor(new BlockPlan.Anchor("terrace", terrace[0] + 0.5, terrace[1], terrace[2] + 0.5,
                StatueKit.yaw(terrace[0] + 0.5, terrace[2] + 0.5, GARGOYLE[0], GARGOYLE[1]), -14));
        plan.anchor(new BlockPlan.Anchor("view_apse", ax.x(L + W + 30, 18) + 0.5, fy + 2, ax.z(L + W + 30, 18) + 0.5,
                StatueKit.yaw(ax.x(L + W + 30, 18), ax.z(L + W + 30, 18), ax.x(L / 2, 0), ax.z(L / 2, 0)), -12));
        return plan;
    }

    /** A waypoint pushing a straight walk out of the gargoyle's ring (r 36) when it would cut through. */
    static double[] around(double ax0, double az0, double bx, double bz) {
        double dx = bx - ax0, dz = bz - az0, l2 = dx * dx + dz * dz;
        double t = Math.max(0, Math.min(1, ((GARGOYLE[0] - ax0) * dx + (GARGOYLE[1] - az0) * dz) / l2));
        double qx = ax0 + dx * t, qz = az0 + dz * t;
        double d = Math.hypot(qx - GARGOYLE[0], qz - GARGOYLE[1]);
        if (d >= 37) return new double[]{(ax0 + bx) / 2, (az0 + bz) / 2};
        double ox = (qx - GARGOYLE[0]) / Math.max(0.01, d), oz = (qz - GARGOYLE[1]) / Math.max(0.01, d);
        if (d < 0.01) {
            ox = -dz / Math.sqrt(l2);
            oz = dx / Math.sqrt(l2);
        }
        return new double[]{GARGOYLE[0] + ox * 40, GARGOYLE[1] + oz * 40};
    }

    /** Nothing of this plan inside the statue's ring (walks and bridges included). */
    private static void stripStatueRing(BlockPlan plan) {
        for (long k : new java.util.ArrayList<>(plan.cells().keySet())) {
            if (statueClear(BlockPlan.keyX(k), BlockPlan.keyZ(k))) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        }
    }

    /** Free piers 7 out from each side wall at every bay, flying buttresses from their tops to the wall heads. */
    private static void flyers(BlockPlan plan, Ground g, Cathedral.Axis ax, int fy, Cathedral.Style st, long salt) {
        for (int a = BAY; a < L; a += BAY) {
            for (int sd = -1; sd <= 1; sd += 2) {
                if (Rand.u(salt, a, sd) < 0.18) continue;          // a pier that fell
                int ps = sd * (W + 7);
                int x = ax.x(a, ps), z = ax.z(a, ps);
                int gt = g.top(x, z);
                if (gt < fy - 12) continue;                          // off the island
                int top = fy + (int) (H * 0.62);
                for (int y = Math.min(gt, fy) - 1; y <= top; y++) {
                    for (int k = 0; k <= 1; k++) {
                        int bx = ax.x(a + k, ps), bz = ax.z(a + k, ps);
                        plan.set(bx, y, bz, Cathedral.stone(st, bx, y, bz, fy, salt + 1).block());
                    }
                }
                Cathedral.pinnacle(plan, x, top + 1, z, 3, st);
                plan.set(ax.x(a + 1, ps), top + 1, ax.z(a + 1, ps), st.trim().slab(false));
                int wx = ax.x(a, sd * (W + 1)), wz = ax.z(a, sd * (W + 1));
                Cathedral.flyer(plan, ax.x(a, ps - sd), top - 1, ax.z(a, ps - sd), wx, fy + H - 3, wz, st);
            }
        }
    }

    /**
     * The Order's furnishings: a violet runner down the aisle (torn in places), violet banners on the piers and walls,
     * Serban's dais in the apse with gilded blackstone steps, crying obsidian, a lectern of silence and soul lanterns,
     * candles along the dais.
     */
    private static void order(BlockPlan plan, Cathedral.Axis ax, int fy, Cathedral.Style st, long salt) {
        for (int a = 2; a <= L + 2; a++) {
            for (int s = -1; s <= 1; s++) {
                int x = ax.x(a, s), z = ax.z(a, s);
                if (Rand.patch(salt, x, z, 2.0) < -0.45) continue;
                if (plan.get(x, fy + 1, z) == null || plan.get(x, fy + 1, z).isAir()) plan.set(x, fy + 1, z, BlockSpec.of("PURPLE_CARPET"));
            }
        }
        // banners on the inner face of the side walls between windows, and on standing piers
        int ps = Math.max(3, W - 4);
        for (int a = BAY; a < L; a += BAY) {
            for (int sd = -1; sd <= 1; sd += 2) {
                Dir in = sd > 0 ? ax.side().opposite() : ax.side();
                int wx = ax.x(a, sd * (W - 1)), wz = ax.z(a, sd * (W - 1));
                for (int y = fy + 9; y >= fy + 8; y--) plan.set(wx, y, wz, BlockSpec.AIR);
                plan.set(wx, fy + 9, wz, BlockSpec.of(BelfryKit.CULT + "_WALL_BANNER", "facing=" + in.id()));
                int px = ax.x(a, sd * ps) + in.dx * 2, pz = ax.z(a, sd * ps) + in.dz * 2;
                BlockSpec pier = plan.get(ax.x(a, sd * ps), fy + 12, ax.z(a, sd * ps));
                if (pier != null && !pier.isAir()) plan.set(px, fy + 10, pz, BlockSpec.of(BelfryKit.CULT + "_WALL_BANNER", "facing=" + in.id()));
            }
        }
        // the dais: three steps of blackstone in the apse
        Mat step = Mat.of("POLISHED_BLACKSTONE_BRICKS"), top = Mat.of("POLISHED_BLACKSTONE");
        for (int k = 0; k < 3; k++) {
            int r = 9 - k * 2;
            for (int a = L - 2 + k * 2; a <= L + W - 2; a++) {
                for (int s = -r; s <= r; s++) {
                    if (Math.hypot(a - L, s) > W - 1.5 - k * 0.5 && a > L) continue;
                    int x = ax.x(a, s), z = ax.z(a, s);
                    int y = fy + 1 + k;
                    boolean edge = a == L - 2 + k * 2 || Math.abs(s) == r;
                    BlockSpec b;
                    if (edge && a == L - 2 + k * 2 && Math.abs(s) < r) b = step.stairs(Dir.WEST, false);
                    else if (k == 2 && Math.abs(s) <= 1) b = BlockSpec.of(Math.floorMod(a, 3) == 0 ? "GILDED_BLACKSTONE" : "POLISHED_BLACKSTONE_BRICKS");
                    else b = (Rand.patch(salt + 1, x, z, 1.8) > 0.45 ? Mat.of("GILDED_BLACKSTONE") : k == 2 ? top : step).block();
                    plan.set(x, y, z, b);
                }
            }
        }
        // the throne-lectern of silence: crying obsidian block, lectern, soul lanterns on blackstone posts, candles
        int ta = L + W - 4, ty = fy + 4;
        plan.set(ax.x(ta, 0), ty, ax.z(ta, 0), BlockSpec.of("CRYING_OBSIDIAN"));
        plan.set(ax.x(ta, 0), ty + 1, ax.z(ta, 0), BlockSpec.of("CRYING_OBSIDIAN"));
        plan.set(ax.x(ta, 0), ty + 2, ax.z(ta, 0), BlockSpec.of("CHISELED_POLISHED_BLACKSTONE"));
        plan.set(ax.x(ta - 1, -1), ty, ax.z(ta - 1, -1), Mat.of("POLISHED_BLACKSTONE").stairs(Dir.EAST, true));
        plan.set(ax.x(ta - 1, 1), ty, ax.z(ta - 1, 1), Mat.of("POLISHED_BLACKSTONE").stairs(Dir.EAST, true));
        plan.set(ax.x(ta - 3, 0), ty, ax.z(ta - 3, 0), BlockSpec.of("LECTERN", "facing=west,has_book=false,powered=false"));
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int a : new int[]{L - 1, L + 4}) {
                int x = ax.x(a, sd * 6), z = ax.z(a, sd * 6);
                int y = fy + 1 + (a >= L ? (a >= L + 2 ? 2 : 1) : 0);
                plan.set(x, y + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
                plan.set(x, y + 2, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
                plan.set(x, y + 3, z, BlockSpec.of("SOUL_LANTERN", "hanging=false,waterlogged=false"));
            }
            for (int k = 0; k < 4; k++) {
                int x = ax.x(L + k, sd * 3), z = ax.z(L + k, sd * 3);
                int y = fy + 4;
                plan.setIfAbsent(x, y, z, BlockSpec.of("PURPLE_CANDLE", "candles=" + (1 + k % 3) + ",lit=true,waterlogged=false"));
            }
        }
        // standing banners in pairs down the aisle edge
        for (int a = 4; a < L - 4; a += BAY) {
            for (int sd = -1; sd <= 1; sd += 2) {
                int x = ax.x(a + 3, sd * 3), z = ax.z(a + 3, sd * 3);
                plan.set(x, fy + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
                plan.set(x, fy + 2, z, BlockSpec.of(BelfryKit.CULT + "_BANNER", "rotation=" + (sd > 0 ? 8 : 0)));
            }
        }
    }

    /**
     * The west terrace: a half-round platform on the rim with a tuff balustrade (wall posts and slabs), a bench and two
     * lanterns, where the gargoyle stands side-on against the sky. Returns {x, feetY, z} of the viewing spot.
     */
    private static int[] terrace(BlockPlan plan, Ground g, Sky sky, Cathedral.Style st, long salt) {
        // on the bearing 231 from the gargoyle, as far out as the island allows (≈ 62)
        double bx = Math.cos(Math.toRadians(231)), bz = Math.sin(Math.toRadians(231));
        int tx = 0, tz = 0, ty = Sky.NONE;
        for (double d = 70; d >= 50; d -= 1) {
            int x = (int) Math.floor(GARGOYLE[0] + bx * d), z = (int) Math.floor(GARGOYLE[1] + bz * d);
            boolean ok = true;
            for (int k = 0; k < 8 && ok; k++) {
                double a = k * Math.PI / 4;
                if (sky.top((int) Math.floor(x + Math.cos(a) * 5), (int) Math.floor(z + Math.sin(a) * 5)) == Sky.NONE) ok = false;
            }
            if (ok) {
                tx = x;
                tz = z;
                ty = sky.top(x, z);
                break;
            }
        }
        if (ty == Sky.NONE) return new int[]{(int) GARGOYLE[0], 230, (int) GARGOYLE[1]};
        int fy = ty;
        Dir out = Dir.of(bx, bz);                                     // toward the rim (away from the gargoyle)
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 5.2) continue;
                int x = tx + dx, z = tz + dz, t = sky.top(x, z);
                if (t == Sky.NONE) continue;
                for (int y = Math.min(t, fy) - 2; y < fy; y++) plan.set(x, y, z, st.foot().block());
                plan.set(x, fy, z, (r < 1.6 ? st.floor()[2] : Math.floorMod(dx + dz, 2) == 0 ? st.floor()[0] : st.floor()[1]).block());
                for (int y = fy + 1; y <= fy + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                // balustrade on the outer half
                if (r > 4.3 && (dx * bx + dz * bz) > -0.5) {
                    boolean post = Math.floorMod(dx * 3 + dz * 5, 4) == 0;
                    plan.set(x, fy + 1, z, post ? BlockSpec.of("POLISHED_TUFF_WALL") : BlockSpec.of("TUFF_BRICK_WALL"));
                    if (post) plan.set(x, fy + 2, z, st.trim().slab(false));
                }
            }
        }
        Dir along = out.cw(1);
        Props.bench(plan, tx - out.dx * 2 - along.dx, fy + 1, tz - out.dz * 2 - along.dz, out, along, 3, BelfryKit.WOOD);
        for (int sd = -1; sd <= 1; sd += 2) {
            int x = tx + along.dx * sd * 4, z = tz + along.dz * sd * 4;
            plan.set(x, fy + 1, z, BlockSpec.of("POLISHED_TUFF_WALL"));
            plan.set(x, fy + 2, z, BlockSpec.of("LANTERN", "hanging=false,waterlogged=false"));
        }
        return new int[]{tx, fy + 1, tz};
    }
}
