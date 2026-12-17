package gg.resona.quest.model;

import java.util.Locale;

/**
 * When a turned-in quest can be taken again. Bounties never use this: the board offers them per reset period.
 */
public enum Repeat {
    /** Once per character. */
    NONE,
    /** Again after the next daily reset. */
    DAILY,
    /** Again after the next weekly reset. */
    WEEKLY,
    /** Right away. */
    ALWAYS;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
