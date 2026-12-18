package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Graded trails over rough ground (docs/WORLD.md §1.5 "어디든 걸어서 간다"): unlike {@link Paths#lay}, which drapes a path
 * over the ground as it is, a graded trail first computes a walkable height profile along its centre line (smoothed,
 * rise limited per block) and then cuts and fills the ground to it — fill under the tread with a stepped shoulder,
 * cut with the bank left standing — so every step is at most one block and gets a stair. The surface is painted with
 * a {@link Paths.Style}. Use it for spurs to arenas, mountain steps and links between roads.
 */
public final class Trails {
    private Trails() {
    }

    /** What a trail produced: per column {dist (0 centre .. 1 edge), y of the tread}. */
    public static final class Graded {
        public final Map<Long, double[]> cols = new HashMap<>();
        public final List<double[]> line = new ArrayList<>();   // centre samples {x, z, y}

        public boolean contains(int x, int z) {
            return cols.containsKey(key(x, z));
        }

        /** Tread y at a column (Integer.MIN_VALUE when not on the trail). */
        public int y(int x, int z) {
            double[] c = cols.get(key(x, z));
            return c == null ? Integer.MIN_VALUE : (int) c[1];
        }
    }

    static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /**
     * Lays a graded trail along {@code pts} (x0, z0, x1, z1, ...), {@code width} wide, with a profile that rises at
     * most {@code maxRise} per block (0.5 = one step every two blocks). {@code fill} is the block used under the tread
     * and in the shoulders (e.g. packed snow, stone). Columns where the plan already holds a block at the tread are
     * left alone.
     */
    public static Graded lay(BlockPlan plan, Ground g, double[] pts, double width, double maxRise, Paths.Style st, String fill,
                             long salt) {
        Graded out = new Graded();
        // densify the centre line to ~1 block
        List<double[]> s = new ArrayList<>();
        for (int i = 0; i + 3 < pts.length; i += 2) {
            double ax = pts[i], az = pts[i + 1], bx = pts[i + 2], bz = pts[i + 3];
            int n = Math.max(1, (int) Math.ceil(Math.hypot(bx - ax, bz - az)));
            for (int k = 0; k < n; k++) s.add(new double[]{ax + (bx - ax) * k / n, az + (bz - az) * k / n, 0});
        }
        s.add(new double[]{pts[pts.length - 2], pts[pts.length - 1], 0});
        int n = s.size();
        double[] h = new double[n];
        for (int i = 0; i < n; i++) h[i] = g.top((int) Math.floor(s.get(i)[0]), (int) Math.floor(s.get(i)[1]));
        // smooth (window 9), keep the two end heights so the trail meets the ground where it starts and stops
        double[] p = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            int c = 0;
            for (int k = Math.max(0, i - 4); k <= Math.min(n - 1, i + 4); k++) {
                sum += h[k];
                c++;
            }
            p[i] = sum / c;
        }
        p[0] = h[0];
        p[n - 1] = h[n - 1];
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 1; i < n; i++) p[i] = Math.max(p[i - 1] - maxRise, Math.min(p[i - 1] + maxRise, p[i]));
            for (int i = n - 2; i >= 0; i--) p[i] = Math.max(p[i + 1] - maxRise, Math.min(p[i + 1] + maxRise, p[i]));
        }
        for (int i = 0; i < n; i++) {
            s.get(i)[2] = Math.round(p[i]);
            out.line.add(s.get(i));
        }
        // columns: nearest centre sample within half + shoulder
        double half = width / 2;
        double shoulder = 2.5;
        Map<Long, double[]> near = new HashMap<>();   // key -> {dist, sample index}
        for (int i = 0; i < n; i++) {
            double[] c = s.get(i);
            int r = (int) Math.ceil(half + shoulder + 1);
            for (int x = (int) Math.floor(c[0]) - r; x <= (int) Math.floor(c[0]) + r; x++) {
                for (int z = (int) Math.floor(c[1]) - r; z <= (int) Math.floor(c[1]) + r; z++) {
                    double d = Math.hypot(x + 0.5 - c[0], z + 0.5 - c[1]);
                    if (d > half + shoulder) continue;
                    long k = key(x, z);
                    double[] o = near.get(k);
                    if (o == null || d < o[0]) near.put(k, new double[]{d, i});
                }
            }
        }
        for (Map.Entry<Long, double[]> e : near.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            double d = e.getValue()[0];
            int i = (int) e.getValue()[1];
            int ty = (int) s.get(i)[2];
            int gy = g.top(x, z);
            if (g.wet(x, z)) continue;
            double edge = half + 0.6 * Rand.patch(salt, x, z, 2.5);
            if (d > edge) {
                // shoulder: ease the ground toward the tread (one block per block of distance)
                double t = d - edge;
                int sy = gy > ty ? Math.max(ty, Math.min(gy, ty + (int) Math.ceil(t))) : Math.min(ty, Math.max(gy, ty - (int) Math.ceil(t)));
                if (sy > gy) for (int y = gy + 1; y <= sy; y++) plan.setIfAbsent(x, y, z, BlockSpec.of(fill));
                else if (sy < gy) for (int y = sy + 1; y <= gy; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                continue;
            }
            if (plan.get(x, ty, z) != null && !plan.get(x, ty, z).isAir()) continue;
            if (ty > gy) for (int y = gy + 1; y < ty; y++) plan.set(x, y, z, BlockSpec.of(fill));
            for (int y = ty + 1; y <= Math.max(gy, ty) + 2; y++) plan.set(x, y, z, BlockSpec.AIR);
            out.cols.put(e.getKey(), new double[]{d / Math.max(0.5, edge), ty});
            plan.set(x, ty, z, BlockSpec.of(surface(st, x, z, d / Math.max(0.5, edge), salt)));
        }
        // steps: a stair on the lower column wherever a neighbour on the trail is one block higher
        for (Map.Entry<Long, double[]> e : out.cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            int y = (int) e.getValue()[1];
            Dir best = null;
            for (Dir dd : Dir.values()) {
                double[] o = out.cols.get(key(x + dd.dx, z + dd.dz));
                if (o != null && (int) o[1] == y + 1) {
                    best = dd;
                    break;
                }
            }
            if (best == null) continue;
            BlockSpec above = plan.get(x, y + 1, z);
            if (above != null && !above.isAir()) continue;
            Mat sm = st.stair() != null ? st.stair() : st.flags()[0];
            plan.set(x, y + 1, z, sm.stairs(best, false));
        }
        return out;
    }

    static String surface(Paths.Style st, int x, int z, double rel, long salt) {
        double flag = Rand.patch(salt + 1, x, z, 1.7) * 0.5 + 0.5;
        if (rel < 0.72 && flag < st.flagShare() + 0.15 * (0.72 - rel)) {
            double shade = Rand.patch(salt + 2, x, z, 4.0) * 0.5 + 0.5;
            return st.flags()[(int) Math.min(st.flags().length - 1, shade * st.flags().length)].full();
        }
        if (rel > 0.72) return st.fringe()[(int) (Rand.u(salt + 3, x, z) * st.fringe().length)];
        return st.bed();
    }

    /** Points along the trail every {@code every} blocks from the start (for cairns, posts, lamps): {x, z, y}. */
    public static List<int[]> marks(Graded t, int every, int offset) {
        List<int[]> l = new ArrayList<>();
        for (int i = offset; i < t.line.size(); i += every) {
            double[] c = t.line.get(i);
            l.add(new int[]{(int) Math.floor(c[0]), (int) Math.floor(c[1]), (int) c[2]});
        }
        return l;
    }
}
