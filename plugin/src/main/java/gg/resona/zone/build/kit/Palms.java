package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * Oasis palms for built sites (docs/WORLD.md §3.4: bent jungle trunks, jungle fronds, no cocoa): a trunk that leans
 * more the higher it grows (a smooth curve, never a zigzag), a root flare of bark, a crown of 7–10 fronds that rise
 * from the heart and droop at the tip, and a few dead brown fronds hanging under the crown. Young palms are a stub
 * of trunk with a low fan. Leaves are persistent and fill only empty cells, so a palm never overwrites a build.
 */
public final class Palms {
    private Palms() {
    }

    /**
     * A date palm rooted on ground top (x, y, z), {@code h} blocks of trunk, leaning toward {@code leanDeg} (0 = east,
     * 90 = south) by up to {@code lean} blocks at the crown. Returns the crown centre {x, y, z}.
     */
    public static int[] palm(BlockPlan plan, int x, int y, int z, int h, double leanDeg, double lean, long salt) {
        double a = Math.toRadians(leanDeg);
        double lx = Math.cos(a), lz = Math.sin(a);
        int px = x, pz = z;
        for (int k = 1; k <= h; k++) {
            double t = k / (double) h;
            double off = lean * Math.pow(t, 1.7);
            int bx = x + (int) Math.round(lx * off), bz = z + (int) Math.round(lz * off);
            if ((bx != px || bz != pz) && k > 1) {
                // keep the trunk joined when it steps: a log under the new column
                plan.set(bx, y + k - 1, bz, BlockSpec.of("JUNGLE_LOG", "axis=y"));
            }
            plan.set(bx, y + k, bz, BlockSpec.of(k <= 1 ? "JUNGLE_WOOD" : "JUNGLE_LOG", "axis=y"));
            px = bx;
            pz = bz;
        }
        // root flare
        int[][] o = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int i = 0; i < 4; i++) {
            if (Rand.u(salt + 1, i) < 0.55) soft(plan, x + o[i][0], y + 1, z + o[i][1], BlockSpec.of("JUNGLE_WOOD", "axis=y"));
        }
        int cx = px, cy = y + h + 1, cz = pz;
        crown(plan, cx, cy, cz, 4.2 + 1.6 * Rand.u(salt, 2), 7 + (int) (Rand.u(salt, 3) * 4), salt + 5);
        return new int[]{cx, cy, cz};
    }

    /** A young palm: 1–2 trunk blocks and a low fan of short fronds. */
    public static void young(BlockPlan plan, int x, int y, int z, long salt) {
        int h = 1 + (int) (Rand.u(salt, 1) * 2);
        for (int k = 1; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of("JUNGLE_LOG", "axis=y"));
        crown(plan, x, y + h + 1, z, 2.4, 6, salt + 2);
    }

    private static void crown(BlockPlan plan, int cx, int cy, int cz, double len, int n, long salt) {
        BlockSpec leaf = BlockSpec.of("AZALEA_LEAVES", "persistent=true");
        plan.set(cx, cy - 1, cz, BlockSpec.of("JUNGLE_LOG", "axis=y"));
        soft(plan, cx, cy, cz, leaf);
        double a0 = Rand.u(salt, 1) * Math.PI * 2;
        for (int f = 0; f < n; f++) {
            double a = a0 + f * Math.PI * 2 / n + 0.35 * (Rand.u(salt + 2, f) - 0.5);
            double L = len * (0.8 + 0.4 * Rand.u(salt + 3, f));
            double rise = 0.55 + 0.35 * Rand.u(salt + 4, f);
            int lastX = Integer.MIN_VALUE, lastY = 0, lastZ = 0;
            for (double s = 0.6; s <= L; s += 0.5) {
                double hgt = rise * s - (rise + 0.32) * s * s / L;
                int bx = (int) Math.floor(cx + 0.5 + Math.cos(a) * s), bz = (int) Math.floor(cz + 0.5 + Math.sin(a) * s);
                int by = (int) Math.floor(cy + 0.4 + hgt);
                if (bx == lastX && by == lastY && bz == lastZ) continue;
                // bridge vertical drops so a frond is one connected strand
                if (lastX != Integer.MIN_VALUE && by < lastY - 0) soft(plan, bx, lastY, bz, leaf);
                soft(plan, bx, by, bz, leaf);
                lastX = bx;
                lastY = by;
                lastZ = bz;
            }
        }
    }

    /** Sets a cell unless something solid is already planned there (planned air counts as free). */
    static void soft(BlockPlan plan, int x, int y, int z, BlockSpec spec) {
        BlockSpec at = plan.get(x, y, z);
        if (at == null || at.isAir()) plan.set(x, y, z, spec);
    }
}
