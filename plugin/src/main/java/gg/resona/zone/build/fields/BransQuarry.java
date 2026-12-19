package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 브란의 채석장 (Bran's Quarry, docs/WORLD.md §3.2): the bandit king's arena. A worked-out hillside quarry: a flat pit
 * floor about 40 across, cut faces stepping up in three benches on the uphill north and west sides, each face showing
 * the hill's strata (andesite, stone, tuff, a diorite seam), an open south mouth with a cart ramp down from the meadow.
 * A timber derrick crane on the east bench still holds a block on its chain. The bandits camp in the pit: striped
 * tents, a fire, stolen crates and barrels, a lookout platform on the upper bench, and Bran's seat of cut blocks under a
 * red banner at the back wall, facing the mouth.
 */
public final class BransQuarry implements SitePlanner {

    @Override
    public String site() {
        return "brans_quarry";
    }

    @Override
    public int version() {
        return 4;
    }

    @Override
    public int priority() {
        return 40;
    }

    /** Grey bands only: a white diorite band read as salt-and-pepper on the bench lips from the rim (client v1). */
    private static final String[] STRATA = {"ANDESITE", "STONE", "TUFF", "STONE", "ANDESITE", "STONE", "COBBLESTONE", "STONE"};

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int F = ctx.y - 9;   // pit floor: nine below the levelled hillside, the benches climb back to it
        int R = 44;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, R, F - 2, F + 30, 6));

        // ---------------------------------------------------------------- dig: target height per column
        int n = 2 * R + 1;
        int[][] top = new int[n][n], cut = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = (int) Math.floor(cx) - R + i, z = (int) Math.floor(cz) - R + j;
                top[i][j] = g.top(x, z);
                cut[i][j] = target(x + 0.5 - cx, z + 0.5 - cz, F, salt);
            }
        }
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = (int) Math.floor(cx) - R + i, z = (int) Math.floor(cz) - R + j;
                int t = top[i][j], c = cut[i][j];
                if (c >= t) continue;
                for (int y = c + 1; y <= t + 2; y++) plan.set(x, y, z, BlockSpec.AIR);
                // exposed face: from the lowest neighbour's new top up to this column's new top, strata by height
                int low = c;
                for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int a = i + o[0], b = j + o[1];
                    if (a < 0 || b < 0 || a >= n || b >= n) continue;
                    low = Math.min(low, Math.min(cut[a][b], top[a][b]));
                }
                for (int y = Math.max(low + 1, c - 6); y <= c; y++) plan.set(x, y, z, BlockSpec.of(stratum(x, y, z, salt)));
                // bench and floor surfaces: worked gravel and stone chips, the odd grass tuft on old benches
                double p = Rand.patch(salt + 1, x, z, 3);
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                String surf;
                if (c == F) surf = p > 0.35 ? "GRAVEL" : p > -0.25 ? "COARSE_DIRT" : (p > -0.5 ? "STONE" : "PACKED_MUD");
                else surf = p > 0.3 ? "GRASS_BLOCK" : p > -0.2 ? "COARSE_DIRT" : "GRAVEL";
                double ang = Math.atan2(z + 0.5 - cz, x + 0.5 - cx);
                boolean ramp = Math.cos(ang - Math.PI / 2) > 0.55 && d > 19;
                BlockSpec step = null;
                if (ramp && low == c - 1) {
                    // the haul ramp: a cobble half-step at every rise so carts and players walk out
                    step = BlockSpec.of("COBBLESTONE_STAIRS", "facing=" + Dir.of(x + 0.5 - cx, z + 0.5 - cz).id() + ",half=bottom,shape=straight");
                } else if (ramp) {
                    surf = p > 0.1 ? "COARSE_DIRT" : "GRAVEL";
                } else if (c > F && low < c) {
                    surf = Rand.patch(salt + 9, x, z, 5) > 0 ? "STONE" : "ANDESITE";   // bench lip: worked rock
                }
                plan.set(x, c, z, step != null ? step : BlockSpec.of(surf));
                if (surf.equals("GRAVEL")) plan.set(x, c - 1, z, BlockSpec.of("STONE"));
                if (step == null && surf.equals("GRASS_BLOCK") && Rand.u(salt + 2, x, z) < 0.3) plan.set(x, c + 1, z, BlockSpec.of("SHORT_GRASS"));
                if (c == F && d < 20 && Rand.u(salt + 3, x, z) < 0.025) plan.set(x, c + 1, z, BlockSpec.of("STONE_BUTTON", "face=floor,facing=north,powered=false"));
            }
        }

        // ---------------------------------------------------------------- dressing
        int bx = (int) Math.floor(cx), bz = (int) Math.floor(cz);
        // Bran's seat at the back (north) wall, facing the mouth
        seat(plan, bx, F + 1, bz - 16, salt);
        // tents round the fire
        tent(plan, bx - 11, F + 1, bz - 4, Dir.EAST, "RED", salt + 10);
        tent(plan, bx + 9, F + 1, bz - 7, Dir.WEST, "BLACK", salt + 11);
        tent(plan, bx - 6, F + 1, bz + 7, Dir.NORTH, "BROWN", salt + 12);
        plan.set(bx, F + 1, bz, BlockSpec.of("CAMPFIRE", "lit=true,signal_fire=false,facing=north"));
        for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {1, 2}, {-2, -1}}) {
            plan.set(bx + o[0], F + 1, bz + o[1], BlockSpec.of(Math.abs(o[0]) + Math.abs(o[1]) == 2 ? "SPRUCE_STAIRS" : "OAK_LOG",
                    Math.abs(o[0]) + Math.abs(o[1]) == 2 ? "facing=" + Dir.of(-o[0], -o[1]).opposite().id() + ",half=bottom,shape=straight" : "axis=x"));
        }
        // loot: crates and barrels against the west face, cut-stone blocks stacked for carting
        for (int i = 0; i < 5; i++) Props.stack(plan, bx - 18 + (i % 2), F + 1, bz - 10 + i * 4, Dir.SOUTH, salt + 20 + i);
        for (int i = 0; i < 4; i++) stoneStack(plan, bx + 12 + (i % 2) * 3, F + 1, bz + 4 + i * 3, salt + 30 + i);
        Props.cart(plan, bx + 3, F + 1, bz + 14, Dir.NORTH, false);
        plan.set(bx + 3, F + 2, bz + 14, BlockSpec.of("SMOOTH_STONE"));
        // the derrick on the east bench
        int[] bench = highest(cut, bx + 22, bz - 6, cx, cz, R, 5);
        derrick(plan, bench[0], bench[2] + 1, bench[1], salt + 40);
        // lookout platform on the north-west rim, a ladder of scaffolding up the faces
        int[] rim = highest(cut, bx - 18, bz - 20, cx, cz, R, 4);
        lookout(plan, rim[0], rim[2] + 1, rim[1]);
        // lanterns on posts round the floor (block light at night), banner poles at the mouth
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(200 + i * 30);
            int x = (int) Math.floor(cx + Math.cos(a) * 15), z = (int) Math.floor(cz + Math.sin(a) * 15);
            Props.lampPost(plan, x, F + 1, z, Dir.of(cx - x, cz - z), "SPRUCE");
        }
        for (int sx : new int[]{-5, 5}) {
            int x = bx + sx, z = bz + 21;
            int y = Math.max(F, g.top(x, z) < cutAt(cut, x, z, cx, cz, R) ? g.top(x, z) : cutAt(cut, x, z, cx, cz, R)) + 1;
            for (int h = 0; h < 4; h++) plan.set(x, y + h, z, BlockSpec.of("SPRUCE_FENCE"));
            plan.set(x, y + 4, z, BlockSpec.of("RED_BANNER", "rotation=" + Props.bannerRotation(0, 1)));
            plan.set(x, y - 1, z, BlockSpec.of("COBBLESTONE"));
        }
        // the rim: meadow round the cut, and a cart track down the ramp
        for (int x = (int) cx - R; x <= cx + R; x++) {
            for (int z = (int) cz - R; z <= cz + R; z++) {
                int c = cutAt(cut, x, z, cx, cz, R);
                if (c < g.top(x, z)) continue;
                Cover.column(plan, g, x, z, Cover.FIELDS, salt + 50);
            }
        }
        plan.anchor(new BlockPlan.Anchor("boss", cx, F + 1, cz - 8, 0, 0));
        plan.anchor(new BlockPlan.Anchor("entry", cx, F + 1, cz + 18, 180, 0));
        plan.anchor(new BlockPlan.Anchor("view", cx + 3, g.top(bx + 3, bz + 50) + 2, cz + 50, 180, -6));
        return plan;
    }

    /** Pit floor F inside r 19; three 4-high benches on the uphill side; the south mouth ramps up to the meadow. */
    static int target(double dx, double dz, int F, long salt) {
        double ang = Math.atan2(dz, dx);
        double r = Math.hypot(dx, dz) * (1 + 0.1 * Rand.patch(salt + 7, Math.cos(ang) * 3, 0, Math.sin(ang) * 3, 1.1));
        double south = Math.cos(ang - Math.PI / 2);   // 1 = due south (+z)
        if (r < 19) return F;
        if (south > 0.55) return F + (int) Math.floor(Math.max(0, r - 19) * 0.45);   // the ramp
        int bench = (int) Math.floor((r - 19) / 4.5);
        return F + 4 * (bench + 1) - (bench == 0 ? 0 : 0);
    }

    private static int cutAt(int[][] cut, int x, int z, double cx, double cz, int R) {
        int i = x - ((int) Math.floor(cx) - R), j = z - ((int) Math.floor(cz) - R);
        if (i < 0 || j < 0 || i >= cut.length || j >= cut.length) return Integer.MAX_VALUE;
        return cut[i][j];
    }

    /** Highest dug column near (x, z): {x, z, y}. */
    private static int[] highest(int[][] cut, int x, int z, double cx, double cz, int R, int r) {
        int[] best = {x, z, Integer.MIN_VALUE};
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int c = cutAt(cut, x + dx, z + dz, cx, cz, R);
                if (c != Integer.MAX_VALUE && c > best[2] && c < 400) best = new int[]{x + dx, z + dz, c};
            }
        }
        return best;
    }

    static String stratum(int x, int y, int z, long salt) {
        double warp = 2.2 * Rand.patch(salt + 5, x, 0, z, 18);
        int band = Math.floorMod((int) Math.floor((y + warp) / 2.0), STRATA.length);
        String m = STRATA[band];
        double p = Rand.patch(salt + 6, x, y, z, 2.2);
        if (p > 0.55) m = m.equals("STONE") ? "COBBLESTONE" : m;
        if (p < -0.6 && !m.equals("DIORITE")) m = "MOSSY_COBBLESTONE";
        return m;
    }

    /** Bran's seat: a block throne of smooth stone and stone bricks on a dais, banner behind, braziers. */
    private static void seat(BlockPlan plan, int x, int y, int z, long s) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -2; dz <= 1; dz++) plan.set(x + dx, y, z + dz, BlockSpec.of(Math.abs(dx) == 3 || dz == 1 ? "STONE_BRICK_SLAB" : "STONE_BRICKS", Math.abs(dx) == 3 || dz == 1 ? "type=bottom" : ""));
        plan.set(x, y + 1, z, BlockSpec.of("STONE_BRICK_STAIRS", "facing=north,half=bottom,shape=straight"));
        plan.set(x - 1, y + 1, z, BlockSpec.of("STONE_BRICK_WALL"));
        plan.set(x + 1, y + 1, z, BlockSpec.of("STONE_BRICK_WALL"));
        plan.set(x, y + 1, z - 1, BlockSpec.of("CHISELED_STONE_BRICKS"));
        plan.set(x, y + 2, z - 1, BlockSpec.of("CHISELED_STONE_BRICKS"));
        plan.set(x, y + 3, z - 1, BlockSpec.of("RED_WALL_BANNER", "facing=south"));
        plan.set(x, y + 3, z - 2, BlockSpec.of("STONE_BRICKS"));
        plan.set(x, y + 4, z - 2, BlockSpec.of("STONE_BRICKS"));
        for (int sx : new int[]{-3, 3}) {
            plan.set(x + sx, y + 1, z - 1, BlockSpec.of("COBBLESTONE_WALL"));
            plan.set(x + sx, y + 2, z - 1, BlockSpec.of("LANTERN", "hanging=false"));   // not campfires: ticking budget
        }
        plan.set(x - 2, y + 1, z + 1, BlockSpec.of("CHEST", "facing=south,type=single"));
        plan.set(x + 2, y + 1, z + 1, BlockSpec.of("BARREL", "facing=up,open=false"));
    }

    /** An A-frame tent of wool over a fence ridge, door toward {@code door}, a bedroll inside. */
    private static void tent(BlockPlan plan, int x, int y, int z, Dir door, String col, long s) {
        Dir along = door, side = door.cw(1);
        for (int i = -2; i <= 2; i++) {
            int ax = x + along.dx * i, az = z + along.dz * i;
            plan.set(ax, y + 2, az, BlockSpec.of(i == -2 || i == 2 ? "SPRUCE_FENCE" : col + "_WOOL"));
            for (int sd = -1; sd <= 1; sd += 2) {
                plan.set(ax + side.dx * sd, y + 1, az + side.dz * sd, BlockSpec.of(i == 2 ? "AIR" : (Math.abs(i) == 2 ? "SPRUCE_FENCE" : col + "_WOOL")));
                plan.set(ax + side.dx * sd * 2, y, az + side.dz * sd * 2, BlockSpec.of(i == 2 ? "AIR" : col + "_CARPET"));
            }
            if (i == -2) plan.set(ax, y + 1, az, BlockSpec.of(col + "_WOOL"));
        }
        plan.set(x + along.dx * 2, y, z + along.dz * 2, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x + along.dx * 2, y + 1, z + along.dz * 2, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x - along.dx, y, z - along.dz, BlockSpec.of("BROWN_CARPET"));
        plan.set(x, y, z, BlockSpec.of("BROWN_CARPET"));
        plan.set(x + along.dx * 3, y, z + along.dz * 3, BlockSpec.of("BARREL", "facing=up,open=false"));
    }

    private static void stoneStack(BlockPlan plan, int x, int y, int z, long s) {
        int h = 1 + (int) (Rand.u(s, 1) * 2.5);
        for (int i = 0; i < h; i++) {
            plan.set(x, y + i, z, BlockSpec.of(i % 2 == 0 ? "SMOOTH_STONE" : "STONE_BRICKS"));
            if (i == 0) plan.set(x + 1, y, z, BlockSpec.of("SMOOTH_STONE"));
        }
        plan.set(x + 1, y + 1, z, BlockSpec.of("SMOOTH_STONE_SLAB", "type=bottom"));
    }

    /** A timber derrick: mast with guy braces, a raking boom, a chain with a dressed block hanging over the pit. */
    private static void derrick(BlockPlan plan, int x, int y, int z, long s) {
        for (int h = 0; h < 14; h++) plan.set(x, y + h, z, BlockSpec.of("SPRUCE_LOG", "axis=y"));
        for (Dir d : Dir.values()) {
            plan.set(x + d.dx, y, z + d.dz, BlockSpec.of("SPRUCE_STAIRS", "facing=" + d.opposite().id() + ",half=bottom,shape=straight"));
            plan.set(x + d.dx, y + 1, z + d.dz, BlockSpec.of("SPRUCE_FENCE"));
        }
        // boom toward the pit (west): rising from the mast at y+3 to the tip 11 out, 8 up
        int tipX = x, tipY = y, tipZ = z;
        int prevY = y + 3;
        for (int i = 1; i <= 11; i++) {
            int bxx = x - i, byy = y + 3 + (int) Math.round(i * 0.72);
            // a rise joins the previous timber under it (stairs): no corner-only touches that read as a broken boom
            if (byy > prevY) plan.set(bxx + 1, byy, z, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=bottom,shape=straight"));
            prevY = byy;
            plan.set(bxx, byy, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
            tipX = bxx;
            tipY = byy;
        }
        // stay line from the mast head to the tip
        for (int i = 1; i <= 10; i++) {
            int lx = x - i, ly = y + 13 - (int) Math.round(i * 0.2);
            if (ly > tipY) plan.set(lx, ly, z, BlockSpec.of("IRON_CHAIN", "axis=x"));
        }
        plan.set(tipX, tipY + 1, tipZ, BlockSpec.of("SPRUCE_FENCE"));
        for (int i = 1; i <= 6; i++) plan.set(tipX, tipY - i, tipZ, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(tipX, tipY - 7, tipZ, BlockSpec.of("SMOOTH_STONE"));
        plan.set(x + 1, y + 2, z, BlockSpec.of("BARREL", "facing=east,open=false"));
    }

    private static void lookout(BlockPlan plan, int x, int y, int z) {
        for (int[] c : new int[][]{{0, 0}, {3, 0}, {0, 3}, {3, 3}}) for (int h = 0; h < 4; h++) plan.set(x + c[0], y + h, z + c[1], BlockSpec.of("SPRUCE_FENCE"));
        for (int dx = 0; dx <= 3; dx++) {
            for (int dz = 0; dz <= 3; dz++) {
                plan.set(x + dx, y + 4, z + dz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
                if (dx == 0 || dx == 3 || dz == 0 || dz == 3) plan.set(x + dx, y + 5, z + dz, BlockSpec.of("SPRUCE_FENCE"));
            }
        }
        for (int h = 0; h <= 4; h++) plan.set(x, y + h, z + 4, BlockSpec.of("LADDER", "facing=south"));
        plan.set(x, y + 5, z + 3, BlockSpec.AIR);
        plan.set(x + 3, y + 6, z + 3, BlockSpec.of("BLACK_BANNER", "rotation=8"));
    }
}
