package gg.resona.dungeon.layout;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;

/**
 * Builds a rift layout from a seed. Pure and deterministic: the same seed and spec always give the same layout.
 *
 * <ol>
 *   <li>The main path (start → arenas and halls → boss) is a self-avoiding walk on a grid. Halls never turn, and the
 *       walk keeps an escape cell free so it cannot trap itself.</li>
 *   <li>Branches hang off arenas: elite room (with the treasure vault behind it) and the lever room.</li>
 *   <li>Every grid column and row becomes a band as wide as its largest room plus the passage gap, so rooms can never
 *       overlap and every passage is at least {@code gap} blocks long.</li>
 * </ol>
 * After 64 failed attempts the generator falls back to a straight line, which always fits.
 */
public final class LayoutGenerator {

    static final int ATTEMPTS = 64;

    private LayoutGenerator() {
    }

    private record Node(RoomType type, int gx, int gz, int depth, int parent, Side entry) {
    }

    public static RiftLayout generate(long seed, LayoutSpec spec) {
        SplittableRandom rng = new SplittableRandom(seed);
        List<RoomType> middle = middle(spec, rng.split());
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            List<Node> nodes = attempt(spec, middle, rng.split());
            if (nodes != null) return place(seed, spec, nodes, rng.split(), false);
        }
        return place(seed, spec, straight(spec, middle), rng.split(), true);
    }

    /** Arenas with halls inserted into distinct gaps between them. */
    static List<RoomType> middle(LayoutSpec spec, SplittableRandom rng) {
        List<Integer> gaps = new ArrayList<>();
        for (int i = 0; i < spec.combatRooms() - 1; i++) gaps.add(i);
        boolean[] hall = new boolean[Math.max(0, spec.combatRooms() - 1)];
        for (int n = 0; n < spec.corridors() && !gaps.isEmpty(); n++) hall[gaps.remove(rng.nextInt(gaps.size()))] = true;
        List<RoomType> out = new ArrayList<>();
        for (int i = 0; i < spec.combatRooms(); i++) {
            out.add(RoomType.COMBAT);
            if (i < hall.length && hall[i]) out.add(RoomType.CORRIDOR);
        }
        return out;
    }

    private static long key(int gx, int gz) {
        return ((long) gx << 32) ^ (gz & 0xffffffffL);
    }

    private static List<Node> attempt(LayoutSpec spec, List<RoomType> middle, SplittableRandom rng) {
        Map<Long, Integer> used = new HashMap<>();
        List<Node> nodes = new ArrayList<>();
        nodes.add(new Node(RoomType.START, 0, 0, 0, -1, null));
        used.put(key(0, 0), 0);
        Side heading = Side.values()[rng.nextInt(4)];
        List<RoomType> path = new ArrayList<>(middle);
        path.add(RoomType.BOSS);
        for (int i = 0; i < path.size(); i++) {
            Node cur = nodes.getLast();
            RoomType next = path.get(i);
            boolean last = i == path.size() - 1;
            List<Side> options = new ArrayList<>();
            List<Integer> weights = new ArrayList<>();
            for (Side s : Side.values()) {
                if (cur.entry() != null && s == cur.entry().opposite()) continue;
                // Halls are straight: leave along the axis they were entered on.
                if (cur.type() == RoomType.CORRIDOR && s != cur.entry()) continue;
                // A hall must leave along its entry axis too, so its exit cell needs a free cell beyond it.
                int nx = cur.gx() + s.dx, nz = cur.gz() + s.dz;
                if (used.containsKey(key(nx, nz))) continue;
                if (!last && freeNeighbours(used, nx, nz) == 0) continue;
                if (next == RoomType.CORRIDOR && used.containsKey(key(nx + s.dx, nz + s.dz))) continue;
                options.add(s);
                weights.add(s == heading ? 3 : 2);
            }
            if (options.isEmpty()) return null;
            Side s = pick(options, weights, rng);
            heading = s;
            int nx = cur.gx() + s.dx, nz = cur.gz() + s.dz;
            used.put(key(nx, nz), nodes.size());
            nodes.add(new Node(next, nx, nz, i + 1, nodes.size() - 1, s));
        }
        List<Integer> hosts = new ArrayList<>();
        for (int i = 1; i < nodes.size(); i++) if (nodes.get(i).type() == RoomType.COMBAT) hosts.add(i);
        int eliteHost = -1;
        if (spec.elite()) {
            eliteHost = branch(nodes, used, hosts, -1, spec.treasure() ? RoomType.TREASURE : null, RoomType.ELITE, rng);
            if (eliteHost < 0) return null;
        }
        if (spec.puzzle() && branch(nodes, used, hosts, eliteHost, null, RoomType.PUZZLE, rng) < 0) return null;
        return nodes;
    }

    /** Attaches {@code type} (and optionally {@code tail} behind it) to a random host. Returns the host or -1. */
    private static int branch(List<Node> nodes, Map<Long, Integer> used, List<Integer> hosts, int avoid, RoomType tail,
                              RoomType type, SplittableRandom rng) {
        List<int[]> options = new ArrayList<>();
        for (int h : hosts) {
            Node host = nodes.get(h);
            for (Side s : Side.values()) {
                int bx = host.gx() + s.dx, bz = host.gz() + s.dz;
                if (used.containsKey(key(bx, bz))) continue;
                if (tail != null) {
                    for (Side t : Side.values()) {
                        if (t == s.opposite()) continue;
                        if (!used.containsKey(key(bx + t.dx, bz + t.dz))) options.add(new int[]{h, s.ordinal(), t.ordinal()});
                    }
                } else {
                    options.add(new int[]{h, s.ordinal(), -1});
                }
            }
        }
        if (options.isEmpty()) return -1;
        // Prefer a host other than the one already carrying a branch.
        List<int[]> preferred = new ArrayList<>();
        for (int[] o : options) if (o[0] != avoid) preferred.add(o);
        List<int[]> pool = preferred.isEmpty() ? options : preferred;
        int[] o = pool.get(rng.nextInt(pool.size()));
        Node host = nodes.get(o[0]);
        Side s = Side.values()[o[1]];
        int bx = host.gx() + s.dx, bz = host.gz() + s.dz;
        int bi = nodes.size();
        used.put(key(bx, bz), bi);
        nodes.add(new Node(type, bx, bz, -1, o[0], s));
        if (tail != null) {
            Side t = Side.values()[o[2]];
            used.put(key(bx + t.dx, bz + t.dz), nodes.size());
            nodes.add(new Node(tail, bx + t.dx, bz + t.dz, -1, bi, t));
        }
        return o[0];
    }

    private static int freeNeighbours(Map<Long, Integer> used, int gx, int gz) {
        int n = 0;
        for (Side s : Side.values()) if (!used.containsKey(key(gx + s.dx, gz + s.dz))) n++;
        return n;
    }

    private static Side pick(List<Side> options, List<Integer> weights, SplittableRandom rng) {
        int total = 0;
        for (int w : weights) total += w;
        int r = rng.nextInt(total);
        for (int i = 0; i < options.size(); i++) {
            r -= weights.get(i);
            if (r < 0) return options.get(i);
        }
        return options.getLast();
    }

    /** Main path along +x; branches north (elite, treasure further north) and south (lever room). */
    private static List<Node> straight(LayoutSpec spec, List<RoomType> middle) {
        List<Node> nodes = new ArrayList<>();
        nodes.add(new Node(RoomType.START, 0, 0, 0, -1, null));
        for (int i = 0; i < middle.size(); i++) nodes.add(new Node(middle.get(i), i + 1, 0, i + 1, i, Side.EAST));
        nodes.add(new Node(RoomType.BOSS, middle.size() + 1, 0, middle.size() + 1, middle.size(), Side.EAST));
        int arena = 1;
        int lever = middle.size() > 2 && middle.get(2) == RoomType.COMBAT ? 3 : 1;
        if (spec.elite()) {
            int ei = nodes.size();
            nodes.add(new Node(RoomType.ELITE, arena, -1, -1, arena, Side.NORTH));
            if (spec.treasure()) nodes.add(new Node(RoomType.TREASURE, arena, -2, -1, ei, Side.NORTH));
        }
        if (spec.puzzle()) nodes.add(new Node(RoomType.PUZZLE, lever, 1, -1, lever, Side.SOUTH));
        return nodes;
    }

    // ------------------------------------------------------------------ geometry

    private static RiftLayout place(long seed, LayoutSpec spec, List<Node> nodes, SplittableRandom rng, boolean fallback) {
        int n = nodes.size();
        int[] hx = new int[n], hz = new int[n];
        for (int i = 0; i < n; i++) {
            Node node = nodes.get(i);
            RoomType t = node.type();
            int a = t.halfX, b = t.halfZ;
            if (t == RoomType.COMBAT && rng.nextBoolean()) {
                a++;
                b++;
            }
            if (t == RoomType.CORRIDOR) {
                // Long axis follows the path.
                boolean alongX = node.entry().alongX();
                a = alongX ? t.halfZ : t.halfX;
                b = alongX ? t.halfX : t.halfZ;
            }
            hx[i] = a;
            hz[i] = b;
        }
        TreeMap<Integer, Integer> colHalf = new TreeMap<>(), rowHalf = new TreeMap<>();
        for (int i = 0; i < n; i++) {
            colHalf.merge(nodes.get(i).gx(), hx[i] + 1, Math::max);
            rowHalf.merge(nodes.get(i).gz(), hz[i] + 1, Math::max);
        }
        Map<Integer, Integer> colX = bands(colHalf, spec.gap());
        Map<Integer, Integer> rowZ = bands(rowHalf, spec.gap());
        int ox = colX.get(nodes.getFirst().gx()), oz = rowZ.get(nodes.getFirst().gz());

        List<Map<Side, Integer>> doors = new ArrayList<>();
        for (int i = 0; i < n; i++) doors.add(new EnumMap<>(Side.class));
        for (int i = 1; i < n; i++) {
            Node node = nodes.get(i);
            doors.get(node.parent()).put(node.entry(), i);
            doors.get(i).put(node.entry().opposite(), node.parent());
        }
        List<RiftLayout.Room> rooms = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Node node = nodes.get(i);
            rooms.add(new RiftLayout.Room(i, node.type(), node.gx(), node.gz(), colX.get(node.gx()) - ox,
                    rowZ.get(node.gz()) - oz, hx[i], hz[i], node.type().height, node.depth(), node.parent(), doors.get(i)));
        }
        List<RiftLayout.Passage> passages = new ArrayList<>();
        for (int i = 1; i < n; i++) {
            RiftLayout.Room b = rooms.get(i);
            RiftLayout.Room a = rooms.get(b.parent());
            Side s = nodes.get(i).entry();
            passages.add(passage(a, b, s));
        }
        return new RiftLayout(seed, spec, rooms, passages, fallback);
    }

    /** Band centres: consecutive bands are separated by both half widths plus the gap and the wall rows. */
    private static Map<Integer, Integer> bands(TreeMap<Integer, Integer> half, int gap) {
        Map<Integer, Integer> out = new HashMap<>();
        Integer prev = null;
        int pos = 0;
        for (Map.Entry<Integer, Integer> e : half.entrySet()) {
            if (prev != null) {
                // Bands are contiguous (the walk moves one cell at a time), but tolerate holes.
                int skipped = e.getKey() - prev - 1;
                pos += half.get(prev) + gap + 1 + e.getValue() + skipped * (gap + 1);
            }
            out.put(e.getKey(), pos);
            prev = e.getKey();
        }
        return out;
    }

    private static RiftLayout.Passage passage(RiftLayout.Room a, RiftLayout.Room b, Side s) {
        return switch (s) {
            case EAST -> new RiftLayout.Passage(a.index(), b.index(), s, a.maxX() + 1, a.cz() - 1, b.minX() - 1, a.cz() + 1);
            case WEST -> new RiftLayout.Passage(a.index(), b.index(), s, b.maxX() + 1, a.cz() - 1, a.minX() - 1, a.cz() + 1);
            case SOUTH -> new RiftLayout.Passage(a.index(), b.index(), s, a.cx() - 1, a.maxZ() + 1, a.cx() + 1, b.minZ() - 1);
            case NORTH -> new RiftLayout.Passage(a.index(), b.index(), s, a.cx() - 1, b.maxZ() + 1, a.cx() + 1, a.minZ() - 1);
        };
    }
}
