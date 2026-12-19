package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Arches;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Cathedral;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.statues.StatueKit;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 부서진 성가대석 (The Broken Choir), the second waystone of the Fallen Belfry (docs/WORLD.md §3.8): the roofless choir
 * of a fallen church on its island above the clouds (top ≈ 205).
 *
 * <p>The choir runs west → east (portal toward the bridge up from Last Landing, apse toward the crown shard): a
 * stepped pointed portal under a broken rose window, side walls with ragged tops and stepped buttresses, a round apse
 * of tall glass slits, two transverse ribs still arching over the open sky. The waystone stands where the altar stood,
 * in the middle of the floor, with the tile pattern carried round it. Dark-oak choir stalls with canopies line both
 * side walls; on the north side the organ — a dark-oak case on a stone loft with its rank of iron pipes leaning out
 * over the choir through the collapsed wall behind it, two fallen pipes across the floor. A breach in the south wall by
 * the apse lets the walk out toward the crown shard bridge.
 *
 * <p>Outside: Lupo the smuggler's lean-to against the north wall (crates, barrels, a ledger lectern) and his patched
 * sky skiff moored on the north rim; the old graves in the south garth with candles; wind-bent trees, fallen
 * pinnacles and rubble on the island, pale moss off the rim. Also built here: the broken stone bridge from chain_steps
 * (and the walk across that islet), and the stone bridge on to crown_shard.
 */
public final class BrokenChoir implements SitePlanner {

    public static final String SITE = "broken_choir";
    public static final int VERSION = 1;
    static final String ISLE = "broken_choir";

    /** Choir: length to the apse, half width (wall line), wall height, bay; the waystone sits at a = SHRINE_A. */
    static final int L = 30, W = 13, H = 18, BAY = 6, SHRINE_A = 15;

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

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        Sky sky = new Sky(ctx.model);
        long salt = ctx.seed ^ 0xC401;
        int[] way = ctx.waystone("belfry_broken_choir");
        if (way == null) way = new int[]{ctx.cx(), ctx.cz()};
        final int[] w = way;
        int fy = sky.top(w[0], w[1]);

        // bridges first: the rest keeps off the decks
        Links.Built in = Links.link(plan, sky, g, "chain_steps", ISLE, "stone", 4, 3, salt + 1);
        Links.Built out = Links.link(plan, sky, g, ISLE, "crown_shard", "stone", 4, 3, salt + 2);
        double[] footW = in.spans().get(in.spans().size() - 1).b, footE = out.spans().get(0).a;

        Cathedral.Axis ax = new Cathedral.Axis(w[0] - SHRINE_A, w[1], Dir.EAST);
        Cathedral.Style st = Cathedral.BELFRY;
        Cathedral.Nave nave = new Cathedral.Nave();
        nave.axis = ax;
        nave.floorY = fy;
        nave.length = L;
        nave.halfW = W;
        nave.height = H;
        nave.bay = BAY;
        nave.ruin = 0.5;
        nave.roseR = 5.5;
        nave.portalW = 5;
        nave.portalH = 9;
        nave.piers = false;
        nave.ribsAt = new int[]{1, 4};
        nave.style = st;
        nave.salt = salt + 3;
        nave.keepOut = (x, z) -> BelfryKit.nearShrine(w, x, z);
        Cathedral.NaveBuilt built = Cathedral.nave(plan, g, nave);
        for (int[] l : built.lights()) plan.setIfAbsent(l[0], l[1], l[2], BlockSpec.of("LIGHT", "level=10,waterlogged=false"));

        floorRound(plan, sky, ax, w, fy, st, salt + 4);
        stalls(plan, ax, w, fy, salt + 5);
        double[] organ = organ(plan, ax, fy, st, salt + 6);
        double[] breach = breach(plan, ax, fy, st, salt + 7);
        double[] lupo = lupo(plan, g, sky, ax, fy, salt + 8);
        graves(plan, g, sky, ax, salt + 9);
        islandDressing(plan, g, sky, sky.isle(ISLE), salt + 10);
        java.util.List<Sky.Isle> up = sky.route("last_landing", "chain_steps");
        BelfryKit.passIsle(plan, g, sky, sky.isle("chain_steps"), up.get(up.size() - 2), 3, in.spans().get(0).a, salt + 11);

        // walks: west bridge → portal, breach → east bridge, round the north side to Lupo
        double px = built.doorX() + 0.5, pz = built.doorZ() + 0.5;
        LastLanding.path(plan, g, sky, new double[]{footW[0], footW[2], (footW[0] + px) / 2, (footW[2] + pz) / 2 + 2, px, pz}, 3, salt + 20);
        LastLanding.path(plan, g, sky, new double[]{breach[0], breach[2] + 2, (breach[0] + footE[0]) / 2, (breach[2] + footE[2]) / 2, footE[0], footE[2]}, 3, salt + 21);
        LastLanding.path(plan, g, sky, new double[]{px - 1, pz - 3, ax.x(4, -W - 6) + 0.5, ax.z(4, -W - 6) + 0.5, lupo[3], lupo[4]}, 2, salt + 22);

        // anchors
        double sx = w[0] + 0.5, sz = w[1] + 0.5;
        plan.anchor(new BlockPlan.Anchor("square", sx + 7, fy + 1, sz + 0.0, Dir.WEST.yaw(), 0));
        plan.anchor(new BlockPlan.Anchor("lupo", lupo[0], lupo[1], lupo[2], StatueKit.yaw(lupo[0], lupo[2], sx, sz), 0));
        plan.anchor(new BlockPlan.Anchor("organ", organ[0], organ[1], organ[2], StatueKit.yaw(organ[0], organ[2], organ[3], organ[4]), -28));
        plan.anchor(new BlockPlan.Anchor("door", px, fy + 1, pz, Dir.EAST.yaw(), -6));
        plan.anchor(new BlockPlan.Anchor("breach", breach[0], breach[1], breach[2], StatueKit.yaw(breach[0], breach[2], footE[0], footE[2]), 0));
        plan.anchor(new BlockPlan.Anchor("bridge_west", footW[0], footW[1], footW[2], StatueKit.yaw(footW[0], footW[2], sx, sz), -8));
        plan.anchor(new BlockPlan.Anchor("bridge_east", footE[0], footE[1], footE[2], StatueKit.yaw(footE[0], footE[2], 950, -1590), 0));
        double[] v = BelfryKit.spanPoint(in, sx, sz, 80);
        if (v != null) {
            plan.anchor(new BlockPlan.Anchor("view", v[0], v[1], v[2], StatueKit.yaw(v[0], v[2], sx, sz),
                    StatueKit.pitch(v[0], v[1] + 1.62, v[2], sx, fy + 10, sz)));
        }
        BelfryKit.clearShrine(plan, g, w);
        return plan;
    }

    // ------------------------------------------------------------------ floor round the waystone

    /**
     * The tile pattern carried into the waystone clearing at ground level (nothing above it): a ring of chiseled tuff at
     * r 8, polished tuff at the shrine pad edge; the shrine's own pad (r ≤ 4.5) is left to the shrine.
     */
    private static void floorRound(BlockPlan plan, Sky sky, Cathedral.Axis ax, int[] w, int fy, Cathedral.Style st, long salt) {
        for (int dx = -11; dx <= 11; dx++) {
            for (int dz = -11; dz <= 11; dz++) {
                int x = w[0] + dx, z = w[1] + dz;
                double r = Math.hypot(dx, dz);
                if (r <= 4.5 || !BelfryKit.nearShrine(w, x, z)) continue;
                int t = sky.top(x, z);
                if (t == Sky.NONE || Math.abs(t - fy) > 1) continue;
                Mat m;
                if (Math.abs(r - 8) < 0.5) m = st.dress();
                else if (r < 5.5) m = Mat.of("POLISHED_TUFF");
                else m = Cathedral.floor(st, ax, x, z, W, salt);
                plan.set(x, t, z, m.block());
            }
        }
    }

    // ------------------------------------------------------------------ stalls

    /**
     * Choir stalls down both side walls: seats (stairs backed against the wall), panelled backs, a canopy on upturned
     * stairs with fence finials every third stall, a book desk in front where the waystone clearing allows. Gaps where
     * the organ stands, at the south breach and where the stalls rotted away.
     */
    private static void stalls(BlockPlan plan, Cathedral.Axis ax, int[] w, int fy, long salt) {
        for (int sd = -1; sd <= 1; sd += 2) {
            Dir toWall = sd < 0 ? Dir.NORTH : Dir.SOUTH;
            for (int a = 3; a <= L - 1; a++) {
                if (sd < 0 && a >= L - 11) continue;                  // the organ
                if (sd > 0 && a >= L - 6) continue;                   // the breach
                int sx = ax.x(a, sd * (W - 2)), sz = ax.z(a, sd * (W - 2));
                int bx = ax.x(a, sd * (W - 1)), bz = ax.z(a, sd * (W - 1));
                if (Rand.patch(salt + sd, a, 0, 3.0) < -0.5) {
                    // rotted away: a broken seat and loose planks
                    if (Rand.u(salt + 1, a, sd) < 0.5) plan.set(sx, fy + 1, sz, BlockSpec.of("DARK_OAK_SLAB", "type=bottom,waterlogged=false"));
                    continue;
                }
                boolean post = Math.floorMod(a, 3) == 0;
                plan.set(sx, fy + 1, sz, post ? BlockSpec.of("DARK_OAK_PLANKS")
                        : BlockSpec.of("DARK_OAK_STAIRS", "facing=" + toWall.id() + ",half=bottom,shape=straight,waterlogged=false"));
                plan.set(bx, fy + 1, bz, BlockSpec.of("DARK_OAK_PLANKS"));
                plan.set(bx, fy + 2, bz, post ? BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y")
                        : BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=" + toWall.opposite().id() + ",half=bottom,open=true,powered=false,waterlogged=false"));
                plan.set(bx, fy + 3, bz, post ? BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y") : BlockSpec.of("DARK_OAK_PLANKS"));
                plan.set(sx, fy + 4, sz, BlockSpec.of("DARK_OAK_STAIRS", "facing=" + toWall.id() + ",half=top,shape=straight,waterlogged=false"));
                plan.set(bx, fy + 4, bz, BlockSpec.of("DARK_OAK_PLANKS"));
                if (post) {
                    plan.set(bx, fy + 5, bz, BlockSpec.of("DARK_OAK_FENCE"));
                    plan.set(sx, fy + 5, sz, BlockSpec.of("DARK_OAK_SLAB", "type=bottom,waterlogged=false"));
                }
                // desk in front (two rows out), outside the waystone clearing
                int dx = ax.x(a, sd * (W - 4)), dz = ax.z(a, sd * (W - 4));
                if (!BelfryKit.nearShrine(w, dx, dz) && a > 3 && Math.floorMod(a, 3) != 0) {
                    plan.set(dx, fy + 1, dz, BlockSpec.of("SPRUCE_SLAB", "type=top,waterlogged=false"));
                }
            }
        }
    }

    // ------------------------------------------------------------------ organ

    /**
     * The organ on the north side by the apse: a dark-oak case on a stone loft against the wall, its console and bench
     * facing the choir; above it nine iron pipes in a crowned rank (tallest in the middle) leaning out over the choir
     * by about 17°, alternate pipes set back a row so each reads alone, the wall behind them fallen so the rank stands
     * against the sky; two pipes lie fallen across the floor. Returns {eyeX, eyeY, eyeZ, lookX, lookZ}.
     */
    private static double[] organ(BlockPlan plan, Cathedral.Axis ax, int fy, Cathedral.Style st, long salt) {
        int a0 = L - 10, a1 = L - 2;
        // break the north wall behind the organ down to the loft top
        for (int a = a0 - 1; a <= a1 + 1; a++) {
            int x = ax.x(a, -W), z = ax.z(a, -W);
            int keep = fy + 6 + (a == a0 - 1 || a == a1 + 1 ? 3 : 0) + (int) Math.round(2 * Math.abs(Rand.patch(salt, a, 0, 1.5)));
            for (int y = keep + 1; y <= fy + H + 3; y++) plan.remove(x, y, z);
            plan.set(x, keep, z, st.cracked().block());
        }
        // loft: stone platform 3 deep, case on it
        for (int a = a0; a <= a1; a++) {
            for (int s = -W + 1; s <= -W + 3; s++) {
                int x = ax.x(a, s), z = ax.z(a, s);
                boolean edgeA = a == a0 || a == a1, front = s == -W + 3;
                for (int y = fy + 1; y <= fy + 2; y++) plan.set(x, y, z, (front && !edgeA ? st.trim() : st.wall()[0]).block());
                for (int y = fy + 3; y <= fy + 5; y++) {
                    BlockSpec b;
                    if (edgeA && (s == -W + 1 || front)) b = BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y");
                    else if (front) b = y == fy + 5 ? BlockSpec.of("DARK_OAK_STAIRS", "facing=north,half=top,shape=straight,waterlogged=false")
                            : BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=south,half=bottom,open=true,powered=false,waterlogged=false");
                    else b = BlockSpec.of("DARK_OAK_PLANKS");
                    plan.set(x, y, z, b);
                }
                plan.set(x, fy + 6, z, front ? BlockSpec.of("DARK_OAK_SLAB", "type=bottom,waterlogged=false") : BlockSpec.of("DARK_OAK_PLANKS"));
            }
        }
        // console and bench
        for (int a = L - 7; a <= L - 5; a++) {
            int x = ax.x(a, -W + 4), z = ax.z(a, -W + 4);
            plan.set(x, fy + 1, z, BlockSpec.of("DARK_OAK_PLANKS"));
            plan.set(x, fy + 2, z, BlockSpec.of("SMOOTH_QUARTZ_SLAB", "type=bottom,waterlogged=false"));
            plan.set(ax.x(a, -W + 6), fy + 1, ax.z(a, -W + 6), BlockSpec.of("DARK_OAK_STAIRS", "facing=south,half=bottom,shape=straight,waterlogged=false"));
        }
        plan.set(ax.x(L - 8, -W + 4), fy + 1, ax.z(L - 8, -W + 4), BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
        plan.set(ax.x(L - 8, -W + 4), fy + 2, ax.z(L - 8, -W + 4), BlockSpec.of("CANDLE", "candles=2,lit=true,waterlogged=false"));
        // the pipe rank
        double lean = Math.tan(Math.toRadians(17));
        int y0 = fy + 7;
        for (int i = 0; i <= a1 - a0; i++) {
            int a = a0 + i;
            double e = (i - (a1 - a0) / 2.0) / ((a1 - a0) / 2.0 + 0.6);
            int h = (int) Math.round(7 + 12 * (1 - e * e));
            int s0 = -W + 2 - (i % 2);
            int px = 0, pz = 0, py = 0;
            for (int k = 0; k < h; k++) {
                int s = s0 + (int) Math.floor(k * lean);
                px = ax.x(a, s);
                pz = ax.z(a, s);
                py = y0 + k;
                plan.set(px, py, pz, BlockSpec.of(k == 0 ? "POLISHED_DEEPSLATE_WALL" : "IRON_BARS"));
            }
            // a pipe lip: alternate gold and verdigris rods
            plan.set(px, py + 1, pz, BlockSpec.of(i % 2 == 0 ? "WAXED_LIGHTNING_ROD" : "WAXED_OXIDIZED_LIGHTNING_ROD",
                    "facing=up,powered=false,waterlogged=false"));
        }
        // a carved crest over the case
        int ca = (a0 + a1) / 2;
        plan.set(ax.x(ca, -W + 3), fy + 7, ax.z(ca, -W + 3), st.dress().block());
        // fallen pipes across the floor
        int[][] fallen = {{L - 12, 7}, {L - 15, 5}};
        for (int[] f : fallen) {
            for (int k = 0; k < f[1]; k++) {
                int x = ax.x(f[0] - (k / 3), -W + 4 + k), z = ax.z(f[0] - (k / 3), -W + 4 + k);
                plan.set(x, fy + 1, z, BlockSpec.of("IRON_BARS"));
            }
        }
        int ex = ax.x(L - 9, 2), ez = ax.z(L - 9, 2);
        return new double[]{ex + 0.5, fy + 1, ez + 0.5, ax.x(ca, -W + 2) + 0.5, ax.z(ca, -W + 2) + 0.5};
    }

    // ------------------------------------------------------------------ south breach

    /** A pointed doorway broken through the south wall by the apse, rubble spilled outside. Returns {x, feetY, z}. */
    private static double[] breach(BlockPlan plan, Cathedral.Axis ax, int fy, Cathedral.Style st, long salt) {
        int a0 = L - 5;
        Arches.opening(plan, ax.x(a0, W), fy + 1, ax.z(a0, W), Dir.EAST, 3, 6, Arches.Profile.POINTED, st.dress());
        for (int k = 0; k < 3; k++) plan.set(ax.x(a0 + k, W), fy, ax.z(a0 + k, W), st.floor()[1].block());
        for (int k = 0; k < 5; k++) {
            int x = ax.x(a0 - 1 + k, W + 2 + (k % 2)), z = ax.z(a0 - 1 + k, W + 2 + (k % 2));
            if (k == 2) continue;
            plan.setIfAbsent(x, fy + 1, z, Rand.u(salt, k) < 0.5 ? st.cracked().block() : st.wall()[1].slab(false));
        }
        int x = ax.x(a0 + 1, W + 2), z = ax.z(a0 + 1, W + 2);
        return new double[]{x + 0.5, fy + 1, z + 0.5};
    }

    // ------------------------------------------------------------------ Lupo

    /**
     * Lupo's stash outside the north wall: an oiled-canvas lean-to, crates, barrels, a lectern with his ledger, a lamp;
     * his skiff moored on the north rim with a plank to it. Returns {anchorX, anchorY, anchorZ, pathX, pathZ}.
     */
    private static double[] lupo(BlockPlan plan, Ground g, Sky sky, Cathedral.Axis ax, int fy, long salt) {
        int tx = ax.x(L - 4, -W - 6), tz = ax.z(L - 4, -W - 6);
        int ty = sky.top(tx, tz);
        if (ty == Sky.NONE) ty = fy;
        Camp.ridgeTent(plan, tx, ty, tz, Dir.EAST, 6, 2, Camp.CANVAS_OILED, BelfryKit.WOOD, salt);
        Props.stack(plan, tx - 4, ty + 1, tz + 2, Dir.EAST, salt + 1);
        Props.stack(plan, tx + 4, ty + 1, tz - 3, Dir.SOUTH, salt + 2);
        Props.barrel(plan, tx - 4, ty + 1, tz - 2, true, Dir.NORTH);
        Props.barrel(plan, tx - 3, ty + 1, tz - 3, false, Dir.EAST);
        plan.setIfAbsent(tx - 2, ty + 1, tz + 3, BlockSpec.of("LECTERN", "facing=south,has_book=false,powered=false"));
        plan.setIfAbsent(tx + 3, ty + 1, tz + 3, BlockSpec.of("SPRUCE_FENCE"));
        plan.setIfAbsent(tx + 3, ty + 2, tz + 3, BlockSpec.of("LANTERN", "hanging=false,waterlogged=false"));
        // the skiff on the rim due north of the tent
        Sky.Isle is = sky.isle(ISLE);
        double bearing = Math.toDegrees(Math.atan2(tz + 0.5 - is.z(), tx + 0.5 - is.x()));
        BelfryKit.skiff(plan, sky, is, bearing, salt + 3);
        return new double[]{tx - 1.5, ty + 1, tz + 3.5, tx - 1 + 0.5, tz + 5 + 0.5};
    }

    // ------------------------------------------------------------------ garth

    /** Old graves in the south garth: low mounds, headstones of tuff, a few lit candles, a wind tree over them. */
    private static void graves(BlockPlan plan, Ground g, Sky sky, Cathedral.Axis ax, long salt) {
        int n = 0;
        for (int row = 0; row < 2; row++) {
            for (int k = 0; k < 6; k++) {
                int a = 4 + k * 3 + row, s = W + 7 + row * 4;
                int x = ax.x(a, s), z = ax.z(a, s);
                if (Rand.u(salt, k, row) < 0.2) continue;
                if (!LastLanding.clear(plan, g, sky, x, z, 1)) continue;
                int t = sky.top(x, z);
                boolean tilt = Rand.u(salt + 1, k, row) < 0.3;
                plan.set(x, t + 1, z, BlockSpec.of(tilt ? "TUFF_BRICK_STAIRS" : "CHISELED_TUFF_BRICKS",
                        tilt ? "facing=north,half=bottom,shape=straight,waterlogged=false" : ""));
                if (!tilt) plan.set(x, t + 2, z, BlockSpec.of("TUFF_BRICK_SLAB", "type=bottom,waterlogged=false"));
                plan.set(x, t, z + 1, BlockSpec.of("MOSSY_COBBLESTONE"));
                plan.set(x, t + 1, z + 1, BlockSpec.of("MOSSY_COBBLESTONE_SLAB", "type=bottom,waterlogged=false"));
                plan.set(x, t, z + 2, BlockSpec.of("COARSE_DIRT"));
                if (Rand.u(salt + 2, k, row) < 0.4) plan.setIfAbsent(x + 1, t + 1, z, BlockSpec.of("CANDLE", "candles=" + (1 + n % 3) + ",lit=true,waterlogged=false"));
                n++;
            }
        }
        int tx = ax.x(12, W + 14), tz = ax.z(12, W + 14);
        if (LastLanding.clear(plan, g, sky, tx, tz, 2)) BelfryKit.windTree(plan, tx, sky.top(tx, tz), tz, 6, 25, salt + 3);
    }

    // ------------------------------------------------------------------ island

    private static void islandDressing(BlockPlan plan, Ground g, Sky sky, Sky.Isle is, long salt) {
        double[][] trees = {{-36, 22}, {30, 34}, {40, -18}, {-20, -38}, {16, -42}, {-44, -6}, {44, 12}};
        for (int i = 0; i < trees.length; i++) {
            int x = (int) Math.floor(is.x() + trees[i][0]), z = (int) Math.floor(is.z() + trees[i][1]);
            if (!LastLanding.clear(plan, g, sky, x, z, 2)) continue;
            BelfryKit.windTree(plan, x, sky.top(x, z), z, 4 + (int) (Rand.u(salt, i) * 4), 15 + Rand.u(salt + 1, i) * 40, salt + 2 + i);
        }
        Mat[] stones = {Mat.of("TUFF_BRICKS"), Mat.of("CRACKED_DEEPSLATE_BRICKS"), Mat.of("POLISHED_TUFF"), Mat.of("DEEPSLATE_BRICKS")};
        double[][] heaps = {{-24, 28, 3}, {34, -28, 3.5}, {-30, -26, 2.5}, {26, 24, 2.5}};
        for (int i = 0; i < heaps.length; i++) {
            int x = (int) Math.floor(is.x() + heaps[i][0]), z = (int) Math.floor(is.z() + heaps[i][1]);
            if (!LastLanding.clear(plan, g, sky, x, z, 2)) continue;
            BelfryKit.rubble(plan, g, x + 0.5, z + 0.5, heaps[i][2], stones, salt + 20 + i);
        }
        // a fallen pinnacle lying in the grass west of the portal, and one off the south-east
        BelfryKit.fallenPinnacle(plan, sky, (int) Math.floor(is.x() - 30), (int) Math.floor(is.z() - 12), Dir.SOUTH, salt + 30);
        BelfryKit.fallenPinnacle(plan, sky, (int) Math.floor(is.x() + 30), (int) Math.floor(is.z() + 18), Dir.EAST, salt + 31);
        LastLanding.mossRim(plan, sky, is, salt + 40);
    }
}
