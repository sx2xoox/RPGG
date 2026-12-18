package gg.resona.zone.build.hub;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The stepping-stone causeway from the Lantern Point beach to the Listening Pilgrim (docs/WORLD.md §3.1): flat-topped
 * weathered stones rising out of the shallows a jump apart (gaps never wider than 1.5 blocks, tops half a block to a
 * block above the water), a wider resting stone every few steps, half-drowned rocks along both sides so the line reads
 * as a natural reef that someone evened out, and a rough stair of ledges climbing the stack's flank to the crown. Kelp,
 * seagrass and sea pickles on the seabed beside it; the pickles and a few hidden lights mark the way at night.
 *
 * <p>Pure function of the terrain model: all heights come from {@link Ground}.
 */
final class LanternCauseway {

    private final Ground g;
    private final int sea;
    private final long salt;
    private final Sculpture s = new Sculpture();
    private final List<double[]> stones = new ArrayList<>();   // x, z, topY, radius
    private int lowest = Integer.MAX_VALUE;

    private LanternCauseway(Ground g, int sea, long salt) {
        this.g = g;
        this.sea = sea;
        this.salt = salt;
    }

    /**
     * Adds the causeway to {@code plan}.
     *
     * @param path  polyline x0,z0, x1,z1, ... from the beach head to the foot of the stack
     * @param stair polyline from the foot of the stack to the crown landing
     * @param crown walking height at the end of the stair (top of the landing block + 1)
     */
    static void build(BlockPlan plan, Ground g, int sea, double[] path, double[] stair, double crown, long salt) {
        LanternCauseway c = new LanternCauseway(g, sea, salt);
        c.stones(path);
        c.stair(stair, crown);
        if (c.s.pieces().isEmpty()) return;
        Voxelizer.Result r = Voxelizer.voxelize(c.s, Rocks.skin(Rocks.TIDAL, sea, salt + 40, null, Rocks.ROCK), plan,
                new Voxelizer.Options(2.2, Set.of(), c.lowest - 1));
        c.seabed(plan, r);
    }

    // ------------------------------------------------------------------ stones across the water

    private void stones(double[] path) {
        double len = length(path);
        double d = 1.2;
        int i = 0;
        while (d < len - 1.0) {
            double[] p = at(path, d);
            double[] t = tangent(path, d);
            double side = (i % 2 == 0 ? 1 : -1) * (0.5 + 0.5 * Rand.u(salt, i, 1));
            double x = p[0] - t[1] * side, z = p[1] + t[0] * side;
            boolean rest = i % 5 == 3;
            double r = rest ? 2.3 + 0.4 * Rand.u(salt, i, 2) : 1.35 + 0.35 * Rand.u(salt, i, 3);
            int bed = g.top((int) Math.floor(x), (int) Math.floor(z));
            if (bed < sea - 1) {
                // a block or half a block clear of the water surface (sea - 1 is the top water block)
                double top = sea + (Rand.u(salt, i, 4) < 0.35 ? 0.5 : 1.0);
                stone(x, z, bed, top, r, salt + 100 + i);
                stones.add(new double[]{x, z, top, r});
                // drowned and half-drowned rocks flanking the line
                for (int k = 0; k < 2; k++) {
                    if (Rand.u(salt, i, 10 + k) < 0.45) continue;
                    double sd = (k == 0 ? 1 : -1) * (r + 1.6 + 1.6 * Rand.u(salt, i, 12 + k));
                    double fx = x - t[1] * sd + t[0] * (Rand.u(salt, i, 14 + k) - 0.5) * 2, fz = z + t[0] * sd + t[1] * (Rand.u(salt, i, 16 + k) - 0.5) * 2;
                    int fb = g.top((int) Math.floor(fx), (int) Math.floor(fz));
                    if (fb >= sea - 1) continue;
                    double ft = sea - 1.6 + 2.6 * Rand.u(salt, i, 18 + k);
                    stone(fx, fz, fb, ft, 0.9 + 0.9 * Rand.u(salt, i, 20 + k), salt + 300 + i * 2 + k);
                }
            }
            // centre-to-centre spacing: this stone's radius + the next one's + a gap of 0.4 to 1.3 blocks
            double next = (i + 1) % 5 == 3 ? 2.4 : 1.5;
            d += r + next + 0.4 + 0.9 * Rand.u(salt, i, 5);
            i++;
        }
    }

    /** A flat-topped stepping stone: a lumpy column from the seabed with its crown planed off at {@code top}. */
    private void stone(double x, double z, int bed, double top, double r, long sl) {
        double y0 = bed - 1.0;
        lowest = Math.min(lowest, (int) Math.floor(y0));
        Sdf col = Rocks.column(x, z, y0, top + 1.5, r * 1.25, r, sl);
        Sdf lump = Rocks.boulder(x, top - 0.9, z, r * 1.05, 1.4, r * 0.95, sl + 1);
        Sdf body = Sdfs.smooth(0.9, col, lump);
        Sdf planed = (px, py, pz) -> Math.max(body.d(px, py, pz), py - top);
        double pad = r * 1.6 + 1.0;
        s.add(Rocks.ROCK, planed, new double[]{x - pad, y0 - 0.5, z - pad, x + pad, top + 0.5, z + pad}, 0.8);
    }

    // ------------------------------------------------------------------ stair up the stack

    private void stair(double[] path, double crown) {
        double len = length(path);
        double start = sea + 1.0;
        int n = Math.max(2, (int) Math.ceil((crown - start) / 0.5));
        double step = len / n;
        for (int i = 0; i <= n; i++) {
            double d = Math.min(len, i * step);
            double[] p = at(path, d);
            double top = Math.min(crown, start + 0.5 * i);
            int bed = g.top((int) Math.floor(p[0]), (int) Math.floor(p[1]));
            if (bed + 1 >= top + 0.5 && i > 0) continue;   // the stack itself is already this high here
            double r = 1.7 + 0.3 * Rand.u(salt, i, 30);
            stone(p[0], p[1], Math.max(bed - 2, sea - 8), top, r, salt + 500 + i);
        }
    }

    // ------------------------------------------------------------------ seabed life + night marks

    private void seabed(BlockPlan plan, Voxelizer.Result r) {
        int n = 0;
        for (double[] st : stones) {
            double x = st[0], z = st[1], rad = st[3];
            // hidden light over every third stone (marks the line at night without lamps on the water)
            if (n % 3 == 0) {
                int lx = (int) Math.floor(x), lz = (int) Math.floor(z), ly = (int) Math.floor(st[2]) + 1;
                if (!r.solid(lx, ly, lz) && plan.get(lx, ly, lz) == null) plan.set(lx, ly, lz, BlockSpec.of("LIGHT", "level=7"));
            }
            for (int k = 0; k < 5; k++) {
                double a = Rand.u(salt, n, 40 + k) * Math.PI * 2;
                double dist = rad + 1.2 + 2.5 * Rand.u(salt, n, 50 + k);
                int bx = (int) Math.floor(x + Math.cos(a) * dist), bz = (int) Math.floor(z + Math.sin(a) * dist);
                int bed = g.top(bx, bz);
                if (bed > sea - 3) continue;
                int y = bed + 1;
                if (r.solid(bx, y, bz) || plan.get(bx, y, bz) != null) continue;
                double kind = Rand.u(salt, n, 60 + k);
                if (kind < 0.35) {
                    int h = Math.min(sea - 2 - y, 2 + (int) (Rand.u(salt, n, 70 + k) * 5));
                    for (int j = 0; j < h; j++) {
                        if (r.solid(bx, y + j, bz)) break;
                        plan.set(bx, y + j, bz, BlockSpec.of(j == h - 1 ? "KELP" : "KELP_PLANT", j == h - 1 ? "age=25" : ""));
                    }
                } else if (kind < 0.8) {
                    plan.set(bx, y, bz, BlockSpec.of("SEAGRASS"));
                } else {
                    plan.set(bx, y, bz, BlockSpec.of("SEA_PICKLE", "pickles=" + (2 + (int) (Rand.u(salt, n, 80 + k) * 2.99)) + ",waterlogged=true"));
                }
            }
            n++;
        }
    }

    // ------------------------------------------------------------------ beach-head cairn

    /**
     * The fishermen's cairn where the causeway leaves the beach: three stacked, shrinking boulders with a lantern
     * hung from a driftwood post on top, so the way out reads from the trail and glows at dusk.
     */
    static void cairn(BlockPlan plan, Ground g, double x, double z, long salt) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        int y = g.top(bx, bz) + 1;
        Sculpture s = new Sculpture();
        Rocks.add(s, Rocks.ROCK, x, y + 0.2, z, 2.4, 1.5, 2.1, salt, 0.8);
        Rocks.add(s, Rocks.ROCK, x + 0.3, y + 2.2, z - 0.2, 1.6, 1.1, 1.5, salt + 1, 0.6);
        Rocks.add(s, Rocks.ROCK, x - 0.1, y + 3.6, z + 0.1, 1.0, 0.8, 1.0, salt + 2, 0.4);
        Voxelizer.Result r = Voxelizer.voxelize(s, Rocks.skin(Rocks.COAST, g.model().sea, salt + 3, null, Rocks.ROCK), plan,
                new Voxelizer.Options(2.2, Set.of(), y - 2));
        int top = y;
        for (int yy = r.y0 + r.ny - 1; yy >= r.y0; yy--) {
            if (r.solid(bx, yy, bz)) {
                top = yy;
                break;
            }
        }
        plan.set(bx, top + 1, bz, BlockSpec.of("STRIPPED_SPRUCE_WOOD", "axis=y"));
        plan.set(bx, top + 2, bz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(bx, top + 3, bz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(bx + 1, top + 3, bz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(bx + 1, top + 2, bz, BlockSpec.of("LANTERN", "hanging=true"));
    }

    // ------------------------------------------------------------------ polyline helpers

    static double length(double[] p) {
        double l = 0;
        for (int i = 2; i < p.length; i += 2) l += Math.hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]);
        return l;
    }

    static double[] at(double[] p, double d) {
        for (int i = 2; i < p.length; i += 2) {
            double sl = Math.hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]);
            if (d <= sl || i == p.length - 2) {
                double t = sl == 0 ? 0 : Math.min(1, d / sl);
                return new double[]{p[i - 2] + (p[i] - p[i - 2]) * t, p[i - 1] + (p[i + 1] - p[i - 1]) * t};
            }
            d -= sl;
        }
        return new double[]{p[0], p[1]};
    }

    static double[] tangent(double[] p, double d) {
        double[] a = at(p, Math.max(0, d - 0.5)), b = at(p, d + 0.5);
        double l = Math.max(1e-6, Math.hypot(b[0] - a[0], b[1] - a[1]));
        return new double[]{(b[0] - a[0]) / l, (b[1] - a[1]) / l};
    }
}
