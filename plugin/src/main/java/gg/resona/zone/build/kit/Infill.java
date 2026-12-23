package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Densifies a finished settlement plan (docs/WORLD.md §2.4): finds what is still open ground, sets more buildings along
 * the existing paths on level spots, walks a lane from each new door to the nearest path, then scatters yard pieces over
 * what is left. It never touches a column the plan already uses, a road, water, or the surroundings of an anchor, so it
 * runs last (before ground cover) and leaves every hand-placed thing and NPC spot as it was. Deterministic per salt.
 */
public final class Infill {

    /** Whether a column belongs to the settlement. */
    public interface Area {
        boolean contains(int x, int z);
    }

    /** Builds a house on the footprint and returns the cell in front of its door as {x, z}. */
    public interface Builder {
        int[] build(int x0, int z0, int w, int d, int ground, Dir door, int i, long salt);
    }

    /** Places something centred on (x, z) whose ground top is {@code y}. */
    public interface Prop {
        void place(int x, int y, int z, int i, long salt);
    }

    /** Lays a lane along the points. */
    public interface Lane {
        void lay(double[] pts, long salt);
    }

    /** Ground tops that are still lawn or snow, not a path. */
    private static final Set<String> LAWN = Set.of("GRASS_BLOCK", "MOSS_BLOCK", "SNOW_BLOCK", "PODZOL", "COARSE_DIRT", "ROOTED_DIRT", "DIRT", "SAND");

    private final BlockPlan plan;
    private final Ground g;
    private final int cx, cz, r;
    private final long salt;
    private final Set<Long> open = new HashSet<>();
    private final Set<Long> walk = new HashSet<>();
    private final Map<Long, Integer> dist = new HashMap<>();
    private final Map<Long, Long> next = new HashMap<>();

    public Infill(BlockPlan plan, Ground g, int cx, int cz, int r, int[] way, long salt, Area area) {
        this.plan = plan;
        this.g = g;
        this.cx = cx;
        this.cz = cz;
        this.r = r;
        this.salt = salt;
        Set<Long> built = new HashSet<>(), paved = new HashSet<>();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            int x = BlockPlan.keyX(e.getKey()), y = BlockPlan.keyY(e.getKey()), z = BlockPlan.keyZ(e.getKey());
            if (Math.abs(x - cx) > r + 2 || Math.abs(z - cz) > r + 2) continue;
            int top = g.top(x, z);
            if (y > top && !e.getValue().isAir()) built.add(k(x, z));
            else if (y == top && !LAWN.contains(e.getValue().material())) paved.add(k(x, z));
        }
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                if (!area.contains(x, z)) continue;
                Ground.Col c = g.col(x, z);
                if (c.wet() || built.contains(k(x, z))) continue;
                // the verge beside a road counts as road: nothing is built on it, but a lane may cross it
                if (paved.contains(k(x, z)) || c.roadClass() > 0 && c.roadD() <= c.roadHalf() + 1) walk.add(k(x, z));
                else open.add(k(x, z));
            }
        }
        for (BlockPlan.Anchor a : plan.anchors().values()) use((int) Math.floor(a.x()), (int) Math.floor(a.z()), 5);
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) if (Math.hypot(dx, dz) <= 12) open.remove(k(way[0] + dx, way[1] + dz));
        }
    }

    private static long k(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** Takes a square out of the open ground. */
    public void use(int x, int z, int half) {
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) open.remove(k(x + dx, z + dz));
    }

    public boolean open(int x, int z) {
        return open.contains(k(x, z));
    }

    /** Walking distance from every open column to the nearest path, with the way back. */
    private void flood() {
        dist.clear();
        next.clear();
        ArrayDeque<Long> q = new ArrayDeque<>();
        walk.stream().sorted().forEach(w -> {
            dist.put(w, 0);
            q.add(w);
        });
        while (!q.isEmpty()) {
            long c = q.poll();
            int x = (int) (c >> 32), z = (int) c, d = dist.get(c);
            if (d >= 22) continue;
            for (Dir f : Dir.values()) {
                long n = k(x + f.dx, z + f.dz);
                if (dist.containsKey(n) || !open.contains(n) || Math.abs(g.top(x + f.dx, z + f.dz) - g.top(x, z)) > 1) continue;
                dist.put(n, d + 1);
                next.put(n, c);
                q.add(n);
            }
        }
    }

    /** Whether nothing stands in the box; paths may run through a margin. */
    private boolean margin(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) if (!open.contains(k(x, z)) && !walk.contains(k(x, z))) return false;
        }
        return true;
    }

    private int[] range(int x0, int z0, int x1, int z1) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!open.contains(k(x, z))) return null;
                int t = g.top(x, z);
                lo = Math.min(lo, t);
                hi = Math.max(hi, t);
            }
        }
        return new int[]{lo, hi};
    }

    /**
     * Places up to {@code max} houses, nearest the paths and the centre first. {@code sizes} are {width along the front,
     * depth}; {@code side}/{@code back} the free margins; {@code slope} the most the ground may fall under one house.
     */
    public int houses(int max, int[][] sizes, int side, int back, int slope, String footing, Lane lane, Builder b) {
        int placed = 0;
        for (int i = 0; i < max; i++) {
            flood();
            int[] size = sizes[i % sizes.length];
            double best = Double.MAX_VALUE;
            int[] at = null;
            for (Dir door : Dir.values()) {
                boolean ns = door == Dir.NORTH || door == Dir.SOUTH;
                int w = ns ? size[0] : size[1], d = ns ? size[1] : size[0];
                for (int x0 = cx - r; x0 <= cx + r - w; x0++) {
                    for (int z0 = cz - r; z0 <= cz + r - d; z0++) {
                        int fx = ns ? x0 + w / 2 : door == Dir.EAST ? x0 + w + 1 : x0 - 2;
                        int fz = ns ? (door == Dir.SOUTH ? z0 + d + 1 : z0 - 2) : z0 + d / 2;
                        Integer way = dist.get(k(fx, fz));
                        if (way == null || way < 2 || way > 18) continue;
                        double score = Math.abs(way - 4) + 0.16 * Math.hypot(x0 + w / 2.0 - cx, z0 + d / 2.0 - cz)
                                + 5 * Rand.u(salt + 17, x0 * 4 + door.ordinal(), z0);
                        if (score >= best) continue;
                        int xa = x0 - (ns ? side : door == Dir.EAST ? back : 2), xb = x0 + w - 1 + (ns ? side : door == Dir.EAST ? 2 : back);
                        int za = z0 - (!ns ? side : door == Dir.SOUTH ? back : 2), zb = z0 + d - 1 + (!ns ? side : door == Dir.SOUTH ? 2 : back);
                        if (!margin(xa, za, xb, zb) || range(x0 - 1, z0 - 1, x0 + w, z0 + d) == null) continue;
                        int[] h = range(x0, z0, x0 + w - 1, z0 + d - 1);
                        int G = median(x0, z0, w, d);
                        if (h[1] - h[0] > slope || h[1] > G + 1 || Math.abs(g.top(fx, fz) - G) > 1) continue;
                        score += 2 * (h[1] - h[0]);
                        if (score >= best) continue;
                        best = score;
                        at = new int[]{x0, z0, w, d, G, door.ordinal(), fx, fz, xa, za, xb, zb};
                    }
                }
            }
            if (at == null) continue;
            long s = salt + 1000 + i * 97L;
            plan.sweep(BlockPlan.SweepOp.rect(at[8], at[9], at[10], at[11], at[4] - 3, at[4] + 24, 5));
            int[] f = b.build(at[0], at[1], at[2], at[3], at[4], Dir.values()[at[5]], i, s);
            for (int x = at[0]; x < at[0] + at[2]; x++) {
                for (int z = at[1]; z < at[1] + at[3]; z++) {
                    for (int y = g.top(x, z) + 1; y < at[4] - 1; y++) plan.setIfAbsent(x, y, z, BlockSpec.of(footing));
                }
            }
            // the lane home: follow the flood back to the path, taking every third step so it curves instead of stepping
            List<Double> pts = new ArrayList<>();
            pts.add(f[0] + 0.5);
            pts.add(f[1] + 0.5);
            long c = k(at[6], at[7]);
            int step = 0;
            List<Long> trail = new ArrayList<>();
            while (true) {
                trail.add(c);
                Long n = next.get(c);
                if (n == null || step++ % 3 == 0) {
                    pts.add((int) (c >> 32) + 0.5);
                    pts.add((int) c + 0.5);
                }
                if (n == null) break;
                c = n;
            }
            for (int x = at[8]; x <= at[10]; x++) for (int z = at[9]; z <= at[11]; z++) open.remove(k(x, z));
            lane.lay(pts.stream().mapToDouble(Double::doubleValue).toArray(), s + 1);
            for (long t : trail) {
                use((int) (t >> 32), (int) t, 1);
                walk.add(t);
            }
            placed++;
        }
        return placed;
    }

    private int median(int x0, int z0, int w, int d) {
        List<Integer> h = new ArrayList<>();
        for (int x = x0; x < x0 + w; x++) for (int z = z0; z < z0 + d; z++) h.add(g.top(x, z));
        h.sort(Integer::compare);
        return h.get(h.size() / 2);
    }

    /**
     * Scatters up to {@code max} props on open squares of half-size {@code half} whose ground differs by at most
     * {@code slope}, at least {@code gap} apart from each other and no further than {@code reach} from a path.
     */
    public int scatter(int max, int half, int gap, int reach, int slope, Prop p) {
        flood();
        List<long[]> c = new ArrayList<>();
        for (long o : open) {
            Integer d = dist.get(o);
            if (d != null && d <= reach) c.add(new long[]{o, Rand.mix(o * 31 + salt + half * 7L + gap)});
        }
        c.sort(Comparator.comparingLong(q -> q[1]));
        List<int[]> done = new ArrayList<>();
        for (long[] q : c) {
            if (done.size() >= max) break;
            int x = (int) (q[0] >> 32), z = (int) q[0];
            boolean near = false;
            for (int[] o : done) near |= Math.hypot(o[0] - x, o[1] - z) < gap;
            if (near) continue;
            int[] h = range(x - half, z - half, x + half, z + half);
            if (h == null || h[1] - h[0] > slope) continue;
            plan.sweep(BlockPlan.SweepOp.circle(x + 0.5, z + 0.5, half + 0.5, h[0] - 1, h[1] + 20, 5));
            p.place(x, g.top(x, z), z, done.size(), salt + 5000 + half * 100L + done.size());
            use(x, z, half);
            done.add(new int[]{x, z});
        }
        return done.size();
    }
}
