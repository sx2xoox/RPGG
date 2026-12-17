package gg.resona.npc.hook;

import java.util.Locale;

/** Quest state as seen from a dialogue condition ({@code quest: {id, state}}). */
public enum QuestState {
    /** Requirements not met yet (level, previous quest). */
    LOCKED,
    /** Can be accepted now. */
    AVAILABLE,
    /** Accepted, objectives not complete. */
    ACTIVE,
    /** Objectives complete, waiting to be turned in. */
    READY,
    /** Turned in (and not repeatable right now). */
    COMPLETED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static QuestState parse(String raw) {
        return valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
