package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Cloth for a caravan town (docs/WORLD.md §3.4: striped wool awnings in white, orange and sky blue): wall awnings
 * with a banner valance, market stalls with a peaked striped roof, goods on the counter and a lantern under the
 * cloth, and shade sails strung between two walls. Cloth is wool (a solid block: it never pops off like an unsupported
 * carpet); the valance is wall banners hanging from the front edge.
 */
public final class Canopy {
    private Canopy() {
    }

    /** Stripe pairs used by the bazaar (first, second). */
    public static final String[][] STRIPES = {{"WHITE", "ORANGE"}, {"WHITE", "LIGHT_BLUE"}, {"ORANGE", "YELLOW"},
            {"WHITE", "CYAN"}, {"RED", "WHITE"}, {"LIGHT_BLUE", "WHITE"}};

    public static String[] stripes(long salt, int i) {
        return STRIPES[(int) Math.floor(Rand.u(salt, i) * STRIPES.length)];
    }

    /**
     * An awning on a wall: from the wall face cell (x, z) looking {@code out}, {@code len} blocks along {@code along},
     * {@code depth} blocks out, at height y. Stripes run out from the wall, two blocks wide; the front row drops a
     * banner valance; fence poles hold the front corners down to {@code groundY}.
     */
    public static void awning(BlockPlan plan, int x, int y, int z, Dir out, Dir along, int len, int depth, String[] col,
                              int groundY, boolean poles) {
        for (int i = 0; i < len; i++) {
            String c = col[(i / 2) % 2];
            for (int d = 1; d <= depth; d++) {
                int bx = x + along.dx * i + out.dx * d, bz = z + along.dz * i + out.dz * d;
                // the outer half of a deep awning steps down a block: a sloped look in whole blocks
                int yy = depth >= 3 && d > (depth + 1) / 2 ? y - 1 : y;
                plan.set(bx, yy, bz, BlockSpec.of(c + "_WOOL"));
                if (d == depth) plan.set(bx + out.dx, yy, bz + out.dz, BlockSpec.of(col[0] + "_WALL_BANNER", "facing=" + out.id()));
            }
        }
        if (poles) {
            int fy = depth >= 3 ? y - 2 : y - 1;
            for (int e = 0; e < 2; e++) {
                int i = e == 0 ? 0 : len - 1;
                int bx = x + along.dx * i + out.dx * depth, bz = z + along.dz * i + out.dz * depth;
                for (int yy = groundY + 1; yy <= fy; yy++) plan.set(bx, yy, bz, BlockSpec.of("JUNGLE_FENCE"));
            }
        }
    }

    /**
     * A market stall on ground top {@code y}: a counter facing {@code front} ({@code w} wide, 3 deep), four poles, a
     * striped peaked roof (ridge one block higher along the middle), a banner valance, goods and a hanging lantern.
     * (x, z) is the front-left corner. Returns the counter's centre cell {x, z} (for a shopkeeper anchor behind it).
     */
    public static int[] stall(BlockPlan plan, int x, int y, int z, Dir front, int w, String[] col, long salt) {
        Dir right = front.cw(1), back = front.opposite();
        int d = 3;
        int roof = y + 4;
        for (int i = -1; i <= w; i++) {
            for (int k = -1; k <= d; k++) {
                int bx = x + right.dx * i + back.dx * k, bz = z + right.dz * i + back.dz * k;
                for (int yy = y + 1; yy <= roof + 1; yy++) plan.setIfAbsent(bx, yy, bz, BlockSpec.AIR);
                // roof: two outer rows at roof, middle ridge row higher
                boolean ridge = k == 1;
                String c = col[Math.floorMod(i, 4) < 2 ? 0 : 1];
                plan.set(bx, ridge ? roof + 1 : roof, bz, BlockSpec.of(c + "_WOOL"));
                if (ridge) plan.set(bx, roof, bz, BlockSpec.of(c + "_WOOL"));
            }
            int vx = x + right.dx * i + front.dx, vz = z + right.dz * i + front.dz;
            plan.set(vx, roof, vz, BlockSpec.of(col[0] + "_WALL_BANNER", "facing=" + front.id()));
        }
        // poles at the corners
        int[][] corners = {{-1, -1}, {w, -1}, {-1, d}, {w, d}};
        for (int[] c : corners) {
            int bx = x + right.dx * c[0] + back.dx * c[1], bz = z + right.dz * c[0] + back.dz * c[1];
            for (int yy = y + 1; yy < roof; yy++) plan.set(bx, yy, bz, BlockSpec.of("JUNGLE_FENCE"));
        }
        // counter across the front, goods on it
        for (int i = 0; i < w; i++) {
            int bx = x + right.dx * i, bz = z + right.dz * i;
            double r = Rand.u(salt, i);
            plan.set(bx, y + 1, bz, r < 0.5 ? BlockSpec.of("BARREL", "facing=" + front.id() + ",open=false")
                    : BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=top"));
            double g = Rand.u(salt + 1, i);
            BlockSpec good;
            if (g < 0.25) good = BlockSpec.of("DECORATED_POT", "facing=" + front.id());
            else if (g < 0.45) good = BlockSpec.of(Rand.pick(salt + 2, i, Desert.RUGS) + "_CARPET");
            else if (g < 0.6) good = BlockSpec.of(Rand.u(salt + 3, i) < 0.5 ? "POTTED_CACTUS" : "POTTED_DEAD_BUSH");
            else if (g < 0.75) good = BlockSpec.of(Rand.pick(salt + 4, i, new String[]{"ORANGE_CANDLE", "YELLOW_CANDLE", "WHITE_CANDLE"}),
                    "candles=" + (2 + (int) (Rand.u(salt + 5, i) * 3)) + ",lit=true,waterlogged=false");
            else if (g < 0.88) good = BlockSpec.of("FLOWER_POT");
            else good = BlockSpec.AIR;
            plan.set(bx, y + 2, bz, good);
        }
        // stock behind: rolled cloth (wool), sacks, crates
        for (int i = 0; i < w; i++) {
            int bx = x + right.dx * i + back.dx * 2, bz = z + right.dz * i + back.dz * 2;
            if (Rand.u(salt + 6, i) < 0.55) {
                plan.set(bx, y + 1, bz, Rand.u(salt + 7, i) < 0.5 ? BlockSpec.of(Rand.pick(salt + 8, i, Desert.RUGS) + "_WOOL")
                        : BlockSpec.of("BARREL", "facing=up,open=false"));
                if (Rand.u(salt + 9, i) < 0.4) plan.set(bx, y + 2, bz, BlockSpec.of(Rand.pick(salt + 10, i, Desert.RUGS) + "_WOOL"));
            }
        }
        int mx = x + right.dx * (w / 2) + back.dx, mz = z + right.dz * (w / 2) + back.dz;
        plan.set(mx, roof - 1, mz, BlockSpec.of("LANTERN", "hanging=true"));
        return new int[]{mx, mz};
    }

    /**
     * A shade sail between two points at height y: a strip of wool {@code width} wide along the segment (x0, z0) →
     * (x1, z1), alternating two colours, sagging one block in the middle third.
     */
    public static void sail(BlockPlan plan, int x0, int z0, int x1, int z1, int y, int width, String[] col) {
        double dx = x1 - x0, dz = z1 - z0, len = Math.hypot(dx, dz);
        if (len < 1) return;
        double ux = dx / len, uz = dz / len, px = -uz, pz = ux;
        for (double s = 0; s <= len; s += 0.5) {
            double t = s / len;
            int yy = t > 0.33 && t < 0.67 ? y - 1 : y;
            for (double o = -(width - 1) / 2.0; o <= (width - 1) / 2.0 + 1e-6; o += 0.5) {
                int bx = (int) Math.floor(x0 + 0.5 + ux * s + px * o), bz = (int) Math.floor(z0 + 0.5 + uz * s + pz * o);
                plan.setIfAbsent(bx, yy, bz, BlockSpec.of(col[((int) Math.floor(s / 2)) % 2] + "_WOOL"));
            }
        }
    }
}
