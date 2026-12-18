package gg.resona.progression;

import gg.resona.core.event.Activity;
import gg.resona.progression.achievement.AchievementCategory;
import gg.resona.progression.achievement.AchievementData;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.achievement.AchievementLogic;
import gg.resona.progression.achievement.Criterion;
import gg.resona.progression.achievement.Medal;
import gg.resona.progression.achievement.StateMetric;
import gg.resona.progression.common.ActivityFilter;
import gg.resona.progression.common.ValueMatcher;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AchievementLogicTest {

    private static AchievementDef def(String id, Criterion c, long... goals) {
        Medal[] medals = Medal.values();
        List<AchievementDef.Tier> tiers = new java.util.ArrayList<>();
        for (int i = 0; i < goals.length; i++) tiers.add(new AchievementDef.Tier(goals[i], medals[Math.min(i, 2)], 10 * (i + 1), null, false));
        return new AchievementDef(id, id, "", AchievementCategory.COMBAT, 0, "gui/x", false, c, tiers);
    }

    private static Criterion count(Activity a, ValueMatcher key, Map<String, ValueMatcher> where, boolean sum) {
        return new Criterion(Criterion.Type.COUNT, new ActivityFilter(a, key, where), sum, null, null);
    }

    @Test
    void countingTiersUnlockInOrderAndOnlyOnce() {
        AchievementDef kills = def("kills", count(Activity.KILL, null, Map.of(), false), 2, 4, 6);
        AchievementLogic logic = new AchievementLogic(List.of(kills));
        AchievementData data = new AchievementData();
        assertTrue(logic.onActivity(data, Activity.KILL, "echo_rat", 1, Map.of(), Map.of()).isEmpty());
        List<AchievementLogic.Unlock> u = logic.onActivity(data, Activity.KILL, "echo_rat", 1, Map.of(), Map.of());
        assertEquals(1, u.size());
        assertEquals(0, u.getFirst().tier());
        for (int i = 0; i < 4; i++) logic.onActivity(data, Activity.KILL, "x", 1, Map.of(), Map.of());
        assertEquals(3, data.tiers.get("kills"));
        assertEquals(60, logic.points(data), "10 + 20 + 30");
        assertTrue(logic.onActivity(data, Activity.KILL, "x", 1, Map.of(), Map.of()).isEmpty(), "complete achievements stop counting");
        assertEquals(6L, data.counters.get("kills"));
    }

    @Test
    void sumUsesAmountAndSkipsNegative() {
        AchievementDef gold = def("gold", count(Activity.CURRENCY_EARN, ValueMatcher.of("gold"),
                Map.of("reason", ValueMatcher.of("mob:*", "quest:*")), true), 1000);
        AchievementLogic logic = new AchievementLogic(List.of(gold));
        AchievementData data = new AchievementData();
        logic.onActivity(data, Activity.CURRENCY_EARN, "gold", 600, Map.of("reason", "mob:echo_rat"), Map.of());
        logic.onActivity(data, Activity.CURRENCY_EARN, "gold", 5000, Map.of("reason", "mail"), Map.of());
        logic.onActivity(data, Activity.CURRENCY_EARN, "shard", 5000, Map.of("reason", "mob:x"), Map.of());
        logic.onActivity(data, Activity.CURRENCY_EARN, "gold", -900, Map.of("reason", "quest:q"), Map.of());
        assertEquals(600L, data.counters.get("gold"));
        assertEquals(1, logic.onActivity(data, Activity.CURRENCY_EARN, "gold", 400, Map.of("reason", "quest:q"), Map.of()).size());
    }

    @Test
    void attributesFilterByDerivedValues() {
        AchievementDef beasts = def("beasts", count(Activity.KILL, null, Map.of("mob_category", ValueMatcher.of("beast")), false), 2);
        AchievementLogic logic = new AchievementLogic(List.of(beasts));
        AchievementData data = new AchievementData();
        logic.onActivity(data, Activity.KILL, "echo_rat", 1, Map.of(), Map.of("mob_category", "beast"));
        logic.onActivity(data, Activity.KILL, "field_bandit", 1, Map.of(), Map.of("mob_category", "humanoid"));
        logic.onActivity(data, Activity.KILL, "other", 1, Map.of(), null);
        assertEquals(1L, data.counters.get("beasts"));
    }

    @Test
    void maxAndDistinct() {
        AchievementDef tier = def("tier", new Criterion(Criterion.Type.MAX, new ActivityFilter(Activity.DUNGEON_CLEAR, null,
                Map.of("timed", ValueMatcher.of("true"))), false, null, null), 10, 20);
        AchievementDef zones = def("zones", new Criterion(Criterion.Type.DISTINCT, new ActivityFilter(Activity.REACH,
                ValueMatcher.of("!poi:*"), Map.of()), false, null, null), 3);
        AchievementLogic logic = new AchievementLogic(List.of(tier, zones));
        AchievementData data = new AchievementData();
        logic.onActivity(data, Activity.DUNGEON_CLEAR, "t", 25, Map.of("timed", "false"), Map.of());
        assertEquals(0L, data.counters.getOrDefault("tier", 0L), "untimed clears do not count");
        logic.onActivity(data, Activity.DUNGEON_CLEAR, "t", 12, Map.of("timed", "true"), Map.of());
        logic.onActivity(data, Activity.DUNGEON_CLEAR, "t", 8, Map.of("timed", "true"), Map.of());
        assertEquals(12L, data.counters.get("tier"), "max keeps the best");
        assertEquals(1, data.tiers.get("tier"));

        for (String k : List.of("rustwood", "rustwood", "poi:iron_oak", "glass_dunes")) logic.onActivity(data, Activity.REACH, k, 1, Map.of(), Map.of());
        assertEquals(2, AchievementLogic.storedValue(data, zones));
        logic.onActivity(data, Activity.REACH, "hushed_tundra", 1, Map.of(), Map.of());
        assertEquals(1, data.tiers.get("zones"));
    }

    @Test
    void statesAndReconcile() {
        AchievementDef lvl = def("lvl", new Criterion(Criterion.Type.STATE, null, false, StateMetric.LEVEL, null), 10, 50, 100);
        AchievementLogic logic = new AchievementLogic(List.of(lvl));
        AchievementData data = new AchievementData();
        assertEquals(2, logic.evaluateStates(data, (m, p) -> m == StateMetric.LEVEL ? 60 : 0).size());
        assertTrue(logic.evaluateStates(data, (m, p) -> 60).isEmpty());
        assertTrue(logic.evaluateStates(data, (m, p) -> 5).isEmpty(), "tiers are never lost");
        assertEquals(2, data.tiers.get("lvl"));

        AchievementDef kills = def("kills", count(Activity.KILL, null, Map.of(), false), 100);
        AchievementData d2 = new AchievementData();
        d2.counters.put("kills", 150L);
        assertEquals(1, new AchievementLogic(List.of(kills)).reconcile(d2).size(), "stored counter already past a goal");
    }

    @Test
    void cosmeticTokensFollowUnlockedTiersAndSpendingIsBounded() {
        assertEquals(0, Medal.BRONZE.defaultTokens());
        assertEquals(1, Medal.SILVER.defaultTokens());
        assertEquals(3, Medal.GOLD.defaultTokens());
        AchievementDef kills = def("kills", count(Activity.KILL, null, Map.of(), false), 1, 2, 3);
        AchievementDef custom = new AchievementDef("custom", "custom", "", AchievementCategory.SECRET, 0, "gui/x", true,
                count(Activity.TALK, null, Map.of(), false), List.of(new AchievementDef.Tier(1, Medal.SILVER, 10, null, false, 7)));
        assertEquals(4, kills.maxTokens(), "bronze 0 + silver 1 + gold 3");
        AchievementLogic logic = new AchievementLogic(List.of(kills, custom));
        AchievementData data = new AchievementData();
        logic.onActivity(data, Activity.KILL, "x", 1, Map.of(), Map.of());
        assertEquals(0, logic.tokens(data), "bronze pays no token");
        logic.onActivity(data, Activity.KILL, "x", 1, Map.of(), Map.of());
        logic.onActivity(data, Activity.TALK, "npc", 1, Map.of(), Map.of());
        assertEquals(8, logic.tokensEarned(data), "silver 1 + content override 7");
        assertFalse(logic.spendTokens(data, 9), "cannot overspend");
        assertFalse(logic.spendTokens(data, 0));
        assertFalse(logic.spendTokens(data, -3), "negative spends are refused, not refunds");
        assertTrue(logic.spendTokens(data, 5));
        assertEquals(3, logic.tokens(data));
        logic.onActivity(data, Activity.KILL, "x", 1, Map.of(), Map.of());
        assertEquals(6, logic.tokens(data), "gold tier adds 3 after spending");
        data.tiers.clear();
        assertEquals(0, logic.tokens(data), "balance never goes negative after a reset");
    }

    @Test
    void slotsAndRecent() {
        assertEquals(0, AchievementLogic.earnedSlots(100, new int[]{250, 750, 1500}));
        assertEquals(2, AchievementLogic.earnedSlots(800, new int[]{250, 750, 1500}));
        AchievementDef k = def("k", count(Activity.KILL, null, Map.of(), false), 1, 2);
        AchievementData data = new AchievementData();
        AchievementLogic.remember(data, new AchievementLogic.Unlock(k, 0), 1, 2);
        AchievementLogic.remember(data, new AchievementLogic.Unlock(k, 1), 2, 2);
        AchievementLogic.remember(data, new AchievementLogic.Unlock(k, 0), 3, 2);
        assertEquals(List.of("k#0", "k#1"), data.recent);
    }

    @Test
    void valueMatcherForms() {
        assertTrue(ValueMatcher.of(">=5").test("5"));
        assertFalse(ValueMatcher.of(">5").test("5"));
        assertTrue(ValueMatcher.of("<3").test("2.5"));
        assertFalse(ValueMatcher.of("<=3").test("abc"));
        assertTrue(ValueMatcher.of("!boss").test(null));
        assertFalse(ValueMatcher.of("!boss").test("BOSS"));
        assertTrue(ValueMatcher.of("boss", "world_boss").test("world_boss"));
        assertTrue(ValueMatcher.of("poi:*").test("poi:iron_oak"));
        assertFalse(ValueMatcher.of("poi:*").test(null));
        assertTrue(ValueMatcher.of("*:refund").test("forge:enhance:refund"));
        assertFalse(ValueMatcher.of("!*:refund").test("forge:enhance:refund"));
        // negations are AND-ed, positives OR-ed
        ValueMatcher earned = ValueMatcher.of("!*:refund", "!mail");
        assertTrue(earned.test("mob:echo_rat"));
        assertFalse(earned.test("mail"));
        assertFalse(earned.test("x:refund"));
        assertTrue(earned.test(null));
        ValueMatcher mixed = ValueMatcher.of("mob:*", "quest:*", "!mob:herald_of_silence");
        assertTrue(mixed.test("quest:ch1_01_letter"));
        assertFalse(mixed.test("mob:herald_of_silence"));
        assertFalse(mixed.test("loot"));
        String[] p = new String[1];
        assertNull(ValueMatcher.parse(List.of(">=x"), p));
        assertNotNull(p[0]);
    }
}
