package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/** 빛이 한쪽에서만 드는 유리 굴: a blister of fused sand, open to the east. Whoever is inside has one shadow. */
final class GlassDen extends Lair {
    GlassDen() {
        super("glass_den", "glass_dunes", 1124, -700);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 36, G - 6, G + 24, 4));
        Den d = new Den(plan, g, cx, cz, G - 4, 18, 13, 3, salt);
        Den.Paint wall = (x, y, z, s) -> {
            double rib = Math.sin(Math.atan2(z - cz, x - cx) * 9 + 1.5 * Rand.patch(salt + 20, x, y, z, 8));
            return rib > 0.72 ? "ORANGE_STAINED_GLASS" : Den.blend(salt + 21, x, y * 1.4, z, 5, "RED_SANDSTONE", "SANDSTONE", "SMOOTH_SANDSTONE", "CUT_SANDSTONE");
        };
        d.dig((x, y, z, s) -> Den.blend(salt + 22, x, 0, z, 5, "SAND", "SAND", "SMOOTH_SANDSTONE", "RED_SAND", "SANDSTONE"), wall,
                (x, y, z, s) -> Den.blend(salt + 23, x, 0, z, 6, "SMOOTH_SANDSTONE", "SANDSTONE", "SAND"));
        // sand needs something under it
        int[] end = d.way(1, 0.12, 4.6, 8, 2.2, (x, y, z, s) -> Rand.patch(salt + 24, x, z, 3) > 0.2 ? "SMOOTH_SANDSTONE" : "SANDSTONE", wall, "SMOOTH_SANDSTONE_SLAB");
        // glass that ran down the walls and set
        for (int i = 0; i < 34; i++) {
            double a = Math.toRadians(20 + 320.0 / 34 * i);
            double r = 15.4 + 1.6 * Rand.u(salt + 25, i);
            int x = (int) Math.round(cx + Math.cos(a) * r), z = (int) Math.round(cz + Math.sin(a) * r);
            if (!d.inside(x, z)) continue;
            int h = 1 + (int) (Rand.u(salt + 26, i) * 4);
            for (int k = 0; k < h; k++) plan.set(x, d.floor + 1 + k, z, BlockSpec.of(k == h - 1 ? "ORANGE_STAINED_GLASS_PANE" : i % 3 == 0 ? "YELLOW_STAINED_GLASS" : "ORANGE_STAINED_GLASS"));
            if (i % 2 == 0) d.hang(x - (int) Math.round(Math.cos(a) * 3), z - (int) Math.round(Math.sin(a) * 3), 2 + i % 3, BlockSpec.of("ORANGE_STAINED_GLASS"), BlockSpec.of("ORANGE_STAINED_GLASS_PANE"));
        }
        // light from the mouth, less of it further in
        for (int x = cx - 15; x <= cx + 21; x += 6) {
            for (int z = cz - 12; z <= cz + 12; z += 6) {
                if (d.share(x, z) < 0.9) plan.set(x, d.floor + 4, z, BlockSpec.of("LIGHT", "level=" + Math.clamp(8 + (x - cx) / 4, 6, 13)));
            }
        }
        // its tracks: every fourth step a pad of glass
        for (int i = 0; i < 14; i++) {
            double s = Math.hypot(end[0] - cx, end[2] - cz) + 2 + i * 3.4;
            int x = (int) Math.floor(cx + s), z = (int) Math.floor(cz + 0.12 * s + (i % 2 == 0 ? 1.4 : -1.4) + 3 * Math.sin(i * 0.35));
            if (plan.get(x, g.top(x, z), z) != null || g.wet(x, z)) continue;
            plan.set(x, g.top(x, z), z, BlockSpec.of("ORANGE_STAINED_GLASS"));
            plan.set(x, g.top(x, z) - 1, z, BlockSpec.of("SMOOTH_SANDSTONE"));
            if (i % 3 == 0) plan.set(x + 1, g.top(x + 1, z), z, BlockSpec.of("YELLOW_STAINED_GLASS"));
        }
        d.anchors(end[0], end[2], Math.hypot(end[0] - cx, end[2] - cz) + 3);
        return plan;
    }
}
