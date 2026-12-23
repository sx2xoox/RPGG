package gg.resona.tutorial;

import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.logic.Transition;
import gg.resona.tutorial.logic.TutorialMachine;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.StepId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Step state machine transitions. */
class TutorialMachineTest {

    private final TutorialMachine m = new TutorialMachine(Plans.full());

    private static TutorialData fresh() {
        return new TutorialData().normalize();
    }

    /** Completes every objective of the current step. */
    private void finishStep(TutorialData d) {
        for (Objective o : m.pending(d)) m.complete(d, o.id(), 1);
    }

    @Test
    void startEntersFirstStep() {
        TutorialData d = fresh();
        List<Transition> t = m.start(d, 100);
        assertEquals(Status.ACTIVE, d.status());
        assertEquals(StepId.INTRO, d.step);
        assertEquals(100, d.startedAt);
        assertInstanceOf(Transition.Started.class, t.get(0));
        assertEquals(new Transition.StepEntered(StepId.INTRO), t.get(1));
        assertTrue(m.start(d, 200).isEmpty(), "start twice does nothing");
    }

    @Test
    void completingAStepEntersTheNext() {
        TutorialData d = fresh();
        m.start(d, 0);
        List<Transition> t = m.complete(d, "intro", 1);
        assertEquals(List.of(new Transition.ObjectiveDone(m.plan().objective("intro").orElseThrow()),
                new Transition.StepCompleted(StepId.INTRO), new Transition.StepEntered(StepId.CLASS)), t);
        assertEquals(StepId.CLASS, d.step);
    }

    @Test
    void progressCountsUpAndClamps() {
        TutorialData d = fresh();
        m.start(d, 0);
        m.jump(d, StepId.TRAINING, 0);
        List<Transition> t = m.progress(d, "dummy_hits", 2, 1);
        assertEquals(List.of(new Transition.Progressed(m.plan().objective("dummy_hits").orElseThrow(), 2)), t);
        assertEquals(2, d.progress.get("dummy_hits"));
        m.progress(d, "dummy_hits", 99, 2);
        assertTrue(d.done.contains("dummy_hits"));
        assertFalse(d.progress.containsKey("dummy_hits"));
        assertEquals(5, m.count(d, m.plan().objective("dummy_hits").orElseThrow()));
        assertTrue(m.progress(d, "dummy_hits", 1, 3).isEmpty(), "done objectives ignore further progress");
        assertTrue(m.progress(d, "dummy_hits", 0, 3).isEmpty());
    }

    @Test
    void objectivesOfOtherStepsAreIgnored() {
        TutorialData d = fresh();
        m.start(d, 0);
        assertTrue(m.complete(d, "skill_1", 1).isEmpty());
        assertTrue(m.complete(d, "no_such_objective", 1).isEmpty());
        assertFalse(d.done.contains("skill_1"));
        assertEquals(StepId.INTRO, d.step);
    }

    @Test
    void currentIsFirstPendingInPlanOrder() {
        TutorialData d = fresh();
        m.start(d, 0);
        m.jump(d, StepId.GUIDE, 0);
        assertEquals("stop.mira", m.current(d).orElseThrow().id(), "stops sorted by order");
        m.complete(d, "stop.garon", 1);
        assertEquals("stop.mira", m.current(d).orElseThrow().id(), "any order is accepted");
        assertEquals(2, m.pending(d).size());
    }

    @Test
    void walkingEveryStepCompletes() {
        TutorialData d = fresh();
        m.start(d, 0);
        int guard = 0;
        while (d.status() == Status.ACTIVE && guard++ < 20) finishStep(d);
        assertEquals(Status.COMPLETED, d.status());
        assertNull(d.step);
        assertTrue(d.progress.isEmpty());
        assertEquals(1, d.finishedAt);
    }

    @Test
    void lastObjectiveFinishes() {
        TutorialData d = fresh();
        m.start(d, 0);
        m.jump(d, StepId.QUEST, 0);
        m.complete(d, "quest_accept", 5);
        List<Transition> t = m.complete(d, "depart", 6);
        assertEquals(new Transition.StepCompleted(StepId.QUEST), t.get(1));
        assertEquals(new Transition.Finished(Status.COMPLETED), t.get(2));
    }

    @Test
    void skipFromNoneOrActiveOnlyOnce() {
        TutorialData a = fresh();
        assertEquals(List.of(new Transition.Finished(Status.SKIPPED)), m.skip(a, 5));
        assertEquals(Status.SKIPPED, a.status());
        assertTrue(m.skip(a, 6).isEmpty());
        assertTrue(m.start(a, 7).isEmpty(), "a skipped tutorial does not restart by itself");

        TutorialData b = fresh();
        m.start(b, 0);
        m.complete(b, "intro", 0);
        m.skip(b, 9);
        assertEquals(Status.SKIPPED, b.status());
        assertNull(b.step);
    }

    @Test
    void forceCompleteFromAnyUnfinishedState() {
        TutorialData d = fresh();
        assertEquals(List.of(new Transition.Finished(Status.COMPLETED)), m.forceComplete(d, 1));
        assertTrue(m.forceComplete(d, 2).isEmpty());
        TutorialData s = fresh();
        m.skip(s, 0);
        m.forceComplete(s, 3);
        assertEquals(Status.COMPLETED, s.status());
    }

    @Test
    void jumpReopensLaterObjectivesAndRestartsFinished() {
        TutorialData d = fresh();
        m.start(d, 0);
        int guard = 0;
        while (d.status() == Status.ACTIVE && guard++ < 20) finishStep(d);
        List<Transition> t = m.jump(d, StepId.TRAINING, 10);
        assertInstanceOf(Transition.Started.class, t.get(0));
        assertEquals(StepId.TRAINING, d.step);
        assertTrue(d.done.contains("intro"), "earlier steps stay done");
        assertFalse(d.done.contains("dummy_hits"));
        assertFalse(d.done.contains("depart"));
        assertEquals(0, d.finishedAt);
    }

    @Test
    void jumpToUnplannedStepUsesTheNextOne() {
        TutorialMachine noGuide = new TutorialMachine(TutorialPlan.build(Plans.SPEC, List.of(), o -> true));
        TutorialData d = fresh();
        noGuide.start(d, 0);
        noGuide.jump(d, StepId.GUIDE, 0);
        assertEquals(StepId.TRAINING, d.step);
    }

    @Test
    void resetKeepsRewardsAndTips() {
        TutorialData d = fresh();
        m.start(d, 0);
        d.rewards.add("starter");
        d.tips.add("loot");
        d.offers = 2;
        m.complete(d, "intro", 0);
        TutorialMachine.reset(d);
        assertEquals(Status.NONE, d.status());
        assertNull(d.step);
        assertTrue(d.done.isEmpty());
        assertEquals(0, d.offers);
        assertTrue(d.rewards.contains("starter"));
        assertTrue(d.tips.contains("loot"));
    }

    @Test
    void emptyPlanCompletesOnStart() {
        TutorialMachine empty = new TutorialMachine(TutorialPlan.empty());
        TutorialData d = fresh();
        List<Transition> t = empty.start(d, 0);
        assertEquals(List.of(new Transition.Started(), new Transition.Finished(Status.COMPLETED)), t);
    }

    @Test
    void stepWithEveryObjectiveAlreadyDoneIsPassedThrough() {
        TutorialData d = fresh();
        d.done.add("class_welcome");
        m.start(d, 0);
        List<Transition> t = m.complete(d, "intro", 0);
        assertEquals(StepId.GUIDE, d.step);
        assertTrue(t.contains(new Transition.StepCompleted(StepId.CLASS)));
    }
}
