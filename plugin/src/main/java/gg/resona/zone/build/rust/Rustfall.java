package gg.resona.zone.build.rust;

import gg.resona.zone.build.kit.Waysides;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.IronTrees;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 녹물 폭포 (Rustfall, docs/WORLD.md §3.3): an iron spring breaks out high on a granite crag on the east bank of the
 * Rustwater and falls in three steps — a spout, two stone basins, a plunge pool — into the river. Everything the water
 * touches is stained: orange and red terracotta, raw copper, cinnabar under the basins, so the shallow water reads
 * rust-orange over its beds while the deep river stays copper-green. Spray moss and ferns cling round the falls; the
 * river itself drops over a rock sill below the crag in a short run of rapids.
 *
 * <p>The site also carries the Rustwood road works that have no site of their own ({@link RustRoads}): the trestle
 * causeway along the tarn shore, the covered bridge over the outlet and the trail to the stag's cliff.
 */
public final class Rustfall implements SitePlanner {

    @Override
    public String site() {
        return "rustfall";
    }

    @Override
    public int version() {
        return 4;
    }

    @Override
    public int priority() {
        return 30;
    }

    /** One basin of the cascade: centre, radii, water level (top water block), outflow lip direction. */
    record Pool(double x, double z, double rx, double rz, int level, int lipDx, int lipDz) {
        double d(int px, int pz) {
            return Math.hypot((px + 0.5 - x) / rx, (pz + 0.5 - z) / rz);
        }
    }

    private static final Mat[] STAIN = {Mat.of("BROWN_TERRACOTTA", null, null, null), Mat.of("RED_TERRACOTTA", null, null, null),
            Mat.of("TERRACOTTA", null, null, null), Mat.of("ORANGE_TERRACOTTA", null, null, null)};
    private static final Mat[] CRAG = {Mat.of("TUFF"), Mat.of("GRANITE"), Mat.of("GRANITE"), Mat.of("POLISHED_GRANITE")};

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        plan.sweep(BlockPlan.SweepOp.circle(-801.5, -1104.5, 18, 74, 110, 8));

        Pool[] pools = {
                new Pool(-806.0, -1104.5, 2.4, 2.9, 91, -1, 0),
                new Pool(-810.5, -1103.0, 2.9, 3.4, 85, -1, 0),
                new Pool(-817.5, -1102.0, 5.2, 4.6, 77, -1, 0),
        };
        List<int[]> wet = new ArrayList<>();   // x, z of every water column, for staining
        // ------------------------------------------------ the crag
        Sculpture s = new Sculpture();
        Rocks.add(s, Rocks.ROCK, -797.5, 83, -1104.5, 9.5, 9, 13.5, salt, 0);
        Rocks.addColumn(s, Rocks.ROCK, -800.5, -1101.5, 76, 100.5, 7.0, 3.6, salt + 1, 2.5);
        Rocks.addColumn(s, Rocks.ROCK, -795.5, -1113.5, 76, 95, 5.6, 3.0, salt + 2, 2.5);
        Rocks.addColumn(s, Rocks.ROCK, -802.5, -1093.5, 76, 88.5, 4.4, 2.4, salt + 3, 2);
        Rocks.add(s, Rocks.ROCK, -806.5, 88.2, -1104.5, 4.6, 3.6, 4.8, salt + 4, 1.5);     // ledge under basin 1
        Rocks.add(s, Rocks.ROCK, -810.5, 81.0, -1103.0, 5.0, 4.6, 5.4, salt + 5, 1.5);     // ledge under basin 2
        Rocks.add(s, Rocks.ROCK, -790.5, 80, -1097.5, 5, 4, 5, salt + 6, 2);               // back slope (the way up)
        Rocks.add(s, Rocks.ROCK, -789.5, 79, -1112.5, 4.5, 3.5, 4.5, salt + 7, 2);
        Skin skin = c -> {
            double near = 99;
            for (int[] w : wet) near = Math.min(near, Math.hypot(c.x - w[0], c.z - w[1]));
            double v = Rand.patch(salt + 10, c.x, c.y * 0.25, c.z, 1.8);
            if (near < 1.1 && c.y <= 92) return Skin.ramp(STAIN, Skin.light(c, v));
            if (near < 2.4 && c.y <= 93) {
                if (c.ny > 0.35) return Mat.of(v > 0 ? "MOSS_BLOCK" : "MOSSY_COBBLESTONE", null, null, null);
                return v > 0.25 ? Mat.of("RAW_COPPER_BLOCK", null, null, null) : Skin.ramp(STAIN, Skin.light(c, v) * 0.7 + 0.25);
            }
            // rust drips: long vertical streaks under the brow of the crag
            double drip = Rand.patch(salt + 11, c.x * 1.3, c.y * 0.08, c.z * 1.3, 1.6);
            if (c.ny < 0.3 && drip > 0.45) return Mat.of(drip > 0.62 ? "ORANGE_TERRACOTTA" : "TERRACOTTA", null, null, null);
            if (c.ny < 0.25 && Rand.patch(salt + 12, c.x * 0.7, c.y * 1.4, c.z * 0.7, 1.3) > 0.6) return Mat.of("COPPER_ORE", null, null, null);
            if (c.ny > 0.7 && Rand.patch(salt + 13, c.x, 0, c.z, 3) > 0.15) return Mat.of("MOSS_BLOCK", null, null, null);
            return Skin.ramp(CRAG, Skin.light(c, v));
        };
        // water columns first (the skin needs them): basins, falls, the plunge pool
        for (Pool p : pools) {
            for (int x = (int) Math.floor(p.x - p.rx - 2); x <= p.x + p.rx + 2; x++) {
                for (int z = (int) Math.floor(p.z - p.rz - 2); z <= p.z + p.rz + 2; z++) if (p.d(x, z) <= 1.45) wet.add(new int[]{x, z});
            }
        }
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(2.0, Set.of(), 70));
        // ------------------------------------------------ basins: bed, rim, water, open sky above
        for (int i = 0; i < pools.length; i++) {
            Pool p = pools[i];
            boolean plunge = i == pools.length - 1;
            for (int x = (int) Math.floor(p.x - p.rx - 2); x <= p.x + p.rx + 2; x++) {
                for (int z = (int) Math.floor(p.z - p.rz - 2); z <= p.z + p.rz + 2; z++) {
                    double d = p.d(x, z) + 0.12 * Rand.patch(salt + 20 + i, x, z, 1.5);
                    if (d > 1.5) continue;
                    int depth = plunge ? 4 : 2;
                    if (d <= 1.0) {
                        for (int y = p.level - depth + 1; y <= p.level; y++) plan.set(x, y, z, BlockSpec.of("WATER", "level=0"));
                        String bed = Rand.u(salt + 30, x, z) < 0.35 ? "CINNABAR" : Rand.u(salt + 31, x, z) < 0.6 ? "RAW_COPPER_BLOCK" : "ORANGE_TERRACOTTA";
                        if (plunge && d > 0.55) bed = "GRAVEL";
                        plan.set(x, p.level - depth, z, BlockSpec.of(bed));
                        for (int y = p.level + 1; y <= p.level + 4; y++) plan.set(x, y, z, BlockSpec.AIR);
                        if (!plunge) fillDown(plan, g, vox, x, p.level - depth - 1, z, "GRANITE");
                    } else if (!plunge) {
                        // rim: rock to the water line, one lower at the lip
                        boolean lip = (p.lipDx != 0 && Integer.signum((int) Math.round(x + 0.5 - p.x)) == p.lipDx && Math.abs(z + 0.5 - p.z) < 1.2)
                                || (p.lipDz != 0 && Integer.signum((int) Math.round(z + 0.5 - p.z)) == p.lipDz && Math.abs(x + 0.5 - p.x) < 1.2);
                        int top = lip ? p.level - 1 : p.level + (d < 1.25 ? 0 : 1);
                        for (int y = p.level - depth; y <= top; y++) {
                            if (!vox.solid(x, y, z)) plan.set(x, y, z, BlockSpec.of(y == top && !lip ? "MOSSY_COBBLESTONE" : "GRANITE"));
                        }
                        for (int y = top + 1; y <= p.level + 3; y++) if (!vox.solid(x, y, z) || y > p.level + 1) plan.set(x, y, z, BlockSpec.AIR);
                        if (lip) plan.set(x, p.level, z, BlockSpec.of("WATER", "level=1"));
                        fillDown(plan, g, vox, x, p.level - depth - 1, z, "GRANITE");
                    } else {
                        // plunge pool shore: shelving gravel and mossy stones
                        int top = g.top(x, z);
                        if (top >= p.level) {
                            plan.set(x, p.level, z, BlockSpec.of(Rand.u(salt + 32, x, z) < 0.5 ? "MOSSY_COBBLESTONE" : "GRAVEL"));
                            for (int y = p.level + 1; y <= top; y++) plan.set(x, y, z, BlockSpec.AIR);
                        }
                    }
                }
            }
        }
        // ------------------------------------------------ the falls: spout from a cleft, two curtains between the basins
        int[][] spout = {{-803, -1105}, {-803, -1104}};
        for (int[] c : spout) {
            for (int y = 92; y <= 95; y++) plan.set(c[0], y, c[1], BlockSpec.AIR);
            plan.set(c[0], 95, c[1], BlockSpec.of("WATER", "level=0"));
            plan.set(c[0] - 1, 95, c[1], BlockSpec.of("WATER", "level=1"));
            for (int y = 94; y > pools[0].level; y--) plan.set(c[0] - 1, y, c[1], BlockSpec.of("WATER", "level=8"));
            plan.set(c[0] + 1, 95, c[1], BlockSpec.of("GRANITE"));
            plan.set(c[0], 96, c[1], BlockSpec.of("GRANITE"));
            plan.set(c[0], 94, c[1], BlockSpec.of("ORANGE_TERRACOTTA"));
        }
        for (int i = 0; i + 1 < pools.length; i++) {
            Pool a = pools[i], b = pools[i + 1];
            int lx = (int) Math.floor(a.x - a.rx * 1.25) - 1;
            for (int dz = -1; dz <= 0; dz++) {
                int z = (int) Math.floor(a.z) + dz;
                for (int y = a.level; y > b.level; y--) plan.set(lx, y, z, BlockSpec.of("WATER", "level=8"));
                plan.set(lx + 1, a.level, z, BlockSpec.of("WATER", "level=1"));
            }
        }
        // ------------------------------------------------ the river through the site: a rock sill and a short run of rapids
        rapids(plan, g, salt + 40);
        // spray: ferns, moss carpet and dripleaf round the plunge pool
        Pool pl = pools[2];
        for (int x = (int) pl.x - 9; x <= pl.x + 9; x++) {
            for (int z = (int) pl.z - 9; z <= pl.z + 9; z++) {
                double d = pl.d(x, z);
                if (d < 1.5 || d > 2.6) continue;
                int top = g.top(x, z);
                if (g.wet(x, z) || plan.get(x, top + 1, z) != null || plan.get(x, top, z) != null) continue;
                double u = Rand.u(salt + 50, x, z);
                plan.set(x, top, z, BlockSpec.of(u < 0.5 ? "MOSS_BLOCK" : "MOSSY_COBBLESTONE"));
                if (u < 0.25) plan.set(x, top + 1, z, BlockSpec.of("FERN"));
                else if (u < 0.32) plan.set(x, top + 1, z, BlockSpec.of("SMALL_DRIPLEAF", "facing=west,half=lower"));
                else if (u < 0.36) plan.set(x, top + 1, z, BlockSpec.of("RED_SHRUB"));
            }
        }
        // a few iron trees on the crag's back
        int[][] trees = {{-788, -1102, 12}, {-793, -1120, 10}, {-784, -1090, 14}};
        for (int i = 0; i < trees.length; i++) {
            int x = trees[i][0], z = trees[i][1];
            int y = g.top(x, z);
            for (int k = 110; k > y; k--) if (vox.solid(x, k, z)) { y = k; break; }
            IronTrees.grow(plan, x, y, z, IronTrees.Spec.forest(trees[i][2], salt + 60 + i));
        }
        Cover.paint(plan, g, ctx.layout, cx + 0.5, cz + 0.5, 24, Cover.RUST, salt + 70, (x, z) -> true);
        RustRoads.build(plan, ctx, salt + 1000);
        plan.anchor(new BlockPlan.Anchor("view", -842.5, g.top(-843, -1098) + 2, -1097.5, Props.yaw(28, -6), -14));
        plan.anchor(new BlockPlan.Anchor("pool", -821.5, g.top(-822, -1101) + 1, -1100.5, Props.yaw(6, -2), -28));
        Waysides.build(plan, ctx, Waysides.RUST, salt + 7000);
        return plan;
    }

    private static boolean isWater(BlockSpec b) {
        return b != null && b.material().equals("WATER");
    }

    private static void fillDown(BlockPlan plan, Ground g, Voxelizer.Result vox, int x, int y, int z, String m) {
        int floor = g.top(x, z);
        for (int k = y; k > floor && k > y - 12; k--) {
            if (vox.solid(x, k, z)) break;
            BlockSpec cur = plan.get(x, k, z);
            if (cur != null && !cur.isAir() && !cur.material().equals("WATER")) break;
            plan.set(x, k, z, BlockSpec.of(m));
        }
    }

    /**
     * Joins the river above the site (surface 78) to the river below (76) through the plateau with a rock sill: a
     * channel at 77 between two lips of mossy stones the water slides over (flowing-water surface on each lip).
     */
    private static void rapids(BlockPlan plan, Ground g, long salt) {
        double[] line = {-822.5, -1113.5, -824.5, -1102.5, -828.0, -1091.5};
        double half = 2.6;
        for (int x = -834; x <= -815; x++) {
            for (int z = -1117; z <= -1087; z++) {
                double best = 99, t = 0;
                for (int i = 0; i + 3 < line.length; i += 2) {
                    double ax = line[i], az = line[i + 1], bx = line[i + 2], bz = line[i + 3];
                    double dx = bx - ax, dz = bz - az, l2 = dx * dx + dz * dz;
                    double u = Math.max(0, Math.min(1, ((x + 0.5 - ax) * dx + (z + 0.5 - az) * dz) / l2));
                    double d = Math.hypot(x + 0.5 - (ax + dx * u), z + 0.5 - (az + dz * u));
                    if (d < best) { best = d; t = i / 2.0 + u; }
                }
                double w = half + 0.6 * Rand.patch(salt, x, z, 2.5);
                if (best > w + 1.3) continue;
                int top = g.top(x, z);
                if (g.wet(x, z) && best > w) continue;
                int level = t < 0.35 ? 78 : t < 1.4 ? 77 : 76;
                if (best <= w) {
                    boolean sill = (t > 0.3 && t < 0.42) || (t > 1.35 && t < 1.47);
                    int bed = level - 2;
                    plan.set(x, bed, z, BlockSpec.of(Rand.u(salt + 1, x, z) < 0.4 ? "GRAVEL" : Rand.u(salt + 2, x, z) < 0.5 ? "RAW_COPPER_BLOCK" : "GRANITE"));
                    plan.set(x, bed + 1, z, sill ? BlockSpec.of("MOSSY_COBBLESTONE") : BlockSpec.of("WATER", "level=0"));
                    plan.set(x, level, z, BlockSpec.of("WATER", sill ? "level=2" : "level=0"));
                    for (int y = level + 1; y <= Math.max(top, level) + 2; y++) plan.set(x, y, z, BlockSpec.AIR);
                    if (sill && Rand.u(salt + 3, x, z) < 0.3) plan.set(x, level, z, BlockSpec.of("MOSSY_COBBLESTONE"));
                } else if (top > level - 1 && !isWater(plan.get(x, level, z))) {
                    // banks: boulders and gravel down to the water's edge
                    double u = Rand.u(salt + 4, x, z);
                    for (int y = level + 1; y <= top; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, level, z, BlockSpec.of(u < 0.3 ? "MOSSY_COBBLESTONE" : u < 0.6 ? "GRAVEL" : "COARSE_DIRT"));
                    if (u > 0.9) plan.set(x, level + 1, z, BlockSpec.of("FERN"));
                }
            }
        }
    }
}
