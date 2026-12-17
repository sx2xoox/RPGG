package gg.resona.quest;

import gg.resona.core.event.Activity;
import gg.resona.quest.logic.ObjectiveMatcher;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static gg.resona.quest.Fixtures.collect;
import static gg.resona.quest.Fixtures.kill;
import static gg.resona.quest.Fixtures.leveled;
import static gg.resona.quest.Fixtures.objective;
import static gg.resona.quest.Fixtures.talk;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObjectiveMatcherTest {

    private static int inc(Objective o, Activity a, String key, long amount, Map<String, String> ctx) {
        return ObjectiveMatcher.increment(o, "q", a, key, amount, ctx);
    }

    @Test
    void wrongActivityNeverMatches() {
        Objective o = objective("k", ObjectiveType.KILL, 5, "field_boar");
        assertEquals(0, inc(o, Activity.COLLECT, "field_boar", 1, Map.of()));
    }

    @Test
    void keysFilterAndEmptyKeysMeanAny() {
        Objective boar = objective("k", ObjectiveType.KILL, 5, "field_boar");
        assertEquals(1, inc(boar, Activity.KILL, "field_boar", 1, Map.of()));
        assertEquals(0, inc(boar, Activity.KILL, "reed_wisp", 1, Map.of()));
        assertEquals(0, inc(boar, Activity.KILL, null, 1, Map.of()));
        Objective any = objective("k", ObjectiveType.KILL, 5);
        assertEquals(1, inc(any, Activity.KILL, "reed_wisp", 1, Map.of()));
    }

    @Test
    void killFiltersRankAndZone() {
        Objective o = kill("k", 3, Set.of("elite"), Set.of("whispering_fields"));
        assertEquals(1, inc(o, Activity.KILL, "x", 1, Map.of("rank", "elite", "zone", "whispering_fields")));
        assertEquals(0, inc(o, Activity.KILL, "x", 1, Map.of("rank", "normal", "zone", "whispering_fields")));
        assertEquals(0, inc(o, Activity.KILL, "x", 1, Map.of("rank", "elite", "zone", "rustwood")));
        assertEquals(0, inc(o, Activity.KILL, "x", 1, Map.of("rank", "elite")));
    }

    @Test
    void killCountsAtLeastOne() {
        Objective o = objective("k", ObjectiveType.KILL, 5);
        assertEquals(1, inc(o, Activity.KILL, "x", 0, Map.of()));
        assertEquals(2, inc(o, Activity.KILL, "x", 2, Map.of()));
    }

    @Test
    void collectPickedCountsAmountAndSource() {
        Objective o = collect("c", Objective.CollectMode.PICKED, 10, Set.of("loot"), "wind_feather");
        assertEquals(3, inc(o, Activity.COLLECT, "wind_feather", 3, Map.of("source", "loot")));
        assertEquals(0, inc(o, Activity.COLLECT, "wind_feather", 3, Map.of("source", "salvage")));
        assertEquals(0, inc(o, Activity.COLLECT, "wind_feather", 3, Map.of()));
    }

    @Test
    void collectInventoryIgnoresEvents() {
        Objective o = collect("c", Objective.CollectMode.INVENTORY, 10, Set.of(), "wind_feather");
        assertEquals(0, inc(o, Activity.COLLECT, "wind_feather", 3, Map.of("source", "loot")));
        assertTrue(o.inventoryCount());
    }

    @Test
    void talkWithSceneNeedsItsOwnScene() {
        Objective o = talk("t", "gord", true);
        assertEquals(1, inc(o, Activity.TALK, "gord", 1, Map.of(ObjectiveMatcher.SCENE_CONTEXT, "q/t")));
        assertEquals(0, inc(o, Activity.TALK, "gord", 1, Map.of(ObjectiveMatcher.SCENE_CONTEXT, "other/t")));
        assertEquals(0, inc(o, Activity.TALK, "gord", 1, Map.of()));
    }

    @Test
    void talkWithoutSceneTakesPlainConversationsOnly() {
        Objective o = talk("t", "gord", false);
        assertEquals(1, inc(o, Activity.TALK, "gord", 1, Map.of()));
        assertEquals(0, inc(o, Activity.TALK, "gord", 1, Map.of(ObjectiveMatcher.SCENE_CONTEXT, "q/x")));
        assertEquals(0, inc(o, Activity.TALK, "ona", 1, Map.of()));
    }

    @Test
    void reachAndInteractMatchByKey() {
        Objective reach = objective("r", ObjectiveType.REACH, 1, "poi:old_mill_race");
        assertEquals(1, inc(reach, Activity.REACH, "poi:old_mill_race", 1, Map.of()));
        assertEquals(0, inc(reach, Activity.REACH, "whispering_fields", 1, Map.of()));
        Objective ws = objective("w", ObjectiveType.INTERACT, 1, "waystone:rustwood_gate");
        assertEquals(1, inc(ws, Activity.INTERACT, "waystone:rustwood_gate", 1, Map.of()));
    }

    @Test
    void thresholdsUseTheirLevel() {
        Objective lv = leveled("l", ObjectiveType.LEVEL_UP, 10);
        assertEquals(0, inc(lv, Activity.LEVEL_UP, null, 9, Map.of()));
        assertEquals(1, inc(lv, Activity.LEVEL_UP, null, 10, Map.of()));
        assertTrue(ObjectiveMatcher.metByLevel(lv, 12));
        assertFalse(ObjectiveMatcher.metByLevel(lv, 9));

        Objective enh = leveled("e", ObjectiveType.ENHANCE, 3);
        assertEquals(0, inc(enh, Activity.ENHANCE, null, 2, Map.of()));
        assertEquals(1, inc(enh, Activity.ENHANCE, null, 4, Map.of()));
        assertEquals(0, inc(enh, Activity.ENHANCE, null, 4, Map.of("success", "false")));

        Objective dun = leveled("d", ObjectiveType.DUNGEON_CLEAR, 2);
        assertEquals(0, inc(dun, Activity.DUNGEON_CLEAR, null, 1, Map.of("tier", "1")));
        assertEquals(1, inc(dun, Activity.DUNGEON_CLEAR, null, 1, Map.of("tier", "2")));
        assertEquals(0, inc(dun, Activity.DUNGEON_CLEAR, null, 1, Map.of("tier", "x")));
    }

    @Test
    void craftGatherAndSkillCountEvents() {
        assertEquals(2, inc(objective("c", ObjectiveType.CRAFT, 5, "iron_ingot"), Activity.CRAFT, "iron_ingot", 2, Map.of()));
        assertEquals(1, inc(objective("g", ObjectiveType.GATHER, 5), Activity.GATHER, "copper_vein", 1, Map.of()));
        assertEquals(1, inc(objective("s", ObjectiveType.SKILL_CAST, 1), Activity.SKILL_CAST, "slash", 0, Map.of()));
    }
}
