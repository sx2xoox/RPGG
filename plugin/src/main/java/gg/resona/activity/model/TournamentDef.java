package gg.resona.activity.model;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/**
 * A fishing tournament ({@code content/tournaments/*.yml}): held at fixed times in one zone. Players join by
 * landing a fish there while it runs.
 *
 * @param tables      fishing tables that count (empty = any fishing table in the zone)
 * @param places      rewards of 1st, 2nd, 3rd (paid on top of participation)
 * @param firstWin    item given on a character's first win of this tournament (nullable)
 * @param winTitle    title for winning it (nullable)
 */
public record TournamentDef(String id, String name, String zone, Set<String> tables, List<LocalTime> times,
                            Set<DayOfWeek> days, int warnSeconds, int durationSeconds, int minCatches,
                            ActReward participation, List<ActReward> places, String firstWin, String winTitle,
                            List<String> description) {

    public TournamentDef {
        tables = Set.copyOf(tables);
        times = List.copyOf(times);
        days = Set.copyOf(days);
        places = List.copyOf(places);
        description = List.copyOf(description);
    }
}
