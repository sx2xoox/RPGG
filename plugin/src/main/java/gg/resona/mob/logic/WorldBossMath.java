package gg.resona.mob.logic;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;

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
     * Next spawn time strictly after {@code now}: the earliest of the daily {@code times}, or, when none are given,
     * {@code last + interval} (or {@code now + interval} if there was no previous spawn).
     */
    public static ZonedDateTime next(ZonedDateTime now, List<LocalTime> times, Duration interval, ZonedDateTime last) {
        if (!times.isEmpty()) {
            ZonedDateTime best = null;
            for (int day = 0; day <= 1; day++) {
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
