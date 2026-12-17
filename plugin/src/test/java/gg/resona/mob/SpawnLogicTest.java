package gg.resona.mob;

import gg.resona.mob.logic.RespawnSlots;
import gg.resona.mob.logic.RingLayout;
import gg.resona.mob.logic.SpawnBudget;
import gg.resona.mob.logic.SpawnRules;
import gg.resona.mob.model.TimeWindow;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Spawn budget, respawn slots, visibility rules and the ring layout. */
class SpawnLogicTest {

    @Test
    void groupAllowanceRespectsEveryCap() {
        // 20 cap, 12 alive, 3 slots cooling → 5 open, but only 4 left this cycle.
        assertEquals(4, SpawnBudget.groupAllowance(20, 12, 3, 100, 1500, 4));
        assertEquals(5, SpawnBudget.groupAllowance(20, 12, 3, 100, 1500, 24));
        // Global cap nearly reached.
        assertEquals(2, SpawnBudget.groupAllowance(20, 0, 0, 1498, 1500, 24));
        // Over the cap after a reload that lowered max_alive: never negative.
        assertEquals(0, SpawnBudget.groupAllowance(5, 9, 0, 10, 1500, 24));
        assertEquals(0, SpawnBudget.groupAllowance(20, 0, 0, 1600, 1500, 24));
    }

    @Test
    void perPlayerAndChunkCaps() {
        assertEquals(4, SpawnBudget.nearPlayerAllowance(6, 2));
        assertEquals(0, SpawnBudget.nearPlayerAllowance(6, 9));
        assertTrue(SpawnBudget.chunkHasRoom(7, 8));
        assertFalse(SpawnBudget.chunkHasRoom(8, 8));
    }

    @Test
    void respawnSlotsReopenInOrder() {
        RespawnSlots slots = new RespawnSlots();
        slots.block(0, 100);
        slots.block(10, 100);
        slots.block(20, 0); // no delay: nothing to block
        assertEquals(2, slots.cooling(50));
        assertEquals(1, slots.cooling(100));
        assertEquals(0, slots.cooling(110));
        // A shorter delay after a reload still reopens on time.
        slots.block(200, 600);
        slots.block(210, 30);
        assertEquals(1, slots.cooling(240));
        assertEquals(0, slots.cooling(800));
    }

    private static final double COS70 = Math.cos(Math.toRadians(70));

    @Test
    void neverSpawnsCloseOrInView() {
        // Player at origin looking toward +X.
        List<SpawnRules.Viewer> viewers = List.of(new SpawnRules.Viewer(0, 64, 0, 1, 0, 0));
        assertFalse(SpawnRules.acceptable(10, 64, 0, viewers, 24, 36, COS70, false), "too close");
        assertFalse(SpawnRules.acceptable(30, 64, 0, viewers, 24, 36, COS70, false), "in front, in view");
        assertTrue(SpawnRules.acceptable(-30, 64, 0, viewers, 24, 36, COS70, false), "behind");
        assertTrue(SpawnRules.acceptable(40, 64, 0, viewers, 24, 36, COS70, false), "in front but beyond view distance");
        assertTrue(SpawnRules.acceptable(0, 64, 30, viewers, 24, 36, COS70, false), "to the side, outside the cone");
        assertTrue(SpawnRules.acceptable(30, 64, 0, viewers, 24, 36, COS70, true), "boss arena allows view");
        assertFalse(SpawnRules.acceptable(10, 64, 0, viewers, 24, 36, COS70, true), "but never too close");
    }

    @Test
    void everyViewerMustAgree() {
        List<SpawnRules.Viewer> viewers = List.of(new SpawnRules.Viewer(0, 64, 0, 1, 0, 0),
                new SpawnRules.Viewer(-60, 64, 0, 1, 0, 0));
        // Behind player 1 but right in front of player 2.
        assertFalse(SpawnRules.acceptable(-30, 64, 0, viewers, 24, 36, COS70, false));
    }

    @Test
    void ringLayoutLooksUpAndSamplesInsideRings() {
        RingLayout layout = new RingLayout(100, -50, RingLayout.sorted(List.of(
                new RingLayout.Ring("rustwood", 400, 800), new RingLayout.Ring("fields", 80, 400))));
        assertEquals("fields", layout.rings().getFirst().zone());
        assertEquals("fields", layout.zoneAt(100 + 80, -50));
        assertEquals("rustwood", layout.zoneAt(100, -50 + 400));
        assertEquals(null, layout.zoneAt(100, -50));
        assertEquals(null, layout.zoneAt(100 + 900, -50));
        SplittableRandom rng = new SplittableRandom(7);
        for (int i = 0; i < 2000; i++) {
            double[] p = layout.sample(layout.ring("rustwood"), rng);
            assertTrue(layout.contains("rustwood", p[0], p[1]), "sample " + p[0] + "," + p[1]);
        }
        assertFalse(layout.contains("unknown", 0, 0));
    }

    @Test
    void timeWindows() {
        assertTrue(TimeWindow.DAY.matches(1000));
        assertFalse(TimeWindow.DAY.matches(14000));
        assertTrue(TimeWindow.NIGHT.matches(13000));
        assertTrue(TimeWindow.NIGHT.matches(24000 * 3 + 20000));
        assertTrue(TimeWindow.ANY.matches(-5));
    }
}
