package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Gears;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 녹슨 숲 균열 흔적 (Rustwood rift scar, docs/WORLD.md §3.3): a short, deep crack in the forest floor whose lips
 * have turned to metal — oxidized copper and raw iron grading out through cinnabar-veined granite into leaf litter.
 * Above it hang shards of ground torn upward and a broken gear rim, turning nowhere; violet light seeps from the crack.
 */
public final class RustRift implements SitePlanner {

    @Override
    public String site() {
        return "rustwood_rift_scar";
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
        long salt = ctx.seed;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 16, G - 4, G + 24, 6));
        double ax = Math.cos(Math.toRadians(-58)), az = Math.sin(Math.toRadians(-58));
        for (int x = (int) cx - 16; x <= cx + 16; x++) {
            for (int z = (int) cz - 16; z <= cz + 16; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double along = dx * ax + dz * az, across = -dx * az + dz * ax;
                double oval = Math.hypot(along / 1.5, across) / 8.5 + 0.25 * Rand.patch(salt, x, z, 3);
                if (oval > 1.3) continue;
                int top = g.top(x, z);
                double fis = Math.abs(across + 1.1 * Math.sin(along * 0.6) + 0.5 * Rand.patch(salt + 1, along, 0, 0, 1.5)) - (1.4 - Math.abs(along) * 0.1);
                if (fis < 0 && Math.abs(along) < 12) {
                    int depth = 3 + (int) Math.round(3 * (1 - Math.abs(along) / 12.0));
                    for (int y = top - depth + 1; y <= top + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, top - depth, z, BlockSpec.of(Rand.u(salt + 2, x, z) < 0.35 ? "CRYING_OBSIDIAN" : "OBSIDIAN"));
                    if (Rand.u(salt + 3, x, z) < 0.2) plan.set(x, top - depth + 1, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up"));
                    // the walls of the crack turn to metal
                    for (int y = top - depth + 1; y <= top; y++) {
                        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            if (plan.get(x + o[0], y, z + o[1]) == null) {
                                double u = Rand.u(salt + 4, x + o[0], y, z + o[1]);
                                plan.set(x + o[0], y, z + o[1], BlockSpec.of(u < 0.4 ? "WAXED_OXIDIZED_COPPER" : u < 0.7 ? "RAW_IRON_BLOCK" : "CINNABAR"));
                            }
                        }
                    }
                    continue;
                }
                String m;
                double k = fis < 1.2 ? 0 : oval;
                double p = Rand.patch(salt + 5, x, z, 2);
                if (fis < 0.9) m = p > 0 ? "WAXED_OXIDIZED_CUT_COPPER" : "RAW_IRON_BLOCK";
                else if (k < 0.4) m = p > 0.1 ? "WAXED_WEATHERED_COPPER" : p > -0.3 ? "RAW_COPPER_BLOCK" : "CINNABAR";
                else if (k < 0.7) m = p > 0 ? "GRANITE" : "CINNABAR";
                else if (k < 0.95) m = p > -0.2 ? "COARSE_DIRT" : "GRANITE";
                else m = p > 0.1 ? "ROOTED_DIRT" : "COARSE_DIRT";
                plan.set(x, top, z, BlockSpec.of(m));
                plan.set(x, top + 1, z, BlockSpec.AIR);
                double u = Rand.u(salt + 6, x, z);
                if (k > 0.8 && u < 0.18) plan.set(x, top + 1, z, BlockSpec.of("LEAF_LITTER", "facing=north,segment_amount=" + (1 + (int) (u * 20))));
                else if (k > 0.5 && k < 0.8 && u < 0.05) plan.set(x, top + 1, z, BlockSpec.of("WAXED_EXPOSED_LIGHTNING_ROD", "facing=up"));
            }
        }
        // shards of ground and metal hanging above the crack, rising and shrinking
        Sculpture s = new Sculpture();
        for (int i = 0; i < 10; i++) {
            double t = i / 9.0;
            double a = i * 2.3 + Rand.u(salt + 10, i) * 0.7;
            double r = 2 + 5.5 * (1 - t) + Rand.u(salt + 11, i) * 1.5;
            double y = G + 4 + t * 11 + Rand.u(salt + 12, i) * 1.5;
            double size = 2.2 * (1 - 0.6 * t) + Rand.u(salt + 13, i) * 0.6;
            Rocks.add(s, i % 3 == 0 ? "clod" : "stone", cx + Math.cos(a) * r, y, cz + Math.sin(a) * r, size * 1.1, size * 0.75, size * 0.9, salt + 14 + i, 0);
        }
        Gears.add(s, new double[]{cx + 1.5, G + 9.5, cz - 1.5}, new double[]{0.5, 0.3, 0.81}, 4.2, 9, 1.0, 1.2, 0, 1.4, 12);
        // the gear is broken: a third of the rim carved away
        s.carve(gg.resona.zone.build.sculpt.Sdfs.sphere(cx + 4.5, G + 7.5, cz - 3.5, 3.4), new double[]{cx, G + 3, cz - 8, cx + 9, G + 12, cz + 1}, 0);
        Mat[] dark = {Mat.of("BLACKSTONE"), Mat.of("TUFF"), Mat.of("GRANITE"), Mat.of("GRANITE")};
        Skin gear = Gears.skin(salt + 20, 0.7, G, null);
        Skin skin = c -> {
            if (c.part.equals(Gears.RIM) || c.part.equals(Gears.HUB)) return gear.pick(c);
            if (c.part.equals("clod") && c.ny > 0.55) return Mat.of("PODZOL", null, null, null);
            if (c.part.equals("clod")) return c.ny < -0.4 ? Mat.of("ROOTED_DIRT", null, null, null) : Mat.of("COARSE_DIRT", null, null, null);
            if (c.ny < -0.45 && Rand.patch(salt + 21, c.x, c.y, c.z, 1.5) > 0.35) return Mat.of("RAW_COPPER_BLOCK", null, null, null);
            return Skin.ramp(dark, Skin.light(c, Rand.patch(salt + 22, c.x, c.y, c.z, 2.5)));
        };
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(Gears.RIM), G + 2));
        for (var e : java.util.List.copyOf(plan.cells().entrySet())) {
            if (!e.getValue().material().equals("ROOTED_DIRT")) continue;
            long key = e.getKey();
            int x = BlockPlan.keyX(key), y = BlockPlan.keyY(key), z = BlockPlan.keyZ(key);
            if (y <= G + 2 || vox.solid(x, y - 1, z) || Rand.u(salt + 23, x, y, z) > 0.5) continue;
            plan.set(x, y - 1, z, BlockSpec.of("HANGING_ROOTS"));
        }
        for (int i = -8; i <= 8; i += 4) {
            int x = (int) Math.floor(cx + ax * i), z = (int) Math.floor(cz + az * i);
            plan.setIfAbsent(x, g.top(x, z) + 1, z, BlockSpec.of("LIGHT", "level=8"));
        }
        plan.anchor(new BlockPlan.Anchor("view", cx + 16, g.top((int) cx + 16, (int) cz + 12) + 2, cz + 12, Props.yaw(-16, -12), -12));
        return plan;
    }
}
