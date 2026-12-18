package gg.resona.tutorial.logic;

import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.StepId;

/** What a state change did, in order, so the runtime can present it (sounds, titles, rewards). */
public sealed interface Transition {

    /** The tutorial went from NONE (or a finished state, by an admin) to ACTIVE. */
    record Started() implements Transition {
    }

    record StepEntered(StepId step) implements Transition {
    }

    record ObjectiveDone(Objective objective) implements Transition {
    }

    record StepCompleted(StepId step) implements Transition {
    }

    /** Progress changed without completing an objective. */
    record Progressed(Objective objective, int count) implements Transition {
    }

    /** COMPLETED or SKIPPED. */
    record Finished(Status status) implements Transition {
    }
}
