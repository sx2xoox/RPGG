package gg.resona.quest;

import gg.resona.quest.logic.ResetSchedule;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResetScheduleTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final ResetSchedule S = ResetSchedule.DEFAULT;

    private static long at(int year, int month, int day, int hour, int minute) {
        return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, SEOUL).toInstant().toEpochMilli();
    }

    private static ZonedDateTime seoul(long millis) {
        return Instant.ofEpochMilli(millis).atZone(SEOUL);
    }

    @Test
    void defaultIsSeoulSixAmMonday() {
        assertEquals(SEOUL, S.zone());
        assertEquals(LocalTime.of(6, 0), S.time());
        assertEquals(DayOfWeek.MONDAY, S.weeklyDay());
    }

    @Test
    void dayBeforeSixBelongsToThePreviousPeriod() {
        long before = at(2026, 3, 11, 5, 59);
        long after = at(2026, 3, 11, 6, 0);
        assertEquals(LocalDate.of(2026, 3, 10).toEpochDay(), S.dailyPeriod(before));
        assertEquals(LocalDate.of(2026, 3, 11).toEpochDay(), S.dailyPeriod(after));
        assertEquals(S.dailyPeriod(after), S.dailyPeriod(at(2026, 3, 12, 5, 59)));
    }

    @Test
    void periodStartsAtSixSeoulTime() {
        long now = at(2026, 3, 11, 14, 30);
        assertEquals(at(2026, 3, 11, 6, 0), S.dailyStart(now));
        assertEquals(at(2026, 3, 12, 6, 0), S.nextDaily(now));
        assertEquals(at(2026, 3, 11, 6, 0), S.nextDaily(at(2026, 3, 11, 5, 0)));
        // 06:00 Seoul is 21:00 UTC the day before.
        ZonedDateTime utc = Instant.ofEpochMilli(S.dailyStart(now)).atZone(ZoneId.of("UTC"));
        assertEquals(21, utc.getHour());
        assertEquals(10, utc.getDayOfMonth());
    }

    @Test
    void nextResetIsStrictlyLater() {
        long reset = at(2026, 3, 11, 6, 0);
        assertEquals(at(2026, 3, 12, 6, 0), S.nextDaily(reset));
        assertTrue(S.nextDaily(reset - 1) == reset);
    }

    @Test
    void weekStartsMondaySix() {
        // 2026-03-16 is a Monday.
        long sundayNight = at(2026, 3, 15, 23, 0);
        long mondayEarly = at(2026, 3, 16, 5, 59);
        long mondayReset = at(2026, 3, 16, 6, 0);
        assertEquals(at(2026, 3, 9, 6, 0), S.weeklyStart(sundayNight));
        assertEquals(at(2026, 3, 9, 6, 0), S.weeklyStart(mondayEarly));
        assertEquals(mondayReset, S.weeklyStart(mondayReset));
        assertEquals(mondayReset, S.nextWeekly(sundayNight));
        assertEquals(at(2026, 3, 23, 6, 0), S.nextWeekly(mondayReset));
        assertEquals(DayOfWeek.MONDAY, seoul(S.weeklyStart(at(2026, 3, 19, 12, 0))).getDayOfWeek());
    }

    @Test
    void periodsAgreeAcrossYearEnd() {
        long newYear = at(2027, 1, 1, 3, 0);
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), S.dailyPeriod(newYear));
        // 2026-12-28 is a Monday.
        assertEquals(LocalDate.of(2026, 12, 28).toEpochDay(), S.weeklyPeriod(newYear));
    }

    @Test
    void customScheduleIsHonoured() {
        ResetSchedule s = new ResetSchedule(ZoneId.of("UTC"), LocalTime.MIDNIGHT, DayOfWeek.THURSDAY);
        long t = ZonedDateTime.of(2026, 3, 11, 0, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli();
        assertEquals(LocalDate.of(2026, 3, 11).toEpochDay(), s.dailyPeriod(t));
        assertEquals(LocalDate.of(2026, 3, 5).toEpochDay(), s.weeklyPeriod(t));
    }
}
