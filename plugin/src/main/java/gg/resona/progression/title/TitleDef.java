package gg.resona.progression.title;

import java.util.Locale;

/**
 * A title ({@code content/titles/*.yml}). Purely cosmetic: shown before the name in chat and on the nameplate, never
 * grants stats. {@code name} is MiniMessage with palette tags only.
 *
 * @param hidden not listed in the title menu until owned (secret achievements, events)
 * @param cost   cosmetic tokens (꾸밈 증표, earned from achievement tiers) to exchange for the title in the title menu;
 *               0 = cannot be exchanged
 */
public record TitleDef(String id, String name, String description, Source source, int order, boolean hidden, int cost) {

    public TitleDef(String id, String name, String description, Source source, int order, boolean hidden) {
        this(id, name, description, source, order, hidden, 0);
    }

    public boolean exchangeable() {
        return cost > 0;
    }

    /** Where a title comes from (menu grouping). Lang {@code progression.title.source.<id>}. */
    public enum Source {
        ACHIEVEMENT, REPUTATION, SEASON, QUEST, RIFT, CODEX, SPECIAL,
        /** Exchanged for cosmetic tokens ({@code cost}). */
        TOKEN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Source parse(String raw) {
            if (raw == null) return null;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
