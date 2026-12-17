package gg.resona.economy;

import gg.resona.economy.shop.ResetClock;
import gg.resona.economy.shop.StockLimit;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class StockResetTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final ResetClock clock = new ResetClock(SEOUL, 6, DayOfWeek.MONDAY);

    private static long at(int y, int mo, int d, int h, int mi) {
        return ZonedDateTime.of(y, mo, d, h, mi, 0, 0, SEOUL).toInstant().toEpochMilli();
    }

    @Test
    void dailyPeriodTurnsAtResetHour() {
        long before = at(2026, 3, 10, 5, 59);
        long after = at(2026, 3, 10, 6, 0);
        long evening = at(2026, 3, 10, 23, 0);
        long nextEarly = at(2026, 3, 11, 5, 0);
        assertNotEquals(clock.dailyPeriod(before), clock.dailyPeriod(after));
        assertEquals(clock.dailyPeriod(after), clock.dailyPeriod(evening));
        assertEquals(clock.dailyPeriod(after), clock.dailyPeriod(nextEarly), "before 06:00 still counts as the previous day");
    }

    @Test
    void weeklyPeriodTurnsOnMondayAtResetHour() {
        // 2026-03-09 is a Monday
        long sundayNight = at(2026, 3, 8, 22, 0);
        long mondayEarly = at(2026, 3, 9, 5, 30);
        long mondayReset = at(2026, 3, 9, 6, 0);
        long saturday = at(2026, 3, 14, 12, 0);
        assertEquals(clock.weeklyPeriod(sundayNight), clock.weeklyPeriod(mondayEarly));
        assertNotEquals(clock.weeklyPeriod(mondayEarly), clock.weeklyPeriod(mondayReset));
        assertEquals(clock.weeklyPeriod(mondayReset), clock.weeklyPeriod(saturday));
    }

    @Test
    void nextResetTimes() {
        long now = at(2026, 3, 10, 12, 0);
        assertEquals(at(2026, 3, 11, 6, 0), clock.nextReset(StockLimit.Period.DAILY, now));
        assertEquals(at(2026, 3, 16, 6, 0), clock.nextReset(StockLimit.Period.WEEKLY, now));
        assertEquals(Long.MAX_VALUE, clock.nextReset(StockLimit.Period.LIFETIME, now));
        long early = at(2026, 3, 10, 3, 0);
        assertEquals(at(2026, 3, 10, 6, 0), clock.nextReset(StockLimit.Period.DAILY, early));
        long mondayEarly = at(2026, 3, 9, 5, 0);
        assertEquals(at(2026, 3, 9, 6, 0), clock.nextReset(StockLimit.Period.WEEKLY, mondayEarly));
    }

    @Test
    void lifetimePeriodIsConstant() {
        assertEquals(ResetClock.LIFETIME, clock.period(StockLimit.Period.LIFETIME, at(2020, 1, 1, 0, 0)));
        assertEquals(ResetClock.LIFETIME, clock.period(StockLimit.Period.LIFETIME, at(2030, 1, 1, 0, 0)));
    }

    @Test
    void remainingResetsWithNewPeriod() {
        StockLimit limit = new StockLimit(5, StockLimit.Period.DAILY);
        assertEquals(5, limit.remaining(100, 0, 0));
        assertEquals(2, limit.remaining(100, 100, 3));
        assertEquals(0, limit.remaining(100, 100, 9));
        assertEquals(5, limit.remaining(101, 100, 5), "an older counter does not count");
        assertEquals(4, limit.after(100, 100, 3, 1));
        assertEquals(2, limit.after(101, 100, 5, 2), "a new period starts from zero");
        assertEquals(5, limit.remaining(100, 100, -3), "negative stored counts are ignored");
    }
}
