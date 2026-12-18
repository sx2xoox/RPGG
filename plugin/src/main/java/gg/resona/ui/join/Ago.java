package gg.resona.ui.join;

/**
 * "How long ago" buckets for the welcome panel: lang key suffix and count. Pure.
 * {@code moments} (&lt; 1 min), {@code minutes}, {@code hours}, {@code days}, {@code months} (30 days), {@code long} (a year+).
 */
public record Ago(String unit, long count) {

    private static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;

    public static Ago of(long elapsedMillis) {
        long e = Math.max(0, elapsedMillis);
        if (e < MIN) return new Ago("moments", 0);
        if (e < HOUR) return new Ago("minutes", e / MIN);
        if (e < DAY) return new Ago("hours", e / HOUR);
        if (e < 30 * DAY) return new Ago("days", e / DAY);
        if (e < 365 * DAY) return new Ago("months", e / (30 * DAY));
        return new Ago("long", e / (365 * DAY));
    }
}
