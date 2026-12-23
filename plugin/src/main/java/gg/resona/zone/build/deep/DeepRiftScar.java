package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 심연 균열 흔적 (deep rift scar) (docs/WORLD.md §3.7, §6): on the south floor of the crater. Here the rift did not tear
 * the ground open so much as pull it upward: a star-shaped crack of crying obsidian and amethyst in a disc of
 * scorched floor (crying obsidian → blackstone → tuff → cobbled deepslate), and above it a slow spiral column of
 * debris rising out of the crack — rock lumps whose undersides tore away as crying obsidian, and violet crystal
 * shards (purple / magenta glass round a pearlescent core), smaller and sparser the higher they climb.
 */
public final class DeepRiftScar implements SitePlanner {

    @Override
    public String site() {
        return "deep_rift_scar";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xD1F7;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 15, G - 4, G + 30, 4));
        // a star crack: five arms of unequal length
        int arms = 5;
        double[] armA = new double[arms], armL = new double[arms];
        for (int i = 0; i < arms; i++) {
            armA[i] = i * Math.PI * 2 / arms + (Rand.u(salt, i) - 0.5) * 0.6;
            armL[i] = 6 + Rand.u(salt + 1, i) * 6;
        }
        for (int x = (int) cx - 15; x <= cx + 15; x++) {
            for (int z = (int) cz - 15; z <= cz + 15; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz, d = Math.hypot(dx, dz);
                double disc = d / 11.0 + 0.3 * Rand.patch(salt + 2, x, z, 3);
                if (disc > 1.25) continue;
                int top = g.top(x, z);
                if (Math.abs(top - G) > 5) continue;
                double a = Math.atan2(dz, dx);
                double crack = 99;
                for (int i = 0; i < arms; i++) {
                    double da = Math.IEEEremainder(a - armA[i], Math.PI * 2);
                    double along = d * Math.cos(da), across = Math.abs(d * Math.sin(da)) + 0.5 * Rand.patch(salt + 3, x, z, 1.6);
                    if (along < -1 || along > armL[i]) continue;
                    double w = 1.7 * (1 - along / armL[i]) + 0.3;
                    crack = Math.min(crack, across - w);
                }
                if (d < 2.2) crack = Math.min(crack, d - 2.2);
                if (crack < 0) {
                    int depth = 2 + (int) Math.round(3 * Math.max(0, 1 - d / 10));
                    for (int y = top - depth + 1; y <= top + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, top - depth, z, BlockSpec.of(Rand.u(salt + 4, x, z) < 0.5 ? "CRYING_OBSIDIAN" : "OBSIDIAN"));
                    if (Rand.u(salt + 5, x, z) < 0.2) plan.set(x, top - depth + 1, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up,waterlogged=false"));
                    continue;
                }
                double q = Rand.patch(salt + 6, x, z, 2);
                String m;
                if (crack < 0.9) m = q > 0.1 ? "CRYING_OBSIDIAN" : "AMETHYST_BLOCK";
                else if (disc < 0.45) m = q > -0.1 ? "BLACKSTONE" : "OBSIDIAN";
                else if (disc < 0.75) m = q > 0.2 ? "BLACKSTONE" : q > -0.3 ? "POLISHED_BLACKSTONE" : "TUFF";
                else if (disc < 1.05) m = q > 0.25 ? "TUFF" : q > -0.25 ? "COBBLED_DEEPSLATE" : "BLACKSTONE";
                else m = q > 0.3 ? "TUFF" : "COBBLED_DEEPSLATE";
                plan.set(x, top, z, BlockSpec.of(m));
                plan.set(x, top + 1, z, BlockSpec.AIR);
                if (crack < 2 && Rand.u(salt + 7, x, z) < 0.12) plan.set(x, top + 1, z, BlockSpec.of("SMALL_AMETHYST_BUD", "facing=up,waterlogged=false"));
            }
        }
        // the rising spiral of debris
        Sculpture s = new Sculpture();
        int n = 14;
        List<int[]> cores = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            double a = t * Math.PI * 3.2 + Rand.u(salt + 11, i) * 0.5;
            double r = 2.5 + 4.5 * t + Rand.u(salt + 12, i) * 1.2;
            double y = G + 3 + 22 * Math.pow(t, 0.85) + Rand.u(salt + 13, i) * 1.5;
            double size = 2.4 - 1.5 * t + Rand.u(salt + 14, i) * 0.4;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            if (i % 3 == 1) {
                double yaw = Rand.u(salt + 16, i) * Math.PI * 2, tilt = 0.3 + Rand.u(salt + 17, i) * 0.8;
                double L = 2.2 + size * 1.6;
                double ux = Math.cos(yaw) * Math.sin(tilt), uy = Math.cos(tilt), uz = Math.sin(yaw) * Math.sin(tilt);
                double[] p0 = {x - ux * L / 2, y - uy * L / 2, z - uz * L / 2}, p1 = {x + ux * L / 2, y + uy * L / 2, z + uz * L / 2};
                double rr = 0.75 + size * 0.3;
                s.add("shard", Forms.crystal(p0, p1, rr, 0.55, Rand.u(salt + 18, i) * Math.PI),
                        new double[]{Math.min(p0[0], p1[0]) - rr - 1, Math.min(p0[1], p1[1]) - rr - 1, Math.min(p0[2], p1[2]) - rr - 1,
                                Math.max(p0[0], p1[0]) + rr + 1, Math.max(p0[1], p1[1]) + rr + 1, Math.max(p0[2], p1[2]) + rr + 1}, 0);
                cores.add(new int[]{(int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)});
            } else {
                Rocks.add(s, "rock", x, y, z, size * 1.1, size * 0.9, size, salt + 15 + i, 0);
            }
        }
        Mat[] rock = {Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE"), Mat.of("TUFF"), Mat.of("POLISHED_DEEPSLATE")};
        Skin skin = c -> {
            if (c.part.equals("shard")) {
                double q = Rand.patch(salt + 19, c.x, c.y, c.z, 1.2);
                return Mat.of(q > 0.3 ? "PURPLE_STAINED_GLASS" : q > -0.3 ? "MAGENTA_STAINED_GLASS" : "AMETHYST_BLOCK", null, null, null);
            }
            double edge = c.ny + 0.35 * Rand.patch(salt + 23, c.x, c.y, c.z, 1.3);
            if (edge < -0.45) return Mat.of(Rand.patch(salt + 20, c.x, c.y, c.z, 1.5) > 0.1 ? "CRYING_OBSIDIAN" : "OBSIDIAN", null, null, null);
            if (edge < -0.15) return Mat.of(Rand.patch(salt + 24, c.x, c.y, c.z, 1.5) > 0 ? "BLACKSTONE" : "TUFF", null, null, null);
            return Skin.ramp(rock, Skin.light(c, Rand.patch(salt + 21, c.x, c.y, c.z, 2.5)));
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), G + 1));
        for (int[] c : cores) plan.set(c[0], c[1], c[2], BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
        plan.anchor(new BlockPlan.Anchor("view", cx + 16, g.top((int) cx + 16, (int) cz - 12) + 2, cz - 12, TheClapper.yaw(-16, 12), -18));
        gg.resona.zone.build.kit.Giants.build(plan, ctx, "hollow_deep", null, salt + 7000);
        return plan;
    }
}
