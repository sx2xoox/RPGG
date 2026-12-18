package gg.resona.tutorial;

import gg.resona.tutorial.logic.PlanSpec;
import gg.resona.tutorial.logic.ReminderPolicy;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.model.Feature;
import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.StepId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Plan construction (availability filtering) and the reminder policy. */
class PlanTest {

    private static List<String> ids(TutorialPlan plan, StepId step) {
        return plan.step(step).orElseThrow().objectives().stream().map(Objective::id).toList();
    }

    @Test
    void fullPlanHasEveryStepInOrder() {
        TutorialPlan p = Plans.full();
        assertEquals(List.of(StepId.values()), p.steps().stream().map(TutorialPlan.Step::id).toList());
        assertEquals(List.of("stop.mira", "stop.garon", "stop.lumen_plaza"), ids(p, StepId.GUIDE));
        assertEquals(List.of("dummy_hits", "stance", "skill_1", "skill_2", "dodge"), ids(p, StepId.TRAINING));
        assertEquals(List.of("quest_accept", "depart"), ids(p, StepId.QUEST));
        assertEquals(5, p.objective("dummy_hits").orElseThrow().required());
        assertEquals("2", p.objective("skill_2").orElseThrow().target());
        assertEquals(1, p.position(StepId.INTRO));
        assertEquals(6, p.size());
    }

    @Test
    void missingModulesDropObjectivesAndEmptySteps() {
        TutorialPlan p = TutorialPlan.build(Plans.SPEC, Plans.STOPS, o -> !o.kind().needs().contains(Feature.CLASS)
                && !o.kind().needs().contains(Feature.QUEST));
        assertTrue(p.step(StepId.CLASS).isEmpty());
        assertEquals(List.of("dummy_hits", "dodge"), ids(p, StepId.TRAINING));
        assertEquals(List.of("depart"), ids(p, StepId.QUEST));
        assertEquals(StepId.GUIDE, p.after(StepId.INTRO).orElseThrow().id());
        assertEquals(StepId.GUIDE, p.atOrAfter(StepId.CLASS).orElseThrow().id());
        assertEquals(2, p.position(StepId.GUIDE));
    }

    @Test
    void specSwitchesShapeThePlan() {
        PlanSpec spec = new PlanSpec(false, 0, false, List.of(0, 3, 9), 0, false, false, null, false);
        TutorialPlan p = TutorialPlan.build(spec, List.of(), o -> true);
        assertEquals(List.of(StepId.CLASS, StepId.TRAINING), p.steps().stream().map(TutorialPlan.Step::id).toList());
        assertEquals(List.of("skill_3"), ids(p, StepId.TRAINING), "only slots 1-5");
        assertFalse(p.after(StepId.TRAINING).isPresent());
    }

    @Test
    void objectivesMustBelongToTheirStep() {
        assertThrows(IllegalArgumentException.class, () -> TutorialPlan.of(List.of(
                new TutorialPlan.Step(StepId.GUIDE, List.of(Objective.of("x", StepId.QUEST, ObjectiveKind.DEPART))))));
        assertThrows(IllegalArgumentException.class, () -> TutorialPlan.of(List.of(
                new TutorialPlan.Step(StepId.GUIDE, List.of(Objective.of("x", StepId.GUIDE, ObjectiveKind.TALK))),
                new TutorialPlan.Step(StepId.QUEST, List.of(Objective.of("x", StepId.QUEST, ObjectiveKind.DEPART))))));
    }

    @Test
    void stopIdsComeFromThePrefix() {
        assertEquals("garon", Plans.full().objective("stop.garon").orElseThrow().stopId());
        assertEquals(null, Plans.full().objective("depart").orElseThrow().stopId());
    }

    @Test
    void reminderPolicy() {
        ReminderPolicy r = new ReminderPolicy(150_000, 120_000, 2);
        assertFalse(r.due(100_000, 0, 0, 0), "not idle long enough");
        assertTrue(r.due(150_000, 0, 0, 0));
        assertFalse(r.due(200_000, 0, 150_000, 1), "gap not over");
        assertTrue(r.due(270_000, 0, 150_000, 1));
        assertFalse(r.due(900_000, 0, 270_000, 2), "per-step cap");
        assertFalse(new ReminderPolicy(0, 1, 3).due(Long.MAX_VALUE, 0, 0, 0), "idle 0 disables");
    }
}
