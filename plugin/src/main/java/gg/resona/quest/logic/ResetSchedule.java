package gg.resona.quest.logic;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * Daily and weekly reset times (default Asia/Seoul 06:00, weekly on Monday). A period is identified by the epoch
 * day of the date its reset happened on, so every server and every restart agrees on it.
 */
public record ResetSchedule(ZoneId zone, LocalTime time, DayOfWeek weeklyDay) {

    public static final ResetSchedule DEFAULT = new ResetSchedule(ZoneId.of("Asia/Seoul"), LocalTime.of(6, 0), DayOfWeek.MONDAY);

    private LocalDate resetDate(long epochMillis) {
        ZonedDateTime t = Instant.ofEpochMilli(epochMillis).atZone(zone);
        LocalDate d = t.toLocalDate();
        return t.toLocalTime().isBefore(time) ? d.minusDays(1) : d;
    }

    /** Daily period containing the instant. */
    public long dailyPeriod(long epochMillis) {
        return resetDate(epochMillis).toEpochDay();
    }

    /** Weekly period containing the instant (epoch day of the reset day that started it). */
    public long weeklyPeriod(long epochMillis) {
        return resetDate(epochMillis).with(TemporalAdjusters.previousOrSame(weeklyDay)).toEpochDay();
    }

    /** Epoch millis a period started at. */
    public long start(long period) {
        return LocalDate.ofEpochDay(period).atTime(time).atZone(zone).toInstant().toEpochMilli();
    }

    public long dailyStart(long epochMillis) {
        return start(dailyPeriod(epochMillis));
    }

    public long weeklyStart(long epochMillis) {
        return start(weeklyPeriod(epochMillis));
    }

    /** Next daily reset strictly after the instant. */
    public long nextDaily(long epochMillis) {
        return start(dailyPeriod(epochMillis) + 1);
    }

    /** Next weekly reset strictly after the instant. */
    public long nextWeekly(long epochMillis) {
        return start(weeklyPeriod(epochMillis) + 7);
    }
}
