package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Gears;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.IronTrees;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 태엽 멈춘 빈터 (Stopped Clockwork, docs/WORLD.md §3.3): a clearing in the deep wood where three gears of some machine
 * nobody remembers lie half sunk in the forest floor, still meshed — the great wheel on edge and leaning, a middle
 * wheel propped against it, a small one fallen flat and drowned in leaves. Moss and red shrubs have grown into their
 * spokes. On the west side, by the {@code rustwood_cog_hollow} waystone, the tinkerer Pippin has built his workshop out
 * of salvage under a copper roof; his tools, crates of parts and a hand-cranked test wheel stand round the door.
 */
public final class StoppedClockwork implements SitePlanner {

    @Override
    public String site() {
        return "stopped_clockwork";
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
        int cx = ctx.cx(), cz = ctx.cz();
        int G = g.top(cx, cz);
        int[] ws = ctx.waystone("rustwood_cog_hollow");
        final int[] way = ws != null ? ws : new int[]{-684, -1264};
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 24, G - 3, G + 30, 8));

        // ------------------------------------------------ the three gears (world-space centres, tilted axles)
        Sculpture s = new Sculpture();
        double[] c1 = {cx + 3.5, G + 4.2, cz - 2.5};
        Gears.add(s, c1, unit(0.82, 0.18, 0.55), 10.5, 16, 2.3, 2.2, 6, 2.0, 7);
        double[] c2 = {cx - 8.5, G + 2.6, cz + 6.5};
        Gears.add(s, c2, unit(0.62, 0.42, 0.66), 6.5, 11, 1.3, 1.8, 5, 1.6, 21);
        double[] c3 = {cx + 9.5, G + 0.4, cz + 10.5};
        Gears.add(s, c3, unit(0.12, 0.96, 0.25), 4.6, 9, 1.1, 1.4, 4, 1.3, 3);
        // an axle stub through the great wheel, snapped off
        s.add("axle", gg.resona.zone.build.sculpt.Sdfs.capsule(c1[0] - 0.82 * 3.5, c1[1] - 0.18 * 3.5, c1[2] - 0.55 * 3.5,
                c1[0] + 0.82 * 2.2, c1[1] + 0.18 * 2.2, c1[2] + 0.55 * 2.2, 1.0),
                new double[]{c1[0] - 5, c1[1] - 3, c1[2] - 4, c1[0] + 4, c1[1] + 3, c1[2] + 4}, 0);
        Skin gears = Gears.skin(salt + 1, 0.85, G, c -> c.part.equals("axle") ? Mat.of("IRON_BLOCK", null, null, null) : null);
        Skin mossy = c -> {
            if (c.ny > 0.72 && c.part.equals(Gears.RIM) && Rand.patch(salt + 2, c.x, c.y, c.z, 2.2) > 0.25) {
                return Mat.of("MOSS_BLOCK", null, null, null);
            }
            return gears.pick(c);
        };
        Voxelizer.Result vox = Voxelizer.voxelize(s, mossy, plan, new Voxelizer.Options(1.6, Set.of(Gears.RIM), G - 3));
        // the ground heaves round each buried rim: a collar of coarse dirt, rooted dirt and stones
        for (int x = cx - 22; x <= cx + 22; x++) {
            for (int z = cz - 22; z <= cz + 22; z++) {
                int top = g.top(x, z);
                if (!vox.solid(x, top, z) && !vox.solid(x, top - 1, z)) {
                    boolean near = false;
                    for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {2, 0}, {0, 2}, {-2, 0}, {0, -2}}) {
                        if (vox.solid(x + o[0], top, z + o[1]) || vox.solid(x + o[0], top + 1, z + o[1])) near = true;
                    }
                    if (near && plan.get(x, top + 1, z) == null) {
                        double u = Rand.u(salt + 3, x, z);
                        plan.set(x, top, z, BlockSpec.of(u < 0.4 ? "COARSE_DIRT" : u < 0.7 ? "ROOTED_DIRT" : "PODZOL"));
                        if (u > 0.82) plan.set(x, top + 1, z, BlockSpec.of(u > 0.93 ? "RED_SHRUB" : "FERN"));
                    }
                }
            }
        }
        // ferns and red shrubs grown through the spokes of the great wheel
        for (int i = 0; i < 18; i++) {
            int x = cx - 8 + (int) (Rand.u(salt + 4, i) * 22), z = cz - 12 + (int) (Rand.u(salt + 5, i) * 24);
            int top = g.top(x, z);
            if (vox.solid(x, top + 1, z) || plan.get(x, top + 1, z) != null) continue;
            if (!vox.solid(x + 1, top + 1, z) && !vox.solid(x - 1, top + 1, z) && !vox.solid(x, top + 1, z + 1) && !vox.solid(x, top + 1, z - 1)) continue;
            plan.set(x, top + 1, z, BlockSpec.of(i % 3 == 0 ? "RED_SHRUB" : i % 3 == 1 ? "FERN" : "BUSH"));
        }
        // iron trees close round the clearing
        int[][] trees = {{cx + 20, cz - 14, 15}, {cx - 4, cz - 22, 17}, {cx + 22, cz + 12, 13}, {cx - 20, cz + 18, 14}, {cx + 4, cz + 24, 12}};
        for (int i = 0; i < trees.length; i++) {
            IronTrees.grow(plan, trees[i][0], g.top(trees[i][0], trees[i][1]), trees[i][1], IronTrees.Spec.forest(trees[i][2], salt + 10 + i));
        }

        workshop(plan, g, way, salt + 100);
        Cover.paint(plan, g, ctx.layout, cx + 0.5, cz + 0.5, 26, Cover.RUST, salt + 200, (x, z) -> {
            double dw = Math.hypot(x - way[0], z - way[1]);
            return dw > 10.5 && !(x >= -705 && x <= -688 && z >= -1262 && z <= -1250);
        });
        // nothing above ground in the waystone's clearing
        java.util.List<Long> drop = new java.util.ArrayList<>();
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (Math.hypot(x + 0.5 - (way[0] + 0.5), z + 0.5 - (way[1] + 0.5)) <= 10.0 && y > g.top(x, z)) drop.add(k);
        }
        for (long k : drop) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        plan.anchor(new BlockPlan.Anchor("view", cx - 19.5, g.top(cx - 20, cz - 16) + 2, cz - 15.5, Props.yaw(20, 15), -12));
        return plan;
    }

    private static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }

    /** Pippin's salvage workshop: a small timber shop under a patched copper roof, a test wheel, parts crates. */
    private static void workshop(BlockPlan plan, Ground g, int[] way, long salt) {
        int x0 = -704, z0 = -1261, w = 8, d = 7;
        int G = RustKit.median(g, x0, z0, x0 + w - 1, z0 + d - 1);
        // the forest must not close over the shop: clear vanilla trees round the yard
        plan.sweep(BlockPlan.SweepOp.circle(x0 + w / 2.0, z0 + d / 2.0, 12, G - 2, G + 26, 8));
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, 1, Dir.EAST, Roofs.copper(Mat.of("POPLAR_PLANKS"), salt),
                Mat.of("POPLAR_PLANKS"), "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "SPRUCE_PLANKS", false, 1, House.Fit.SHOP, salt, RustKit.TRIM));
        for (int x = x0; x < x0 + w; x++) for (int z = z0; z < z0 + d; z++) {
            for (int y = g.top(x, z) + 1; y < G - 2; y++) plan.set(x, y, z, BlockSpec.of("COBBLESTONE"));
        }
        // a hand-cranked test wheel on the south wall, a copper bulb at its hub
        Gears.flat(plan, x0 + 4, G + 4, z0 + d, new int[]{1, 0, 0}, new int[]{0, 1, 0}, 2.2, 8, 4,
                new Mat[]{Patina.CUT[1], Patina.CUT[0], Patina.CUT[1]}, Patina.CHISELED[0], salt + 1);
        plan.set(x0 + 4, G + 4, z0 + d, BlockSpec.of("WAXED_COPPER_BULB", "lit=true,powered=false"));
        plan.set(x0 + 4, G + 4, z0 + d + 1, BlockSpec.of("LEVER", "face=wall,facing=south,powered=false"));
        // workbench yard in front (east)
        int fx = b.frontX() + 1, fz = b.frontZ();
        plan.set(fx + 1, G + 1, fz - 2, BlockSpec.of("CRAFTER", "orientation=north_up,crafting=false,triggered=false"));
        plan.set(fx + 1, G + 1, fz + 2, BlockSpec.of("GRINDSTONE", "face=floor,facing=north"));
        plan.set(fx, G + 1, fz + 3, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(fx + 1, G + 1, fz + 3, BlockSpec.of("BARREL", "facing=east,open=false"));
        plan.set(fx, G + 2, fz + 3, BlockSpec.of("WAXED_EXPOSED_COPPER_GRATE"));
        plan.set(fx, G + 1, fz - 3, BlockSpec.of("WAXED_WEATHERED_COPPER"));
        plan.set(fx, G + 2, fz - 3, BlockSpec.of("WAXED_COPPER_BULB", "lit=true,powered=false"));
        plan.set(fx - 1, G + 1, fz - 3, BlockSpec.of("CHEST", "facing=east,type=single"));
        // half-finished little gears leaning on the wall
        Gears.flat(plan, x0 + w, G + 2, z0 + 1, new int[]{0, 0, 1}, new int[]{0, 1, 0}, 1.2, 6, 0,
                new Mat[]{Patina.CUT[2], Patina.CUT[2], Patina.CUT[1]}, Patina.CUT[1], salt + 2);
        Paths.lay(plan, g, new double[]{b.frontX() + 0.5, b.frontZ() + 0.5, way[0] - 8.5, way[1] + 0.5}, 2.0, RustKit.TRAIL, salt + 3);
        plan.anchor(new BlockPlan.Anchor("pippin", b.frontX() + 2.5, G + 1, b.frontZ() + 0.5, 90, 0));
    }
}
