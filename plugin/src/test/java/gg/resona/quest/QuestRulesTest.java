package gg.resona.quest;

import gg.resona.npc.hook.QuestState;
import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.logic.QuestRules.Block;
import gg.resona.quest.logic.ResetSchedule;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.Repeat;
import gg.resona.quest.model.Requirements;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static gg.resona.quest.Fixtures.objective;
import static gg.resona.quest.Fixtures.quest;
import static gg.resona.quest.Fixtures.requires;
import static gg.resona.quest.Fixtures.stage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestRulesTest {

    private static final ResetSchedule S = ResetSchedule.DEFAULT;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private static long at(int month, int day, int hour, int minute) {
        return ZonedDateTime.of(2026, month, day, hour, minute, 0, 0, SEOUL).toInstant().toEpochMilli();
    }

    private static QuestDef q(String id, Repeat repeat, Requirements r) {
        return quest(id, repeat, r, stage("s", false, objective("o", ObjectiveType.KILL, 1)));
    }

    @Test
    void freshCharacterCanTakeAnOpenQuest() {
        Fixtures.View v = new Fixtures.View();
        QuestDef d = q("a", Repeat.NONE, Requirements.NONE);
        assertTrue(QuestRules.blocks(d, v, S, at(3, 1, 12, 0), 25).isEmpty());
        assertEquals(QuestState.AVAILABLE, QuestRules.state(d, v, S, at(3, 1, 12, 0), false));
    }

    @Test
    void prerequisitesMustBeTurnedIn() {
        QuestDef d = q("b", Repeat.NONE, requires(1, 0, List.of("a"), Map.of(), List.of(), Set.of()));
        Fixtures.View v = new Fixtures.View();
        assertEquals(List.of(Block.PREREQUISITE), QuestRules.requirements(d.requires(), v));
        v.active.add("a");
        assertEquals(List.of(Block.PREREQUISITE), QuestRules.requirements(d.requires(), v));
        v.active.remove("a");
        v.done("a", 1);
        assertTrue(QuestRules.requirements(d.requires(), v).isEmpty());
    }

    @Test
    void levelClassAndFlagsAreChecked() {
        Requirements r = requires(10, 20, List.of(), Map.of("quest.ch1.stones", 2), List.of("quest.ch1.betrayed"),
                Set.of("mage"));
        Fixtures.View v = new Fixtures.View();
        v.level = 5;
        assertEquals(List.of(Block.LEVEL, Block.CLASS, Block.FLAG), QuestRules.requirements(r, v));
        v.level = 25;
        v.classId = "mage";
        v.flags.put("quest.ch1.stones", 1);
        assertEquals(List.of(Block.MAX_LEVEL, Block.FLAG), QuestRules.requirements(r, v));
        v.level = 15;
        v.flags.put("quest.ch1.stones", 2);
        assertTrue(QuestRules.requirements(r, v).isEmpty());
        v.flags.put("quest.ch1.betrayed", 1);
        assertEquals(List.of(Block.NO_FLAG), QuestRules.requirements(r, v));
        v.classId = null;
        assertTrue(QuestRules.requirements(r, v).contains(Block.CLASS));
    }

    @Test
    void activeQuestIsReportedAlone() {
        Fixtures.View v = new Fixtures.View();
        QuestDef d = q("a", Repeat.NONE, requires(50, 0, List.of(), Map.of(), List.of(), Set.of()));
        v.active.add("a");
        assertEquals(List.of(Block.ACTIVE), QuestRules.blocks(d, v, S, 0, 25));
        assertEquals(QuestState.ACTIVE, QuestRules.state(d, v, S, 0, false));
        assertEquals(QuestState.READY, QuestRules.state(d, v, S, 0, true));
    }

    @Test
    void fullJournalBlocksOnlyWhenNothingElseDoes() {
        Fixtures.View v = new Fixtures.View();
        for (int i = 0; i < 25; i++) v.active.add("other" + i);
        QuestDef open = q("a", Repeat.NONE, Requirements.NONE);
        assertEquals(List.of(Block.FULL), QuestRules.blocks(open, v, S, 0, 25));
        assertEquals(QuestState.AVAILABLE, QuestRules.state(open, v, S, 0, false));
        QuestDef high = q("b", Repeat.NONE, requires(30, 0, List.of(), Map.of(), List.of(), Set.of()));
        assertEquals(List.of(Block.LEVEL), QuestRules.blocks(high, v, S, 0, 25));
    }

    @Test
    void oneTimeQuestIsDoneForever() {
        Fixtures.View v = new Fixtures.View().done("a", at(1, 1, 12, 0));
        QuestDef d = q("a", Repeat.NONE, Requirements.NONE);
        assertEquals(List.of(Block.DONE), QuestRules.blocks(d, v, S, at(12, 1, 12, 0), 25));
        assertEquals(QuestState.COMPLETED, QuestRules.state(d, v, S, at(12, 1, 12, 0), false));
    }

    @Test
    void dailyRepeatOpensAtTheNextSixAm() {
        Fixtures.View v = new Fixtures.View().done("a", at(3, 10, 22, 0));
        QuestDef d = q("a", Repeat.DAILY, Requirements.NONE);
        assertEquals(Block.COOLDOWN, QuestRules.repeat(d, v, S, at(3, 11, 5, 59)));
        assertEquals(null, QuestRules.repeat(d, v, S, at(3, 11, 6, 0)));
    }

    @Test
    void weeklyRepeatOpensOnMonday() {
        // 2026-03-11 is a Wednesday.
        Fixtures.View v = new Fixtures.View().done("a", at(3, 11, 12, 0));
        QuestDef d = q("a", Repeat.WEEKLY, Requirements.NONE);
        assertEquals(Block.COOLDOWN, QuestRules.repeat(d, v, S, at(3, 15, 23, 0)));
        assertEquals(Block.COOLDOWN, QuestRules.repeat(d, v, S, at(3, 16, 5, 59)));
        assertEquals(null, QuestRules.repeat(d, v, S, at(3, 16, 6, 0)));
    }

    @Test
    void alwaysRepeatIsNeverBlocked() {
        Fixtures.View v = new Fixtures.View().done("a", at(3, 11, 12, 0));
        assertEquals(null, QuestRules.repeat(q("a", Repeat.ALWAYS, Requirements.NONE), v, S, at(3, 11, 12, 1)));
    }

    @Test
    void nearlyAvailableOnlyWhenLevelIsTheOnlyGap() {
        Fixtures.View v = new Fixtures.View();
        v.level = 8;
        QuestDef d = q("b", Repeat.NONE, requires(10, 0, List.of(), Map.of(), List.of(), Set.of()));
        assertTrue(QuestRules.nearlyAvailable(d, v, 3));
        assertFalse(QuestRules.nearlyAvailable(d, v, 1));
        QuestDef chained = q("c", Repeat.NONE, requires(10, 0, List.of("a"), Map.of(), List.of(), Set.of()));
        assertFalse(QuestRules.nearlyAvailable(chained, v, 3));
        assertEquals(QuestState.LOCKED, QuestRules.state(chained, v, S, 0, false));
    }
}
