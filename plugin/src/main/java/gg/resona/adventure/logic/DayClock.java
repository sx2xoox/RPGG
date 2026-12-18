package gg.resona.adventure.logic;

import java.time.Instant;
import java.time.ZoneId;

/** Day numbers for daily limits (server time zone, reset at midnight). Pure. */
public final class DayClock {

    private DayClock() {
    }

    public static long day(long epochMillis, ZoneId zone) {
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toEpochDay();
    }
}
