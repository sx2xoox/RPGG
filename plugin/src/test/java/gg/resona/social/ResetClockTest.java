package gg.resona.social;

import gg.resona.social.common.InviteBook;
import gg.resona.social.common.ResetClock;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResetClockTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final ResetClock clock = new ResetClock(SEOUL, 6, DayOfWeek.MONDAY);

    private static long at(int y, int m, int d, int h, int min) {
        return ZonedDateTime.of(y, m, d, h, min, 0, 0, SEOUL).toInstant().toEpochMilli();
    }

    @Test
    void dayRollsAtSixLocal() {
        assertEquals(clock.day(at(2026, 12, 17, 5, 59)), clock.day(at(2026, 12, 16, 7, 0)));
        assertNotEquals(clock.day(at(2026, 12, 17, 5, 59)), clock.day(at(2026, 12, 17, 6, 0)));
        assertEquals(at(2026, 12, 18, 6, 0), clock.nextDay(at(2026, 12, 17, 12, 0)));
    }

    @Test
    void weekRollsMondaySix() {
        // 2026-12-21 is a Monday
        int sunday = clock.week(at(2026, 12, 20, 23, 0));
        assertEquals(sunday, clock.week(at(2026, 12, 21, 5, 59)));
        assertNotEquals(sunday, clock.week(at(2026, 12, 21, 6, 0)));
        assertEquals(clock.week(at(2026, 12, 21, 6, 0)), clock.week(at(2026, 12, 27, 22, 0)));
        assertEquals(at(2026, 12, 21, 6, 0), clock.nextWeek(at(2026, 12, 17, 12, 0)));
    }

    @Test
    void inviteBook() {
        InviteBook<String, Integer> b = new InviteBook<>();
        assertTrue(b.put("a", "b", 1, 0, 1000));
        assertFalse(b.put("a", "b", 1, 500, 1000), "refresh");
        assertNotNull(b.peek("a", "b", 1400));
        assertEquals(1, b.to("b", 1400).size());
        assertNotNull(b.only("b", 1400));
        assertNull(b.take("a", "b", 1500), "expired at 1500");
        b.put("a", "c", 2, 0, 1000);
        b.put("d", "c", 3, 0, 1000);
        assertNull(b.only("c", 10), "ambiguous");
        b.forget("d");
        assertNotNull(b.only("c", 10));
        assertEquals(2, b.take("a", "c", 10).payload());
        b.put("x", "y", 9, 0, 10);
        assertEquals(1, b.purge(100).size());
        assertEquals(0, b.size());
    }
}
