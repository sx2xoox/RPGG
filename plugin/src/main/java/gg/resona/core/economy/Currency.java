package gg.resona.core.economy;

import java.util.Locale;

/** Character-bound currencies. Lang key {@code currency.<id>}, glyph {@code icon.currency.<id>}. */
public enum Currency {
    /** Soft currency. */
    GOLD,
    /** Crafting currency from salvage/rifts/bosses. */
    SHARD,
    /** Bounty tokens for reputation vendors. */
    BOUNTY_TOKEN,
    /** Rift crystals for keys and ascended gear. */
    RIFT_CRYSTAL,
    /** Artisan seals: crafting/cooking commissions, fishing tournaments and race medals (activity module). */
    ARTISAN_SEAL;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Currency parse(String raw) {
        return valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
