package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Snags;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.HashMap;
import java.util.Map;

/**
 * 잿더미 언덕 (ash heap) (docs/WORLD.md §3.6): the mound the charcoal burners left when the bog woods burned — twenty
 * blocks of grey ash (gravel, tuff, coarse dirt) slumped over basalt, with burnt trunks still sticking out of it and
 * embers (magma) glowing in its cracks. A terraced track winds once and a quarter round it to the top, where the
 * biggest snag stands over a view of the whole mire. At its foot a collapsed charcoal kiln (a split mud-brick dome
 * with coal and embers inside) and a burner's cart. This planner also lays the north end of the thaw road: the tall
 * viaduct off the tundra cliff and the boardwalks south of it (z ≤ -1250).
 */
public final class AshHeap implements SitePlanner {

    @Override
    public String site() {
        return "ash_heap";
    }

    @Override
    public int version() {
        return 2;
    }

    static final double R = 21, PEAK = 21;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xA5E;
        int cx = ctx.cx(), cz = ctx.cz();
        int G = MireKit.median(g, cx - 20, cz - 20, cx + 20, cz + 20);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 30, G - 3, G + 40, 4));
        Map<Long, Double> track = track(cx, cz, G);
        heap(plan, g, cx, cz, G, track, salt);
        kiln(plan, g, cx + 16, cz + 17, salt + 50);
        // the summit snag and a few more out of the slopes
        int top = (int) Math.round(G + PEAK);
        Snags.snag(plan, cx - 1, top - 1, cz + 1, 13, true, salt + 60);
        int[][] more = {{9, -8}, {-10, 6}, {-6, -12}, {12, 7}, {-14, -3}};
        for (int i = 0; i < more.length; i++) {
            int x = cx + more[i][0], z = cz + more[i][1];
            Snags.snag(plan, x, (int) Math.round(height(cx, cz, G, x, z, salt)) - 1, z, 5 + i % 3 * 2, false, salt + 70 + i);
        }
        Props.cart(plan, cx + 21, G + 1, cz + 12, Dir.SOUTH, false);
        Paths.lay(plan, g, new double[]{cx + 24, cz - 1, cx + 36, cz + 4}, 2.6, MireKit.ASH, salt + 80);
        MireKit.lamp(plan, g, cx + 24, cz - 4, salt + 81);
        MireKit.snags(plan, g, cx - 26, cz + 14, 3, 5, salt + 82);
        MireRoads.thawSpans(plan, ctx, -1e9, -1250, salt + 90);
        plan.anchor(new BlockPlan.Anchor("summit", cx + 1.5, top + 1, cz - 1.5, Props.yaw(1, 1), 10));
        plan.anchor(new BlockPlan.Anchor("view", cx + 44.5, G + 16, cz + 30.5, Props.yaw(-44, -30), 14));
        return plan;
    }

    /** Heap surface height at (x, z) before the track is cut. */
    static double height(int cx, int cz, int G, int x, int z, long salt) {
        double dx = (x + 0.5 - cx - 0.5) / 1.12, dz = z + 0.5 - cz - 0.5;
        double r = Math.hypot(dx, dz) / (R + 2.5 * Rand.patch(salt, x, z, 9));
        if (r >= 1) return G;
        double h = PEAK * Math.pow(1 - Math.pow(r, 1.7), 1.15);
        h += 1.6 * Rand.patch(salt + 1, x, z, 4) * (1 - r) + 0.7 * Rand.patch(salt + 2, x, z, 1.6) * (1 - r);
        return G + Math.max(0, h);
    }

    /** The spiral track: column → walking height (in blocks, fractional), rising from the east foot to the top. */
    private Map<Long, Double> track(int cx, int cz, int G) {
        Map<Long, Double> t = new HashMap<>();
        double[] pts = Paths.spiral(cx + 0.5, cz + 0.5, 19.5, 2.5, 0.0, 1.25, 120);
        int n = pts.length / 2;
        for (int i = 0; i < n; i++) {
            double f = i / (double) (n - 1);
            double y = G + 1 + (PEAK - 0.6) * Math.pow(f, 0.92);
            double px = pts[i * 2], pz = pts[i * 2 + 1];
            for (int x = (int) Math.floor(px - 2); x <= px + 2; x++) {
                for (int z = (int) Math.floor(pz - 2); z <= pz + 2; z++) {
                    if (Math.hypot(x + 0.5 - px, z + 0.5 - pz) > 1.7) continue;
                    long k = BlockPlan.key(x, 0, z);
                    t.merge(k, y, Math::min);
                }
            }
        }
        return t;
    }

    private void heap(BlockPlan plan, Ground g, int cx, int cz, int G, Map<Long, Double> track, long salt) {
        for (int x = cx - 28; x <= cx + 28; x++) {
            for (int z = cz - 28; z <= cz + 28; z++) {
                double h = height(cx, cz, G, x, z, salt);
                Double walk = track.get(BlockPlan.key(x, 0, z));
                int top = g.top(x, z);
                if (h <= G + 0.4 && walk == null) continue;
                double surf = walk != null ? walk - 1 : h;
                int y = (int) Math.floor(surf);
                double q = Rand.patch(salt + 3, x, z, 2.2) + 0.3 * Rand.patch(salt + 4, x, z, 0.8);
                for (int yy = Math.min(top, G) + 1; yy <= y; yy++) {
                    int depth = y - yy;
                    String m;
                    if (depth == 0) {
                        if (walk != null) m = q > 0.3 ? "COARSE_DIRT" : q > -0.3 ? "PACKED_MUD" : "GRAVEL";
                        else m = q > 0.45 ? "TUFF" : q > 0.0 ? "GRAVEL" : q > -0.45 ? "COARSE_DIRT" : "COBBLED_DEEPSLATE";
                    } else if (depth < 3) {
                        m = q > 0 ? "GRAVEL" : "TUFF";
                    } else {
                        m = Rand.patch(salt + 5, x, yy, z, 3) > 0 ? "BASALT" : "TUFF";
                    }
                    if (depth == 0 && walk == null && Rand.u(salt + 6, x, z) < 0.035) m = "MAGMA_BLOCK";
                    plan.set(x, yy, z, BlockSpec.of(m, m.equals("BASALT") ? "axis=y" : ""));
                }
                for (int yy = y + 1; yy <= Math.max(y, top) + 3; yy++) plan.set(x, yy, z, BlockSpec.AIR);
                // half steps on the track so it walks without jumping
                if (walk != null && walk - 1 - y >= 0.5) plan.set(x, y + 1, z, Mat.of("TUFF").slab(false));
                // the track's outer edge gets a lip of tuff wall now and then (the drop is the danger)
                if (walk != null) {
                    double hOut = height(cx, cz, G, x + Integer.signum(x - cx), z + Integer.signum(z - cz), salt);
                    if (track.get(BlockPlan.key(x + Integer.signum(x - cx), 0, z + Integer.signum(z - cz))) == null && walk - hOut > 3
                            && Rand.u(salt + 7, x, z) < 0.25) plan.set(x, y + 1, z, BlockSpec.of("TUFF_WALL"));
                }
            }
        }
    }

    /** A collapsed charcoal kiln: a mud-brick dome split open on one side, coal and embers inside, a chimney stub. */
    private void kiln(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z);
        double r = 4.5;
        for (int bx = x - 5; bx <= x + 5; bx++) {
            for (int bz = z - 5; bz <= z + 5; bz++) {
                for (int by = y; by <= y + 5; by++) {
                    double d = Math.sqrt(Math.pow(bx - x, 2) + Math.pow((by - y) * 1.15, 2) + Math.pow(bz - z, 2));
                    if (d > r) continue;
                    boolean broken = bx - x + (bz - z) < -1 && by > y + 1 && Rand.u(salt, bx, by, bz) < 0.85;
                    if (d > r - 1.1 && !broken) {
                        double p = Rand.patch(salt + 1, bx, by, bz, 1.5);
                        plan.set(bx, by, bz, BlockSpec.of(p > 0.3 ? "MUD_BRICKS" : p > -0.3 ? "PACKED_MUD" : "BRICKS"));
                    } else if (by == y) {
                        plan.set(bx, by, bz, BlockSpec.of(Rand.u(salt + 2, bx, bz) < 0.3 ? "MAGMA_BLOCK" : "COAL_BLOCK"));
                    } else {
                        plan.set(bx, by, bz, by == y + 1 && Rand.u(salt + 3, bx, bz) < 0.4 ? BlockSpec.of("COAL_BLOCK") : BlockSpec.AIR);
                    }
                }
            }
        }
        for (int k = 5; k <= 8; k++) plan.set(x + 1, y + k, z + 1, BlockSpec.of(k == 8 ? "MUD_BRICK_WALL" : "MUD_BRICKS"));
        // a spill of charcoal and broken brick out of the split
        for (int i = 0; i < 9; i++) {
            int bx = x - 5 - (int) (Rand.u(salt + 4, i) * 3), bz = z - 2 - (int) (Rand.u(salt + 5, i) * 4);
            int by = g.top(bx, bz) + 1;
            plan.set(bx, by, bz, i % 3 == 0 ? Mat.of("MUD_BRICKS").slab(false) : BlockSpec.of(i % 2 == 0 ? "COAL_BLOCK" : "GRAVEL"));
        }
    }
}
