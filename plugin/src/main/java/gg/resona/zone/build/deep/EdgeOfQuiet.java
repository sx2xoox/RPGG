package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Megaliths;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 고요의 가장자리 (The Edge of Quiet) (docs/WORLD.md §3.7): on the east floor of the crater, where sounds arrive late.
 * The Silent Order set a ring of nine standing stones round a hollow here and cut rings into the ground between them —
 * as if the place were an ear. The stones are deepslate veined with sculk (the deep's own listening tissue grew into
 * the cuts), they lean outward like something pushed them, two have fallen. In the middle a low listening stone with
 * a hollow top holds candles; three broken rings of polished deepslate are set into the floor round it, and sculk
 * spreads from the centre in a blot that fades into the deepslate floor.
 */
public final class EdgeOfQuiet implements SitePlanner {

    public static final String SITE = "edge_of_quiet";

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xE0;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 18, G - 2, G + 18, 6));

        Sculpture s = new Sculpture();
        int n = 9;
        double R = 12.5;
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(i * 360.0 / n + (Rand.u(salt, i) - 0.5) * 10);
            double r = R + (Rand.u(salt + 1, i) - 0.5) * 1.4;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            int y = g.top((int) Math.floor(x), (int) Math.floor(z)) + 1;
            double facing = Math.toDegrees(a);            // faces outward: lean > 0 tips them away from the centre
            double w = 2.2 + Rand.u(salt + 2, i) * 1.0, t = 1.3 + Rand.u(salt + 3, i) * 0.5;
            double h = 7 + 5 * Math.abs(Math.sin(i * 1.7 + 0.4)) + Rand.u(salt + 4, i) * 1.5;
            if (i == 2 || i == 6) {
                Megaliths.stump(s, "stone", x, y, z, facing, 2.4, w, t, salt + 10 + i);
                double fa = a + (i == 2 ? 0.22 : -0.2);
                double fx = cx + Math.cos(fa) * (r + 4.5), fz = cz + Math.sin(fa) * (r + 4.5);
                Megaliths.fallen(s, "stone", fx, g.top((int) Math.floor(fx), (int) Math.floor(fz)) + 0.2, fz,
                        Math.toDegrees(fa) + 80, h - 2, w * 0.9, t, salt + 30 + i);
                continue;
            }
            Megaliths.standing(s, "stone", x, y, z, facing, h, w, t, 4 + Rand.u(salt + 5, i) * 6, i % 3 == 0 ? 0.62 : 0, 0.7, salt + 20 + i);
        }
        Megaliths.recumbent(s, "stone", cx, G + 1, cz, 35, 3.6, 2.6, 1.3, salt + 40);
        Rocks.add(s, "stone", cx - 7.5, G + 0.5, cz + 4.5, 1.3, 0.8, 1.1, salt + 41, 0);
        Rocks.add(s, "stone", cx + 5.0, G + 0.5, cz - 7.0, 1.0, 0.6, 1.2, salt + 42, 0);
        Mat[] dark = {Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE"), Mat.of("DEEPSLATE"), Mat.of("POLISHED_DEEPSLATE"), Mat.of("DEEPSLATE_TILES")};
        Skin skin = c -> {
            // sculk grows up out of the ground into the cuts and creases: low and enclosed cells first
            double grow = (G + 4 - c.y) / 6.0 + 0.8 * c.enclosure + 0.5 * Rand.patch(salt + 50, c.x, c.y, c.z, 1.6);
            if (grow > 0.85) return Mat.of("SCULK", null, null, null);
            double vein = Math.abs(Rand.patch(salt + 51, c.x, c.y, c.z, 2.0));
            if (vein < 0.07 && grow > 0.1) return Mat.of("SCULK", null, null, null);
            return Skin.ramp(dark, Skin.light(c, Rand.patch(salt + 52, c.x, c.y, c.z, 2.5)));
        };
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), G - 3));

        // the floor: three broken rings of polished deepslate, sculk blot from the centre fading out
        for (int x = (int) cx - 18; x <= cx + 18; x++) {
            for (int z = (int) cz - 18; z <= cz + 18; z++) {
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                if (d > 18) continue;
                int y = g.top(x, z);
                if (Math.abs(y - G) > 3 || vox.solid(x, y + 1, z) || plan.get(x, y, z) != null) continue;
                double ang = Math.atan2(z + 0.5 - cz, x + 0.5 - cx);
                boolean ring = false;
                for (double rr : new double[]{4.5, 7.5, 10.0}) {
                    double gap = Math.sin(ang * (rr > 8 ? 5 : 3) + rr) ;
                    if (Math.abs(d - rr) < 0.55 && gap > -0.55) ring = true;
                }
                double blot = d / 15.0 + 0.45 * Rand.patch(salt + 60, x, 0, z, 3.0);
                String m;
                if (ring) m = blot < 0.5 && Rand.u(salt + 61, x, z) > 0.6 ? "SCULK" : "POLISHED_DEEPSLATE";
                else if (blot < 0.45) m = "SCULK";
                else if (blot < 0.7) m = Rand.patch(salt + 62, x, 0, z, 1.3) > 0 ? "SCULK" : "DEEPSLATE";
                else continue;
                plan.set(x, y, z, BlockSpec.of(m));
                if (m.equals("DEEPSLATE") && Rand.u(salt + 63, x, z) > 0.75) {
                    plan.set(x, y + 1, z, BlockSpec.of("SCULK_VEIN", "down=true,east=false,north=false,south=false,up=false,west=false,waterlogged=false"));
                }
            }
        }
        // the listening stone's hollow: candles (cyan and white), unlit by day in the quiet
        int ax = (int) Math.floor(cx), az = (int) Math.floor(cz), at = G + 1;
        while (vox.solid(ax, at + 1, az)) at++;
        plan.set(ax, at + 1, az, BlockSpec.of("CYAN_CANDLE", "candles=3,lit=true"));
        if (!vox.solid(ax + 1, at + 1, az) && vox.solid(ax + 1, at, az)) plan.set(ax + 1, at + 1, az, BlockSpec.of("WHITE_CANDLE", "candles=2,lit=true"));
        DeepKit.hushMark(plan, (int) Math.floor(cx) - 9, G + 1, (int) Math.floor(cz) + 9, gg.resona.zone.worldgen.Dir.of(1, -1));
        plan.anchor(new BlockPlan.Anchor("view", cx - 22, G + 2, cz + 16, TheClapper.yaw(22, -16), -8));
        return plan;
    }
}
