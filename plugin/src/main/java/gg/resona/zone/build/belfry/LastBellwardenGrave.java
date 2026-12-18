package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Cathedral;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.statues.StatueKit;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.List;

/**
 * 마지막 종지기의 무덤 (The Last Bellwarden's Grave), the Fallen Belfry's hidden place (docs/WORLD.md §3.8): a small
 * island off the road (top ≈ 240) with no bridge — only floating stepping stones weaving up from the forward watch.
 * On it, under one old wind-bent tree hung with pale moss, the knight's tomb: a raised deepslate chest with his effigy
 * in tuff (hands on the hilt of a sword laid down its length), his blue shield-banner at the head, the warden's hand
 * bell set on the foot, candles somebody keeps lit, and the only flowers in the sky — white and blue, in a ring.
 *
 * <p>Also built here, since the grave's route starts there: the forward watch (the knights' last outpost before the
 * cathedral: a broken ring wall, a timber watchtower, a signal fire, a tent and a rack), the chain bridge from it to
 * rubble_b and the walk across that islet.
 */
public final class LastBellwardenGrave implements SitePlanner {

    public static final String SITE = "last_bellwarden_grave";
    public static final int VERSION = 1;
    static final String ISLE = "grave_isle";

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
        return 25;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        Sky sky = new Sky(ctx.model);
        long salt = ctx.seed ^ 0x6A7E;
        int cx = ctx.cx(), cz = ctx.cz();

        Links.Built toRubble = Links.link(plan, sky, g, "forward_watch", "rubble_b", "chain", 3, 3, salt + 1);
        List<int[]> stones = Links.steps(plan, sky, "forward_watch", ISLE, 3.3, salt + 2);
        watch(plan, g, sky, toRubble, salt + 10);
        rubbleB(plan, g, sky, toRubble, salt + 20);
        double[] tomb = tomb(plan, g, sky, cx, cz, salt + 30);
        LastLanding.mossRim(plan, sky, sky.isle(ISLE), salt + 40);

        int[] last = stones.isEmpty() ? new int[]{cx, sky.top(cx, cz), cz} : stones.get(stones.size() - 1);
        int[] first = stones.isEmpty() ? last : stones.get(0);
        plan.anchor(new BlockPlan.Anchor("tomb", tomb[0], tomb[1], tomb[2], StatueKit.yaw(tomb[0], tomb[2], cx + 0.5, cz + 0.5), 20));
        plan.anchor(new BlockPlan.Anchor("steps_start", first[0] + 0.5, first[1] + 1, first[2] + 0.5,
                StatueKit.yaw(first[0], first[2], cx, cz), -6));
        plan.anchor(new BlockPlan.Anchor("steps_end", last[0] + 0.5, last[1] + 1, last[2] + 0.5, StatueKit.yaw(last[0], last[2], cx, cz), 0));
        return plan;
    }

    // ------------------------------------------------------------------ forward watch

    /**
     * The forward watch: a ring wall of tuff (r ≈ 11) mostly fallen, open toward both bridges, a timber watchtower
     * looking at the cathedral, a signal fire, a tent, a weapon rack, the order's banner.
     */
    private static void watch(BlockPlan plan, Ground g, Sky sky, Links.Built out, long salt) {
        Sky.Isle is = sky.isle("forward_watch");
        int cx = (int) Math.floor(is.x()), cz = (int) Math.floor(is.z());
        Cathedral.Style st = Cathedral.BELFRY;
        double[] outFoot = out.spans().get(0).a;
        // incoming bridge from the reef (built by the crown debris plan): its foot toward the reef side
        List<Sky.Isle> inRoute = sky.route("bellmetal_reef", "forward_watch");
        double[] inFoot = BelfryKit.foot(sky, is, inRoute.get(inRoute.size() - 2).x(), inRoute.get(inRoute.size() - 2).z(), 3);
        double aIn = Math.atan2(inFoot[2] - cz, inFoot[0] - cx), aOut = Math.atan2(outFoot[2] - cz, outFoot[0] - cx);
        double aGrave = Math.atan2(-2060 - cz, 1230 - cx);
        for (double t = 0; t < 360; t += 1.5) {
            double a = Math.toRadians(t);
            if (angDiff(a, aIn) < 0.35 || angDiff(a, aOut) < 0.35 || angDiff(a, aGrave) < 0.2) continue;
            int x = cx + (int) Math.round(Math.cos(a) * 11), z = cz + (int) Math.round(Math.sin(a) * 11);
            int top = sky.top(x, z);
            if (top == Sky.NONE || plan.get(x, top + 1, z) != null) continue;
            int h = Cathedral.ragged(salt, t / 6.0, 5, 0.55);
            for (int y = top - 1; y <= top + h; y++) plan.set(x, y, z, Cathedral.stone(st, x, y, z, top, salt).block());
            if (h >= 4) plan.set(x, top + h + 1, z, st.trim().slab(false));
        }
        // paving inside, the walk between the bridges
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                if (Math.hypot(dx, dz) > 9.5 + Rand.patch(salt + 1, dx, dz, 2)) continue;
                int x = cx + dx, z = cz + dz, t = sky.top(x, z);
                if (t == Sky.NONE || plan.get(x, t + 1, z) != null) continue;
                if (Rand.patch(salt + 2, x, z, 2.0) > -0.2) plan.set(x, t, z, BlockSpec.of(Rand.u(salt + 3, x, z) < 0.6 ? "TUFF_BRICKS" : "COBBLED_DEEPSLATE"));
            }
        }
        LastLanding.path(plan, g, sky, new double[]{inFoot[0], inFoot[2], cx + 0.5, cz + 0.5, outFoot[0], outFoot[2]}, 3, salt + 4);
        // watchtower on the side toward the cathedral
        double ac = Math.atan2(-1940 - cz, 1440 - cx);
        int tx = cx + (int) Math.round(Math.cos(ac + 0.9) * 6), tz = cz + (int) Math.round(Math.sin(ac + 0.9) * 6);
        int tt = sky.top(tx, tz);
        if (tt != Sky.NONE) Camp.watchtower(plan, g, tx, tz, tt, 9, Dir.of(-Math.cos(ac), -Math.sin(ac)), BelfryKit.WOOD, salt + 5);
        int fx = cx + (int) Math.round(Math.cos(ac - 1.4) * 5), fz = cz + (int) Math.round(Math.sin(ac - 1.4) * 5);
        if (LastLanding.clear(plan, g, sky, fx, fz, 2)) {
            int ft = sky.top(fx, fz);
            plan.set(fx, ft + 1, fz, BlockSpec.of("CAMPFIRE", "facing=north,lit=true,signal_fire=true,waterlogged=false"));
            plan.set(fx, ft, fz, BlockSpec.of("HAY_BLOCK", "axis=y"));
            for (Dir d : Dir.values()) plan.setIfAbsent(fx + d.dx, ft + 1, fz + d.dz, Mat.of("COBBLED_DEEPSLATE").slab(false));
        }
        int kx = cx + (int) Math.round(Math.cos(ac + Math.PI) * 6), kz = cz + (int) Math.round(Math.sin(ac + Math.PI) * 6);
        if (LastLanding.clear(plan, g, sky, kx, kz, 3)) {
            Camp.ridgeTent(plan, kx, sky.top(kx, kz), kz, Dir.of(Math.cos(ac), Math.sin(ac)).cw(1), 5, 2, Camp.CANVAS_WHITE, BelfryKit.WOOD, salt + 6);
        }
        int rx = cx + (int) Math.round(Math.cos(ac - 2.4) * 7), rz = cz + (int) Math.round(Math.sin(ac - 2.4) * 7);
        if (LastLanding.clear(plan, g, sky, rx, rz, 2)) {
            Camp.shieldRack(plan, rx, sky.top(rx, rz) + 1, rz, Dir.EAST, Dir.SOUTH, 3, new String[]{BelfryKit.KNIGHT, BelfryKit.KNIGHT2}, BelfryKit.WOOD);
        }
        int bx = cx + (int) Math.round(Math.cos(aOut + 0.5) * 8), bz = cz + (int) Math.round(Math.sin(aOut + 0.5) * 8);
        int bt = sky.top(bx, bz);
        if (bt != Sky.NONE && plan.get(bx, bt + 1, bz) == null) Camp.bannerPole(plan, bx, bt, bz, 7, BelfryKit.KNIGHT, 0, BelfryKit.WOOD);
        double[][] trees = {{-22, 14}, {20, 20}, {-18, -20}};
        for (int i = 0; i < trees.length; i++) {
            int x = (int) Math.floor(is.x() + trees[i][0]), z = (int) Math.floor(is.z() + trees[i][1]);
            if (LastLanding.clear(plan, g, sky, x, z, 2)) BelfryKit.windTree(plan, x, sky.top(x, z), z, 5, 30 + i * 25, salt + 7 + i);
        }
        LastLanding.mossRim(plan, sky, is, salt + 9);
    }

    private static double angDiff(double a, double b) {
        double d = Math.abs(a - b) % (2 * Math.PI);
        return d > Math.PI ? 2 * Math.PI - d : d;
    }

    /** rubble_b: the walk between the chain bridges, a fallen pinnacle, a lantern, a tree. */
    private static void rubbleB(BlockPlan plan, Ground g, Sky sky, Links.Built in, long salt) {
        Sky.Isle is = sky.isle("rubble_b");
        double[] a = in.spans().get(in.spans().size() - 1).b;
        List<Sky.Isle> next = sky.route("rubble_b", "cathedral");
        double[] b = BelfryKit.foot(sky, is, next.get(1).x(), next.get(1).z(), 1.5);
        BelfryKit.passIsle(plan, g, sky, is, in.route().get(in.route().size() - 2), 1.5, b, salt);
        LastLanding.path(plan, g, sky, new double[]{a[0], a[2], b[0], b[2]}, 2.5, salt + 1);
    }

    // ------------------------------------------------------------------ the grave

    /**
     * The tomb under the tree: a raised chest of polished deepslate on a tuff step, the effigy on its lid, sword, shield
     * banner, hand bell, candles, a ring of white and blue flowers, the tree. Returns a standing point {x, y, z} at the
     * foot of the tomb.
     */
    private static double[] tomb(BlockPlan plan, Ground g, Sky sky, int cx, int cz, long salt) {
        int t0 = sky.top(cx, cz);
        Dir along = Dir.EAST;                                         // head west, feet east (toward the sunrise)
        Dir side = along.cw(1);
        // step and chest: 7 × 4 step, 5 × 2 chest
        for (int a = -3; a <= 3; a++) {
            for (int s = -2; s <= 1; s++) {
                int x = cx + along.dx * a + side.dx * s, z = cz + along.dz * a + side.dz * s;
                int t = sky.top(x, z);
                if (t == Sky.NONE) continue;
                for (int y = Math.min(t, t0) - 1; y < t0; y++) plan.set(x, y, z, BlockSpec.of("TUFF"));
                boolean edge = Math.abs(a) == 3 || s == -2 || s == 1;
                plan.set(x, t0, z, edge ? BlockSpec.of("POLISHED_TUFF") : BlockSpec.of("TUFF_BRICKS"));
                for (int y = t0 + 1; y <= t0 + 4; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        for (int a = -2; a <= 2; a++) {
            for (int s = -1; s <= 0; s++) {
                int x = cx + along.dx * a + side.dx * s, z = cz + along.dz * a + side.dz * s;
                plan.set(x, t0 + 1, z, Math.abs(a) == 2 ? BlockSpec.of("CHISELED_DEEPSLATE") : BlockSpec.of("POLISHED_DEEPSLATE"));
            }
        }
        // effigy: head (west), body of slabs, the sword down the middle (iron bars hilt to tip), feet
        int ey = t0 + 2;
        plan.set(cx - 2, ey, cz - 1, BlockSpec.of("CHISELED_TUFF"));
        plan.set(cx - 2, ey, cz, BlockSpec.of("POLISHED_TUFF_SLAB", "type=bottom,waterlogged=false"));
        for (int a = -1; a <= 1; a++) plan.set(cx + a, ey, cz - 1, BlockSpec.of("TUFF_BRICK_SLAB", "type=bottom,waterlogged=false"));
        plan.set(cx + 2, ey, cz - 1, BlockSpec.of("TUFF_BRICK_STAIRS", "facing=west,half=bottom,shape=straight,waterlogged=false"));
        plan.set(cx - 1, ey, cz, BlockSpec.of("STONE_BUTTON", "face=floor,facing=east,powered=false"));
        plan.set(cx, ey, cz, BlockSpec.of("IRON_BARS"));
        plan.set(cx + 1, ey, cz, BlockSpec.of("IRON_BARS"));
        plan.set(cx + 2, ey, cz, BlockSpec.of("LIGHTNING_ROD", "facing=east,powered=false,waterlogged=false"));
        // head: the knight's blue banner on a post, the hand bell at the foot
        plan.set(cx - 4, t0 + 1, cz - 1, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
        plan.set(cx - 4, t0 + 2, cz - 1, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
        plan.set(cx - 3, t0 + 2, cz - 1, BlockSpec.of(BelfryKit.KNIGHT + "_WALL_BANNER", "facing=east"));
        plan.set(cx + 3, t0 + 1, cz - 1, BlockSpec.of("POLISHED_TUFF_WALL"));
        plan.set(cx + 3, t0 + 2, cz - 1, BlockSpec.of("BELL", "attachment=floor,facing=east,powered=false"));
        // candles
        int[][] candles = {{-3, 1, 2}, {3, 1, 1}, {-1, 1, 3}, {2, -2, 1}};
        for (int[] c : candles) {
            int x = cx + c[0], z = cz + c[1];
            plan.setIfAbsent(x, t0 + 1, z, BlockSpec.of("WHITE_CANDLE", "candles=" + c[2] + ",lit=true,waterlogged=false"));
        }
        // the flower ring (r 5–7)
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < 4.6 || r > 7.4) continue;
                int x = cx + dx, z = cz + dz, t = sky.top(x, z);
                if (t == Sky.NONE || plan.get(x, t + 1, z) != null) continue;
                double p = Rand.patch(salt, x, z, 1.7);
                if (p < -0.15) continue;
                String f = p > 0.5 ? "AZURE_BLUET" : p > 0.25 ? "LILY_OF_THE_VALLEY" : p > 0.05 ? "CORNFLOWER" : "SHORT_GRASS";
                plan.set(x, t + 1, z, BlockSpec.of(f));
            }
        }
        // the old tree over the tomb's head, moss hanging off it
        int tx = cx - 6, tz = cz + 3;
        int tt = sky.top(tx, tz);
        if (tt != Sky.NONE) {
            plan.remove(tx, tt + 1, tz);
            BelfryKit.windTree(plan, tx, tt, tz, 8, 345, salt + 1);
            for (int dx = -4; dx <= 5; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    for (int y = tt + 6; y <= tt + 11; y++) {
                        BlockSpec b = plan.get(tx + dx, y, tz + dz);
                        if (b == null || !b.material().endsWith("_LEAVES")) continue;
                        if (plan.get(tx + dx, y - 1, tz + dz) != null) continue;
                        if (Rand.u(salt + 2, tx + dx, y, tz + dz) < 0.3) BelfryKit.hangMoss(plan, tx + dx, y - 1, tz + dz, 1 + (int) (Rand.u(salt + 3, tx + dx, tz + dz) * 3));
                    }
                }
            }
        }
        Props.stoneLantern(plan, cx + 5, sky.top(cx + 5, cz - 4) + 1, cz - 4, salt + 4);
        return new double[]{cx + 6.5, t0 + 1, cz + 0.5};
    }
}
