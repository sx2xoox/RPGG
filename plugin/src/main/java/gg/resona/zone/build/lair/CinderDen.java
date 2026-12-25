package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/** 식은 숯의 굴: half pools, half dry ash. The pools' hollows match mob/rule/EmberRule, which draws the water in them. */
final class CinderDen extends Lair {
    /** The hollows, from the middle: EmberRule.POOLS (a test keeps them equal). */
    static final double[][] POOLS = {{-9, -6}, {-10, 6}, {-1, 11}};

    CinderDen() {
        super("cinder_den", "ashen_mire", -1312, -832);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 34, G - 4, G + 26, 5));
        Den d = new Den(plan, g, cx, cz, G, 18.5, 12, 3, salt);
        Den.Paint wall = (x, y, z, s) -> x < cx - 2 + 4 * Rand.patch(salt + 9, y, z, 6)
                ? Den.blend(salt + 10, x, y * 1.5, z, 5, "MUD", "PACKED_MUD", "MOSSY_COBBLESTONE", "TUFF")
                : Den.blend(salt + 11, x, y * 1.5, z, 5, "BLACKSTONE", "BASALT", "TUFF", "COBBLED_DEEPSLATE");
        d.dig((x, y, z, s) -> floor(x - cx, z - cz, x, z, salt), wall, (x, y, z, s) -> Den.blend(salt + 12, x, 0, z, 5, "TUFF", "COARSE_DIRT", "MUD", "BLACKSTONE"));
        d.hole(cx + 6, cz - 5, 3.2);
        int[] end = d.way(1, 0.5, 3, 7, 3, (x, y, z, s) -> Den.blend(salt + 13, x, 0, z, 3, "TUFF", "COARSE_DIRT", "PACKED_MUD"), wall, "TUFF_SLAB");
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int z = cz - 18; z <= cz + 18; z++) {
                double s = d.share(x, z), u = Rand.u(salt + 14, x, z);
                if (s > 0.97) continue;
                if (x < cx && u < 0.05) d.hang(x, z, 1, BlockSpec.of("MANGROVE_ROOTS"), BlockSpec.of("HANGING_ROOTS"));
                if (x > cx + 1 && s > 0.88 && u < 0.10) plan.set(x, d.floor + 1, z, BlockSpec.of(u < 0.05 ? "MAGMA_BLOCK" : "BASALT", u < 0.05 ? "" : "axis=y"));
                if (x < cx && s > 0.88 && u > 0.85) plan.set(x, d.floor + 1, z, BlockSpec.of(u > 0.93 ? "MUD" : "BROWN_MUSHROOM"));
            }
        }
        d.glow(6, 13);
        // a pool before the door that never cools
        int px = end[0] + 7, pz = end[2] - 5;
        for (int x = px - 4; x <= px + 4; x++) {
            for (int z = pz - 4; z <= pz + 4; z++) {
                double e = Math.hypot(x - px, z - pz) + 0.8 * Rand.patch(salt + 15, x, z, 2);
                int t = g.top(x, z);
                if (e > 4.4 || plan.get(x, t, z) != null || g.wet(x, z)) continue;
                if (e > 3.3) {
                    plan.set(x, t, z, BlockSpec.of("BLACKSTONE"));
                    continue;
                }
                plan.set(x, t, z, BlockSpec.of("WATER"));
                plan.set(x, t - 1, z, BlockSpec.of(Rand.u(salt + 16, x, z) < 0.25 ? "MAGMA_BLOCK" : "MUD"));
            }
        }
        d.anchors(end[0], end[2], Math.hypot(end[0] - cx, end[2] - cz) + 3);
        return plan;
    }

    private static String floor(double dx, double dz, int x, int z, long salt) {
        for (double[] p : POOLS) {
            double e = Math.hypot(dx + 0.5 - p[0], dz + 0.5 - p[1]) + 0.5 * Rand.patch(salt + 20, x, z, 2.5);
            if (e < 4.2) return "MUD";
            if (e < 5.4) return "PACKED_MUD";
        }
        double wet = -dx + 5 * Rand.patch(salt + 21, x, z, 6);
        return wet > 1 ? Den.blend(salt + 22, x, 0, z, 4, "PACKED_MUD", "COARSE_DIRT", "PACKED_MUD", "MOSSY_COBBLESTONE")
                : Den.blend(salt + 23, x, 0, z, 4, "TUFF", "GRAVEL", "TUFF", "BASALT", "BLACKSTONE");
    }
}
