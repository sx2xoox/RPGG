package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * Hand-shaped trees for sites where vanilla decoration is off (docs/WORLD.md §2.5): broad field oaks with a leaning
 * trunk, three or four limbs and clumped crowns, slim birches, and shrubs. Leaves are persistent (they never decay
 * away from their logs) and only fill empty cells, so a tree never overwrites a build.
 */
public final class Trees {
    private Trees() {
    }

    /** A field oak about {@code h} tall rooted on ground top (x, y, z). */
    public static void oak(BlockPlan plan, int x, int y, int z, int h, long salt) {
        tree(plan, x, y, z, h, salt, "OAK_LOG", "OAK_LEAVES", 3 + (int) (Rand.u(salt, 1) * 2), 2.6, 0.55);
    }

    /** A slim birch. */
    public static void birch(BlockPlan plan, int x, int y, int z, int h, long salt) {
        tree(plan, x, y, z, h, salt, "BIRCH_LOG", "BIRCH_LEAVES", 2, 1.9, 0.75);
    }

    /** A birch whose short limbs stay inside its crown, for the open country where it is seen from every side. */
    public static void slimBirch(BlockPlan plan, int x, int y, int z, int h, long salt) {
        for (int k = 1; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of("BIRCH_LOG", "axis=y"));
        blob(plan, x + 0.5, y + h - 0.6, z + 0.5, 2.5, 1.5, "BIRCH_LEAVES", salt + 1, 0.25);
        blob(plan, x + 0.2 + 0.6 * Rand.u(salt, 1), y + h + 1.2, z + 0.2 + 0.6 * Rand.u(salt, 2), 1.7, 1.7, "BIRCH_LEAVES", salt + 2, 0.25);
    }

    /** A narrow snow-country spruce: tiers of boughs that shrink to a pointed crown. */
    public static void spruce(BlockPlan plan, int x, int y, int z, int h, long salt) {
        for (int k = 1; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of("SPRUCE_LOG", "axis=y"));
        for (int k = 3; k <= h + 2; k++) {
            double rr = Math.min(2.9, (h + 3 - k) * 0.42) * (k % 2 == 0 ? 0.62 : 1);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.hypot(dx, dz) > rr + 0.35 * Rand.u(salt, dx * 9 + k, dz)) continue;
                    plan.setIfAbsent(x + dx, y + k, z + dz, BlockSpec.of("SPRUCE_LEAVES", "persistent=true"));
                }
            }
        }
    }

    /** A low round shrub (leaf blob, optional flowering azalea). */
    public static void shrub(BlockPlan plan, int x, int y, int z, double r, String leaves, long salt) {
        blob(plan, x + 0.5, y + 1 + r * 0.6, z + 0.5, r, r * 0.75, leaves, salt, 0.15);
        plan.setIfAbsent(x, y + 1, z, BlockSpec.of("OAK_LOG", "axis=y"));
    }

    private static void tree(BlockPlan plan, int x, int y, int z, int h, long salt, String log, String leaves, int limbs,
                             double crown, double limbStart) {
        // trunk with a gentle lean
        double lean = Rand.u(salt, 2) * Math.PI * 2, leanAmt = 0.12 + 0.12 * Rand.u(salt, 3);
        double lx = Math.cos(lean) * leanAmt, lz = Math.sin(lean) * leanAmt;
        double tx = x + 0.5, tz = z + 0.5;
        int top = y + h;
        int lastX = x, lastZ = z;
        for (int yy = y + 1; yy <= top; yy++) {
            int bx = (int) Math.floor(tx), bz = (int) Math.floor(tz);
            if ((bx != lastX || bz != lastZ) && yy > y + 1) {
                // keep the trunk connected when it steps sideways
                plan.set(bx, yy - 1, bz, BlockSpec.of(log, "axis=y"));
            }
            plan.set(bx, yy, bz, BlockSpec.of(log, "axis=y"));
            lastX = bx;
            lastZ = bz;
            tx += lx;
            tz += lz;
        }
        // root flare
        if (h >= 6) {
            for (int k = 0; k < 4; k++) {
                if (Rand.u(salt + 4, k) < 0.5) continue;
                int[][] o = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                plan.setIfAbsent(x + o[k][0], y + 1, z + o[k][1], BlockSpec.of(log, "axis=" + (o[k][0] != 0 ? "x" : "z")));
            }
        }
        // limbs: logs angled out and up, a leaf clump at each end
        double ty = top;
        for (int i = 0; i < limbs; i++) {
            double a = lean + i * (Math.PI * 2 / limbs) + Rand.u(salt + 5, i) * 0.9;
            double sy = y + h * (limbStart + 0.25 * Rand.u(salt + 6, i));
            double len = crown + 1.2 + Rand.u(salt + 7, i) * 1.5;
            double sx = x + 0.5 + lx * (sy - y), sz = z + 0.5 + lz * (sy - y);
            double ex = sx + Math.cos(a) * len, ez = sz + Math.sin(a) * len, ey = sy + len * 0.75;
            int steps = (int) Math.ceil(len * 1.6);
            for (int t = 0; t <= steps; t++) {
                double f = t / (double) steps;
                int bx = (int) Math.floor(sx + (ex - sx) * f), by = (int) Math.floor(sy + (ey - sy) * f), bz = (int) Math.floor(sz + (ez - sz) * f);
                String axis = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? "x" : "z";
                plan.set(bx, by, bz, BlockSpec.of(log, "axis=" + (f < 0.3 ? "y" : axis)));
            }
            blob(plan, ex, ey + 0.8, ez, crown * (0.8 + 0.3 * Rand.u(salt + 8, i)), crown * 0.65, leaves, salt + 20 + i, 0.25);
        }
        // crown over the top
        blob(plan, x + 0.5 + lx * h, ty + 0.6, z + 0.5 + lz * h, crown * 1.15, crown * 0.8, leaves, salt + 9, 0.25);
    }

    /** Leaf ellipsoid with a noisy edge (holes and tufts), persistent leaves in empty cells only. */
    public static void blob(BlockPlan plan, double cx, double cy, double cz, double r, double ry, String leaves, long salt,
                            double rough) {
        int R = (int) Math.ceil(r + 1), RY = (int) Math.ceil(ry + 1);
        for (int dx = -R; dx <= R; dx++) {
            for (int dy = -RY; dy <= RY; dy++) {
                for (int dz = -R; dz <= R; dz++) {
                    int x = (int) Math.floor(cx) + dx, y = (int) Math.floor(cy) + dy, z = (int) Math.floor(cz) + dz;
                    double ux = (x + 0.5 - cx) / r, uy = (y + 0.5 - cy) / ry, uz = (z + 0.5 - cz) / r;
                    double d = Math.sqrt(ux * ux + uy * uy + uz * uz);
                    double n = Rand.patch(salt, x, y, z, 1.6) * rough + (Rand.u(salt + 1, x, y, z) - 0.5) * rough * 0.8;
                    if (d + n > 1) continue;
                    // flat-ish underside
                    if (uy < -0.55 && Rand.u(salt + 2, x, z) < 0.6) continue;
                    plan.setIfAbsent(x, y, z, BlockSpec.of(leaves, "persistent=true"));
                }
            }
        }
    }
}
