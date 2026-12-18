package gg.resona.ui.join;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Daily reset instants (bounty boards reset at a wall-clock time in a time zone, Asia/Seoul 06:00 by default; the
 * quest module's {@code reset.zone}/{@code reset.time}). Pure and DST-safe: the reset is the first instant at or after
 * the local time on each date.
 */
public record ResetClock(ZoneId zone, LocalTime time) {

    public static final ResetClock DEFAULT = new ResetClock(ZoneId.of("Asia/Seoul"), LocalTime.of(6, 0));

    /** Parses zone id and "HH:mm"; invalid input falls back to {@link #DEFAULT} parts. */
    public static ResetClock parse(String zone, String time) {
        ZoneId z;
        try {
            z = ZoneId.of(zone);
        } catch (Exception e) {
            z = DEFAULT.zone();
        }
        LocalTime t;
        try {
            t = LocalTime.parse(time);
        } catch (Exception e) {
            t = DEFAULT.time();
        }
        return new ResetClock(z, t);
    }

    private Instant at(LocalDate date) {
        return ZonedDateTime.of(date, time, zone).toInstant();
    }

    /** The most recent reset at or before {@code nowMillis}. */
    public long lastReset(long nowMillis) {
        Instant now = Instant.ofEpochMilli(nowMillis);
        LocalDate today = now.atZone(zone).toLocalDate();
        Instant r = at(today);
        if (r.isAfter(now)) r = at(today.minusDays(1));
        return r.toEpochMilli();
    }

    /** The next reset strictly after {@code nowMillis}. */
    public long nextReset(long nowMillis) {
        Instant now = Instant.ofEpochMilli(nowMillis);
        LocalDate today = now.atZone(zone).toLocalDate();
        Instant r = at(today);
        if (!r.isAfter(now)) r = at(today.plusDays(1));
        return r.toEpochMilli();
    }

    /** True when a reset happened after {@code thenMillis} and at or before {@code nowMillis}. */
    public boolean resetSince(long thenMillis, long nowMillis) {
        return thenMillis > 0 && lastReset(nowMillis) > thenMillis;
    }
}
