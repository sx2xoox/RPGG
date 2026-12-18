package gg.resona.tutorial.model;

import java.util.Objects;

/**
 * One objective of a step.
 *
 * @param id       unique over the whole plan ({@code dummy_hits}, {@code stop.garon}); stored in character data
 * @param step     the step it belongs to
 * @param kind     what it waits for
 * @param target   npc id, waystone id, skill slot, quest id; "" when unused
 * @param required count to reach (≥ 1)
 */
public record Objective(String id, StepId step, ObjectiveKind kind, String target, int required) {

    public Objective {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(kind, "kind");
        target = target == null ? "" : target;
        required = Math.max(1, required);
    }

    public static Objective of(String id, StepId step, ObjectiveKind kind) {
        return new Objective(id, step, kind, "", 1);
    }

    /** Stop objectives carry the stop id after {@code stop.}. */
    public String stopId() {
        return id.startsWith(STOP_PREFIX) ? id.substring(STOP_PREFIX.length()) : null;
    }

    public static final String STOP_PREFIX = "stop.";
}
