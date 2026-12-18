package gg.resona.ui.join;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResetClockTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private static long at(int y, int mo, int d, int h, int mi, ZoneId z) {
        return ZonedDateTime.of(y, mo, d, h, mi, 0, 0, z).toInstant().toEpochMilli();
    }

    @Test
    void lastAndNextAroundTheResetTime() {
        ResetClock c = ResetClock.DEFAULT;
        long before = at(2026, 3, 10, 5, 59, SEOUL);
        long after = at(2026, 3, 10, 6, 1, SEOUL);
        assertEquals(at(2026, 3, 9, 6, 0, SEOUL), c.lastReset(before));
        assertEquals(at(2026, 3, 10, 6, 0, SEOUL), c.nextReset(before));
        assertEquals(at(2026, 3, 10, 6, 0, SEOUL), c.lastReset(after));
        assertEquals(at(2026, 3, 11, 6, 0, SEOUL), c.nextReset(after));
        long exact = at(2026, 3, 10, 6, 0, SEOUL);
        assertEquals(exact, c.lastReset(exact));
        assertEquals(at(2026, 3, 11, 6, 0, SEOUL), c.nextReset(exact), "next is strictly after");
    }

    @Test
    void resetSinceLastSeen() {
        ResetClock c = ResetClock.DEFAULT;
        long seen = at(2026, 3, 10, 5, 0, SEOUL);
        assertTrue(c.resetSince(seen, at(2026, 3, 10, 7, 0, SEOUL)));
        assertFalse(c.resetSince(seen, at(2026, 3, 10, 5, 30, SEOUL)));
        assertFalse(c.resetSince(0, at(2026, 3, 10, 7, 0, SEOUL)), "first visit is not a return");
    }

    @Test
    void daylightSavingGapUsesTheNextValidInstant() {
        ResetClock c = new ResetClock(ZoneId.of("America/New_York"), LocalTime.of(2, 30));
        // 2026-03-08 02:30 does not exist in New York (clocks jump 02:00 -> 03:00)
        long now = at(2026, 3, 8, 12, 0, ZoneId.of("America/New_York"));
        long last = c.lastReset(now);
        assertEquals(ZonedDateTime.of(2026, 3, 8, 2, 30, 0, 0, ZoneId.of("America/New_York")).toInstant().toEpochMilli(), last);
        assertTrue(last <= now);
    }

    @Test
    void parseFallsBackOnBadInput() {
        assertEquals(ResetClock.DEFAULT, ResetClock.parse("Not/AZone", "25:99"));
        ResetClock c = ResetClock.parse("UTC", "04:15");
        assertEquals(ZoneId.of("UTC"), c.zone());
        assertEquals(LocalTime.of(4, 15), c.time());
    }
}
