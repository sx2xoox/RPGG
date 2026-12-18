package gg.resona.zone.build.mire;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.Arches;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * The mire's old church masonry (the drowned chapel, the sunken belfry, the burnt abbey): tuff-brick walls gone
 * mossy and cracked toward the waterline, soot-blackened (blackstone, basalt) toward the top where the fire went,
 * polished tuff dressings, lancet windows and stepped buttresses.
 */
final class Gothic {
    private Gothic() {
    }

    static final Mat TRIM = Mat.of("POLISHED_TUFF");
    static final Mat HEAD = Mat.of("TUFF_BRICKS");

    /**
     * Wall stone at a cell: mossy and cracked under {@code wetY}, sooty over {@code sootY} (pass a large value for
     * none), tuff bricks with stone-brick repairs between.
     */
    static String stone(long salt, int x, int y, int z, int wetY, int sootY) {
        double p = Rand.patch(salt, x, y, z, 2.6) + 0.35 * Rand.patch(salt + 1, x, y, z, 1.1);
        if (y <= wetY + (int) Math.round(Rand.patch(salt + 2, x, 0, z, 3) * 1.5)) {
            return p > 0.25 ? "MOSSY_STONE_BRICKS" : p > -0.3 ? "MOSSY_COBBLESTONE" : "CRACKED_STONE_BRICKS";
        }
        double soot = (y - sootY) / 4.0 + 0.6 * Rand.patch(salt + 3, x, y, z, 2.2);
        if (soot > 0.6) return p > 0.2 ? "POLISHED_BLACKSTONE_BRICKS" : p > -0.3 ? "CRACKED_POLISHED_BLACKSTONE_BRICKS" : "BLACKSTONE";
        if (soot > 0.1) return p > 0 ? "TUFF_BRICKS" : "POLISHED_BLACKSTONE_BRICKS";
        if (p > 0.55) return "STONE_BRICKS";
        if (p < -0.6) return "CRACKED_STONE_BRICKS";
        if (p < -0.3) return "TUFF";
        return "TUFF_BRICKS";
    }

    /** A wall box outline (x0..x1, z0..z1) from y0 to y1 inclusive, one block thick. */
    static void walls(BlockPlan plan, int x0, int z0, int x1, int z1, int y0, int y1, long salt, int wetY, int sootY) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    plan.set(x, y, z, BlockSpec.of(corner && y % 4 == 0 ? "CHISELED_TUFF_BRICKS" : stone(salt, x, y, z, wetY, sootY)));
                }
            }
        }
    }

    /** A lancet window: a pointed opening {@code w} wide, {@code h} high in the wall plane, iron bars above {@code barsFrom}. */
    static void lancet(BlockPlan plan, int x, int y, int z, Dir along, int w, int h, int barsFrom) {
        Arches.opening(plan, x, y, z, along, w, h, Arches.Profile.POINTED, HEAD);
        int[] t = Arches.heights(w, h, Arches.Profile.POINTED);
        for (int i = 0; i < w; i++) {
            for (int k = 0; k < t[i]; k++) {
                int yy = y + k;
                if (yy >= barsFrom) plan.set(x + along.dx * i, yy, z + along.dz * i, BlockSpec.of("IRON_BARS"));
            }
        }
        // sill
        for (int i = 0; i < w; i++) plan.set(x + along.dx * i, y - 1, z + along.dz * i, TRIM.slab(true));
    }

    /** A stepped buttress against a wall at (x, z) pushing {@code out}: two deep to y0+lower, one deep to top, stair caps. */
    static void buttress(BlockPlan plan, int x, int z, Dir out, int y0, int lower, int top, long salt, int wetY, int sootY) {
        for (int y = y0; y <= top; y++) {
            plan.set(x + out.dx, y, z + out.dz, BlockSpec.of(stone(salt, x + out.dx, y, z + out.dz, wetY, sootY)));
            if (y <= y0 + lower) plan.set(x + out.dx * 2, y, z + out.dz * 2, BlockSpec.of(stone(salt, x + out.dx * 2, y, z + out.dz * 2, wetY, sootY)));
        }
        plan.set(x + out.dx * 2, y0 + lower + 1, z + out.dz * 2, Mat.of("TUFF_BRICKS").stairs(out.opposite(), false));
        plan.set(x + out.dx, top + 1, z + out.dz, Mat.of("TUFF_BRICKS").stairs(out.opposite(), false));
    }

    /**
     * A rose window in a gable wall plane at centre (x, y, z) with the wall running {@code along}: a ring of polished
     * tuff, iron-bar tracery and a stained-glass centre (amber — the mire's ember colour).
     */
    static void rose(BlockPlan plan, int x, int y, int z, Dir along, double r) {
        int R = (int) Math.ceil(r);
        for (int i = -R; i <= R; i++) {
            for (int k = -R; k <= R; k++) {
                double d = Math.hypot(i, k);
                if (d > r + 0.5) continue;
                int bx = x + along.dx * i, bz = z + along.dz * i;
                BlockSpec s;
                if (d > r - 0.5) s = TRIM.block();
                else if (d < 0.8) s = BlockSpec.of("ORANGE_STAINED_GLASS");
                else if (i == 0 || k == 0 || Math.abs(Math.abs(i) - Math.abs(k)) < 0.5) s = BlockSpec.of("IRON_BARS");
                else s = BlockSpec.of(d < r * 0.55 ? "ORANGE_STAINED_GLASS_PANE" : "BROWN_STAINED_GLASS_PANE");
                plan.set(bx, y + k, bz, s);
            }
        }
    }
}
