package gg.resona.social;

import gg.resona.core.event.Activity;
import gg.resona.social.guild.GoalPicker;
import gg.resona.social.guild.GuildGoalDef;
import gg.resona.social.guild.GuildLevels;
import gg.resona.social.guild.GuildXpRules;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuildProgressTest {

    private final GuildLevels levels = new GuildLevels(900, 1.5, 600, 30);

    @Test
    void curveMatchesTheDocumentedValues() {
        assertEquals(1500, levels.toNext(1));
        assertEquals(34_460, levels.toNext(10));
        assertEquals(157_952, levels.toNext(29));
        long total = levels.total(30);
        assertTrue(total > 1_900_000 && total < 2_050_000, "total " + total);
        assertEquals(Long.MAX_VALUE, levels.toNext(30));
    }

    @Test
    void addCarriesOverSeveralLevels() {
        GuildLevels.Progress p = levels.add(1, 0, 1500 + levels.toNext(2) + 10);
        assertEquals(3, p.level());
        assertEquals(10, p.xp());
        assertEquals(2, p.gained());
    }

    @Test
    void capDiscardsOverflow() {
        GuildLevels.Progress p = levels.add(29, 157_000, 10_000);
        assertEquals(30, p.level());
        assertEquals(0, p.xp());
        GuildLevels.Progress q = levels.add(30, 0, 99_999);
        assertEquals(30, q.level());
        assertEquals(0, q.gained());
        assertEquals(1.0, levels.fraction(30, 0));
    }

    private final GuildXpRules rules = new GuildXpRules(Map.of("normal", 1L, "elite", 4L, "boss", 30L), 40, 15, 50, 10, 80,
            Map.of("kill", 400L, "bounty", 240L, "quest", 150L));

    @Test
    void activityMapping() {
        assertEquals(new GuildXpRules.Gain("kill", 4), rules.gain(Activity.KILL, "bandit", 1, Map.of("rank", "elite")));
        assertEquals(new GuildXpRules.Gain("kill", 1), rules.gain(Activity.KILL, "rat", 1, Map.of()));
        assertNull(rules.gain(Activity.KILL, "x", 1, Map.of("rank", "champion")), "unconfigured rank gives nothing");
        assertEquals(new GuildXpRules.Gain("bounty", 40), rules.gain(Activity.QUEST_COMPLETE, "b1", 1, Map.of("type", "daily_bounty")));
        assertEquals(new GuildXpRules.Gain("quest", 15), rules.gain(Activity.QUEST_COMPLETE, "q1", 1, Map.of("type", "side")));
        assertEquals(new GuildXpRules.Gain("dungeon", 80), rules.gain(Activity.DUNGEON_CLEAR, "rift", 3, Map.of()));
        assertEquals(new GuildXpRules.Gain("world_boss", 80), rules.gain(Activity.WORLD_BOSS, "wb", 1, Map.of()));
        assertNull(rules.gain(Activity.CRAFT, "r", 1, Map.of()));
    }

    @Test
    void dailyCap() {
        assertEquals(30, rules.capped("bounty", 210, 40));
        assertEquals(0, rules.capped("bounty", 240, 40));
        assertEquals(40, rules.capped("bounty", 0, 40));
        assertEquals(500, rules.capped("dungeon", 99_999, 500), "uncapped category");
    }

    private static GuildGoalDef goal(String id, int weight, int minLevel) {
        return new GuildGoalDef(id, id, "", "", Activity.KILL, Set.of("*"), Map.of(), false, 10, 100, 0, weight, minLevel);
    }

    @Test
    void goalPickIsDeterministicDistinctAndLevelGated() {
        List<GuildGoalDef> pool = new ArrayList<>();
        for (int i = 0; i < 8; i++) pool.add(goal("g" + i, 1 + i, i < 6 ? 1 : 20));
        List<GuildGoalDef> a = GoalPicker.pick(pool, 42, 20_000, 5, 3);
        List<GuildGoalDef> b = GoalPicker.pick(new ArrayList<>(pool.reversed()), 42, 20_000, 5, 3);
        assertEquals(a, b, "same guild and week, any pool order");
        assertEquals(3, new HashSet<>(a).size());
        for (GuildGoalDef g : a) assertTrue(g.minLevel() <= 5);
        boolean differs = false;
        for (int w = 1; w < 20 && !differs; w++) differs = !GoalPicker.pick(pool, 42, 20_000 + w, 5, 3).equals(a);
        assertTrue(differs, "weeks rotate");
        assertEquals(6, GoalPicker.pick(pool, 1, 1, 5, 10).size(), "never more than the open pool");
    }

    @Test
    void goalMatching() {
        GuildGoalDef g = new GuildGoalDef("elite", "", "", "", Activity.KILL, Set.of(), Map.of("rank", "elite"), false, 50, 0, 0, 1, 1);
        assertTrue(g.matches(Activity.KILL, "bandit", Map.of("rank", "elite")));
        assertFalse(g.matches(Activity.KILL, "bandit", Map.of("rank", "normal")));
        assertFalse(g.matches(Activity.GATHER, "bandit", Map.of("rank", "elite")));
        GuildGoalDef keyed = new GuildGoalDef("rats", "", "", "", Activity.KILL, Set.of("echo_rat"), Map.of(), true, 50, 0, 0, 1, 1);
        assertFalse(keyed.matches(Activity.KILL, "bandit", Map.of()));
        assertEquals(5, keyed.units(5));
    }
}
