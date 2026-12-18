package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * Fire-killed trees (docs/WORLD.md §3.6 "그을린 고사목"): a leaning trunk whose foot is charred to basalt and whose bark
 * is dark oak, a few dead limbs that reach out and turn up (never a symmetric cross), bare twig fences at the tips and
 * grey hanging moss in the crooks. Big snags get a two-wide foot with buttress roots and a split crown. No leaves.
 */
public final class Snags {
    private Snags() {
    }

    /**
     * A snag rooted at ground top {@code y} (trunk starts at y + 1), {@code h} tall, at (x, z). {@code big} gives a
     * 2×2 foot and more limbs. Cells already in the plan are kept (structures win).
     */
    public static void snag(BlockPlan plan, int x, int y, int z, int h, boolean big, long salt) {
        double lean = Rand.u(salt, 1) * Math.PI * 2;
        double amount = 0.08 + 0.14 * Rand.u(salt, 2);
        double lx = Math.cos(lean) * amount, lz = Math.sin(lean) * amount;
        double cx = x + 0.5, cz = z + 0.5;
        int foot = big ? 2 : 1;
        for (int i = 0; i <= h; i++) {
            double t = i / (double) h;
            double px = cx + lx * i + 0.6 * Rand.patch(salt + 3, i, 0, 0, 5) * t;
            double pz = cz + lz * i + 0.6 * Rand.patch(salt + 4, i, 0, 0, 5) * t;
            int bx = (int) Math.floor(px), bz = (int) Math.floor(pz);
            String m = t < 0.22 ? (Rand.patch(salt + 5, bx, y + i, bz, 2) > 0.1 ? "BASALT" : "POLISHED_BASALT")
                    : t < 0.3 ? "DARK_OAK_WOOD" : "DARK_OAK_LOG";
            int w = big && t < 0.45 ? 2 : 1;
            for (int a = 0; a < w; a++) {
                for (int b = 0; b < w; b++) {
                    soft(plan, bx + a, y + 1 + i, bz + b, BlockSpec.of(m, "axis=y"));
                }
            }
            if (i == h) {
                // broken top: a jagged stub of stripped wood and a fence splinter
                soft(plan, bx, y + 2 + i, bz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
                soft(plan, bx, y + 3 + i, bz, BlockSpec.of("DARK_OAK_FENCE"));
            }
        }
        // buttress roots on big snags, root knuckles on small ones
        for (int k = 0; k < (big ? 6 : 3); k++) {
            double a = lean + k * (Math.PI * 2 / (big ? 6 : 3)) + Rand.u(salt + 6, k) * 0.6;
            int len = big ? 2 + (int) (Rand.u(salt + 7, k) * 2) : 1;
            for (int s = 1; s <= len; s++) {
                int rx = (int) Math.floor(cx + (big ? 0.5 : 0) + Math.cos(a) * (s + foot * 0.5)), rz = (int) Math.floor(cz + (big ? 0.5 : 0) + Math.sin(a) * (s + foot * 0.5));
                int ry = y + (s == len ? 0 : 1);
                soft(plan, rx, ry, rz, BlockSpec.of(s == len ? "MUDDY_MANGROVE_ROOTS" : "DARK_OAK_WOOD", "axis=y"));
            }
        }
        // limbs: out then up, alternating sides, from 40% height
        int limbs = big ? 4 + (int) (Rand.u(salt, 8) * 2) : 1 + (int) (Rand.u(salt, 9) * 2.2);
        double ang = lean + Math.PI * 0.6;
        for (int k = 0; k < limbs; k++) {
            ang += Math.PI * (0.55 + 0.5 * Rand.u(salt + 10, k));
            int at = (int) Math.round(h * (0.42 + 0.5 * (k + 0.5) / limbs));
            double sx = cx + lx * at + 0.6 * Rand.patch(salt + 3, at, 0, 0, 5) * (at / (double) h);
            double sz = cz + lz * at + 0.6 * Rand.patch(salt + 4, at, 0, 0, 5) * (at / (double) h);
            int len = (big ? 4 : 2) + (int) (Rand.u(salt + 11, k) * (big ? 4 : 2));
            double dx = Math.cos(ang), dz = Math.sin(ang);
            double px = sx, pz = sz, py = y + 1 + at;
            for (int s = 1; s <= len; s++) {
                double rise = s < len / 2 ? 0.25 : 0.85;
                px += dx * (1 - rise * 0.5);
                pz += dz * (1 - rise * 0.5);
                py += rise;
                int bx = (int) Math.floor(px), by = (int) Math.floor(py), bz = (int) Math.floor(pz);
                boolean tip = s == len;
                String axis = rise > 0.6 ? "y" : Math.abs(dx) > Math.abs(dz) ? "x" : "z";
                soft(plan, bx, by, bz, tip ? BlockSpec.of("DARK_OAK_FENCE") : BlockSpec.of(s > len - 2 ? "STRIPPED_DARK_OAK_LOG" : "DARK_OAK_LOG", "axis=" + axis));
                // grey moss hanging from the lower limbs
                if (!tip && s == 2 && Rand.u(salt + 12, k) < 0.55) {
                    int hl = 1 + (int) (Rand.u(salt + 13, k) * 3);
                    for (int m = 1; m <= hl; m++) {
                        soft(plan, bx, by - m, bz, BlockSpec.of("PALE_HANGING_MOSS", "tip=" + (m == hl)));
                    }
                }
                if (tip && Rand.u(salt + 14, k) < 0.5) soft(plan, bx, by + 1, bz, BlockSpec.of("DARK_OAK_FENCE"));
            }
        }
    }

    private static void soft(BlockPlan plan, int x, int y, int z, BlockSpec s) {
        if (plan.get(x, y, z) == null) plan.set(x, y, z, s);
    }
}
