package gg.resona.zone.logic;

/** How dangerous a zone's level range is for a player; drives the color of the level text. */
public enum DangerLevel {
    /** Zone has no level range. */
    NONE("text"),
    /** Far below the player: no challenge. */
    TRIVIAL("muted"),
    /** Somewhat below the player. */
    EASY("info"),
    /** Within the range. */
    FAIR("success"),
    /** Below the minimum. */
    HARD("warning"),
    /** Far below the minimum. */
    DEADLY("error");

    /** Levels under the minimum that are still HARD rather than DEADLY. */
    public static final int HARD_MARGIN = 5;
    /** Levels over the maximum that still count as EASY rather than TRIVIAL. */
    public static final int EASY_MARGIN = 8;

    private final String color;

    DangerLevel(String color) {
        this.color = color;
    }

    /** Palette color name ({@code <c:...>}). */
    public String color() {
        return color;
    }

    public static DangerLevel of(int playerLevel, int min, int max) {
        if (min <= 0) return NONE;
        if (playerLevel < min - HARD_MARGIN) return DEADLY;
        if (playerLevel < min) return HARD;
        if (playerLevel <= max) return FAIR;
        if (playerLevel <= max + EASY_MARGIN) return EASY;
        return TRIVIAL;
    }
}
