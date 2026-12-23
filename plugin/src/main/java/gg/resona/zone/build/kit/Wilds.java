package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;


/**
 * Finds in the open country away from the roads (docs/WORLD.md §2.6), drawn by {@link Waysides}: a ring of standing
 * stones, a fallen giant, a still pool, half an arch, a bloom of singing crystal and the stump of a watchtower.
 */
final class Wilds {
    private Wilds() {
    }

    static final int KINDS = 6;

    static void scene(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, int kind, long salt) {
        switch (kind) {
            case 0 -> ring(plan, g, st, x, z, salt);
            case 1 -> fallen(plan, g, st, x, z, salt);
            case 2 -> pool(plan, g, st, x, z, salt);
            case 3 -> arch(plan, g, st, x, z, salt);
            case 4 -> crystal(plan, g, st, x, z, salt);
            default -> tower(plan, g, st, x, z, salt);
        }
    }

    private static BlockSpec wall(Waysides.Style st, long salt, int x, int y, int z) {
        double p = Rand.patch(salt, x, y, z, 2.4) * 0.5 + 0.5;
        return BlockSpec.of(st.wall()[(int) Math.max(0, Math.min(3, p * 4))]);
    }

    /** Standing stones in a ring, one of them down, an offering bowl in the middle. */
    private static void ring(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, long salt) {
        int n = 6 + (int) (Rand.u(salt, 1) * 3);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + Rand.u(salt, 2);
            int sx = (int) Math.round(x + Math.cos(a) * 5), sz = (int) Math.round(z + Math.sin(a) * 5), t = g.top(sx, sz);
            boolean ew = Math.abs(Math.cos(a)) < Math.abs(Math.sin(a));   // the broad face looks at the middle
            int h = i == 0 ? 1 : 3 + (int) (Rand.u(salt + 3, i) * 3);
            for (int w = 0; w <= (i == 0 ? 3 : 1); w++) {
                int px = sx + (ew ? w : 0), pz = sz + (ew ? 0 : w), top = g.top(px, pz);
                for (int y = Math.min(t, top) - 1; y <= t + h - (i > 0 ? w * (1 + (i & 1)) : 0); y++) plan.set(px, y, pz, wall(st, salt + 4, px, y, pz));
            }
        }
        int y = g.top(x, z);
        plan.set(x, y, z, BlockSpec.of(st.wall()[2]));
        plan.set(x, y + 1, z, BlockSpec.of(st.wall()[3]));
        plan.set(x, y + 2, z, BlockSpec.of("DECORATED_POT", "facing=south"));
        for (Dir d : Dir.values()) plan.set(x + d.dx, g.top(x + d.dx, z + d.dz), z + d.dz, BlockSpec.of(st.floor()[0]));
    }

    /** A great trunk that came down long ago: root plate, hollow bole, moss or mushrooms along its back. */
    private static void fallen(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, long salt) {
        boolean ew = Rand.u(salt, 1) < 0.5;
        String log = st.wood() + "_LOG", axis = "axis=" + (ew ? "x" : "z");
        int y = Integer.MIN_VALUE;
        for (int i = -6; i <= 6; i++) y = Math.max(y, g.top(ew ? x + i : x, ew ? z : z + i));
        for (int i = -6; i <= 6; i++) {
            for (int q = -1; q <= 1; q++) {
                for (int k = 0; k <= 2; k++) {
                    int px = ew ? x + i : x + q, pz = ew ? z + q : z + i;
                    boolean corner = q != 0 && k != 1;
                    if (corner && (i > 2 || Rand.u(salt + 2, i, q * 3 + k) < 0.25)) continue;
                    if (i > 4 && k == 2) continue;
                    boolean hollow = q == 0 && k == 1 && i < 3;
                    if (k == 0) for (int d = g.top(px, pz) + 1; d <= y; d++) plan.set(px, d, pz, BlockSpec.of(st.floor()[0]));
                    plan.set(px, y + 1 + k, pz, hollow ? BlockSpec.AIR : BlockSpec.of(q == 0 && k == 1 ? "STRIPPED_" + log : log, axis));
                    if (k == 2 && q == 0 && i < 4 && Rand.u(salt + 3, i) < 0.4) {
                        plan.set(px, y + 4, pz, BlockSpec.of(Rand.u(salt + 4, i) < 0.6 ? "MOSS_CARPET" : "BROWN_MUSHROOM"));
                    }
                }
            }
        }
        for (int q = -3; q <= 3; q++) {   // the root plate stands up at the thick end
            for (int k = 0; k <= 4; k++) {
                if (Math.hypot(q, k - 1.5) > 2.9 || Rand.u(salt + 5, q, k) < 0.18) continue;
                plan.set(ew ? x - 7 : x + q, y + k, ew ? z + q : z - 7, BlockSpec.of(Rand.u(salt + 6, q, k) < 0.5 ? "ROOTED_DIRT" : st.wood() + "_WOOD", ""));
            }
        }
    }

    /** A still pool sunk into level ground with a stone lip and trees leaning over it; ice in the snow country. */
    private static void pool(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, long salt) {
        int y = Integer.MAX_VALUE;
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) y = Math.min(y, g.top(x + dx, z + dz));
        boolean ice = st == Waysides.TUNDRA;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double r = Math.hypot(dx * 0.9, dz * 1.1) + 0.9 * Rand.patch(salt, x + dx, z + dz, 3);
                int px = x + dx, pz = z + dz, t = g.top(px, pz);
                if (r > 5.4) continue;
                for (int k = y + 1; k <= t + 2; k++) plan.set(px, k, pz, BlockSpec.AIR);
                if (r > 4) {
                    plan.set(px, y, pz, BlockSpec.of(Rand.patch(salt + 1, px, pz, 1.6) > 0 ? st.wall()[1] : st.floor()[0]));
                    plan.set(px, y - 1, pz, BlockSpec.of(st.wall()[0]));
                    continue;
                }
                int deep = r < 2.4 ? 2 : 1;
                for (int k = 0; k < deep; k++) plan.set(px, y - k, pz, BlockSpec.of(ice && k == 0 ? "PACKED_ICE" : "WATER", ice && k == 0 ? "" : "level=0"));
                plan.set(px, y - deep, pz, BlockSpec.of(r < 1.4 ? "CLAY" : st.wall()[0]));
                plan.set(px, y - deep - 1, pz, BlockSpec.of(st.wall()[0]));
                if (!ice && r > 1.6 && Rand.u(salt + 2, dx, dz) < 0.16) plan.set(px, y + 1, pz, BlockSpec.of("LILY_PAD"));
            }
        }
        for (int i = 0; i < 3; i++) {
            double a = Rand.u(salt, 3) * 6.28 + i * 2.1;
            int tx = (int) Math.round(x + Math.cos(a) * 7), tz = (int) Math.round(z + Math.sin(a) * 7);
            if (!g.wet(tx, tz)) st.tree().grow(plan, tx, g.top(tx, tz), tz, i, salt + 10 + i);
        }
    }

    /** What is left of a gate: two piers, one side of the arch still springing, its keystone in the grass. */
    private static void arch(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, long salt) {
        boolean ew = Rand.u(salt, 1) < 0.5;
        int base = Math.max(g.top(ew ? x - 4 : x, ew ? z : z - 4), g.top(ew ? x + 4 : x, ew ? z : z + 4));
        for (int s : new int[]{-1, 1}) {
            for (int a = 3; a <= 5; a++) {
                for (int q = -1; q <= 1; q++) {
                    int px = ew ? x + s * a : x + q, pz = ew ? z + q : z + s * a;
                    int h = s < 0 ? 7 : 4 - Math.abs(q) + (a == 5 ? 1 : 0);
                    for (int y = g.top(px, pz) - 1; y <= base + h; y++) plan.set(px, y, pz, wall(st, salt + 2, px, y, pz));
                }
            }
        }
        for (int a = -3; a <= 1; a++) {
            for (int q = -1; q <= 1; q++) {
                if (a == 1 && q != 0) continue;
                int px = ew ? x + a : x + q, pz = ew ? z + q : z + a;
                int lo = base + 7 + (a <= -3 ? -1 : a == -2 ? 0 : 1);
                for (int y = lo; y <= base + 9; y++) plan.set(px, y, pz, wall(st, salt + 2, px, y, pz));
            }
        }
        for (int i = 0; i < 9; i++) {
            int px = x + (int) (Rand.u(salt + 3, i) * 9) - 4, pz = z + (int) (Rand.u(salt + 4, i) * 9) - 4, t = g.top(px, pz);
            if (plan.get(px, t + 1, pz) == null) plan.set(px, t + 1, pz, wall(st, salt + 5, px, t, pz));
        }
        int lx = ew ? x - 2 : x, lz = ew ? z : z - 2;
        plan.set(lx, base + 6, lz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(lx, base + 5, lz, BlockSpec.of("LANTERN", "hanging=true"));
    }

    /** Resonance made stone: leaning amethyst spires round a brighter heart, budding out of cracked ground. */
    private static void crystal(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, long salt) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.hypot(dx, dz) + 1.4 * Rand.patch(salt, x + dx, z + dz, 1.8);
                if (r > 4.4) continue;
                plan.set(x + dx, g.top(x + dx, z + dz), z + dz, BlockSpec.of(r < 1.8 ? "SMOOTH_BASALT" : r < 3 ? "CALCITE" : st.wall()[0]));
            }
        }
        int n = 4 + (int) (Rand.u(salt, 1) * 3);
        for (int i = 0; i < n; i++) {
            double a = i * 2.4 + Rand.u(salt, 2) * 6, out = i == 0 ? 0 : 1.6 + Rand.u(salt + 3, i) * 1.8, lean = i == 0 ? 0.05 : 0.38;
            double h = i == 0 ? 8 : 3 + Rand.u(salt + 4, i) * 3, w = i == 0 ? 1.5 : 0.95;
            double bx = x + 0.5 + Math.cos(a) * out, bz = z + 0.5 + Math.sin(a) * out;
            int y0 = g.top((int) Math.floor(bx), (int) Math.floor(bz));
            for (int k = -1; k <= h; k++) {
                double cx = bx + Math.cos(a) * lean * k, cz = bz + Math.sin(a) * lean * k, rr = w * (1 - 0.75 * Math.max(0, k) / h) + 0.15;
                for (int px = (int) Math.floor(cx - rr); px <= cx + rr; px++) {
                    for (int pz = (int) Math.floor(cz - rr); pz <= cz + rr; pz++) {
                        if (Math.hypot(px + 0.5 - cx, pz + 0.5 - cz) > Math.max(rr, 0.72)) continue;
                        plan.set(px, y0 + k, pz, BlockSpec.of(i == 0 && k > 0 && k < 3 ? "PEARLESCENT_FROGLIGHT" : i == 0 && k > h - 1 ? "PURPLE_STAINED_GLASS" : "AMETHYST_BLOCK",
                                i == 0 && k > 0 && k < 3 ? "axis=y" : ""));
                    }
                }
            }
        }
        for (int i = 0; i < 9; i++) {
            double a = i * 0.7 + Rand.u(salt + 6, i), r = 2.6 + Rand.u(salt + 7, i) * 2;
            int px = (int) Math.floor(x + Math.cos(a) * r), pz = (int) Math.floor(z + Math.sin(a) * r), t = g.top(px, pz);
            if (plan.get(px, t + 1, pz) != null) continue;
            plan.set(px, t, pz, BlockSpec.of("CALCITE"));
            plan.set(px, t + 1, pz, BlockSpec.of(i % 3 == 0 ? "AMETHYST_CLUSTER" : i % 3 == 1 ? "LARGE_AMETHYST_BUD" : "MEDIUM_AMETHYST_BUD", "facing=up"));
        }
    }

    /** A round watchtower broken open on one side, floor beams still in the wall, rubble below the breach. */
    private static void tower(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, long salt) {
        int base = g.top(x, z);
        double open = Rand.u(salt, 1) * Math.PI * 2;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.hypot(dx, dz);
                int px = x + dx, pz = z + dz, t = g.top(px, pz);
                if (r > 4.6) continue;
                double off = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - open, Math.PI * 2));
                if (r < 3.4) {
                    plan.set(px, t, pz, BlockSpec.of(Rand.patch(salt + 2, px, pz, 2) > 0 ? st.wall()[1] : st.floor()[0]));
                    if (off < 0.9 && r > 1.5 && Rand.u(salt + 3, dx, dz) < 0.4) plan.set(px, t + 1, pz, wall(st, salt + 4, px, t, pz));
                    if (off > 1.6 && (dx & 1) == 0 && r > 1) plan.set(px, base + 6, pz, BlockSpec.of("STRIPPED_" + st.wood() + "_LOG", "axis=z"));
                    continue;
                }
                int h = (int) Math.round((off < 0.55 ? 0 : 1 + 11 * Math.min(1, (off - 0.55) / 1.9)) + 1.6 * Rand.patch(salt + 5, px, pz, 1.7));
                for (int y = t - 1; y <= base + h; y++) {
                    boolean slit = off > 1.4 && (y - base == 3 || y - base == 4 || y - base == 9) && (dx == 0 || dz == 0);
                    if (!slit) plan.set(px, y, pz, wall(st, salt + 6, px, y, pz));
                }
            }
        }
        int cx = x - (int) Math.round(Math.cos(open) * 2), cz = z - (int) Math.round(Math.sin(open) * 2);
        plan.set(cx, g.top(cx, cz) + 1, cz, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(cx, g.top(cx, cz) + 2, cz, BlockSpec.of("LANTERN", "hanging=false"));
    }
}
