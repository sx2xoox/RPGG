package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bridges over open air (docs/WORLD.md §3.8 — the sky-island links; usable for any chasm): a hanging chain bridge whose
 * plank deck sags between two pylons on iron cables with chain hangers, a broken stone bridge with a thick arched
 * keel, gapped parapets and a timber patch over a fallen stretch, and floating stepping stones for a hidden route.
 *
 * <p>Spans run in any direction. A deck follows a height profile quantised to half blocks (full blocks and bottom
 * slabs), and the profile is limited so neighbouring columns never differ by more than half a block: every bridge is
 * walkable without jumping. Rails and cables are rasterised as 4-connected lines (6-connected in 3D for cables), so
 * fences and bars stay joined on diagonals. Pure function of the inputs and the salt.
 */
public final class SkyBridges {
    private SkyBridges() {
    }

    /** Chain bridge materials. */
    public record ChainStyle(Mat deck, Mat repair, String stringer, String rail, String cable, String hanger, String pylon,
                             String pylonCap, String lantern) {
    }

    /** Stone bridge materials: deck dark → light, keel body dark → light, parapet wall, timber patch. */
    public record StoneStyle(Mat[] deck, Mat[] body, Mat cracked, Mat parapet, Mat trim, String patch, String moss) {
    }

    public static final ChainStyle IRON = new ChainStyle(Mat.of("DARK_OAK_PLANKS"), Mat.of("SPRUCE_PLANKS"), "STRIPPED_DARK_OAK_LOG",
            "IRON_BARS", "IRON_BARS", "IRON_CHAIN", "DEEPSLATE_BRICKS", "DEEPSLATE_BRICK_WALL", "LANTERN");

    public static final StoneStyle TUFF = new StoneStyle(
            new Mat[]{Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF"), Mat.of("TUFF_BRICKS")},
            new Mat[]{Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE_BRICKS"), Mat.of("TUFF"), Mat.of("TUFF_BRICKS")},
            Mat.of("CRACKED_DEEPSLATE_BRICKS"), Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF"), "SPRUCE", "MOSS_CARPET");

    /** What a bridge built: its walkable surface per column (feet height, in blocks, may end in .5) and the deck ends. */
    public static final class Span {
        public final Map<Long, Double> surface = new HashMap<>();
        public double[] a, b;   // {x, feetY, z}
        public final List<int[]> lamps = new ArrayList<>();

        public static long key(int x, int z) {
            return ((long) x << 32) ^ (z & 0xffffffffL);
        }

        public boolean covers(int x, int z) {
            return surface.containsKey(key(x, z));
        }
    }

    // ------------------------------------------------------------------ geometry helpers

    /** 4-connected cells of the segment (supercover walk): no diagonal-only steps. */
    public static List<int[]> line4(double x0, double z0, double x1, double z1) {
        List<int[]> out = new ArrayList<>();
        int cx = (int) Math.floor(x0), cz = (int) Math.floor(z0);
        int ex = (int) Math.floor(x1), ez = (int) Math.floor(z1);
        double dx = x1 - x0, dz = z1 - z0;
        int sx = dx > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double tdx = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx), tdz = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double tx = dx == 0 ? Double.MAX_VALUE : ((sx > 0 ? cx + 1 - x0 : x0 - cx) * tdx);
        double tz = dz == 0 ? Double.MAX_VALUE : ((sz > 0 ? cz + 1 - z0 : z0 - cz) * tdz);
        out.add(new int[]{cx, cz});
        int guard = 0;
        while ((cx != ex || cz != ez) && guard++ < 100000) {
            if (tx < tz) {
                tx += tdx;
                cx += sx;
            } else {
                tz += tdz;
                cz += sz;
            }
            out.add(new int[]{cx, cz});
        }
        return out;
    }

    /** 6-connected cells of a 3D polyline (each step changes one coordinate), for cables of bars or fences. */
    public static List<int[]> line6(List<double[]> pts) {
        List<int[]> out = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        int[] cur = null;
        for (double[] p : pts) {
            int[] c = {(int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2])};
            if (cur == null) {
                cur = c;
                out.add(cur.clone());
                continue;
            }
            while (cur[0] != c[0] || cur[1] != c[1] || cur[2] != c[2]) {
                // step the axis with the largest remaining difference (horizontal first on ties)
                int ax = Math.abs(c[0] - cur[0]), ay = Math.abs(c[1] - cur[1]), az = Math.abs(c[2] - cur[2]);
                if (ax >= ay && ax >= az) cur[0] += Integer.signum(c[0] - cur[0]);
                else if (az >= ay) cur[2] += Integer.signum(c[2] - cur[2]);
                else cur[1] += Integer.signum(c[1] - cur[1]);
                long k = BlockPlan.key(cur[0], cur[1], cur[2]);
                if (seen.add(k)) out.add(cur.clone());
            }
        }
        return out;
    }

    /** The deck block for a feet height {@code q} (multiple of 0.5): full block below an integer, bottom slab under .5. */
    static void deckAt(BlockPlan plan, int x, int z, double q, Mat m, boolean overwrite) {
        int y = (int) Math.floor(q);
        BlockSpec s;
        int at;
        if (q - y < 0.25) {
            at = y - 1;
            s = m.block();
        } else {
            at = y;
            s = m.slab(false);
        }
        if (overwrite || plan.get(x, at, z) == null) plan.set(x, at, z, s);
        int f = feetY(q);
        for (int k = 0; k < 2; k++) if (plan.get(x, f + k, z) == null) plan.set(x, f + k, z, BlockSpec.AIR);
    }

    /** Top solid y of a deck column whose feet height is {@code q}. */
    static int solidY(double q) {
        int y = (int) Math.floor(q);
        return q - y < 0.25 ? y - 1 : y;
    }

    /** Smallest y a walker's feet occupy above the deck (the first air block). */
    static int feetY(double q) {
        int y = (int) Math.floor(q);
        return q - y < 0.25 ? y : y + 1;
    }

    /**
     * Quantised walkable profile: {@code n + 1} samples, one per block of span, feet height at both ends exactly
     * {@code ya}/{@code yb}, the shape {@code f(t)} added in between, every neighbour within half a block.
     */
    static double[] profile(int n, double ya, double yb, java.util.function.DoubleUnaryOperator f) {
        double[] q = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            q[i] = Math.round((ya + (yb - ya) * t + f.applyAsDouble(t)) * 2) / 2.0;
        }
        q[0] = Math.round(ya * 2) / 2.0;
        q[n] = Math.round(yb * 2) / 2.0;
        // limit the step both ways (forward then backward), then once more forward
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 1; i <= n; i++) q[i] = Math.max(q[i - 1] - 0.5, Math.min(q[i - 1] + 0.5, q[i]));
            for (int i = n - 1; i >= 0; i--) q[i] = Math.max(q[i + 1] - 0.5, Math.min(q[i + 1] + 0.5, q[i]));
        }
        return q;
    }

    private static double sample(double[] q, double s) {
        int n = q.length - 1;
        int i = (int) Math.round(Math.max(0, Math.min(n, s)));
        return q[i];
    }

    // ------------------------------------------------------------------ chain bridge

    /**
     * A hanging chain bridge from {@code a} to {@code b} ({x, feetY, z}; feet heights are snapped to half blocks): a
     * deck {@code width} wide sagging {@code sag} blocks at mid-span (reduced if the ends would get too steep), stringer
     * logs under both edges, iron rails, two pylons at each end with a lantern, cables from the pylon tops dipping to
     * two above the rail at mid-span, chain hangers every three blocks, a few chains and a lantern hanging under the
     * deck. Repaired planks come in patches.
     */
    public static Span chain(BlockPlan plan, double[] a, double[] b, double width, double sag, ChainStyle st, long salt) {
        Span span = new Span();
        double dx = b[0] - a[0], dz = b[2] - a[2], L = Math.hypot(dx, dz);
        double ux = dx / L, uz = dz / L, px = -uz, pz = ux;
        int n = Math.max(2, (int) Math.ceil(L));
        double rise = Math.abs(b[1] - a[1]) / L;
        double s0 = Math.max(0, Math.min(sag, (0.42 - rise) * L / 4));
        double[] q = profile(n, a[1], b[1], t -> -s0 * 4 * t * (1 - t));
        span.a = new double[]{a[0], q[0], a[2]};
        span.b = new double[]{b[0], q[n], b[2]};
        double half = width / 2;
        // deck cells
        int x0 = (int) Math.floor(Math.min(a[0], b[0]) - half - 2), x1 = (int) Math.ceil(Math.max(a[0], b[0]) + half + 2);
        int z0 = (int) Math.floor(Math.min(a[2], b[2]) - half - 2), z1 = (int) Math.ceil(Math.max(a[2], b[2]) + half + 2);
        Set<Long> railCells = new LinkedHashSet<>();
        List<int[]> railL = line4(a[0] + px * (half + 0.5), a[2] + pz * (half + 0.5), b[0] + px * (half + 0.5), b[2] + pz * (half + 0.5));
        List<int[]> railR = line4(a[0] - px * (half + 0.5), a[2] - pz * (half + 0.5), b[0] - px * (half + 0.5), b[2] - pz * (half + 0.5));
        for (int[] c : railL) railCells.add(Span.key(c[0], c[1]));
        for (int[] c : railR) railCells.add(Span.key(c[0], c[1]));
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double rx = x + 0.5 - a[0], rz = z + 0.5 - a[2];
                double s = rx * ux + rz * uz, d = rx * px + rz * pz;
                if (s < -0.5 || s > L + 0.5) continue;
                boolean rail = railCells.contains(Span.key(x, z));
                if (Math.abs(d) > half + 0.3 && !rail) continue;
                if (Math.abs(d) > half + 1.6) continue;
                double qq = sample(q, s);
                double p = Rand.patch(salt, x, z, 3.0);
                Mat m = p > 0.45 ? st.repair() : st.deck();
                deckAt(plan, x, z, qq, m, false);
                if (!rail) span.surface.put(Span.key(x, z), qq);
            }
        }
        // stringers under the rails, rails on top
        for (List<int[]> line : List.of(railL, railR)) {
            for (int i = 0; i < line.size(); i++) {
                int[] c = line.get(i);
                double s = (c[0] + 0.5 - a[0]) * ux + (c[1] + 0.5 - a[2]) * uz;
                double qq = sample(q, s);
                int y = solidY(qq);
                char axis = Math.abs(ux) > Math.abs(uz) ? 'x' : 'z';
                if (i + 1 < line.size()) axis = line.get(i + 1)[0] != c[0] ? 'x' : 'z';
                plan.set(c[0], y - 1, c[1], BlockSpec.of(st.stringer(), "axis=" + axis));
                plan.set(c[0], feetY(qq), c[1], BlockSpec.of(st.rail()));
            }
        }
        // pylons: two per end, 4 above the deck, cap + lantern
        double[][] ends = {a, b};
        int[] pylonTop = new int[4];
        double[][] pylonAt = new double[4][];
        for (int e = 0; e < 2; e++) {
            double[] o = ends[e];
            double qq = e == 0 ? q[0] : q[n];
            for (int side = 0; side < 2; side++) {
                double sg = side == 0 ? 1 : -1;
                double ox = o[0] + px * sg * (half + 0.5) - (e == 0 ? ux : -ux) * 0.5;
                double oz = o[2] + pz * sg * (half + 0.5) - (e == 0 ? uz : -uz) * 0.5;
                int x = (int) Math.floor(ox), z = (int) Math.floor(oz);
                int y0 = solidY(qq), top = feetY(qq) + 3;
                for (int y = y0 - 2; y <= top; y++) plan.set(x, y, z, BlockSpec.of(st.pylon()));
                plan.set(x, top + 1, z, BlockSpec.of(st.pylonCap()));
                plan.set(x, top + 2, z, BlockSpec.of(st.lantern(), "hanging=false"));
                span.lamps.add(new int[]{x, top + 2, z});
                pylonTop[e * 2 + side] = top;
                pylonAt[e * 2 + side] = new double[]{x + 0.5, z + 0.5};
            }
        }
        // cables and hangers
        for (int side = 0; side < 2; side++) {
            double sg = side == 0 ? 1 : -1;
            double[] pa = pylonAt[side], pb = pylonAt[2 + side];
            double ya = pylonTop[side] + 0.5, yb = pylonTop[2 + side] + 0.5;
            List<double[]> pts = new ArrayList<>();
            double cl = Math.hypot(pb[0] - pa[0], pb[1] - pa[1]);
            int m = (int) Math.ceil(cl * 3);
            for (int i = 0; i <= m; i++) {
                double t = i / (double) m;
                double x = pa[0] + (pb[0] - pa[0]) * t, z = pa[1] + (pb[1] - pa[1]) * t;
                double s = (x - a[0]) * ux + (z - a[2]) * uz;
                double deck = feetY(sample(q, s));
                double straight = ya + (yb - ya) * t;
                // a parabola through both tops that touches deck + 2 at mid-span
                double mid = feetY(sample(q, L / 2)) + 2;
                double dip = Math.max(0, (ya + yb) / 2 - mid);
                double y = Math.max(deck + 1.6, straight - dip * 4 * t * (1 - t));
                pts.add(new double[]{x, y, z});
            }
            List<int[]> cable = line6(pts);
            for (int[] c : cable) {
                BlockSpec old = plan.get(c[0], c[1], c[2]);
                if (old == null || old.isAir()) plan.set(c[0], c[1], c[2], BlockSpec.of(st.cable()));
            }
            // hangers: every third rail cell, chain from rail + 1 up to just below the cable
            List<int[]> rail = side == 0 ? railL : railR;
            Map<Long, Integer> cableLow = new HashMap<>();
            for (int[] c : cable) cableLow.merge(Span.key(c[0], c[2]), c[1], Math::min);
            for (int i = 3; i < rail.size() - 3; i += 3) {
                int[] c = rail.get(i);
                Integer cy = cableLow.get(Span.key(c[0], c[1]));
                if (cy == null) continue;
                double s = (c[0] + 0.5 - a[0]) * ux + (c[1] + 0.5 - a[2]) * uz;
                int ry = feetY(sample(q, s));
                for (int y = ry + 1; y < cy; y++) plan.set(c[0], y, c[1], BlockSpec.of(st.hanger(), "axis=y"));
            }
        }
        // underside: chains hanging from the stringers here and there, a lantern near mid-span
        for (int i = 4; i < n - 3; i += 5) {
            double s = i + (Rand.u(salt + 3, i) - 0.5) * 2;
            double sg = Rand.u(salt + 4, i) > 0.5 ? 1 : -1;
            int x = (int) Math.floor(a[0] + ux * s + px * sg * (half + 0.5)), z = (int) Math.floor(a[2] + uz * s + pz * sg * (half + 0.5));
            int y = solidY(sample(q, s)) - 2;
            int len = 1 + (int) (Rand.u(salt + 5, i) * 3);
            for (int k = 0; k < len; k++) plan.setIfAbsent(x, y - k, z, BlockSpec.of(st.hanger(), "axis=y"));
            if (Math.abs(s - L / 2) < 3) {
                plan.setIfAbsent(x, y - len, z, BlockSpec.of(st.lantern(), "hanging=true"));
                span.lamps.add(new int[]{x, y - len, z});
            }
        }
        return span;
    }

    // ------------------------------------------------------------------ stone bridge

    /**
     * A broken stone bridge from {@code a} to {@code b}: a deck {@code width} wide with a gentle hump, an arched keel
     * under it (thick where it leaves the islands, thin at mid-span, deepest under the centre line) that drips pointed
     * dripstone and hanging roots, wall parapets with gaps where stones have fallen, one stretch where the edge broke
     * away and the gap is spanned with planks on joists, moss in damp patches.
     */
    public static Span stone(BlockPlan plan, double[] a, double[] b, double width, StoneStyle st, long salt) {
        Span span = new Span();
        double dx = b[0] - a[0], dz = b[2] - a[2], L = Math.hypot(dx, dz);
        double ux = dx / L, uz = dz / L, px = -uz, pz = ux;
        int n = Math.max(2, (int) Math.ceil(L));
        double rise = Math.abs(b[1] - a[1]) / L;
        double hump = Math.max(0, Math.min(L / 22, (0.42 - rise) * L / 4));
        double[] q = profile(n, a[1], b[1], t -> hump * 4 * t * (1 - t));
        span.a = new double[]{a[0], q[0], a[2]};
        span.b = new double[]{b[0], q[n], b[2]};
        double half = width / 2;
        // the broken stretch: a third of the way along, on one side
        double breakAt = L * (0.3 + 0.35 * Rand.u(salt, 1)), breakLen = 3 + Rand.u(salt, 2) * 3;
        double breakSide = Rand.u(salt, 3) > 0.5 ? 1 : -1;
        List<int[]> parL = line4(a[0] + px * (half + 0.5), a[2] + pz * (half + 0.5), b[0] + px * (half + 0.5), b[2] + pz * (half + 0.5));
        List<int[]> parR = line4(a[0] - px * (half + 0.5), a[2] - pz * (half + 0.5), b[0] - px * (half + 0.5), b[2] - pz * (half + 0.5));
        Set<Long> parCells = new LinkedHashSet<>();
        for (int[] c : parL) parCells.add(Span.key(c[0], c[1]));
        for (int[] c : parR) parCells.add(Span.key(c[0], c[1]));
        int x0 = (int) Math.floor(Math.min(a[0], b[0]) - half - 2), x1 = (int) Math.ceil(Math.max(a[0], b[0]) + half + 2);
        int z0 = (int) Math.floor(Math.min(a[2], b[2]) - half - 2), z1 = (int) Math.ceil(Math.max(a[2], b[2]) + half + 2);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double rx = x + 0.5 - a[0], rz = z + 0.5 - a[2];
                double s = rx * ux + rz * uz, d = rx * px + rz * pz;
                if (s < -0.5 || s > L + 0.5) continue;
                boolean par = parCells.contains(Span.key(x, z));
                if (Math.abs(d) > half + 0.3 && !par) continue;
                if (Math.abs(d) > half + 1.6) continue;
                double t = Math.max(0, Math.min(1, s / L));
                boolean broken = Math.abs(s - breakAt) < breakLen / 2 && d * breakSide > half - 1.2;
                double qq = sample(q, s);
                int top = solidY(qq);
                // keel depth: thick at the ends, arched up toward mid-span, deepest on the centre line
                double u = Math.abs(2 * t - 1);
                double keel = 1 + 6.5 * u * u * u + 2.2 * Math.max(0, 1 - Math.abs(d) / (half + 1)) * (1 - 0.6 * u)
                        + 0.8 * Rand.patch(salt + 7, x, z, 2.2);
                boolean half5 = qq - Math.floor(qq) >= 0.25;
                if (broken) {
                    // the edge fell away: joists and planks carry the walk; nothing below but a ragged stump
                    if (!par) {
                        plan.set(x, top, z, BlockSpec.of(st.patch() + "_SLAB", "type=" + (half5 ? "bottom" : "top") + ",waterlogged=false"));
                        span.surface.put(Span.key(x, z), qq);
                    }
                    continue;
                }
                for (int k = 0; k < keel; k++) {
                    int y = top - k;
                    BlockSpec bs;
                    if (k == 0) {
                        double wear = Rand.patch(salt + 2, x, z, 2.6) + 0.3 * Rand.patch(salt + 3, x, z, 1.0);
                        Mat dm = wear > 0.45 ? st.cracked() : st.deck()[(int) Math.min(st.deck().length - 1,
                                Math.max(0, (wear + 1) / 2 * st.deck().length))];
                        bs = half5 ? dm.slab(false) : dm.block();
                    } else {
                        double l = 1 - k / Math.max(1.0, keel) + 0.25 * Rand.patch(salt + 4, x, y, z, 2.0);
                        Mat bm = ramp(st.body(), l);
                        if (k >= keel - 1.2 && Rand.patch(salt + 5, x, y, z, 1.5) > 0.35) bm = st.cracked();
                        bs = bm.block();
                    }
                    plan.set(x, y, z, bs);
                }
                int fy = feetY(qq);
                for (int k = 0; k < 2; k++) if (plan.get(x, fy + k, z) == null) plan.set(x, fy + k, z, BlockSpec.AIR);
                if (!par) span.surface.put(Span.key(x, z), qq);
                // drips under the keel
                int bot = (int) (top - Math.ceil(keel));
                double h = Rand.u(salt + 9, x, z);
                if (h < 0.05) {
                    int len = 1 + (int) (Rand.u(salt + 10, x, z) * 3);
                    for (int k = 0; k < len; k++) {
                        String th = k == len - 1 ? "tip" : k == len - 2 ? "frustum" : "middle";
                        plan.setIfAbsent(x, bot - k, z, BlockSpec.of("POINTED_DRIPSTONE", "thickness=" + th + ",vertical_direction=down,waterlogged=false"));
                    }
                } else if (h < 0.10) {
                    plan.setIfAbsent(x, bot, z, BlockSpec.of("HANGING_ROOTS", "waterlogged=false"));
                }
            }
        }
        // parapets with gaps; trim course under them on the outside face
        for (List<int[]> line : List.of(parL, parR)) {
            for (int[] c : line) {
                double s = (c[0] + 0.5 - a[0]) * ux + (c[1] + 0.5 - a[2]) * uz;
                double d = (c[0] + 0.5 - a[0]) * px + (c[1] + 0.5 - a[2]) * pz;
                if (Math.abs(s - breakAt) < breakLen / 2 + 0.5 && d * breakSide > 0) continue;
                double qq = sample(q, s);
                int fy = feetY(qq);
                double gap = Rand.patch(salt + 11, c[0], c[1], 3.2);
                if (gap < -0.42) continue;                  // fallen stones
                if (gap < -0.25) {
                    plan.set(c[0], fy, c[1], st.parapet().slab(false));
                    continue;
                }
                BlockSpec w = st.parapet().wallOrNull();
                plan.set(c[0], fy, c[1], w != null ? w : st.parapet().block());
                if (Rand.patch(salt + 12, c[0], c[1], 2.0) > 0.55) plan.setIfAbsent(c[0], fy + 1, c[1], BlockSpec.of(st.moss()));
            }
        }
        // joists under the planked stretch
        for (double s = breakAt - breakLen / 2; s <= breakAt + breakLen / 2; s += 2) {
            for (double d = half - 1.2; d <= half + 0.6; d += 0.5) {
                int x = (int) Math.floor(a[0] + ux * s + px * breakSide * d), z = (int) Math.floor(a[2] + uz * s + pz * breakSide * d);
                int y = solidY(sample(q, s)) - 1;
                char axis = Math.abs(px) > Math.abs(pz) ? 'x' : 'z';
                plan.setIfAbsent(x, y, z, BlockSpec.of("STRIPPED_" + st.patch() + "_LOG", "axis=" + axis));
            }
        }
        // damp moss on the deck in a few patches (on full blocks only)
        for (Map.Entry<Long, Double> e : span.surface.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            double qq = e.getValue();
            if (qq - Math.floor(qq) >= 0.25) continue;
            if (Rand.patch(salt + 13, x, z, 2.4) > 0.62) plan.setIfAbsent(x, (int) qq, z, BlockSpec.of(st.moss()));
        }
        return span;
    }

    private static Mat ramp(Mat[] ramp, double light) {
        int i = (int) Math.floor(Math.max(0, Math.min(0.999, light)) * ramp.length);
        return ramp[i];
    }

    // ------------------------------------------------------------------ stepping stones

    /**
     * Floating stepping stones from {@code a} to {@code b} ({x, feetY, z}): small rocks with flat walkable tops (2–3
     * across), centres about {@code spacing} apart along a gently weaving line, each top at most one block above the
     * previous one, undersides tapering to a dripstone point. Returns the stone tops {x, y, z} (y = top block).
     */
    public static List<int[]> steps(BlockPlan plan, double[] a, double[] b, double spacing, String[] top, String[] body, long salt) {
        List<int[]> out = new ArrayList<>();
        double dx = b[0] - a[0], dz = b[2] - a[2], L = Math.hypot(dx, dz);
        double ux = dx / L, uz = dz / L, px = -uz, pz = ux;
        int n = Math.max(1, (int) Math.round(L / spacing));
        double rise = (b[1] - a[1]) / n;
        int prev = (int) Math.floor(a[1]) - 1;
        for (int i = 1; i < n; i++) {
            double s = L * i / n;
            double weave = 2.6 * Math.sin(i * 0.55 + Rand.u(salt, 0) * 6) + 1.2 * (Rand.u(salt + 1, i) - 0.5);
            double cx = a[0] + ux * s + px * weave, cz = a[2] + uz * s + pz * weave;
            int ty = (int) Math.floor(a[1] - 1 + rise * i + 0.6 * (Rand.u(salt + 2, i) - 0.5));
            ty = Math.max(prev - 1, Math.min(prev + 1, ty));
            prev = ty;
            double r = 1.05 + Rand.u(salt + 3, i) * 0.7;
            int depth = 2 + (int) (Rand.u(salt + 4, i) * 3);
            int R = (int) Math.ceil(r + 0.5);
            int bx = (int) Math.floor(cx), bz = (int) Math.floor(cz);
            for (int ox = -R; ox <= R; ox++) {
                for (int oz = -R; oz <= R; oz++) {
                    double dd = Math.hypot(ox + 0.5 - (cx - bx), oz + 0.5 - (cz - bz));
                    if (dd > r + 0.35) continue;
                    int x = bx + ox, z = bz + oz;
                    double p = Rand.patch(salt + 5, x, z, 1.6);
                    plan.set(x, ty, z, BlockSpec.of(top[(int) Math.min(top.length - 1, Math.max(0, (p + 1) / 2 * top.length))]));
                    int d = (int) Math.round(depth * (1 - dd / (r + 0.6)) + Rand.u(salt + 6, x, z));
                    for (int k = 1; k <= d; k++) plan.set(x, ty - k, z, BlockSpec.of(body[Math.min(body.length - 1, k - 1)]));
                    if (dd < 0.8) plan.set(x, ty - d - 1, z, BlockSpec.of("POINTED_DRIPSTONE",
                            "thickness=tip,vertical_direction=down,waterlogged=false"));
                    plan.setIfAbsent(x, ty + 1, z, BlockSpec.AIR);
                    plan.setIfAbsent(x, ty + 2, z, BlockSpec.AIR);
                }
            }
            out.add(new int[]{bx, ty, bz});
        }
        return out;
    }
}
