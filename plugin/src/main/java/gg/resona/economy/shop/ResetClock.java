package gg.resona.economy.shop;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

/**
 * Purchase-limit periods. A period is identified by a number that changes exactly at the reset moment:
 * daily periods roll over at {@code dailyHour} local time, weekly ones at {@code dailyHour} on {@code weeklyDay}.
 * Daylight-saving shifts are handled by working in local dates.
 */
public record ResetClock(ZoneId zone, int dailyHour, DayOfWeek weeklyDay) {

    /** Lifetime limits never reset. */
    public static final long LIFETIME = 0;

    /** Day number (local date of the reset-shifted clock) of the period containing {@code epochMillis}. */
    public long dailyPeriod(long epochMillis) {
        return shiftedDate(epochMillis).toEpochDay();
    }

    /** Week number: the shifted local date of the most recent {@code weeklyDay}, as an epoch day. */
    public long weeklyPeriod(long epochMillis) {
        LocalDate d = shiftedDate(epochMillis);
        return d.with(TemporalAdjusters.previousOrSame(weeklyDay)).toEpochDay();
    }

    public long period(StockLimit.Period p, long epochMillis) {
        return switch (p) {
            case DAILY -> dailyPeriod(epochMillis);
            case WEEKLY -> weeklyPeriod(epochMillis);
            case LIFETIME -> LIFETIME;
        };
    }

    /** Epoch millis of the next reset for the period kind (Long.MAX_VALUE for lifetime). */
    public long nextReset(StockLimit.Period p, long epochMillis) {
        if (p == StockLimit.Period.LIFETIME) return Long.MAX_VALUE;
        LocalDate d = shiftedDate(epochMillis);
        LocalDate next = p == StockLimit.Period.DAILY ? d.plusDays(1) : d.with(TemporalAdjusters.next(weeklyDay));
        ZonedDateTime at = next.atTime(dailyHour, 0).atZone(zone);
        return at.toInstant().toEpochMilli();
    }

    private LocalDate shiftedDate(long epochMillis) {
        LocalDateTime local = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), zone);
        return local.minus(dailyHour, ChronoUnit.HOURS).toLocalDate();
    }
}
