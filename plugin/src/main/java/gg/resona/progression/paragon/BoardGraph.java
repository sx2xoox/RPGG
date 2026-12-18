package gg.resona.progression.paragon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure adjacency logic of one board. Nodes are linked to their orthogonal neighbours on the grid. A node can take its
 * first point only when it touches the start node or a node that already has points; a node can lose its last point
 * only when every other lit node still reaches the start through lit nodes. Allocation maps hold node id → rank
 * (ranks ≥ 1; the start node is never in the map and always counts as lit).
 */
public final class BoardGraph {

    private final String start;
    private final Map<String, List<String>> neighbours;
    private final Map<String, Integer> maxRanks;

    /**
     * @param positions node id → {x, y}
     * @param maxRanks  node id → maximum rank (0 for the start node)
     */
    public BoardGraph(String start, Map<String, int[]> positions, Map<String, Integer> maxRanks) {
        this.start = start;
        this.maxRanks = Map.copyOf(maxRanks);
        Map<String, String> byCell = new HashMap<>();
        for (Map.Entry<String, int[]> e : positions.entrySet()) byCell.put(e.getValue()[0] + "," + e.getValue()[1], e.getKey());
        Map<String, List<String>> nb = new HashMap<>();
        for (Map.Entry<String, int[]> e : positions.entrySet()) {
            int x = e.getValue()[0], y = e.getValue()[1];
            List<String> list = new ArrayList<>(4);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                String other = byCell.get((x + d[0]) + "," + (y + d[1]));
                if (other != null) list.add(other);
            }
            nb.put(e.getKey(), List.copyOf(list));
        }
        this.neighbours = Collections.unmodifiableMap(nb);
    }

    public String start() {
        return start;
    }

    public boolean contains(String node) {
        return neighbours.containsKey(node);
    }

    public List<String> neighbours(String node) {
        return neighbours.getOrDefault(node, List.of());
    }

    public int maxRank(String node) {
        return maxRanks.getOrDefault(node, 0);
    }

    /** Nodes that cannot be reached from the start through the board's links (content check). */
    public Set<String> unreachable() {
        Set<String> seen = flood(Set.copyOf(neighbours.keySet()));
        Set<String> out = new HashSet<>(neighbours.keySet());
        out.removeAll(seen);
        return out;
    }

    private boolean lit(Map<String, Integer> alloc, String node) {
        return node.equals(start) || alloc.getOrDefault(node, 0) > 0;
    }

    /** Whether the node has a lit neighbour (or is next to the start). */
    public boolean touchesLit(Map<String, Integer> alloc, String node) {
        for (String n : neighbours(node)) if (lit(alloc, n)) return true;
        return false;
    }

    public enum AllocateResult { OK, UNKNOWN, START, MAXED, NOT_CONNECTED }

    public AllocateResult canAllocate(Map<String, Integer> alloc, String node) {
        if (!contains(node)) return AllocateResult.UNKNOWN;
        if (node.equals(start) || maxRank(node) <= 0) return AllocateResult.START;
        int rank = alloc.getOrDefault(node, 0);
        if (rank >= maxRank(node)) return AllocateResult.MAXED;
        if (rank == 0 && !touchesLit(alloc, node)) return AllocateResult.NOT_CONNECTED;
        return AllocateResult.OK;
    }

    public enum RefundResult { OK, UNKNOWN, EMPTY, WOULD_DISCONNECT }

    public RefundResult canRefund(Map<String, Integer> alloc, String node) {
        if (!contains(node) || node.equals(start)) return RefundResult.UNKNOWN;
        int rank = alloc.getOrDefault(node, 0);
        if (rank <= 0) return RefundResult.EMPTY;
        if (rank > 1) return RefundResult.OK;
        Map<String, Integer> after = new HashMap<>(alloc);
        after.remove(node);
        return disconnected(after).isEmpty() ? RefundResult.OK : RefundResult.WOULD_DISCONNECT;
    }

    /** Lit nodes of the allocation that no longer reach the start through lit nodes. */
    public Set<String> disconnected(Map<String, Integer> alloc) {
        Set<String> litSet = new HashSet<>();
        for (Map.Entry<String, Integer> e : alloc.entrySet()) if (e.getValue() > 0) litSet.add(e.getKey());
        Set<String> seen = flood(litSet);
        Set<String> out = new HashSet<>(litSet);
        out.removeAll(seen);
        return out;
    }

    /** Breadth-first from the start through {@code allowed} nodes (the start itself is always included). */
    private Set<String> flood(Set<String> allowed) {
        Set<String> seen = new HashSet<>();
        if (!neighbours.containsKey(start)) return seen;
        Deque<String> q = new ArrayDeque<>();
        q.add(start);
        seen.add(start);
        while (!q.isEmpty()) {
            String cur = q.poll();
            for (String n : neighbours(cur)) {
                if (!seen.contains(n) && allowed.contains(n)) {
                    seen.add(n);
                    q.add(n);
                }
            }
        }
        return seen;
    }

    /**
     * Repairs a stored allocation against the current board: drops unknown nodes and the start, clamps ranks to the
     * node maximum, then drops nodes cut off from the start. Returns the cleaned copy (insertion order kept).
     */
    public Map<String, Integer> sanitize(Map<String, Integer> alloc) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (alloc == null) return out;
        for (Map.Entry<String, Integer> e : alloc.entrySet()) {
            String id = e.getKey();
            if (id == null || !contains(id) || id.equals(start)) continue;
            int r = e.getValue() == null ? 0 : Math.min(e.getValue(), maxRank(id));
            if (r > 0) out.put(id, r);
        }
        for (String cut : disconnected(out)) out.remove(cut);
        return out;
    }

    public static int spent(Map<String, Integer> alloc) {
        int n = 0;
        if (alloc != null) for (int r : alloc.values()) n += Math.max(0, r);
        return n;
    }
}
