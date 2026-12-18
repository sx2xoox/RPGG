package gg.resona.zone.build.dunes;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Desert;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 굳은 유리 호수 (Glass Lake, docs/WORLD.md §3.4): the lake itself is terrain (the fixed glass plateau). This plan only
 * lays the caravan spur from the north dunes road across the glass to the edge of the scorpion's yard — sandstone
 * flags set into the glass, waymark posts with Consortium lanterns at the junction and at the yard edge — and stops at
 * the statue's r 32 (the statue workflow owns everything inside it).
 */
public final class GlassLake implements SitePlanner {

    /** The statue this spur leads to, and how close the plan may come to it. */
    static final double SX = 1190.5, SZ = -1000.5, KEEP = 34.5;

    @Override
    public String site() {
        return "glass_lake";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public int priority() {
        return 30;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        // the north road's nearest point to the statue (segment (1060, -820) → (1150, -1050)) and the yard edge toward it
        double rx = 1138.5, rz = -1020.5;
        double dx = rx - SX, dz = rz - SZ, d = Math.hypot(dx, dz);
        double ex = SX + dx / d * KEEP, ez = SZ + dz / d * KEEP;
        Paths.lay(plan, g, new double[]{rx, rz, (rx + ex) / 2 + 1.5, (rz + ez) / 2 - 1.0, ex, ez}, 3.0, Desert.STREET, salt + 1);
        // nothing may stand inside the statue's yard: trim whatever the path's ragged edge pushed in
        for (long k : java.util.List.copyOf(plan.cells().keySet())) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (Math.hypot(x + 0.5 - SX, z + 0.5 - SZ) <= 33) plan.remove(x, y, z);
        }
        post(plan, g, (int) Math.floor(rx) - 2, (int) Math.floor(rz) + 2, salt + 2, Dir.EAST);
        int px = (int) Math.floor(ex - dx / d * 1.5 + dz / d * 2.5), pz = (int) Math.floor(ez - dz / d * 1.5 - dx / d * 2.5);
        post(plan, g, px, pz, salt + 3, Dir.SOUTH);
        plan.anchor(new BlockPlan.Anchor("spur", rx, g.top((int) Math.floor(rx), (int) Math.floor(rz)) + 1, rz, 70, 0));
        return plan;
    }

    /** A waymark post: cut sandstone footing, a sandstone wall shaft, chiselled head, gold cap and a hanging lantern. */
    private static void post(BlockPlan plan, Ground g, int x, int z, long salt, Dir arm) {
        int y = g.top(x, z);
        plan.set(x, y, z, BlockSpec.of("CUT_SANDSTONE"));
        plan.set(x, y + 1, z, BlockSpec.of("CUT_SANDSTONE"));
        plan.set(x, y + 2, z, BlockSpec.of("SANDSTONE_WALL"));
        plan.set(x, y + 3, z, BlockSpec.of("SANDSTONE_WALL"));
        plan.set(x, y + 4, z, BlockSpec.of("CHISELED_SANDSTONE"));
        plan.set(x, y + 5, z, BlockSpec.of("GOLD_BLOCK"));
        plan.set(x + arm.dx, y + 4, z + arm.dz, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=top"));
        plan.set(x + arm.dx, y + 3, z + arm.dz, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(x - arm.dx, y + 3, z - arm.dz, BlockSpec.of("ORANGE_WALL_BANNER", "facing=" + arm.opposite().id()));
        if (Rand.u(salt, x, z) < 0.6) plan.set(x + arm.cw(1).dx, y + 1, z + arm.cw(1).dz, BlockSpec.of("DECORATED_POT", "facing=" + arm.id()));
    }
}
