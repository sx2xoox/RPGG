package gg.resona.progression;

import gg.resona.progression.season.SeasonClock;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class SeasonClockTest {

    private static final long W = SeasonClock.WEEK_MILLIS;

    @Test
    void weekIndex() {
        long start = 1_000_000L;
        assertEquals(-1, SeasonClock.week(start - 1, start));
        assertEquals(0, SeasonClock.week(start, start));
        assertEquals(0, SeasonClock.week(start + W - 1, start));
        assertEquals(1, SeasonClock.week(start + W, start));
        assertEquals(12, SeasonClock.week(start + 12 * W + 5, start));
        assertEquals(13, SeasonClock.weeks(start, start + 12 * W + 1), "partial last week counts");
        assertEquals(start + 3 * W, SeasonClock.weekStart(start, 3));
        assertEquals(start + 5, SeasonClock.weekEnd(start, start + 5, 0), "clipped to the season end");
    }

    @Test
    void activeWindowIsHalfOpen() {
        assertTrue(SeasonClock.active(10, 10, 20));
        assertTrue(SeasonClock.active(19, 10, 20));
        assertFalse(SeasonClock.active(20, 10, 20));
        assertFalse(SeasonClock.active(9, 10, 20));
    }

    @Test
    void rotationIsDeterministicAndCoversThePoolBeforeRepeating() {
        List<Integer> pool = IntStream.range(0, 12).boxed().toList();
        assertEquals(SeasonClock.rotation(pool, 4, 2, "s1"), SeasonClock.rotation(pool, 4, 2, "s1"));
        Set<Integer> seen = new HashSet<>();
        for (int w = 0; w < 3; w++) {
            List<Integer> week = SeasonClock.rotation(pool, 4, w, "s1");
            assertEquals(4, week.size());
            assertEquals(4, Set.copyOf(week).size(), "no duplicate within a week");
            for (int i : week) assertTrue(seen.add(i), "objective " + i + " repeated before the pool was used up");
        }
        assertEquals(12, seen.size());
        assertEquals(SeasonClock.rotation(pool, 4, 0, "s1"), SeasonClock.rotation(pool, 4, 3, "s1"), "wraps after the pool");
        assertNotEquals(SeasonClock.rotation(pool, 12, 0, "s1"), SeasonClock.rotation(pool, 12, 0, "s2"), "seasons shuffle differently");
    }

    @Test
    void rotationEdgeCases() {
        assertTrue(SeasonClock.rotation(List.of(), 3, 0, "s").isEmpty());
        assertTrue(SeasonClock.rotation(List.of(1, 2), 3, -1, "s").isEmpty());
        assertEquals(2, SeasonClock.rotation(List.of(1, 2), 5, 7, "s").size(), "never more than the pool");
    }

    @Test
    void trackTier() {
        assertEquals(0, SeasonClock.tier(999, 1000, 50));
        assertEquals(1, SeasonClock.tier(1000, 1000, 50));
        assertEquals(50, SeasonClock.tier(10_000_000, 1000, 50));
        assertEquals(0, SeasonClock.tier(-5, 1000, 50));
        assertEquals(0, SeasonClock.tier(5000, 0, 50));
    }
}
