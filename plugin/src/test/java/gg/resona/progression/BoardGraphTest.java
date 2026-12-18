package gg.resona.progression;

import gg.resona.progression.paragon.BoardGraph;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BoardGraphTest {

    /**
     * <pre>
     *   x: 0 1 2 3
     * y0:  S a b .
     * y1:  . c . e
     * y2:  . d . .
     * </pre>
     * e is isolated (no orthogonal neighbour).
     */
    private static BoardGraph graph() {
        Map<String, int[]> pos = new LinkedHashMap<>();
        pos.put("S", new int[]{0, 0});
        pos.put("a", new int[]{1, 0});
        pos.put("b", new int[]{2, 0});
        pos.put("c", new int[]{1, 1});
        pos.put("d", new int[]{1, 2});
        pos.put("e", new int[]{3, 1});
        Map<String, Integer> ranks = new HashMap<>(Map.of("S", 0, "a", 3, "b", 1, "c", 2, "d", 1, "e", 1));
        return new BoardGraph("S", pos, ranks);
    }

    @Test
    void neighboursAreOrthogonal() {
        BoardGraph g = graph();
        assertEquals(Set.of("S", "b", "c"), Set.copyOf(g.neighbours("a")));
        assertEquals(Set.of("a"), Set.copyOf(g.neighbours("S")));
        assertTrue(g.neighbours("e").isEmpty());
    }

    @Test
    void contentConnectivityFindsIsolatedNodes() {
        assertEquals(Set.of("e"), graph().unreachable());
    }

    @Test
    void allocationNeedsALitNeighbour() {
        BoardGraph g = graph();
        Map<String, Integer> alloc = new HashMap<>();
        assertEquals(BoardGraph.AllocateResult.OK, g.canAllocate(alloc, "a"));
        assertEquals(BoardGraph.AllocateResult.NOT_CONNECTED, g.canAllocate(alloc, "c"));
        assertEquals(BoardGraph.AllocateResult.START, g.canAllocate(alloc, "S"));
        assertEquals(BoardGraph.AllocateResult.UNKNOWN, g.canAllocate(alloc, "zz"));
        alloc.put("a", 1);
        assertEquals(BoardGraph.AllocateResult.OK, g.canAllocate(alloc, "c"));
        assertEquals(BoardGraph.AllocateResult.OK, g.canAllocate(alloc, "a"), "rank 2 of 3");
        alloc.put("a", 3);
        assertEquals(BoardGraph.AllocateResult.MAXED, g.canAllocate(alloc, "a"));
    }

    @Test
    void refundThatWouldDisconnectIsBlocked() {
        BoardGraph g = graph();
        Map<String, Integer> alloc = new HashMap<>(Map.of("a", 1, "c", 2, "d", 1));
        assertEquals(BoardGraph.RefundResult.WOULD_DISCONNECT, g.canRefund(alloc, "a"), "c and d hang off a");
        assertEquals(BoardGraph.RefundResult.OK, g.canRefund(alloc, "c"), "c has 2 ranks: dropping one keeps it lit");
        alloc.put("c", 1);
        assertEquals(BoardGraph.RefundResult.WOULD_DISCONNECT, g.canRefund(alloc, "c"), "d hangs off c");
        assertEquals(BoardGraph.RefundResult.OK, g.canRefund(alloc, "d"), "leaf");
        assertEquals(BoardGraph.RefundResult.EMPTY, g.canRefund(alloc, "b"));
        assertEquals(BoardGraph.RefundResult.UNKNOWN, g.canRefund(alloc, "S"));
    }

    @Test
    void refundWithAlternativePathIsAllowed() {
        // ring: S-a-b / S-c(below S)... build a 2x2 square so every node has two paths
        Map<String, int[]> pos = new LinkedHashMap<>();
        pos.put("S", new int[]{0, 0});
        pos.put("a", new int[]{1, 0});
        pos.put("c", new int[]{0, 1});
        pos.put("d", new int[]{1, 1});
        BoardGraph g = new BoardGraph("S", pos, Map.of("S", 0, "a", 1, "c", 1, "d", 1));
        Map<String, Integer> alloc = new HashMap<>(Map.of("a", 1, "c", 1, "d", 1));
        assertEquals(BoardGraph.RefundResult.OK, g.canRefund(alloc, "a"), "d still reaches S through c");
        alloc.remove("a");
        assertEquals(BoardGraph.RefundResult.WOULD_DISCONNECT, g.canRefund(alloc, "c"));
    }

    @Test
    void sanitizeDropsUnknownClampsAndCutsOrphans() {
        BoardGraph g = graph();
        Map<String, Integer> stored = new LinkedHashMap<>();
        stored.put("a", 9);       // clamped to 3
        stored.put("zz", 2);      // unknown
        stored.put("S", 1);       // start is never stored
        stored.put("d", 1);       // orphan: c is not lit
        stored.put("b", 0);       // empty
        Map<String, Integer> clean = g.sanitize(stored);
        assertEquals(Map.of("a", 3), clean);
        assertEquals(3, BoardGraph.spent(clean));
        assertTrue(g.sanitize(null).isEmpty());
    }

    @Test
    void disconnectedListsOnlyCutNodes() {
        BoardGraph g = graph();
        assertEquals(Set.of("d"), g.disconnected(Map.of("a", 1, "d", 1)));
        assertTrue(g.disconnected(Map.of("a", 1, "c", 1, "d", 1)).isEmpty());
    }
}
