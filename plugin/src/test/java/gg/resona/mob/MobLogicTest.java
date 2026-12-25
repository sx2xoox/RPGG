package gg.resona.mob;

import gg.resona.combat.Contributions;
import gg.resona.combat.Element;
import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.mob.logic.MobStats;
import gg.resona.mob.logic.PhaseTracker;
import gg.resona.mob.logic.RewardMath;
import gg.resona.mob.logic.WorldBossMath;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Stat scaling, rewards, contribution split, boss phases and world boss scheduling. */
class MobLogicTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), D = new UUID(0, 4);

    // ------------------------------------------------------------------ stats

    @Test
    void healthFollowsBalanceTimesMultipliers() {
        for (int level : new int[]{1, 12, 40, 100}) {
            for (MobRank rank : MobRank.values()) {
                StatSheet s = MobStats.build(level, rank, 1.5, 1, 1, 2.0, 1);
                assertEquals(Balance.mobHealth(level, rank, 3.0), s.get(Stat.MAX_HEALTH), 1e-6, level + " " + rank);
            }
        }
    }

    @Test
    void damageAndRanksScaleMonotonically() {
        double prev = 0;
        for (int level = 1; level <= 100; level++) {
            double avg = MobStats.averageDamage(MobStats.build(level, MobRank.NORMAL, 1, 1, 1, 1, 1));
            assertTrue(avg > prev, "level " + level);
            prev = avg;
        }
        double lastHp = 0;
        for (MobRank rank : MobRank.values()) {
            double hp = MobStats.build(50, rank, 1, 1, 1, 1, 1).get(Stat.MAX_HEALTH);
            assertTrue(hp > lastHp, rank.name());
            lastHp = hp;
        }
        double base = MobStats.averageDamage(MobStats.build(30, MobRank.ELITE, 1, 1, 1, 1, 1));
        double scaled = MobStats.averageDamage(MobStats.build(30, MobRank.ELITE, 1, 1.2, 1, 1, 1.5));
        assertEquals(base * 1.8, scaled, base * 1e-9);
    }

    /** Every monster has one weakness, no element is left out of a region file and the five share them about equally. */
    @Test
    void weaknessesAreSpreadOverTheElements() throws Exception {
        java.util.Map<Element, Integer> total = new java.util.EnumMap<>(Element.class);
        for (String f : java.util.List.of("01_fields", "02_rustwood", "03_dunes", "04_tundra", "05_mire", "06_deep", "07_belfry", "08_world_bosses")) {
            java.util.Set<Element> here = java.util.EnumSet.noneOf(Element.class);
            var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    new java.io.File("src/main/resources/content/mobs/" + f + ".yml"));
            for (String id : y.getKeys(false)) {
                String w = y.getString(id + ".weakness");
                org.junit.jupiter.api.Assertions.assertNotNull(w, id + " has no weakness");
                Element e = Element.valueOf(w.toUpperCase(java.util.Locale.ROOT));
                org.junit.jupiter.api.Assertions.assertFalse(y.contains(id + ".resist." + w), id + " resists its own weakness");
                // bodies a boss sends out share the boss's weakness and count once, as the boss
                if (gg.resona.mob.rule.RuleBook.bodies().contains(id)) continue;
                here.add(e);
                total.merge(e, 1, Integer::sum);
            }
            here.remove(Element.PHYSICAL);
            assertEquals(5, here.size(), f + " lacks an element: " + here);
        }
        total.remove(Element.PHYSICAL);
        int max = java.util.Collections.max(total.values()), min = java.util.Collections.min(total.values());
        assertTrue(max - min <= 4, total.toString());
    }

    // ------------------------------------------------------------------ xp / gold

    @Test
    void xpUsesBalanceAndLevelDifference() {
        long same = RewardMath.xp(20, MobRank.NORMAL, 20, -1, 1);
        assertEquals(Balance.mobXp(20, MobRank.NORMAL), same);
        // Mob 3 levels above: +15 %; capped at +25 %.
        assertEquals(Math.round(Balance.mobXp(23, MobRank.NORMAL) * 1.15), RewardMath.xp(23, MobRank.NORMAL, 20, -1, 1));
        assertEquals(Math.round(Balance.mobXp(40, MobRank.NORMAL) * 1.25), RewardMath.xp(40, MobRank.NORMAL, 20, -1, 1));
        // 10 or more levels below the player: nothing.
        assertEquals(Math.round(Balance.mobXp(10, MobRank.BOSS) * 0.5), RewardMath.xp(10, MobRank.BOSS, 20, -1, 1));
        assertEquals(Math.round(Balance.mobXp(1, MobRank.NORMAL) * 0.2), RewardMath.xp(1, MobRank.NORMAL, 40, -1, 1));
        assertEquals(Math.round(Balance.mobXp(15, MobRank.NORMAL) * 0.75), RewardMath.xp(15, MobRank.NORMAL, 20, -1, 1));
        // Fixed override and minion factor.
        assertEquals(500, RewardMath.xp(30, MobRank.ELITE, 30, 500, 1));
        assertEquals(Math.round(Balance.mobXp(30, MobRank.NORMAL) * 0.25), RewardMath.xp(30, MobRank.NORMAL, 30, -1, 0.25));
        assertTrue(RewardMath.xp(30, MobRank.BOSS, 30, -1, 1) > RewardMath.xp(30, MobRank.ELITE, 30, -1, 1));
    }

    @Test
    void goldBonusAppliesAndNeverGoesNegative() {
        assertEquals(150, RewardMath.gold(100, 0.5));
        assertEquals(10, RewardMath.gold(100, -5));
        assertEquals(0, RewardMath.gold(0, 3));
        assertEquals(0, RewardMath.gold(-20, 0));
    }

    // ------------------------------------------------------------------ contribution split

    private static Contributions contributions(double a, double b, double c, double d) {
        Map<UUID, Double> m = new LinkedHashMap<>();
        if (a > 0) m.put(A, a);
        if (b > 0) m.put(B, b);
        if (c > 0) m.put(C, c);
        if (d > 0) m.put(D, d);
        return new Contributions(m, a + b + c + d);
    }

    @Test
    void creditGoesToKillerAndContributorsAboveThreshold() {
        Contributions c = contributions(600, 300, 95, 5);
        // D landed the killing blow with 0.5 %: still credited, first; C at 9.5 % is not.
        assertEquals(List.of(D, A, B), RewardMath.credited(c, D, 0.10));
        assertEquals(List.of(A, B), RewardMath.credited(c, A, 0.10));
        assertEquals(List.of(A, B, C, D), RewardMath.credited(c, null, 0.0));
        assertEquals(List.of(B), RewardMath.credited(Contributions.EMPTY, B, 0.10));
    }

    @Test
    void bossLootShareThreshold() {
        Contributions c = contributions(900, 60, 40, 0);
        // 5 % boss rule: C at exactly 4 % misses out, B at 6 % qualifies.
        List<UUID> looters = c.eligible(0.05);
        assertEquals(List.of(A, B), looters);
        // Boss credit uses min(credit share, loot share): B at 6 % is credited (and rolls loot) even though < 10 %.
        assertEquals(List.of(A, B), RewardMath.credited(c, A, Math.min(0.10, 0.05)));
        assertEquals(List.of(A), RewardMath.credited(c, A, 0.10));
    }

    @Test
    void leaderboardIsSortedAndTruncated() {
        Contributions c = contributions(100, 400, 300, 200);
        List<RewardMath.Rank> top = RewardMath.leaderboard(c, 3);
        assertEquals(3, top.size());
        assertEquals(B, top.get(0).player());
        assertEquals(1, top.get(0).place());
        assertEquals(0.4, top.get(0).share(), 1e-9);
        assertEquals(C, top.get(1).player());
        assertEquals(D, top.get(2).player());
        assertTrue(RewardMath.leaderboard(Contributions.EMPTY, 10).isEmpty());
    }

    // ------------------------------------------------------------------ boss phases

    @Test
    void phasesAdvanceOnceAndCanSkip() {
        PhaseTracker t = new PhaseTracker(new double[]{1.0, 0.6, 0.25});
        assertEquals(-1, t.update(0.9));
        assertEquals(1, t.update(0.6));
        assertEquals(-1, t.update(0.55));
        assertEquals(-1, t.update(0.7)); // healing never goes back
        assertEquals(1, t.current());
        assertEquals(2, t.update(0.1));
        t.reset();
        assertEquals(0, t.current());
        assertEquals(2, t.update(0.2)); // burst straight through phase 2
        assertArrayEquals(new double[]{0.6, 0.25}, t.boundaries());
        assertEquals(0, new PhaseTracker(new double[]{1.0}).boundaries().length);
    }

    // ------------------------------------------------------------------ world boss

    @Test
    void worldBossHealthScalesWithParticipants() {
        assertEquals(1, WorldBossMath.healthScale(0, 0.25, 8));
        assertEquals(1, WorldBossMath.healthScale(1, 0.25, 8));
        assertEquals(1.5, WorldBossMath.healthScale(3, 0.25, 8), 1e-9);
        assertEquals(8, WorldBossMath.healthScale(100, 0.25, 8), 1e-9);
    }

    @Test
    void worldBossAnnouncesEachMarkOnceAndNeverTwoTogether() {
        var marks = List.of(300, 60);
        assertEquals(0, WorldBossMath.dueMark(301, marks, java.util.Set.of()));
        assertEquals(300, WorldBossMath.dueMark(300, marks, java.util.Set.of()));
        assertEquals(0, WorldBossMath.dueMark(200, marks, java.util.Set.of(300)));
        assertEquals(60, WorldBossMath.dueMark(60, marks, java.util.Set.of(300)));
        assertEquals(60, WorldBossMath.dueMark(40, marks, java.util.Set.of())); // server started 40 s before
        assertEquals(0, WorldBossMath.dueMark(10, marks, java.util.Set.of(300, 60)));
    }

    @Test
    void worldBossPlacesAreDryAndFlatFirst() {
        List<WorldBossMath.Spot> spots = new java.util.ArrayList<>();
        for (int i = 0; i < 40; i++) spots.add(new WorldBossMath.Spot(i, 0, i % 5 == 0 ? Double.POSITIVE_INFINITY : i));
        var firsts = new java.util.HashSet<Double>();
        for (int seed = 0; seed < 50; seed++) {
            var ranked = WorldBossMath.rank(spots, 12, new java.util.Random(seed));
            assertEquals(12, ranked.size());
            assertTrue(ranked.stream().allMatch(s -> Double.isFinite(s.relief())));
            assertTrue(ranked.getFirst().relief() <= 9); // 32 dry spots: the flattest eight come first
            firsts.add(ranked.getFirst().x());
        }
        assertTrue(firsts.size() > 4, "the same field every day");
        assertTrue(WorldBossMath.rank(List.of(), 12, new java.util.Random(1)).isEmpty());
    }

    @Test
    void worldBossScheduleFindsNextDailyTime() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        List<LocalTime> times = List.of(LocalTime.of(13, 0), LocalTime.of(20, 30));
        ZonedDateTime morning = ZonedDateTime.of(2026, 12, 17, 9, 0, 0, 0, seoul);
        assertEquals(morning.withHour(13), WorldBossMath.next(morning, times, null, null));
        ZonedDateTime evening = morning.withHour(20).withMinute(30);
        assertEquals(morning.withHour(20).withMinute(30).plusSeconds(0),
                WorldBossMath.next(evening.minusSeconds(1), times, null, null));
        // Exactly at the last slot: tomorrow 13:00.
        assertEquals(morning.plusDays(1).withHour(13), WorldBossMath.next(evening, times, null, null));
    }

    @Test
    void worldBossIntervalSkipsMissedSlots() {
        ZoneId z = ZoneId.of("UTC");
        ZonedDateTime last = ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, z);
        ZonedDateTime now = last.plusHours(5).plusMinutes(10);
        assertEquals(last.plusHours(6), WorldBossMath.next(now, List.of(), Duration.ofHours(2), last));
        assertEquals(now.plusHours(2), WorldBossMath.next(now, List.of(), Duration.ofHours(2), null));
        assertNull(WorldBossMath.next(now, List.of(), Duration.ZERO, null));
        assertNull(WorldBossMath.next(now, List.of(), null, null));
    }

    @Test
    void worldBossWeekdayRotation() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        List<LocalTime> times = List.of(LocalTime.of(21, 0));
        // 2026-12-17 is a Thursday
        ZonedDateTime thu = ZonedDateTime.of(2026, 12, 17, 9, 0, 0, 0, seoul);
        java.util.Set<java.time.DayOfWeek> monSat = java.util.Set.of(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.SATURDAY);
        assertEquals(ZonedDateTime.of(2026, 12, 19, 21, 0, 0, 0, seoul), WorldBossMath.next(thu, times, monSat, null, null));
        // Saturday after the slot: next Monday
        ZonedDateTime satLate = ZonedDateTime.of(2026, 12, 19, 21, 0, 0, 0, seoul);
        assertEquals(ZonedDateTime.of(2026, 12, 21, 21, 0, 0, 0, seoul), WorldBossMath.next(satLate, times, monSat, null, null));
        // today counts when it is one of the days and the slot is still ahead
        java.util.Set<java.time.DayOfWeek> thuOnly = java.util.Set.of(java.time.DayOfWeek.THURSDAY);
        assertEquals(thu.withHour(21), WorldBossMath.next(thu, times, thuOnly, null, null));
        // exactly at the slot: a week later
        assertEquals(thu.withHour(21).plusDays(7), WorldBossMath.next(thu.withHour(21), times, thuOnly, null, null));
        // no days = every day, as before
        assertEquals(thu.withHour(21), WorldBossMath.next(thu, times, java.util.Set.of(), null, null));
    }
}
