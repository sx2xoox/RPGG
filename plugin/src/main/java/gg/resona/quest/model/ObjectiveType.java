package gg.resona.quest.model;

import gg.resona.core.event.Activity;

import java.util.Locale;

/** Objective kinds and the activity that drives each. Progress comes only from {@code RpgActivityEvent}. */
public enum ObjectiveType {
    KILL(Activity.KILL),
    COLLECT(Activity.COLLECT),
    TALK(Activity.TALK),
    REACH(Activity.REACH),
    INTERACT(Activity.INTERACT),
    CRAFT(Activity.CRAFT),
    GATHER(Activity.GATHER),
    DUNGEON_CLEAR(Activity.DUNGEON_CLEAR),
    LEVEL_UP(Activity.LEVEL_UP),
    ENHANCE(Activity.ENHANCE),
    SKILL_CAST(Activity.SKILL_CAST);

    private final Activity activity;

    ObjectiveType(Activity activity) {
        this.activity = activity;
    }

    public Activity activity() {
        return activity;
    }

    /** Lang key suffix ({@code quest.objective.<id>}). */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Objectives whose progress is a threshold of a value (level reached), not a count of events. */
    public boolean threshold() {
        return this == LEVEL_UP;
    }
}
