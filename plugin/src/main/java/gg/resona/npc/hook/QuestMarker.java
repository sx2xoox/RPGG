package gg.resona.npc.hook;

/**
 * Marker floating above an NPC for one player. Higher {@link #priority()} wins when an NPC has several quests
 * in different states (a quest ready to turn in beats a new one, which beats one in progress).
 */
public enum QuestMarker {
    NONE(null, 0),
    IN_PROGRESS("icon.ui.quest_in_progress", 1),
    REPEATABLE("icon.ui.quest_repeatable", 2),
    AVAILABLE("icon.ui.quest_available", 3),
    TURN_IN("icon.ui.quest_turnin", 4);

    private final String glyph;
    private final int priority;

    QuestMarker(String glyph, int priority) {
        this.glyph = glyph;
        this.priority = priority;
    }

    /** Glyph name drawn above the NPC, null for {@link #NONE}. */
    public String glyph() {
        return glyph;
    }

    public int priority() {
        return priority;
    }

    /** The more important of two markers. */
    public static QuestMarker max(QuestMarker a, QuestMarker b) {
        if (a == null) return b == null ? NONE : b;
        if (b == null) return a;
        return a.priority >= b.priority ? a : b;
    }
}
