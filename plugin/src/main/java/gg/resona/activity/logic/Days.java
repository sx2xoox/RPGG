package gg.resona.activity.logic;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;

/** Day, week and arena season keys in the server time zone. Pure. */
public final class Days {

    private Days() {
    }

    public static String day(long millis, ZoneId zone) {
        return LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone).toString();
    }

    public static String week(long millis, ZoneId zone) {
        LocalDate d = LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone);
        return d.get(IsoFields.WEEK_BASED_YEAR) + "-W" + String.format("%02d", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
    }

    /** Arena season = calendar month, e.g. {@code 2026-12}. */
    public static String season(long millis, ZoneId zone) {
        LocalDate d = LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone);
        return d.getYear() + "-" + String.format("%02d", d.getMonthValue());
    }
}
