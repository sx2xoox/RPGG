package gg.resona.tutorial;

import com.google.gson.Gson;
import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.logic.Transition;
import gg.resona.tutorial.logic.TutorialMachine;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.model.Feature;
import gg.resona.tutorial.model.StepId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Relog / reload / module change: stored state is brought in line with the current plan. */
class ResumeTest {

    private final TutorialMachine full = new TutorialMachine(Plans.full());

    private static TutorialData at(StepId step) {
        TutorialData d = new TutorialData();
        d.status = Status.ACTIVE;
        d.step = step;
        return d.normalize();
    }

    @Test
    void relogMidStepKeepsProgress() {
        TutorialData d = at(StepId.TRAINING);
        d.progress.put("dummy_hits", 3);
        d.done.add("skill_1");
        assertTrue(full.resume(d, 0).isEmpty());
        assertEquals(StepId.TRAINING, d.step);
        assertEquals(3, d.progress.get("dummy_hits"));
        assertEquals("dummy_hits", full.current(d).orElseThrow().id());
    }

    @Test
    void survivesAJsonRoundTrip() {
        TutorialData d = at(StepId.GUIDE);
        d.done.add("stop.mira");
        d.rewards.add("starter");
        Gson gson = new Gson();
        TutorialData back = gson.fromJson(gson.toJson(d), TutorialData.class).normalize();
        full.resume(back, 0);
        assertEquals(StepId.GUIDE, back.step);
        assertEquals("stop.garon", full.current(back).orElseThrow().id());
        assertTrue(back.rewards.contains("starter"));
    }

    @Test
    void unknownEnumAndNullFieldsAreRepaired() {
        TutorialData d = new Gson().fromJson("{\"status\":\"ACTIVE\",\"step\":\"NO_SUCH_STEP\",\"done\":null}", TutorialData.class).normalize();
        assertEquals(Status.ACTIVE, d.status());
        assertNull(d.step);
        List<Transition> t = full.resume(d, 0);
        assertEquals(StepId.INTRO, d.step, "a lost step restarts at the first planned step");
        assertEquals(new Transition.StepEntered(StepId.INTRO), t.getFirst());
    }

    @Test
    void stepRemovedFromThePlanMovesToTheNextPlannedStep() {
        // waystone and NPC modules gone: the guide step has no objectives left and is dropped
        TutorialMachine m = new TutorialMachine(TutorialPlan.build(Plans.SPEC, Plans.STOPS,
                o -> !o.kind().needs().contains(Feature.NPC) && !o.kind().needs().contains(Feature.WAYSTONE)));
        assertTrue(m.plan().step(StepId.GUIDE).isEmpty());
        TutorialData d = at(StepId.GUIDE);
        d.done.add("stop.mira");
        d.progress.put("stop.garon", 0);
        List<Transition> t = m.resume(d, 0);
        assertEquals(StepId.TRAINING, d.step);
        assertEquals(List.of(new Transition.StepEntered(StepId.TRAINING)), t);
        assertTrue(d.progress.isEmpty());
    }

    @Test
    void stepPastTheEndOfThePlanCompletes() {
        TutorialMachine m = new TutorialMachine(TutorialPlan.build(Plans.SPEC, Plans.STOPS, o -> o.step() != StepId.QUEST));
        TutorialData d = at(StepId.QUEST);
        assertEquals(List.of(new Transition.Finished(Status.COMPLETED)), m.resume(d, 7));
        assertEquals(Status.COMPLETED, d.status());
    }

    @Test
    void stepWhoseObjectivesAreAllDoneAdvances() {
        // e.g. a stop that was not done was removed from content while the player was offline
        TutorialData d = at(StepId.GUIDE);
        d.done.add("stop.mira");
        d.done.add("stop.garon");
        d.done.add("stop.lumen_plaza");
        List<Transition> t = full.resume(d, 0);
        assertEquals(StepId.TRAINING, d.step);
        assertTrue(t.contains(new Transition.StepCompleted(StepId.GUIDE)));
    }

    @Test
    void progressOfObjectivesNoLongerInTheStepIsPruned() {
        TutorialData d = at(StepId.TRAINING);
        d.progress.put("dummy_hits", 2);
        d.progress.put("old_objective", 4);
        full.resume(d, 0);
        assertEquals(2, d.progress.get("dummy_hits"));
        assertFalse(d.progress.containsKey("old_objective"));
    }

    @Test
    void finishedAndNotStartedAreLeftAlone() {
        for (Status s : List.of(Status.NONE, Status.COMPLETED, Status.SKIPPED)) {
            TutorialData d = new TutorialData();
            d.status = s;
            d.step = StepId.GROWTH;
            assertTrue(full.resume(d, 0).isEmpty());
            assertEquals(s, d.status());
            assertNull(d.step, "normalize clears the step of a non-active tutorial");
        }
    }

    @Test
    void emptyPlanCompletesAnActiveTutorial() {
        TutorialMachine empty = new TutorialMachine(TutorialPlan.empty());
        TutorialData d = at(StepId.TRAINING);
        empty.resume(d, 0);
        assertEquals(Status.COMPLETED, d.status());
    }
}
