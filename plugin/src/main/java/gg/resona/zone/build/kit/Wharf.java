package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Small waterside props: flat-bottomed punts moored on still water, mooring piles, fish and herb drying racks, nets
 * hung to dry, woven fish traps and reed beds. All pure block plans; boats are blocks, not entities, so they stay put.
 */
public final class Wharf {
    private Wharf() {
    }

    /**
     * A punt floating at (x, z): its hull floor is a dry bottom slab in the top water block, sides are stairs sloping
     * in, pointed at both ends, {@code len} long along {@code along}; a pole, a lantern on the stern post and some cargo.
     * Returns false (nothing placed) when the water is not deep enough.
     */
    public static boolean punt(BlockPlan plan, Ground g, int x, int z, Dir along, int len, String wood, long salt) {
        int w = g.water(x, z);
        if (w == TerrainModel.NONE || w - g.top(x, z) < 2) return false;
        int y = w - 1;   // top water block
        Dir side = along.cw(1);
        for (int i = 0; i < len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            boolean end = i == 0 || i == len - 1;
            if (end) {
                Dir face = i == 0 ? along : along.opposite();
                plan.set(bx, y, bz, BlockSpec.of(wood + "_STAIRS", "facing=" + face.id() + ",half=bottom,shape=straight,waterlogged=false"));
                continue;
            }
            plan.set(bx, y, bz, BlockSpec.of(wood + "_SLAB", "type=bottom,waterlogged=false"));
            for (int s = -1; s <= 1; s += 2) {
                Dir out = s < 0 ? side.opposite() : side;
                plan.set(bx + side.dx * s, y, bz + side.dz * s,
                        BlockSpec.of(wood + "_STAIRS", "facing=" + out.opposite().id() + ",half=bottom,shape=straight,waterlogged=false"));
                if (i == 1 || i == len - 2) {
                    plan.set(bx + side.dx * s, y + 1, bz + side.dz * s,
                            BlockSpec.of(wood + "_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true,waterlogged=false"));
                }
            }
        }
        // cargo and fittings
        int mx = x + along.dx * (len / 2), mz = z + along.dz * (len / 2);
        double u = Rand.u(salt, 1);
        if (u < 0.4) plan.set(mx, y + 1, mz, BlockSpec.of("BARREL", "facing=up,open=false"));
        else if (u < 0.7) plan.set(mx, y + 1, mz, BlockSpec.of(wood + "_SLAB", "type=bottom"));
        else plan.set(mx, y + 1, mz, BlockSpec.of("DECORATED_POT", "facing=" + along.id()));
        int sx = x + along.dx * (len - 2), sz = z + along.dz * (len - 2);
        plan.set(sx, y + 1, sz, BlockSpec.of(wood + "_FENCE"));
        plan.set(sx, y + 2, sz, BlockSpec.of("LANTERN", "hanging=false"));
        // the pole laid along the gunwale
        int px = x + along.dx + side.dx, pz = z + along.dz + side.dz;
        plan.set(px, y + 1, pz, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + (along.dx != 0 ? "x" : "z")));
        return true;
    }

    /** A mooring pile from the bed up to {@code topY} with a rope (chain) wrap and a fence cap. */
    public static void mooring(BlockPlan plan, Ground g, int x, int z, int topY, String log) {
        for (int y = g.top(x, z); y < topY; y++) Stilts.put(plan, g, x, y, z, BlockSpec.of(log, "axis=y"));
        Stilts.put(plan, g, x, topY, z, BlockSpec.of("STRIPPED_" + log.replace("STRIPPED_", ""), "axis=y"));
        plan.set(x, topY + 1, z, BlockSpec.of(log.replace("_LOG", "_FENCE").replace("STRIPPED_", "")));
    }

    /**
     * A drying rack: two posts {@code len} apart along {@code along} carrying a pole at y + 3, with bundles hanging
     * from it (mangrove pods, roots, grey moss — herbs and fish read the same at a distance) and a basket at a foot.
     */
    public static void rack(BlockPlan plan, int x, int y, int z, Dir along, int len, String wood, long salt) {
        String fence = wood + "_FENCE";
        for (int i = 0; i <= len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            boolean post = i == 0 || i == len;
            if (post) {
                plan.set(bx, y + 1, bz, BlockSpec.of(fence));
                plan.set(bx, y + 2, bz, BlockSpec.of(fence));
            }
            plan.set(bx, y + 3, bz, post ? BlockSpec.of(fence) : BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + (along.dx != 0 ? "x" : "z")));
            if (!post) {
                double u = Rand.u(salt, i);
                if (u < 0.35) plan.set(bx, y + 2, bz, BlockSpec.of("MANGROVE_PROPAGULE", "hanging=true,age=4"));
                else if (u < 0.6) plan.set(bx, y + 2, bz, BlockSpec.of("HANGING_ROOTS"));
                else if (u < 0.85) plan.set(bx, y + 2, bz, BlockSpec.of("PALE_HANGING_MOSS", "tip=true"));
            }
        }
        Dir side = along.cw(1);
        plan.setIfAbsent(x + side.dx, y + 1, z + side.dz, BlockSpec.of("MUDDY_MANGROVE_ROOTS", "axis=y"));
    }

    /** A net hung over a rail to dry: cobweb mesh on a fence frame two high, {@code len} long. */
    public static void net(BlockPlan plan, int x, int y, int z, Dir along, int len, String wood) {
        for (int i = 0; i < len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            boolean end = i == 0 || i == len - 1;
            plan.set(bx, y + 1, bz, end ? BlockSpec.of(wood + "_FENCE") : BlockSpec.of("COBWEB"));
            plan.set(bx, y + 2, bz, end ? BlockSpec.of(wood + "_FENCE") : (i % 2 == 0 ? BlockSpec.of("COBWEB") : BlockSpec.of(wood + "_FENCE")));
        }
    }

    /** A woven fish trap (mangrove roots basket) on a chain from a deck edge, its foot in the water. */
    public static void trap(BlockPlan plan, Ground g, int x, int deckY, int z) {
        int w = g.water(x, z);
        int bottom = w == TerrainModel.NONE ? deckY - 2 : Math.max(g.top(x, z) + 1, w - 2);
        for (int y = bottom + 1; y < deckY; y++) Stilts.put(plan, g, x, y, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
        Stilts.put(plan, g, x, bottom, z, BlockSpec.of("MUDDY_MANGROVE_ROOTS", "axis=y"));
    }

    /**
     * Reed bed along a muddy edge cell: sugar cane two or three high, ferns and grass in the shallows, lily pads on
     * open water next to it. Only on columns the plan has not touched.
     */
    public static void reeds(BlockPlan plan, Ground g, int x, int z, long salt) {
        Ground.Col c = g.col(x, z);
        int y = c.top();
        if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) return;
        double u = Rand.u(salt, x, z);
        if (c.wet()) {
            int depth = c.water() - 1 - y;
            if (depth >= 2 && u < 0.2) {
                plan.set(x, y + 1, z, BlockSpec.of("TALL_SEAGRASS", "half=lower"));
                plan.set(x, y + 2, z, BlockSpec.of("TALL_SEAGRASS", "half=upper"));
            } else if (u < 0.45) {
                plan.set(x, y + 1, z, BlockSpec.of("SEAGRASS"));
            }
            if (u > 0.82) plan.set(x, c.water(), z, BlockSpec.of("LILY_PAD"));
            return;
        }
        boolean shore = false;
        for (Dir d : Dir.values()) if (g.wet(x + d.dx, z + d.dz)) shore = true;
        if (shore && u < 0.55) {
            int h = 2 + (int) (Rand.u(salt + 1, x, z) * 2);
            plan.set(x, y, z, BlockSpec.of("MUD"));
            for (int k = 1; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of("SUGAR_CANE", "age=0"));
        } else if (u < 0.3) {
            plan.set(x, y + 1, z, BlockSpec.of(u < 0.12 ? "FERN" : "SHORT_GRASS"));
        } else if (u > 0.94) {
            plan.set(x, y + 1, z, BlockSpec.of("FIREFLY_BUSH"));
        }
    }
}
