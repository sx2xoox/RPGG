package gg.resona.mob.logic;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/** World boss scheduling and scaling (pure). */
public final class WorldBossMath {
    private WorldBossMath() {
    }

    /** Health multiplier for {@code participants} players: {@code min(cap, 1 + perExtra × (n − 1))}. */
    public static double healthScale(int participants, double perExtra, double cap) {
        if (participants <= 1) return 1;
        return Math.min(Math.max(1, cap), 1 + perExtra * (participants - 1));
    }

    /**
     * The announcement due {@code left} seconds before the spawn: the smallest mark already reached, or 0 when it was
     * sent before. A server started late in the countdown so announces once, not once per missed mark.
     */
    public static int dueMark(long left, List<Integer> marks, Set<Integer> sent) {
        int due = 0;
        for (int m : marks) if (left <= m && (due == 0 || m < due)) due = m;
        return due == 0 || sent.contains(due) ? 0 : due;
    }

    /** One random point of a zone and the height difference of the ground around it. */
    public record Spot(double x, double z, double relief) {
    }

    /**
     * Up to {@code limit} places for a world boss, in the order to try them: the flattest quarter of the usable points
     * (finite relief) shuffled, so the boss does not return to the one flattest field every day, then the rest from
     * flat to steep.
     */
    public static List<Spot> rank(List<Spot> spots, int limit, RandomGenerator rng) {
        List<Spot> usable = new ArrayList<>(spots);
        usable.removeIf(s -> !Double.isFinite(s.relief()));
        usable.sort(Comparator.comparingDouble(Spot::relief));
        for (int i = Math.ceilDiv(usable.size(), 4) - 1; i > 0; i--) Collections.swap(usable, i, rng.nextInt(i + 1));
        return List.copyOf(usable.subList(0, Math.min(limit, usable.size())));
    }

    /**
     * Next spawn time strictly after {@code now}: the earliest of the daily {@code times}, or, when none are given,
     * {@code last + interval} (or {@code now + interval} if there was no previous spawn).
     */
    public static ZonedDateTime next(ZonedDateTime now, List<LocalTime> times, Duration interval, ZonedDateTime last) {
        return next(now, times, Set.of(), interval, last);
    }

    /**
     * As {@link #next(ZonedDateTime, List, Duration, ZonedDateTime)}, but the daily {@code times} only count on the
     * given weekdays (empty = every day): a weekly rotation where several world bosses share the evening slots.
     * Interval schedules ignore the weekdays.
     */
    public static ZonedDateTime next(ZonedDateTime now, List<LocalTime> times, Set<DayOfWeek> days, Duration interval,
                                     ZonedDateTime last) {
        if (!times.isEmpty()) {
            ZonedDateTime best = null;
            for (int day = 0; day <= 7; day++) {
                if (best != null) break;
                if (!days.isEmpty() && !days.contains(now.toLocalDate().plusDays(day).getDayOfWeek())) continue;
                for (LocalTime t : times) {
                    ZonedDateTime c = now.toLocalDate().plusDays(day).atTime(t).atZone(now.getZone());
                    if (c.isAfter(now) && (best == null || c.isBefore(best))) best = c;
                }
            }
            return best;
        }
        if (interval == null || interval.isZero() || interval.isNegative()) return null;
        ZonedDateTime base = last == null ? now : last;
        ZonedDateTime n = base.plus(interval);
        while (!n.isAfter(now)) n = n.plus(interval);
        return n;
    }
}
