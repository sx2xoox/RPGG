package gg.resona.progression;

import gg.resona.progression.reputation.RankTable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RankTableTest {

    private static final RankTable T = new RankTable(new int[]{0, 300, 1200, 3000, 6500, 12000, 21000, 35000}, -3000);

    @Test
    void ranksFollowThresholds() {
        assertEquals(8, T.ranks());
        assertEquals(0, T.rank(-1), "below the first threshold: distrusted");
        assertEquals(1, T.rank(0));
        assertEquals(1, T.rank(299));
        assertEquals(2, T.rank(300));
        assertEquals(7, T.rank(34999));
        assertEquals(8, T.rank(35000));
    }

    @Test
    void clampKeepsFloorAndCeiling() {
        assertEquals(-3000, T.clamp(-99999));
        assertEquals(35000, T.clamp(Long.MAX_VALUE));
        assertEquals(500, T.clamp(500));
    }

    @Test
    void toNextAndProgress() {
        assertEquals(300, T.toNext(0));
        assertEquals(1, T.toNext(299));
        assertEquals(0, T.toNext(35000));
        assertEquals(0.5, T.progress(750), 1e-9, "(750-300)/(1200-300)");
        assertEquals(1.0, T.progress(35000), 1e-9);
        assertEquals(0.5, T.progress(-1500), 1e-9, "distrusted band runs floor..first threshold");
    }

    @Test
    void thresholdOfRank() {
        assertEquals(-3000, T.threshold(0));
        assertEquals(0, T.threshold(1));
        assertEquals(1200, T.threshold(3));
        assertEquals(35000, T.threshold(8));
    }

    @Test
    void rejectsBadTables() {
        assertThrows(IllegalArgumentException.class, () -> new RankTable(new int[]{0, 0}, 0));
        assertThrows(IllegalArgumentException.class, () -> new RankTable(new int[]{}, 0));
        assertThrows(IllegalArgumentException.class, () -> new RankTable(new int[]{0, 10}, 5));
    }
}
