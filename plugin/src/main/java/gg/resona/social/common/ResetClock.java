package gg.resona.social.common;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

/**
 * Daily and weekly periods of the social module (guild XP caps, bank withdrawal limits, weekly goals). A period is a
 * number that changes exactly at the reset moment: days roll over at {@code dailyHour} local time, weeks at
 * {@code dailyHour} on {@code weeklyDay}. Pure; unit-tested.
 */
public record ResetClock(ZoneId zone, int dailyHour, DayOfWeek weeklyDay) {

    public ResetClock {
        dailyHour = Math.clamp(dailyHour, 0, 23);
    }

    /** Epoch day of the reset-shifted local date containing {@code epochMillis}. */
    public int day(long epochMillis) {
        return (int) shifted(epochMillis).toEpochDay();
    }

    /** Epoch day of the most recent reset weekday (shifted), identifying the week. */
    public int week(long epochMillis) {
        return (int) shifted(epochMillis).with(TemporalAdjusters.previousOrSame(weeklyDay)).toEpochDay();
    }

    /** Epoch millis of the next daily reset after {@code epochMillis}. */
    public long nextDay(long epochMillis) {
        return at(shifted(epochMillis).plusDays(1));
    }

    /** Epoch millis of the next weekly reset after {@code epochMillis}. */
    public long nextWeek(long epochMillis) {
        return at(shifted(epochMillis).with(TemporalAdjusters.next(weeklyDay)));
    }

    private long at(LocalDate d) {
        ZonedDateTime z = d.atTime(dailyHour, 0).atZone(zone);
        return z.toInstant().toEpochMilli();
    }

    private LocalDate shifted(long epochMillis) {
        LocalDateTime local = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zone);
        return local.minus(dailyHour, ChronoUnit.HOURS).toLocalDate();
    }
}
