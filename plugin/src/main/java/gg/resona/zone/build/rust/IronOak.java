package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Gears;
import gg.resona.zone.build.kit.IronTrees;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 쇠참나무 고목 (the Iron Oak, docs/WORLD.md §3.3): the oldest iron tree in the wood, 34 high with a trunk five across.
 * Its roots have split and swallowed three granite boulders streaked with copper ore; rust plates and copper grate bands
 * climb the bark and the crown hangs with chains and lightning-rod twigs over a carpet of red leaves. Beside it stands
 * the stump of its twin, felled before the stag's ban: the cut face shows gear teeth where the growth rings should be.
 */
public final class IronOak implements SitePlanner {

    @Override
    public String site() {
        return "iron_oak";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 30;
    }

    static final Rocks.Palette ORE = new Rocks.Palette(
            new Mat[]{Mat.of("TUFF"), Mat.of("GRANITE"), Mat.of("GRANITE"), Mat.of("POLISHED_GRANITE")},
            Mat.of("MOSS_BLOCK"), Mat.of("MOSSY_COBBLESTONE"), null, Mat.of("MOSSY_COBBLESTONE"));

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = g.top(cx, cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 22, G - 2, G + 45, 8));
        // boulders the roots grip, voxelized first so the roots overwrite them where they cross
        Sculpture rocks = new Sculpture();
        double[][] bs = {{6.4, 1.8, 3.8, 3.0, 2.8}, {-5.6, 4.6, 3.2, 2.6, 2.4}, {-1.2, -6.8, 2.8, 2.2, 2.9}, {8.5, -5.5, 1.9, 1.5, 1.7}};
        for (int i = 0; i < bs.length; i++) {
            double bx = cx + 0.5 + bs[i][0], bz = cz + 0.5 + bs[i][1];
            Rocks.add(rocks, Rocks.ROCK, bx, g.top((int) Math.floor(bx), (int) Math.floor(bz)) + bs[i][3] * 0.45, bz,
                    bs[i][2], bs[i][3], bs[i][4], salt + i, 0);
        }
        Skin rockSkin = Rocks.skin(ORE, -999, salt + 9, null);
        Skin ore = c -> {
            double v = Rand.patch(salt + 10, c.x * 0.8, c.y * 1.6, c.z * 0.8, 1.4);
            if (c.ny < 0.5 && v > 0.55) return Mat.of(v > 0.72 ? "RAW_COPPER_BLOCK" : "COPPER_ORE", null, null, null);
            if (c.ny < 0.2 && Rand.patch(salt + 11, c.x, c.y * 0.3, c.z, 1.2) > 0.5) return Mat.of("CINNABAR", null, null, null);
            return rockSkin.pick(c);
        };
        Voxelizer.voxelize(rocks, ore, plan, new Voxelizer.Options(1.8, Set.of(), G - 3));

        IronTrees.Spec spec = new IronTrees.Spec(34, 3.1, 0.40, 8, 14, IronTrees.AUTUMN, 1.45, 0.45, 0.25, 0.55, salt + 20);
        IronTrees.Result tree = IronTrees.grow(plan, cx, G, cz, spec);
        // shelf mushrooms stepping up the shaded north side of the trunk
        for (int y = G + 2; y < G + 10; y += 2) {
            for (int dz = -5; dz <= -1; dz++) {
                int x = cx + (int) Math.round(Rand.u(salt + 30, y) * 2 - 1), z = cz + dz;
                if (tree.body.solid(x, y, z + 1) && !tree.body.solid(x, y, z)) {
                    plan.set(x, y, z, BlockSpec.of("SHELF_MUSHROOM", "age=" + Math.floorMod(y, 2) + ",facing=north"));
                    break;
                }
            }
        }
        // lanterns hung from the lowest limbs (the loggers' offering: they light it, they never cut it)
        int lit = 0;
        for (double[] e : tree.limbEnds) {
            if (lit >= 3) break;
            int x = (int) Math.floor(e[0]), y = (int) Math.floor(e[1]) - 1, z = (int) Math.floor(e[2]);
            if (y > G + 16 || plan.get(x, y, z) != null) continue;
            plan.set(x, y, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(x, y - 1, z, BlockSpec.of("WAXED_WEATHERED_COPPER_LANTERN", "hanging=true"));
            lit++;
        }
        stump(plan, g, cx + 13, cz + 7, salt + 40);
        // red leaves under the crown, mushrooms and shrubs in the root folds
        Cover.paint(plan, g, ctx.layout, cx + 0.5, cz + 0.5, 22, Cover.RUST, salt + 50, (x, z) -> true);
        for (int x = cx - 14; x <= cx + 14; x++) {
            for (int z = cz - 14; z <= cz + 14; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d < 3 || d > 14) continue;
                int y = g.top(x, z);
                if (plan.get(x, y + 1, z) != null || plan.get(x, y, z) != null) continue;
                double u = Rand.u(salt + 60, x, z);
                if (u < 0.45 * (1 - d / 16)) {
                    plan.set(x, y + 1, z, BlockSpec.of("LEAF_LITTER", "facing=" + Dir.values()[(int) (u * 40) & 3].id() + ",segment_amount=" + (1 + (int) (u * 37) % 4)));
                }
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx - 26.5, g.top(cx - 27, cz + 22) + 2, cz + 22.5, Props.yaw(27, -22), -22));
        plan.anchor(new BlockPlan.Anchor("root", cx + 6.5, g.top(cx + 6, cz - 2) + 1, cz - 1.5, Props.yaw(-6, 1), -30));
        return plan;
    }

    /** The felled twin: a broad dark stump whose cut top shows rings of gear teeth, a crosscut saw left in the cut. */
    private static void stump(BlockPlan plan, Ground g, int x, int z, long salt) {
        int G = g.top(x, z);
        double r = 3.3;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d = Math.hypot(dx, dz) - 0.35 * Rand.patch(salt, x + dx, z + dz, 1.5);
                if (d > r + 1.6) continue;
                int top = g.top(x + dx, z + dz);
                int h = d <= r ? 3 + (d > r - 1 ? 0 : 1) : (d < r + 0.9 ? 1 : 0);   // flare at the foot
                for (int y = top + 1; y <= G + h; y++) {
                    plan.set(x + dx, y, z + dz, BlockSpec.of(d > r - 0.9 ? "DARK_OAK_WOOD" : "STRIPPED_DARK_OAK_WOOD"));
                }
            }
        }
        // rings: a copper gear inlaid flush in the cut face, and an inner ring
        int top = G + 4;
        Gears.flat(plan, x, top, z, new int[]{1, 0, 0}, new int[]{0, 0, 1}, 1.9, 9, 0,
                new Mat[]{Patina.CUT[3], Patina.CUT[2], Patina.CUT[3]}, Mat.of("STRIPPED_DARK_OAK_WOOD"), salt + 1);
        plan.set(x, top, z, BlockSpec.of("WAXED_OXIDIZED_CHISELED_COPPER"));
        // saw blade stuck in the side, its handle a fence
        for (int i = -2; i <= 2; i++) plan.set(x + 4, top - 1, z + i, BlockSpec.of("IRON_BARS"));
        plan.set(x + 5, top - 1, z - 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x + 5, top - 1, z + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x + 2, top + 1, z - 1, BlockSpec.of("RED_MUSHROOM"));
        plan.set(x - 1, top + 1, z + 2, BlockSpec.of("MOSS_CARPET"));
        plan.set(x - 2, top + 1, z + 1, BlockSpec.of("MOSS_CARPET"));
        plan.set(x - 4, G + 2, z, BlockSpec.of("SHELF_MUSHROOM", "age=1,facing=west"));
        plan.set(x, G + 2, z - 4, BlockSpec.of("SHELF_MUSHROOM", "age=1,facing=north"));
    }
}
