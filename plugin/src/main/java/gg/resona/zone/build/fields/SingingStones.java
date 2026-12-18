package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Megaliths;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 노래하는 선돌 (Singing Stones, docs/WORLD.md §3.2): seven pierced standing stones in an arc open to the south, their
 * wind holes bored north–south so the north wind sings through them. The tallest stands in the middle; the arc steps
 * down to either side, one stone has broken to a stump and its top lies in the grass. A recumbent altar stone in the
 * hollow of the arc carries candles and a resonance shard (amethyst) left by pilgrims. From the approach the sky shows
 * through every hole.
 */
public final class SingingStones implements SitePlanner {

    @Override
    public String site() {
        return "singing_stones";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public int priority() {
        return 30;
    }

    static final Rocks.Palette MENHIR = new Rocks.Palette(
            new Mat[]{Mat.of("TUFF"), Mat.of("ANDESITE"), Mat.of("STONE"), Mat.of("POLISHED_ANDESITE")},
            Mat.of("MOSS_BLOCK"), Mat.of("MOSSY_COBBLESTONE"), null, Mat.of("MOSSY_COBBLESTONE"));

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 17, G - 2, G + 16, 6));

        Sculpture s = new Sculpture();
        // arc on the north side: angles 200..340 degrees (x = cos, z = sin; north = 270)
        double[] heights = {6.0, 8.0, 9.5, 12.0, 9.0, 0, 6.5};
        double R = 13.0;
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(198 + i * (144.0 / 6) + (Rand.u(salt, i) - 0.5) * 6);
            double r = R + (Rand.u(salt + 1, i) - 0.5) * 1.6;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            int y = g.top((int) Math.floor(x), (int) Math.floor(z)) + 1;
            double facing = Math.toDegrees(a) + 180;     // faces the centre: holes run north-south through the arc
            double w = 2.0 + Rand.u(salt + 2, i) * 1.1, t = 1.4 + Rand.u(salt + 3, i) * 0.5;
            if (heights[i] == 0) {
                Megaliths.stump(s, "rock", x, y, z, facing, 3.2, w, t, salt + 10 + i);
                // its broken top lies beside it, fallen outward
                double fa = a + 0.25;
                Megaliths.fallen(s, "rock", cx + Math.cos(fa) * (r + 4.2), g.top((int) (cx + Math.cos(fa) * (r + 4.2)),
                        (int) (cz + Math.sin(fa) * (r + 4.2))) + 0.2, cz + Math.sin(fa) * (r + 4.2), Math.toDegrees(fa) + 70,
                        6.0, w * 0.9, t, salt + 30);
                continue;
            }
            double lean = -4 + Rand.u(salt + 4, i) * 9;   // some lean back from the centre, some toward it
            Megaliths.standing(s, "rock", x, y, z, facing, heights[i], w, t, lean, 0.68 + Rand.u(salt + 5, i) * 0.08,
                    0.75 + 0.25 * (heights[i] / 11.5), salt + 20 + i);
        }
        // the altar stone in the hollow of the arc, and two low kerb stones
        Megaliths.recumbent(s, "rock", cx, G + 1, cz - 2.5, 0, 4.6, 2.2, 1.4, salt + 40);
        Rocks.add(s, "rock", cx - 6.5, G + 0.6, cz + 3.5, 1.4, 0.8, 1.1, salt + 41, 0);
        Rocks.add(s, "rock", cx + 7.2, G + 0.5, cz + 2.0, 1.1, 0.7, 1.3, salt + 42, 0);
        Voxelizer.Result vox = Voxelizer.voxelize(s, Rocks.skin(MENHIR, G + 1, salt + 50, null, "rock"), plan,
                new Voxelizer.Options(1.6, Set.of(), G - 3));

        // altar dressing: candles, an amethyst shard, a cornflower posy
        int ax = (int) Math.floor(cx), az = (int) Math.floor(cz - 2.5);
        int at = G + 1;
        while (vox.solid(ax, at + 1, az)) at++;
        put(plan, vox, ax - 1, at + 1, az, BlockSpec.of("WHITE_CANDLE", "candles=3,lit=true"));
        put(plan, vox, ax + 1, at + 1, az, BlockSpec.of("AMETHYST_CLUSTER", "facing=up"));
        put(plan, vox, ax, at + 1, az - 1, BlockSpec.of("YELLOW_CANDLE", "candles=2,lit=true"));
        put(plan, vox, ax, at + 1, az + 1, BlockSpec.of("POTTED_CORNFLOWER"));
        plan.setIfAbsent(ax, G + 2, az + 3, BlockSpec.of("LIGHT", "level=7"));

        // worn turf inside the arc, a pilgrim track out to the south
        Paths.lay(plan, g, new double[]{cx, cz + 1, cx + 3, cz + 9, cx + 9, cz + 20, cx + 12, cz + 34}, 2.0, Paths.TRACK, salt + 60);
        for (int x = (int) cx - 17; x <= cx + 17; x++) {
            for (int z = (int) cz - 17; z <= cz + 17; z++) {
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                if (d > 17) continue;
                int y = g.top(x, z);
                if (vox.solid(x, y + 1, z) || plan.get(x, y + 1, z) != null || plan.get(x, y, z) != null) continue;
                // trodden ring just inside the stones
                double ring = Math.abs(d - 7.5) + 1.2 * Rand.patch(salt + 70, x, z, 3);
                if (ring < 1.2 && z + 0.5 < cz + 3) {
                    plan.set(x, y, z, BlockSpec.of(Rand.patch(salt + 71, x, z, 2) > 0.2 ? "COARSE_DIRT" : "DIRT_PATH"));
                    continue;
                }
                Cover.column(plan, g, x, z, d < 9 ? Cover.KNOLL : Cover.FIELDS, salt + 72);
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx + 4, G + 2, cz + 26, BellowingRam.yawToward(cx + 4, cz + 26, cx, cz), -10));
        return plan;
    }

    private static void put(BlockPlan plan, Voxelizer.Result vox, int x, int y, int z, BlockSpec b) {
        if (!vox.solid(x, y, z) && vox.solid(x, y - 1, z)) plan.set(x, y, z, b);
    }
}
