package gg.resona.quest;

import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.Repeat;
import gg.resona.quest.model.Requirements;
import gg.resona.quest.model.Stage;
import org.junit.jupiter.api.Test;

import static gg.resona.quest.Fixtures.objective;
import static gg.resona.quest.Fixtures.quest;
import static gg.resona.quest.Fixtures.stage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionTest {

    private final Stage first = stage("first", false,
            objective("a", ObjectiveType.KILL, 3), objective("b", ObjectiveType.REACH, 1));
    private final Stage second = stage("second", true,
            objective("c", ObjectiveType.TALK, 1), objective("d", ObjectiveType.KILL, 2));
    private final QuestDef def = quest("q", Repeat.NONE, Requirements.NONE, first, second);

    private ActiveQuest fresh() {
        return new ActiveQuest("q", first.objectives().size(), 0, 5);
    }

    @Test
    void addClampsToTheCount() {
        ActiveQuest a = fresh();
        assertEquals(2, Progression.add(first, a, 0, 2));
        assertEquals(1, Progression.add(first, a, 0, 5));
        assertEquals(3, a.get(0));
        assertEquals(0, Progression.add(first, a, 0, 1));
        assertEquals(0, Progression.add(first, a, 1, 0));
    }

    @Test
    void unorderedStageTakesAnyObjective() {
        ActiveQuest a = fresh();
        assertTrue(Progression.open(first, a, 1));
        assertEquals(1, Progression.add(first, a, 1, 1));
        assertEquals(0, Progression.current(first, a));
    }

    @Test
    void stageAdvancesOnlyWhenDoneAndResetsCounters() {
        ActiveQuest a = fresh();
        Progression.add(first, a, 0, 3);
        assertFalse(Progression.advance(def, a));
        Progression.add(first, a, 1, 1);
        assertTrue(Progression.stageDone(first, a));
        assertFalse(Progression.ready(def, a));
        assertTrue(Progression.advance(def, a));
        assertEquals(1, a.stage);
        assertEquals(2, a.progress.size());
        assertEquals(0, a.get(0));
        assertEquals(0, a.get(1));
    }

    @Test
    void orderedStageWaitsForEarlierObjectives() {
        ActiveQuest a = fresh();
        a.stage = 1;
        a.resetProgress(2);
        assertFalse(Progression.open(second, a, 1));
        assertEquals(0, Progression.add(second, a, 1, 1));
        assertEquals(1, Progression.add(second, a, 0, 1));
        assertTrue(Progression.open(second, a, 1));
        assertEquals(2, Progression.add(second, a, 1, 2));
    }

    @Test
    void lastStageMakesTheQuestReadyWithoutAdvancing() {
        ActiveQuest a = fresh();
        a.stage = 1;
        a.resetProgress(2);
        Progression.add(second, a, 0, 1);
        Progression.add(second, a, 1, 2);
        assertTrue(Progression.ready(def, a));
        assertFalse(Progression.advance(def, a));
        assertEquals(1, a.stage);
        assertEquals(1.0, Progression.fraction(def, a), 1e-9);
    }

    @Test
    void heldCountsGoUpAndDownAndRespectOrder() {
        ActiveQuest a = fresh();
        a.stage = 1;
        a.resetProgress(2);
        assertFalse(Progression.setHeld(second, a, 1, 2));
        assertEquals(0, a.get(1));
        Progression.add(second, a, 0, 1);
        assertTrue(Progression.setHeld(second, a, 1, 5));
        assertEquals(2, a.get(1));
        assertTrue(Progression.setHeld(second, a, 1, 1));
        assertEquals(1, a.get(1));
    }

    @Test
    void fractionCountsFinishedStagesWhole() {
        ActiveQuest a = fresh();
        assertEquals(0.0, Progression.fraction(def, a), 1e-9);
        Progression.add(first, a, 0, 3);
        assertEquals(0.25, Progression.fraction(def, a), 1e-9);
        Progression.add(first, a, 1, 1);
        Progression.advance(def, a);
        assertEquals(0.5, Progression.fraction(def, a), 1e-9);
    }
}
