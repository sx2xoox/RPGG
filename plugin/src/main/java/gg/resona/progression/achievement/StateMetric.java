package gg.resona.progression.achievement;

import java.util.Locale;

/**
 * Values achievements read from the current state instead of counting events. Evaluated on character load, after the
 * progression module changes something, and on a slow sweep. {@code param} meaning is noted per metric.
 */
public enum StateMetric {
    /** Current character level. */
    LEVEL(false),
    /** Current character paragon level. */
    PARAGON(false),
    /** Constellation points spent by the current character. */
    CONSTELLATION_POINTS(false),
    /** Keystones lit by the current character. */
    KEYSTONES(false),
    /** Achievement points of the account. */
    ACHIEVEMENT_POINTS(false),
    /** Unlocked achievement tiers; param = category id (optional). */
    ACHIEVEMENTS(true),
    /** Titles owned by the account. */
    TITLES(false),
    /** Highest rank in a faction; param = faction id (optional = any faction). */
    REPUTATION_RANK(true),
    /** Factions at their top rank. */
    REPUTATION_MAXED(false),
    /** Monsters with at least one codex milestone. */
    CODEX_MONSTERS(false),
    /** Sum of monster milestones; param = codex category (optional). */
    CODEX_MONSTER_TIERS(true),
    /** Monsters with every milestone. */
    CODEX_MONSTERS_COMPLETE(false),
    /** Discovered item definitions; param = item category (optional). */
    CODEX_ITEMS(true),
    /** Discovered zones. */
    CODEX_ZONES(false),
    /** Discovered points of interest. */
    CODEX_POIS(false),
    /** Unlocked lore entries. */
    CODEX_LORE(false),
    /** Current gold balance of the character. */
    GOLD(false),
    /** 1 while in a guild. */
    GUILD(false),
    /** Members (including the player) of the current party. */
    PARTY_SIZE(false),
    /** Friends on the account. */
    FRIENDS(false),
    /** Season journey tier of the current character in the running season. */
    SEASON_TIER(false),
    /** Cosmetics collected by the account (cosmetic module); param = appearances, dyes, pets or mounts (optional = all). */
    COSMETICS(true);

    private final boolean takesParam;
    private final String id = name().toLowerCase(Locale.ROOT);

    StateMetric(boolean takesParam) {
        this.takesParam = takesParam;
    }

    public boolean takesParam() {
        return takesParam;
    }

    public String id() {
        return id;
    }

    public static StateMetric parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
