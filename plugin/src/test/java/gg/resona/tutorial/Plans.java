package gg.resona.tutorial;

import gg.resona.tutorial.logic.PlanSpec;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.TourStop;

import java.util.List;

/** Test fixtures: the bundled plan shape with two tour stops. */
final class Plans {

    static final List<TourStop> STOPS = List.of(
            new TourStop("garon", 2, ObjectiveKind.TALK, "garon", "무기상 가론", "가론과 대화", List.of(), null),
            new TourStop("mira", 1, ObjectiveKind.TALK, "mira", "등대지기 미라", "미라와 대화", List.of(), null),
            new TourStop("lumen_plaza", 3, ObjectiveKind.WAYSTONE, "lumen_plaza", "광장 신전", "신전 공명", List.of(), null));

    static final PlanSpec SPEC = new PlanSpec(true, 5, true, List.of(1, 2), 1, true, true, "ch1_01_letter", true);

    private Plans() {
    }

    static TutorialPlan full() {
        return TutorialPlan.build(SPEC, STOPS, o -> true);
    }
}
