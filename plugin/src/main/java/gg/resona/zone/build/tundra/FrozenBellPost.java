package gg.resona.zone.build.tundra;

import gg.resona.zone.build.kit.Waysides;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.Trails;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 얼어붙은 종루 (The Frozen Bell Post) (docs/WORLD.md §3.5): an old Bellwarden signal post on the ridge south of the
 * crossing, abandoned. Its timber belfry still stands on the cracked stone platform, but the bell never rang again —
 * the rope froze into a column of ice that runs from the bell to the ground and has grown crystals all the way up.
 * A frozen pool spreads round its foot. The keeper's lean-to has fallen in beside it; a warning post and cairn mark
 * the path that comes down from the road.
 */
public final class FrozenBellPost implements SitePlanner {

    static final double[] PATH = {210, -1982, 208, -1956, 204, -1932, 214, -1908, 222, -1884, 212, -1860, 205, -1836, 201, -1812};

    @Override
    public String site() {
        return "frozen_bell_post";
    }

    @Override
    public int version() {
        return 6;
    }

    @Override
    public int priority() {
        return 30;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xBE11;
        int cx = ctx.cx(), cz = ctx.cz();
        int G = ctx.y > 0 ? ctx.y : g.top(cx, cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 18, G - 3, G + 22, 4));
        // the cracked platform: tuff and deepslate flags, the edge broken away into the snow, a low parapet in places
        for (int x = cx - 7; x <= cx + 7; x++) {
            for (int z = cz - 7; z <= cz + 7; z++) {
                double e = Math.max(Math.abs(x - cx), Math.abs(z - cz)) + 1.6 * Rand.patch(salt, x, z, 2.5);
                if (e > 7.2) continue;
                int top = g.top(x, z);
                for (int y = top + 1; y < G; y++) plan.set(x, y, z, BlockSpec.of("COBBLED_DEEPSLATE"));
                for (int y = G + 1; y <= top; y++) plan.set(x, y, z, BlockSpec.AIR);
                double p = Rand.patch(salt + 1, x, z, 1.8);
                String m = e > 6.2 ? (p > 0 ? "COBBLED_DEEPSLATE" : "SNOW_BLOCK")
                        : p > 0.45 ? "CRACKED_DEEPSLATE_TILES" : p > 0 ? "POLISHED_TUFF" : p > -0.4 ? "TUFF_BRICKS" : "DEEPSLATE_TILES";
                plan.set(x, G, z, BlockSpec.of(m));
                boolean rim = Math.max(Math.abs(x - cx), Math.abs(z - cz)) == 6 && e < 6.6;
                if (rim && Rand.patch(salt + 2, x, z, 3) > -0.1 && !(x == cx && z > cz)) {
                    plan.set(x, G + 1, z, BlockSpec.of(Rand.u(salt + 3, x, z) < 0.7 ? "TUFF_BRICK_WALL" : "COBBLED_DEEPSLATE_WALL"));
                }
            }
        }
        // the frozen pool round the column's foot
        int bx = cx - 2, bz = cz - 2;
        for (int x = cx - 5; x <= cx + 5; x++) {
            for (int z = cz - 5; z <= cz + 5; z++) {
                double d = Math.hypot(x - cx + 0.5, z - cz + 0.5) + Rand.patch(salt + 4, x, z, 2);
                if (d > 4.2) continue;
                plan.set(x, G, z, BlockSpec.of(d < 2.2 ? "BLUE_ICE" : "PACKED_ICE"));
                if (d > 1.6 && d < 3.6 && Rand.u(salt + 5, x, z) < 0.16) Frost.crystal(plan, x, G + 1, z, "up");
            }
        }
        // the belfry; Camp.belfry with frozen = true grows the ice column from the bell to the floor
        int[] bell = Camp.belfry(plan, g, bx, bz, G, 4, 7, Dir.WEST, "SPRUCE", true, salt + 6);
        plan.set(bell[0], G + 3, bell[2], BlockSpec.of("LIGHT", "level=8"));
        // the keeper's lean-to, fallen in: two posts still up, the roof slid down to the snow, a barrel, a cold hearth
        int lx = cx + 3, lz = cz + 2;
        plan.set(lx, G + 1, lz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        plan.set(lx, G + 2, lz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        plan.set(lx + 3, G + 1, lz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        for (int x = lx; x <= lx + 3; x++) {
            plan.set(x, G + 3, lz, BlockSpec.of(x == lx + 3 ? "SPRUCE_SLAB" : "SPRUCE_STAIRS", x == lx + 3 ? "type=bottom" : "facing=north,half=bottom"));
            plan.set(x, G + 2, lz + 1, BlockSpec.of("SPRUCE_STAIRS", "facing=north,half=bottom"));
            plan.set(x, G + 1, lz + 2, BlockSpec.of(x == lx + 1 ? "SPRUCE_PLANKS" : "SPRUCE_SLAB", x == lx + 1 ? "" : "type=bottom"));
        }
        plan.set(lx + 1, G + 1, lz - 1, BlockSpec.of("BARREL", "facing=east,open=false"));
        plan.set(lx + 2, G + 1, lz - 2, BlockSpec.of("BLACKSTONE_SLAB", "type=bottom"));
        plan.set(lx + 3, G + 1, lz - 1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=north,half=bottom,open=false"));
        // whoever comes up to touch the bell leaves the soul lantern on the short post lit: the only light out here
        plan.set(lx + 3, G + 2, lz, BlockSpec.of("SOUL_LANTERN", "hanging=false"));
        // the path down from the road, a cairn where it leaves and one at the post
        Trails.Graded t = Trails.lay(plan, g, PATH, 2.6, 0.5, Frost.LANE, "SNOW_BLOCK", salt + 7);
        for (int[] m : Trails.marks(t, 40, 30)) TundraKit.cairn(plan, g, m[0] + 3, m[1], 2.0, Dir.SOUTH, false, salt + m[1]);
        TundraKit.cairn(plan, g, 214, -1978, 2.6, Dir.SOUTH, true, salt + 8);
        TundraKit.cairn(plan, g, cx + 4, cz - 8, 2.2, Dir.NORTH, false, salt + 9);
        Frost.drift(plan, g, cx - 8, cz - 3, Dir.WEST, Dir.SOUTH, 7, 2, salt + 10);
        Frost.drift(plan, g, cx + 6, cz + 8, Dir.SOUTH, Dir.EAST, 6, 2, salt + 11);
        Frost.dust(plan, g, salt + 12, 0.8, (x, z) -> t.contains(x, z) || Math.hypot(x - cx, z - cz) < 4.5);
        plan.anchor(new BlockPlan.Anchor("view", cx - 14.5, g.top(cx - 15, cz + 12) + 2, cz + 12.5, -130, -12));
        Waysides.build(plan, ctx, Waysides.TUNDRA, salt + 7000);
        TundraKit.dressCuts(plan, ctx.ground);
        Frost.thaw(plan);
        return plan;
    }
}
