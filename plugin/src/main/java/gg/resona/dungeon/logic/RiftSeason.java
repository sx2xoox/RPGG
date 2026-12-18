package gg.resona.dungeon.logic;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

/**
 * Weekly rift season. Season 1 began at the first weekly reset on or after 2026-01-01; every reset after that starts
 * the next one. The index drives the weekly modifiers and the leaderboard.
 */
public record RiftSeason(int index, long startMillis, long endMillis) {

    static final LocalDate EPOCH = LocalDate.of(2026, 1, 1);

    public static RiftSeason at(long millis, ZoneId zone, DayOfWeek day, LocalTime time) {
        ZonedDateTime now = Instant.ofEpochMilli(millis).atZone(zone);
        ZonedDateTime reset = now.with(TemporalAdjusters.previousOrSame(day)).with(time);
        if (reset.isAfter(now)) reset = reset.minusWeeks(1);
        ZonedDateTime first = EPOCH.atTime(time).atZone(zone).with(TemporalAdjusters.nextOrSame(day));
        int index = reset.isBefore(first) ? 0 : (int) ChronoUnit.WEEKS.between(first.toLocalDate(), reset.toLocalDate()) + 1;
        return new RiftSeason(index, reset.toInstant().toEpochMilli(), reset.plusWeeks(1).toInstant().toEpochMilli());
    }

    public long remainingMillis(long now) {
        return Math.max(0, endMillis - now);
    }
}
