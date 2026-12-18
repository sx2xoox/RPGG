package gg.resona.zone.build.dunes;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Canopy;
import gg.resona.zone.build.kit.Desert;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 모래 테 전망대 (Sand Rim Overlook) on the crater crest (docs/WORLD.md §3.4, §7): a crescent terrace of cut sandstone
 * on the crest looking west into the crater, a breast-high parapet with seats along its arc, a striped shade sail on
 * four poles, a surveyor's sighting post (a gold-ringed post with a glass lens) and a cairn of sandstone capped with
 * a glass shard; the rim trail climbs to its east side.
 */
public final class SandRimOverlook implements SitePlanner {

    @Override
    public String site() {
        return "sand_rim_overlook";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 50;
    }

    static final Mat CUT = Mat.of("CUT_SANDSTONE"), SMOOTH = Mat.of("SMOOTH_SANDSTONE"), SAND = Mat.of("SANDSTONE");

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        int P = ctx.y > 0 ? ctx.y : g.top(cx, cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 12, P - 10, P + 10, 3));
        double R = 7.5;
        for (int x = cx - 10; x <= cx + 10; x++) {
            for (int z = cz - 10; z <= cz + 10; z++) {
                double dx = x + 0.5 - (cx + 0.5), dz = z + 0.5 - (cz + 0.5), d = Math.hypot(dx, dz);
                if (d > R + 0.5) continue;
                int top = g.top(x, z);
                // a footing down into the slope so the terrace never floats
                for (int y = Math.min(top, P - 1); y < P; y++) plan.set(x, y, z, y < P - 1 ? SAND.block() : CUT.block());
                for (int y = P + 1; y <= Math.max(top, P) + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                double p = Rand.patch(salt + 1, x, z, 2.2);
                plan.set(x, P, z, d > R - 0.8 ? CUT.block() : BlockSpec.of(p > 0.3 ? "SMOOTH_SANDSTONE" : p > -0.25 ? "CUT_SANDSTONE" : "SANDSTONE"));
                // parapet on the western arc (facing the crater), seats inside it
                double a = Math.toDegrees(Math.atan2(dz, dx));
                boolean west = Math.abs(Math.abs(a) - 180) < 75;
                if (d > R - 0.8 && west) {
                    plan.set(x, P + 1, z, BlockSpec.of("SANDSTONE_WALL"));
                    if (Rand.u(salt + 2, x, z) < 0.3) plan.set(x, P + 2, z, SMOOTH.slab(false));
                } else if (d > R - 1.8 && d <= R - 0.8 && west && Math.abs(Math.abs(a) - 180) < 55) {
                    plan.set(x, P + 1, z, SMOOTH.stairs(Dir.of(-dx, -dz).opposite(), false));
                }
            }
        }
        // the shade sail on four poles over the east half of the terrace
        int[][] poles = {{cx - 2, cz - 4}, {cx + 4, cz - 4}, {cx - 2, cz + 4}, {cx + 4, cz + 4}};
        for (int[] q : poles) for (int y = P + 1; y <= P + 4; y++) plan.set(q[0], y, q[1], BlockSpec.of("JUNGLE_FENCE"));
        Canopy.sail(plan, cx - 2, cz, cx + 4, cz, P + 5, 9, Canopy.STRIPES[0]);   // white and Consortium orange: reads from the crater floor
        Desert.rug(plan, cx, cz - 2, cx + 3, cz + 2, P + 1, salt + 3);
        Desert.cushion(plan, cx - 1, P, cz - 3, salt + 4);
        Desert.cushion(plan, cx - 1, P, cz + 3, salt + 5);
        Desert.jars(plan, cx + 4, P, cz - 2, salt + 6);
        // the sighting post: a gold-ringed post with a lens looking into the crater
        int sx = cx - 5, sz = cz - 1;
        plan.set(sx, P + 1, sz, CUT.block());
        plan.set(sx, P + 2, sz, BlockSpec.of("SANDSTONE_WALL"));
        plan.set(sx, P + 3, sz, BlockSpec.of("GOLD_BLOCK"));
        plan.set(sx - 1, P + 3, sz, BlockSpec.of("LIGHTNING_ROD", "facing=west,powered=false"));
        plan.set(sx, P + 4, sz, BlockSpec.of("LIGHT_BLUE_STAINED_GLASS_PANE"));
        // the cairn with its glass shard
        int kx = cx - 4, kz = cz + 4;
        plan.set(kx, P + 1, kz, SAND.block());
        plan.set(kx + 1, P + 1, kz, SAND.slab(false));
        plan.set(kx, P + 1, kz + 1, SMOOTH.stairs(Dir.NORTH, false));
        plan.set(kx, P + 2, kz, CUT.block());
        plan.set(kx, P + 3, kz, BlockSpec.of("CYAN_STAINED_GLASS"));
        plan.set(kx, P + 4, kz, BlockSpec.of("LIGHT_BLUE_STAINED_GLASS_PANE"));
        Desert.lampPost(plan, cx + 6, P, cz + 3, salt + 7);
        // steps down to the trail on the east side
        for (int k = 1; k <= 6; k++) {
            int x = cx + (int) R + k, y = P - k + 1;
            for (int z = cz + 1; z <= cz + 3; z++) {
                int top = g.top(x, z);
                if (top >= y + 1) break;
                plan.set(x, y, z, SMOOTH.stairs(Dir.WEST, false));
                for (int yy = top + 1; yy < y; yy++) plan.set(x, yy, z, SAND.block());
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx - 3.5, P + 1, cz + 0.5, 90, 8));
        return plan;
    }
}
