package gg.resona.progression;

import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.achievement.AchievementLogic;
import gg.resona.progression.codex.LoreDef;
import gg.resona.progression.codex.MonsterNote;
import gg.resona.progression.paragon.BoardDef;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.season.SeasonClock;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.title.TitleDef;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Immutable snapshot of all progression content, swapped atomically after every (re)load once validation ran.
 * Lists are sorted for display ({@code order}, then id).
 */
public record ProgressionContent(List<BoardDef> boards, Map<String, BoardDef> boardMap,
                                 List<LoreDef> lore, Map<String, LoreDef> loreMap, Map<String, MonsterNote> notesByMob,
                                 List<AchievementDef> achievements, Map<String, AchievementDef> achievementMap,
                                 AchievementLogic logic,
                                 List<TitleDef> titles, Map<String, TitleDef> titleMap,
                                 List<FactionDef> factions, Map<String, FactionDef> factionMap,
                                 List<SeasonDef> seasons, Map<String, SeasonDef> seasonMap, int generation) {

    public static final ProgressionContent EMPTY = build(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), 0);

    public static ProgressionContent build(Map<String, BoardDef> boards, Map<String, LoreDef> lore,
                                           Map<String, MonsterNote> notesByMob, Map<String, AchievementDef> achievements,
                                           Map<String, TitleDef> titles, Map<String, FactionDef> factions,
                                           Map<String, SeasonDef> seasons, int generation) {
        List<BoardDef> b = boards.values().stream()
                .sorted(Comparator.comparingInt(BoardDef::order).thenComparingInt(BoardDef::unlock).thenComparing(BoardDef::id)).toList();
        List<LoreDef> l = lore.values().stream()
                .sorted(Comparator.comparingInt(LoreDef::order).thenComparing(LoreDef::id)).toList();
        List<AchievementDef> a = achievements.values().stream()
                .sorted(Comparator.comparing(AchievementDef::category).thenComparingInt(AchievementDef::order).thenComparing(AchievementDef::id)).toList();
        List<TitleDef> t = titles.values().stream()
                .sorted(Comparator.comparingInt(TitleDef::order).thenComparing(TitleDef::id)).toList();
        List<FactionDef> f = factions.values().stream()
                .sorted(Comparator.comparingInt(FactionDef::order).thenComparing(FactionDef::id)).toList();
        List<SeasonDef> s = seasons.values().stream()
                .sorted(Comparator.comparingLong(SeasonDef::start).thenComparing(SeasonDef::id)).toList();
        return new ProgressionContent(b, Map.copyOf(boards), l, Map.copyOf(lore), Map.copyOf(notesByMob), a,
                Map.copyOf(achievements), new AchievementLogic(a), t, Map.copyOf(titles), f, Map.copyOf(factions), s,
                Map.copyOf(seasons), generation);
    }

    /** The season running at {@code now}, or null. Seasons never overlap (validated). */
    public SeasonDef activeSeason(long now) {
        for (SeasonDef d : seasons) if (SeasonClock.active(now, d.start(), d.end())) return d;
        return null;
    }

    /** The first season starting after {@code now}, or null. */
    public SeasonDef nextSeason(long now) {
        for (SeasonDef d : seasons) if (d.start() > now) return d;
        return null;
    }
}
