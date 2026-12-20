package gg.resona.npc.hook;

/**
 * Marker floating above an NPC for one player. Higher {@link #priority()} wins when an NPC has several quests
 * in different states (a quest ready to turn in beats a new one, which beats one in progress); within one state
 * a main-story quest beats a side quest, so the main quest is recognisable from the world, not only in the
 * journal. Main markers carry the same !/? inside a gold diamond ring (glyph {@code icon.ui.quest_main_*}).
 */
public enum QuestMarker {
    NONE(null, 0),
    IN_PROGRESS("icon.ui.quest_in_progress", 10),
    MAIN_IN_PROGRESS("icon.ui.quest_main_in_progress", 11),
    REPEATABLE("icon.ui.quest_repeatable", 20),
    AVAILABLE("icon.ui.quest_available", 30),
    MAIN_AVAILABLE("icon.ui.quest_main_available", 31),
    TURN_IN("icon.ui.quest_turnin", 40),
    MAIN_TURN_IN("icon.ui.quest_main_turnin", 41);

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

    /** True for the main-story variants. */
    public boolean main() {
        return name().startsWith("MAIN_");
    }

    /** The marker of one quest state, main-story or not. */
    public static QuestMarker of(QuestMarker state, boolean main) {
        if (!main) return state;
        return switch (state) {
            case IN_PROGRESS -> MAIN_IN_PROGRESS;
            case AVAILABLE -> MAIN_AVAILABLE;
            case TURN_IN -> MAIN_TURN_IN;
            default -> state;
        };
    }

    /** The more important of two markers. */
    public static QuestMarker max(QuestMarker a, QuestMarker b) {
        if (a == null) return b == null ? NONE : b;
        if (b == null) return a;
        return a.priority >= b.priority ? a : b;
    }
}
