package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.HashMap;
import java.util.Map;

/**
 * Footpaths, lanes and step trails laid over the generated ground (docs/WORLD.md §2.4): a ragged edge, a worn core of
 * path blocks with flagstones set into it by patches, a fringe of coarse dirt / gravel, and stairs wherever the ground
 * steps up one block along the way so every path is walkable without jumping.
 */
public final class Paths {
    private Paths() {
    }

    /**
     * Surface materials: {@code flags} dark → light flagstones (picked by patch noise, {@code flagShare} 0..1 of the core),
     * {@code bed} the worn surface between them, {@code fringe} the ragged border mix, {@code stair} the step block
     * family (null = use the flagstone's own).
     */
    public record Style(Mat[] flags, double flagShare, String bed, String[] fringe, Mat stair) {
    }

    /** Village lane: path blocks with cobble / andesite flags, coarse dirt fringe. */
    public static final Style LANE = new Style(new Mat[]{Mat.of("MOSSY_COBBLESTONE"), Mat.of("COBBLESTONE"), Mat.of("ANDESITE")},
            0.22, "DIRT_PATH", new String[]{"COARSE_DIRT", "DIRT_PATH", "GRAVEL"}, Mat.of("COBBLESTONE"));

    /** Pilgrim steps: mostly flagstones (stone bricks / mossy), little bare earth, stone brick stairs. */
    public static final Style STEPS = new Style(new Mat[]{Mat.of("MOSSY_STONE_BRICKS"), Mat.of("MOSSY_COBBLESTONE"),
            Mat.of("STONE_BRICKS"), Mat.of("CRACKED_STONE_BRICKS", null, null, null)}, 0.75, "DIRT_PATH",
            new String[]{"MOSS_BLOCK", "COARSE_DIRT", "DIRT_PATH"}, Mat.of("MOSSY_STONE_BRICKS"));

    /** Field track: two wheel ruts of path, grass between, gravel spots. */
    public static final Style TRACK = new Style(new Mat[]{Mat.of("GRAVEL", null, null, null)}, 0.08, "DIRT_PATH",
            new String[]{"COARSE_DIRT", "GRASS_BLOCK", "DIRT_PATH"}, Mat.of("COBBLESTONE"));

    /** A laid path: per column the distance to the centre line and the travel direction. */
    public static final class Laid {
        public final Map<Long, double[]> cols = new HashMap<>();   // key -> {dist, dirX, dirZ, y}

        public boolean contains(int x, int z) {
            return cols.containsKey(key(x, z));
        }

        public double dist(int x, int z) {
            double[] c = cols.get(key(x, z));
            return c == null ? Double.MAX_VALUE : c[0];
        }

        static long key(int x, int z) {
            return ((long) x << 32) ^ (z & 0xffffffffL);
        }
    }

    /**
     * Lays a path along {@code pts} (x0, z0, x1, z1, ...) of {@code width} blocks over the ground and returns the
     * columns it covers. Columns already holding a plan cell at the ground top are left alone.
     */
    public static Laid lay(BlockPlan plan, Ground g, double[] pts, double width, Style st, long salt) {
        Laid laid = new Laid();
        double half = width / 2;
        for (int i = 0; i + 3 < pts.length; i += 2) {
            double ax = pts[i], az = pts[i + 1], bx = pts[i + 2], bz = pts[i + 3];
            double dx = bx - ax, dz = bz - az, len2 = dx * dx + dz * dz, len = Math.sqrt(len2);
            if (len < 1e-6) continue;
            int x0 = (int) Math.floor(Math.min(ax, bx) - half - 2), x1 = (int) Math.ceil(Math.max(ax, bx) + half + 2);
            int z0 = (int) Math.floor(Math.min(az, bz) - half - 2), z1 = (int) Math.ceil(Math.max(az, bz) + half + 2);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    double px = x + 0.5, pz = z + 0.5;
                    double t = Math.max(0, Math.min(1, ((px - ax) * dx + (pz - az) * dz) / len2));
                    double d = Math.hypot(px - (ax + dx * t), pz - (az + dz * t));
                    double edge = half + 0.7 * Rand.patch(salt, px, pz, 2.5);
                    if (d > edge) continue;
                    long k = Laid.key(x, z);
                    double[] old = laid.cols.get(k);
                    if (old == null || d < old[0]) laid.cols.put(k, new double[]{d / Math.max(0.5, edge), dx / len, dz / len, 0});
                }
            }
        }
        // surfaces
        for (Map.Entry<Long, double[]> e : laid.cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            double[] c = e.getValue();
            int y = g.top(x, z);
            c[3] = y;
            if (g.wet(x, z) || plan.get(x, y, z) != null) continue;
            double rel = c[0];
            String m;
            double flag = Rand.patch(salt + 1, x, z, 1.7) * 0.5 + 0.5;
            if (rel < 0.72 && flag < st.flagShare() + 0.15 * (0.72 - rel)) {
                double shade = Rand.patch(salt + 2, x, z, 4.0) * 0.5 + 0.5;
                m = st.flags()[(int) Math.min(st.flags().length - 1, shade * st.flags().length)].full();
            } else if (rel > 0.72) {
                m = st.fringe()[(int) (Rand.u(salt + 3, x, z) * st.fringe().length)];
            } else {
                m = st.bed();
            }
            plan.set(x, y, z, BlockSpec.of(m));
            if (plan.get(x, y + 1, z) == null) plan.set(x, y + 1, z, BlockSpec.AIR);   // no grass sticking through
        }
        // steps: a stair on the lower column wherever the next column along the way is one block higher
        for (Map.Entry<Long, double[]> e : laid.cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            double[] c = e.getValue();
            int y = (int) c[3];
            Dir best = null;
            double bestDot = 0.2;
            for (Dir d : Dir.values()) {
                double[] n = laid.cols.get(Laid.key(x + d.dx, z + d.dz));
                int ny = n != null ? (int) n[3] : g.top(x + d.dx, z + d.dz);
                if (ny != y + 1) continue;
                if (n == null && c[0] < 0.8) continue;
                double dot = Math.abs(d.dx * c[1] + d.dz * c[2]);
                if (n == null) dot = 0.3;
                if (dot > bestDot) {
                    bestDot = dot;
                    best = d;
                }
            }
            if (best == null) continue;
            BlockSpec above = plan.get(x, y + 1, z);
            if (above != null && !above.isAir()) continue;
            Mat sm = st.stair() != null ? st.stair() : st.flags()[0];
            plan.set(x, y + 1, z, sm.stairs(best, false));
        }
        return laid;
    }

    /** Points of a spiral around (cx, cz) from radius r0 at angle a0 (degrees) to r1 after {@code turns}. */
    public static double[] spiral(double cx, double cz, double r0, double r1, double a0, double turns, int segments) {
        double[] p = new double[(segments + 1) * 2];
        for (int i = 0; i <= segments; i++) {
            double t = i / (double) segments;
            double a = Math.toRadians(a0 + 360 * turns * t);
            double r = r0 + (r1 - r0) * t;
            p[i * 2] = cx + r * Math.cos(a);
            p[i * 2 + 1] = cz + r * Math.sin(a);
        }
        return p;
    }
}
