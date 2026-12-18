package gg.resona.progression.season;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Season calendar math: weeks since the season start and the weekly objective rotation. Pure. */
public final class SeasonClock {

    public static final long WEEK_MILLIS = Duration.ofDays(7).toMillis();

    private SeasonClock() {
    }

    public static boolean active(long now, long start, long end) {
        return now >= start && now < end;
    }

    /** Week index (0 = first week) of {@code now}; -1 before the start. */
    public static int week(long now, long start) {
        if (now < start) return -1;
        return (int) ((now - start) / WEEK_MILLIS);
    }

    /** Number of weeks the season spans (a trailing partial week counts). */
    public static int weeks(long start, long end) {
        if (end <= start) return 0;
        return (int) ((end - start + WEEK_MILLIS - 1) / WEEK_MILLIS);
    }

    /** Start of week {@code w}. */
    public static long weekStart(long start, int w) {
        return start + (long) w * WEEK_MILLIS;
    }

    /** End (exclusive) of week {@code w}, never after the season end. */
    public static long weekEnd(long start, long end, int w) {
        return Math.min(end, weekStart(start, w + 1));
    }

    /**
     * The objectives of week {@code w}: the pool is shuffled once with a seed from the season id, then weeks walk
     * through that order {@code perWeek} at a time, wrapping around. Every objective appears once before any repeats,
     * and no objective shows twice in one week (when the pool is at least {@code perWeek} long).
     */
    public static <T> List<T> rotation(List<T> pool, int perWeek, int w, String seasonId) {
        List<T> out = new ArrayList<>();
        if (pool.isEmpty() || perWeek <= 0 || w < 0) return out;
        List<T> order = new ArrayList<>(pool);
        SplittableRandom rng = new SplittableRandom(seed(seasonId));
        for (int i = order.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            T t = order.get(i);
            order.set(i, order.get(j));
            order.set(j, t);
        }
        int n = Math.min(perWeek, order.size());
        long base = (long) w * n;
        for (int i = 0; i < n; i++) out.add(order.get((int) ((base + i) % order.size())));
        return out;
    }

    /** Stable 64-bit seed of a string (FNV-1a), independent of {@link String#hashCode}. */
    static long seed(String s) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x100000001b3L;
        }
        return h;
    }

    /** Track tier reached with {@code points} (0..maxTier). */
    public static int tier(long points, int pointsPerTier, int maxTier) {
        if (pointsPerTier <= 0) return 0;
        return (int) Math.min(maxTier, Math.max(0, points) / pointsPerTier);
    }

    public static long remaining(long now, long end) {
        return Math.max(0, end - now);
    }

    public static Instant instant(long millis) {
        return Instant.ofEpochMilli(millis);
    }

    /** Epoch millis of {@code date} at {@code hour}:00 in {@code zone}. */
    public static long instant(LocalDate date, ZoneId zone, int hour) {
        return date.atTime(Math.clamp(hour, 0, 23), 0).atZone(zone).toInstant().toEpochMilli();
    }
}
