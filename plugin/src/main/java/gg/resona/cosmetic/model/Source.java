package gg.resona.cosmetic.model;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * One way to earn a cosmetic ({@code sources:} list). {@code ref} is the table, shop, recipe, faction, season or
 * achievement id; {@code number} the rank, tier or token cost; {@code note} free text for events.
 */
public record Source(Type type, @Nullable String ref, int number, @Nullable String note) {

    public enum Type {
        DROP("table", false), SHOP("shop", false), CRAFT("recipe", false), REPUTATION("faction", false),
        SEASON("season", false), ACHIEVEMENT("id", true), TOKENS(null, false), EVENT(null, false), STARTER(null, true);

        private final String refKey;
        private final boolean automatic;

        Type(String refKey, boolean automatic) {
            this.refKey = refKey;
            this.automatic = automatic;
        }

        /** Key of the referenced id in YAML, or null when the type references nothing. */
        public @Nullable String refKey() {
            return refKey;
        }

        /** Granted by the module itself (achievement tiers, first login) rather than through an item. */
        public boolean automatic() {
            return automatic;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Type parse(String s) {
            if (s == null) return null;
            try {
                return valueOf(s.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    /** Distinct "kind of activity" used for the two-sources rule (drop tables of any zone count once). */
    public String family() {
        return type.id();
    }
}
