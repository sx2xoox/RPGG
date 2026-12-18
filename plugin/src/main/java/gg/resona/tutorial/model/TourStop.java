package gg.resona.tutorial.model;

import java.util.List;

/**
 * A place of the harbour tour (content {@code tutorial_stops}).
 *
 * @param kind        TALK (target = npc id) or WAYSTONE (target = waystone id)
 * @param name        short name for lists ("대장장이 오르반")
 * @param objective   objective line for the top bar ("대장장이 오르반과 대화")
 * @param description one or two lines for the step screen
 * @param icon        item model for menus, null = default
 */
public record TourStop(String id, int order, ObjectiveKind kind, String target, String name, String objective,
                       List<String> description, String icon) {

    public TourStop {
        description = List.copyOf(description);
        if (kind != ObjectiveKind.TALK && kind != ObjectiveKind.WAYSTONE) {
            throw new IllegalArgumentException("tour stop kind must be TALK or WAYSTONE");
        }
    }
}
