package gg.resona.zone.build.dunes;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 균열 흔적 (Glass Dunes rift scar) (docs/WORLD.md §3.4, §6): where the rift opened, the sand melted to glass. A
 * jagged fissure floored with crying obsidian runs through an oval of vitrified ground — black tinted glass at the
 * lip grading through brown and orange stained glass into scorched red sand — and lumps of fused sand and glass
 * hang above it in an arch, rock lumps with torn glassy undersides and tumbling shards of violet rift glass with
 * light in their cores. Violet light seeps from the crack at night.
 */
public final class DunesRiftScar implements SitePlanner {

    @Override
    public String site() {
        return "dunes_rift_scar";
    }

    @Override
    public int version() {
        return 4;
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = ctx.y > 0 ? ctx.y : g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 18, G - 4, G + 22, 4));
        double ax = Math.cos(Math.toRadians(-24)), az = Math.sin(Math.toRadians(-24));
        for (int x = (int) cx - 18; x <= cx + 18; x++) {
            for (int z = (int) cz - 18; z <= cz + 18; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double along = dx * ax + dz * az, across = -dx * az + dz * ax;
                double oval = Math.hypot(along / 1.4, across) / 10.5 + 0.22 * Rand.patch(salt, x, z, 3.5);
                if (oval > 1.3) continue;
                int top = g.top(x, z);
                double fis = Math.abs(across + 1.5 * Math.sin(along * 0.5) + 0.6 * Rand.patch(salt + 1, along, 0, 0, 2)) - (1.7 - Math.abs(along) * 0.1);
                if (fis < 0 && Math.abs(along) < 13) {
                    int depth = 2 + (int) Math.round(3 * (1 - Math.abs(along) / 13.0));
                    for (int y = top - depth + 1; y <= top + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, top - depth, z, BlockSpec.of(Rand.u(salt + 2, x, z) < 0.4 ? "CRYING_OBSIDIAN" : "OBSIDIAN"));
                    for (int y = top - depth - 2; y < top - depth; y++) plan.set(x, y, z, BlockSpec.of("SANDSTONE"));
                    if (Rand.u(salt + 3, x, z) < 0.2) plan.set(x, top - depth + 1, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up,waterlogged=false"));
                    continue;
                }
                double k = oval;
                String m;
                if (fis < 0.9) m = "TINTED_GLASS";
                else if (k < 0.35) m = Rand.patch(salt + 4, x, z, 2) > 0 ? "TINTED_GLASS" : "BLACK_STAINED_GLASS";
                else if (k < 0.55) m = Rand.patch(salt + 5, x, z, 2) > -0.1 ? "BROWN_STAINED_GLASS" : "TINTED_GLASS";
                else if (k < 0.75) m = Rand.patch(salt + 6, x, z, 2) > 0.1 ? "ORANGE_STAINED_GLASS" : "RED_SAND";
                else if (k < 1.0) m = Rand.patch(salt + 7, x, z, 2) > 0.2 ? "RED_SANDSTONE" : "RED_SAND";
                else m = Rand.patch(salt + 8, x, z, 1.5) > 0.3 ? "RED_SAND" : "SAND";
                plan.set(x, top, z, BlockSpec.of(m));
                if (m.endsWith("GLASS")) plan.set(x, top - 1, z, BlockSpec.of("SANDSTONE"));
                plan.set(x, top + 1, z, BlockSpec.AIR);
                if (m.equals("RED_SAND") && Rand.u(salt + 9, x, z) < 0.1) plan.set(x, top + 1, z, BlockSpec.of("DEAD_BUSH"));
                if (m.endsWith("GLASS") && Rand.u(salt + 10, x, z) < 0.05) plan.set(x, top + 1, z, BlockSpec.of("SMALL_AMETHYST_BUD", "facing=up,waterlogged=false"));
            }
        }
        // fused lumps thrown up out of the crack and frozen there: an arch of debris over the fissure, the biggest
        // lumps low at the ends, small ones high in the middle, each turning a little off the axis
        Sculpture s = new Sculpture();
        // (client v3: 15 lumps of r 1.3–3.1 on a 24-block arch touched and fused into one orange blob — now fewer,
        // smaller pieces on a longer, higher arch with clear sky between them, sand-toned on top)
        int n = 12;
        java.util.List<int[]> cores = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            double along = -15 + 30 * t + (Rand.u(salt + 11, i) - 0.5) * 1.2;
            double across = (i % 2 == 0 ? -1 : 1) * (1.0 + Rand.u(salt + 12, i) * 2.5);
            double y = G + 3.0 + 13 * Math.sin(Math.PI * t) + Rand.u(salt + 13, i) * 1.5;
            double size = 0.75 + 1.05 * (1 - Math.sin(Math.PI * t)) + Rand.u(salt + 14, i) * 0.35;
            double x = cx + ax * along - az * across, z = cz + az * along + ax * across;
            if (i % 3 == 1) {
                // a shard of rift glass, tumbling: a tilted crystal with light caught in its core
                double yaw = Rand.u(salt + 16, i) * Math.PI * 2, tilt = 0.5 + Rand.u(salt + 17, i) * 0.9;
                double L = 2.2 + size * 1.4;
                double ux = Math.cos(yaw) * Math.sin(tilt), uy = Math.cos(tilt), uz = Math.sin(yaw) * Math.sin(tilt);
                double[] p0 = {x - ux * L / 2, y - uy * L / 2, z - uz * L / 2}, p1 = {x + ux * L / 2, y + uy * L / 2, z + uz * L / 2};
                double r = 0.75 + size * 0.3;
                s.add("glass", gg.resona.zone.build.sculpt.Forms.crystal(p0, p1, r, 0.55, Rand.u(salt + 18, i) * Math.PI),
                        new double[]{Math.min(p0[0], p1[0]) - r - 1, Math.min(p0[1], p1[1]) - r - 1, Math.min(p0[2], p1[2]) - r - 1,
                                Math.max(p0[0], p1[0]) + r + 1, Math.max(p0[1], p1[1]) + r + 1, Math.max(p0[2], p1[2]) + r + 1}, 0);
                cores.add(new int[]{(int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)});
            } else {
                Rocks.add(s, "sand", x, y, z, size * 1.1, size * 0.95, size, salt + 15 + i, 0);
            }
        }
        Mat[] sand = {Mat.of("RED_SANDSTONE"), Mat.of("SANDSTONE"), Mat.of("CUT_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE")};
        Skin skin = c -> {
            if (c.part.equals("glass")) {
                double q = Rand.patch(salt + 19, c.x, c.y, c.z, 1.2);
                return Mat.of(q > 0.35 ? "MAGENTA_STAINED_GLASS" : q > -0.3 ? "PURPLE_STAINED_GLASS" : "TINTED_GLASS", null, null, null);
            }
            // undersides torn out of the vitrified crust (a ragged edge, not a band); tops still sand-coloured
            double edge = c.ny + 0.35 * Rand.patch(salt + 23, c.x, c.y, c.z, 1.3);
            if (edge < -0.5) return Rand.patch(salt + 20, c.x, c.y, c.z, 1.5) > 0.25 ? Mat.of("TINTED_GLASS", null, null, null) : Mat.of("CRYING_OBSIDIAN", null, null, null);
            if (edge < -0.25) return Rand.patch(salt + 24, c.x, c.y, c.z, 1.5) > 0 ? Mat.of("BROWN_STAINED_GLASS", null, null, null) : Mat.of("TERRACOTTA", null, null, null);
            if (c.ny > 0.7 && Rand.patch(salt + 22, c.x, c.y, c.z, 2) > 0.45) return Mat.of("SMOOTH_SANDSTONE");
            return Skin.ramp(sand, Skin.light(c, Rand.patch(salt + 21, c.x, c.y, c.z, 2.5)));
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), G + 1));
        for (int[] c : cores) plan.set(c[0], c[1], c[2], BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
        for (int i = -11; i <= 11; i += 3) {
            int x = (int) Math.floor(cx + ax * i), z = (int) Math.floor(cz + az * i);
            // the crack glows: violet froglight set into the fissure floor (cells above were cleared, so look down)
            for (int y = g.top(x, z) + 1; y > g.top(x, z) - 7; y--) {
                BlockSpec at = plan.get(x, y, z), below = plan.get(x, y - 1, z);
                if ((at == null || at.isAir()) && below != null && !below.isAir()) {
                    if (below.material().contains("OBSIDIAN")) plan.set(x, y - 1, z, BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
                    else plan.set(x, y, z, BlockSpec.of("LIGHT", "level=8"));
                    break;
                }
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx - 18, g.top((int) cx - 18, (int) cz + 14) + 2, cz + 14, -128, -14));
        return plan;
    }
}
