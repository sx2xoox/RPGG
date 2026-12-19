package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Rustwood iron trees (쇠나무, docs/WORLD.md §3.3): oaks turning to metal. A swaying sculpted trunk of dark oak bark
 * that strips pale higher up, bound by verdigris copper grate bands and scabbed with rust-copper plates, forks into
 * limbs that split into twigs; the twig ends carry clumps of red, orange and yellow poplar leaves, copper lightning
 * rods for tines and hanging iron chains. Roots flare out and grip the ground (or a boulder).
 *
 * <p>Everything is a pure function of the position and {@link Spec#salt}. The trunk and limbs are voxelized
 * ({@link Voxelizer}) in bark blocks without stair or slab shapes, so curved bark never shows plank textures; twigs too
 * thin to voxelize are drawn as log and fence lines. Leaves only fill empty cells.
 */
public final class IronTrees {
    private IronTrees() {
    }

    /** Autumn poplar foliage. */
    public static final String[] AUTUMN = {"RED_POPLAR_LEAVES", "ORANGE_POPLAR_LEAVES", "YELLOW_POPLAR_LEAVES"};
    /** Deep-forest foliage (red and orange only). */
    public static final String[] EMBER = {"RED_POPLAR_LEAVES", "ORANGE_POPLAR_LEAVES"};

    /**
     * Tree shape: total {@code height}, trunk radius {@code baseR} at the foot, fork at {@code forkAt} of the height,
     * {@code limbs} main limbs reaching {@code spread} blocks out, foliage clump radius scale {@code foliage} (0 = bare
     * iron, 1 = full), {@code rust} 0..1 how much of the bark has turned to copper plate, {@code rods} share of twig
     * tips that end in a lightning rod instead of a leaf clump, {@code chains} share of limbs hung with a chain.
     */
    public record Spec(double height, double baseR, double forkAt, int limbs, double spread, String[] leaves,
                       double foliage, double rust, double rods, double chains, long salt) {

        /** A forest iron tree about {@code h} tall. */
        public static Spec forest(int h, long salt) {
            return new Spec(h, 0.9 + h * 0.035, 0.5, 3 + (int) (Rand.u(salt, 1) * 2), h * 0.34, AUTUMN, 1.0, 0.25, 0.25, 0.3, salt);
        }
    }

    /** What a grown tree produced (for callers that add more: lanterns, webs, anchors). */
    public static final class Result {
        /** Twig ends {x, y, z}. */
        public final List<double[]> tips = new ArrayList<>();
        /** Limb ends before the twigs split {x, y, z}. */
        public final List<double[]> limbEnds = new ArrayList<>();
        public double topY;
        public Voxelizer.Result body;
    }

    private static final Mat BARK = Mat.of("DARK_OAK_WOOD", null, null, null);
    private static final Mat STRIPPED = Mat.of("STRIPPED_DARK_OAK_WOOD", null, null, null);
    private static final Mat POPLAR = Mat.of("POPLAR_WOOD", null, null, null);

    /** Grows a tree rooted on ground top {@code y} at (x, z). */
    public static Result grow(BlockPlan plan, int x, int y, int z, Spec s) {
        return grow(plan, x, y, z, s, null);
    }

    /**
     * Grows a tree; {@code extra} pieces (a boulder the roots grip, say) join the same sculpture under their own part
     * tags and are painted by {@code extraSkin}.
     */
    public static Result grow(BlockPlan plan, int x, int y, int z, Spec s, Sculpture extra) {
        Result out = new Result();
        long salt = s.salt();
        double h = s.height(), r0 = s.baseR();
        double bx = x + 0.5, bz = z + 0.5, by = y + 0.6;
        Sculpture sc = extra != null ? extra : new Sculpture();
        // ---------------------------------------------------------------- trunk: a swaying chain of cones
        int n = Math.max(4, (int) Math.round(h / 2.5));
        double fork = h * s.forkAt();
        double[] tp = new double[(n + 1) * 3];
        double[] tr = new double[n + 1];
        double lean = Rand.u(salt, 2) * Math.PI * 2;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double hy = by + h * 0.78 * t;
            double sway = 0.55 + r0 * 0.25;
            tp[i * 3] = bx + Math.cos(lean) * t * t * h * 0.06 + sway * Rand.patch(salt + 3, t * 6, 0, 0, 1.0) * t;
            tp[i * 3 + 1] = hy;
            tp[i * 3 + 2] = bz + Math.sin(lean) * t * t * h * 0.06 + sway * Rand.patch(salt + 4, t * 6, 0, 0, 1.0) * t;
            double above = (hy - by) / (h * 0.78);
            tr[i] = r0 * (1 - 0.62 * above) + (i == 0 ? r0 * 0.35 : 0);
        }
        Sdf trunk = Sdfs.displace(Sdfs.tube(tp, tr), salt + 5, Math.min(0.45, r0 * 0.16), Math.max(1.6, r0 * 1.1));
        sc.add("bark", trunk, box(tp, r0 + 1.2), 0);
        out.topY = tp[n * 3 + 1] + 2;
        // ---------------------------------------------------------------- roots
        int roots = 4 + (int) (Rand.u(salt, 6) * 3);
        for (int i = 0; i < roots; i++) {
            double a = i * (Math.PI * 2 / roots) + Rand.u(salt + 7, i) * 0.8;
            double len = r0 * (1.6 + 1.2 * Rand.u(salt + 8, i)) + 1.2;
            double ax = bx + Math.cos(a) * r0 * 0.4, az = bz + Math.sin(a) * r0 * 0.4;
            double mx = bx + Math.cos(a) * len * 0.55, mz = bz + Math.sin(a) * len * 0.55;
            double ex = bx + Math.cos(a + 0.25) * len, ez = bz + Math.sin(a + 0.25) * len;
            double[] rp = {ax, by + r0 * 1.3, az, mx, by + 0.4, mz, ex, by - 1.2, ez};
            double[] rr = {r0 * 0.62, r0 * 0.42, Math.max(0.45, r0 * 0.2)};
            sc.add("root", Sdfs.tube(rp, rr), box(rp, r0 + 0.8), 0.9);
        }
        // ---------------------------------------------------------------- limbs and twigs
        List<double[]> thin = new ArrayList<>();   // segments too thin to voxelize: ax, ay, az, bx, by, bz, r
        double golden = 2.39996;
        for (int i = 0; i < s.limbs(); i++) {
            double t0 = (fork / h) * 0.85 + (0.78 - (fork / h) * 0.85) * (i / (double) Math.max(1, s.limbs() - 1)) * 0.9;
            int k = Math.min(n - 1, (int) Math.floor(t0 * n / 0.78));
            double f = Math.min(1, t0 * n / 0.78 - k);
            double sx = lerp(tp[k * 3], tp[k * 3 + 3], f), sy = lerp(tp[k * 3 + 1], tp[k * 3 + 4], f), sz = lerp(tp[k * 3 + 2], tp[k * 3 + 5], f);
            double rs = lerp(tr[k], tr[k + 1], f) * 0.62;
            double a = lean + i * golden + (Rand.u(salt + 11, i) - 0.5) * 0.7;
            double elev = Math.toRadians(28 + 26 * Rand.u(salt + 12, i) + 10 * (i / (double) s.limbs()));
            double len = s.spread() * (0.72 + 0.4 * Rand.u(salt + 13, i)) * (1 - 0.25 * (i / (double) s.limbs()));
            double ca = Math.cos(a), sa = Math.sin(a);
            double mx = sx + ca * len * 0.5, my = sy + Math.sin(elev) * len * 0.42, mz = sz + sa * len * 0.5;
            double ex = sx + ca * len, ey = sy + Math.sin(elev) * len * 0.62 + len * 0.12, ez = sz + sa * len;
            double re = Math.max(0.42, rs * 0.45);
            if (rs >= 0.7) {
                double[] lp = {sx, sy, sz, mx, my, mz, ex, ey, ez};
                sc.add("bark", Sdfs.tube(lp, new double[]{rs, rs * 0.72, re}), box(lp, rs + 1), 0.6);
                // a log line down the limb's outer half: where the tapering tube end voxelizes short, this closes the
                // gap to the twigs (it only fills cells the tube left empty)
                thin.add(new double[]{mx, my, mz, ex, ey, ez, 0.45});
            } else {
                thin.add(new double[]{sx, sy, sz, mx, my, mz, rs});
                thin.add(new double[]{mx, my, mz, ex, ey, ez, re});
            }
            out.limbEnds.add(new double[]{ex, ey, ez});
            // two or three twigs fan out from the limb end
            int twigs = 2 + (Rand.u(salt + 14, i) < 0.35 ? 1 : 0);
            for (int j = 0; j < twigs; j++) {
                double ta = a + (j - (twigs - 1) / 2.0) * 0.75 + (Rand.u(salt + 15, i, j) - 0.5) * 0.4;
                double tl = len * (0.32 + 0.2 * Rand.u(salt + 16, i, j));
                double tx = ex + Math.cos(ta) * tl, ty = ey + tl * (0.45 + 0.4 * Rand.u(salt + 17, i, j)), tz = ez + Math.sin(ta) * tl;
                thin.add(new double[]{ex, ey, ez, tx, ty, tz, Math.max(0.3, re * 0.7)});
                out.tips.add(new double[]{tx, ty, tz});
            }
        }
        // the leader above the fork ends in its own tip
        double[] top = {tp[n * 3], tp[n * 3 + 1], tp[n * 3 + 2]};
        double[] crown = {top[0] + (Rand.u(salt + 18, 0) - 0.5) * 2, top[1] + h * 0.16, top[2] + (Rand.u(salt + 19, 0) - 0.5) * 2};
        thin.add(new double[]{top[0], top[1], top[2], crown[0], crown[1], crown[2], Math.max(0.35, tr[n] * 0.6)});
        out.tips.add(crown);
        // ---------------------------------------------------------------- voxelize the sculpted wood
        int groundY = y;
        Skin bark = barkSkin(s, groundY, by + fork);
        out.body = Voxelizer.voxelize(sc, bark, plan, new Voxelizer.Options(2.2, Set.of("root"), y - 3));
        // ---------------------------------------------------------------- thin wood as lines
        for (double[] t : thin) line(plan, t, salt);
        // ---------------------------------------------------------------- tips: leaves, rods, chains
        for (int i = 0; i < out.tips.size(); i++) {
            double[] p = out.tips.get(i);
            boolean rod = Rand.u(salt + 21, i) < s.rods();
            if (rod) {
                int rx = (int) Math.floor(p[0]), ry = (int) Math.floor(p[1]), rz = (int) Math.floor(p[2]);
                plan.set(rx, ry + 1, rz, BlockSpec.of(rodId(salt, i), "facing=up"));
                plan.set(rx, ry + 2, rz, BlockSpec.of(rodId(salt, i + 7), "facing=up"));
            }
            if (s.foliage() > 0 && (!rod || Rand.u(salt + 22, i) < 0.5)) {
                String leaf = leafFor(s, p[0], p[2]);
                double r = s.foliage() * (1.9 + 1.4 * Rand.u(salt + 23, i)) * Math.min(1.25, 0.65 + h / 40);
                // a loose cluster of small clumps instead of one ball: ragged crown edge, sky between the clumps
                int parts = r > 2.4 ? 4 : 3;
                for (int q = 0; q < parts; q++) {
                    double qa = Rand.u(salt + 28, i, q) * Math.PI * 2, qd = (q == 0 ? 0.15 : 0.55 + 0.3 * Rand.u(salt + 29, i, q)) * r;
                    double qr = r * (q == 0 ? 0.78 : 0.5 + 0.18 * Rand.u(salt + 30, i, q));
                    String ql = q == parts - 1 && s.leaves().length > 1 ? s.leaves()[(i + 1) % s.leaves().length] : leaf;
                    Trees.blob(plan, p[0] + 0.5 + Math.cos(qa) * qd, p[1] + (rod ? -0.5 : 0.4) + (Rand.u(salt + 31, i, q) - 0.6) * r * 0.6,
                            p[2] + 0.5 + Math.sin(qa) * qd, qr, qr * 0.7, ql, salt + 40 + i * 7 + q, 0.38);
                }
                // a second, smaller clump below in the accent colour reads as depth in the crown
                if (r > 2.2) {
                    String acc = s.leaves()[(java.util.Arrays.asList(s.leaves()).indexOf(leaf) + 1) % s.leaves().length];
                    Trees.blob(plan, p[0] + 0.5 + (Rand.u(salt + 24, i) - 0.5) * 2.5, p[1] - r * 0.55, p[2] + 0.5 + (Rand.u(salt + 25, i) - 0.5) * 2.5,
                            r * 0.6, r * 0.45, acc, salt + 60 + i, 0.3);
                }
            }
        }
        for (int i = 0; i < out.limbEnds.size(); i++) {
            if (Rand.u(salt + 26, i) >= s.chains()) continue;
            double[] p = out.limbEnds.get(i);
            int cx = (int) Math.floor(p[0]), cy = (int) Math.floor(p[1]) - 1, cz = (int) Math.floor(p[2]);
            int len = 2 + (int) (Rand.u(salt + 27, i) * 4);
            for (int k = 0; k < len && cy - k > y + 2; k++) {
                if (plan.get(cx, cy - k, cz) != null && !plan.get(cx, cy - k, cz).material().endsWith("_LEAVES")) break;
                plan.set(cx, cy - k, cz, BlockSpec.of("IRON_CHAIN", "axis=y"));
            }
        }
        return out;
    }

    /** Bark: dark furrowed wood at the foot and in creases, stripped pale above, copper grate bands, rust plates. */
    static Skin barkSkin(Spec s, int groundY, double forkY) {
        long salt = s.salt();
        double band = 3.2 + Rand.u(salt, 30) * 1.5;
        return c -> {
            if (c.part.equals("root")) return c.ny > 0.6 && c.y <= groundY + 1 && Rand.patch(salt + 31, c.x, c.z, 2.5) > 0.25
                    ? Mat.of("MOSS_BLOCK", null, null, null) : BARK;
            double up = (c.y - groundY) / Math.max(1.0, forkY - groundY);
            // copper bands where the bark has split: a ring every few blocks up the trunk, tilted a little
            double ring = (c.y + 0.4 * Rand.patch(salt + 32, c.x, 0, c.z, 3)) / band;
            boolean onBand = up > 0.25 && up < 1.6 && Math.abs(ring - Math.round(ring)) < 0.13 && c.depth < 0.9;
            if (onBand) return Patina.GRATE[Math.min(3, 1 + (int) (2.2 * Rand.patch(salt + 33, c.x, c.y, c.z, 2) + 1.5) / 2)];
            double scab = Rand.patch(salt + 34, c.x, c.y * 0.7, c.z, 3.5);
            if (scab > 1.05 - s.rust() && up > 0.15) {
                int age = Math.max(1, Math.min(3, (int) Math.floor(1.6 - 0.8 * c.ny + 1.2 * c.enclosure + scab)));
                return Patina.BLOCK[age];
            }
            double strip = up * 1.15 + 0.35 * Rand.patch(salt + 35, c.x, c.y * 0.4, c.z, 2.8) - 0.6 * c.enclosure;
            if (strip > 0.72) return STRIPPED;
            if (strip > 0.55 && Rand.patch(salt + 36, c.x, c.y, c.z, 1.8) > 0.2) return POPLAR;
            return BARK;
        };
    }

    private static String rodId(long salt, int i) {
        String[] r = {"WAXED_EXPOSED_LIGHTNING_ROD", "WAXED_WEATHERED_LIGHTNING_ROD", "WAXED_OXIDIZED_LIGHTNING_ROD"};
        return r[(int) (Rand.u(salt + 50, i) * r.length)];
    }

    /** Leaf colour for a crown position: broad patches, so neighbouring clumps agree and the crown is mottled, not confetti. */
    static String leafFor(Spec s, double x, double z) {
        double p = 0.5 + 0.5 * Rand.patch(s.salt() + 70, x, z, 7);
        return s.leaves()[Math.min(s.leaves().length - 1, (int) (p * s.leaves().length))];
    }

    /** A thin branch as blocks: dark oak logs where thick, fences where thin, placed only in empty cells. */
    static void line(BlockPlan plan, double[] t, long salt) {
        double dx = t[3] - t[0], dy = t[4] - t[1], dz = t[5] - t[2];
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.max(1, (int) Math.ceil(len * 1.8));
        String axis = Math.abs(dy) > 0.8 * Math.max(Math.abs(dx), Math.abs(dz)) ? "y" : Math.abs(dx) > Math.abs(dz) ? "x" : "z";
        boolean log = t[6] >= 0.42;
        int lx = Integer.MIN_VALUE, ly = 0, lz = 0;
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps;
            int x = (int) Math.floor(t[0] + dx * f), y = (int) Math.floor(t[1] + dy * f), z = (int) Math.floor(t[2] + dz * f);
            if (x == lx && y == ly && z == lz) continue;
            // keep the line 6-connected (no diagonal-only joints)
            if (lx != Integer.MIN_VALUE) {
                int moved = (x != lx ? 1 : 0) + (y != ly ? 1 : 0) + (z != lz ? 1 : 0);
                if (moved > 1) put(plan, x != lx ? x : lx, ly, z != lz && x == lx ? z : lz, log, axis);
            }
            put(plan, x, y, z, log, axis);
            lx = x;
            ly = y;
            lz = z;
        }
    }

    private static void put(BlockPlan plan, int x, int y, int z, boolean log, String axis) {
        BlockSpec cur = plan.get(x, y, z);
        if (cur != null && !cur.isAir() && !cur.material().endsWith("_LEAVES")) return;
        plan.set(x, y, z, log ? BlockSpec.of("DARK_OAK_LOG", "axis=" + axis) : BlockSpec.of("DARK_OAK_FENCE"));
    }

    private static double[] box(double[] pts, double pad) {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i + 2 < pts.length; i += 3) {
            for (int a = 0; a < 3; a++) {
                b[a] = Math.min(b[a], pts[i + a] - pad);
                b[a + 3] = Math.max(b[a + 3], pts[i + a] + pad);
            }
        }
        return b;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
