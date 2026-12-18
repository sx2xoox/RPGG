package gg.resona.progression.title;

import java.util.Locale;

/**
 * A title ({@code content/titles/*.yml}). Purely cosmetic: shown before the name in chat and on the nameplate, never
 * grants stats. {@code name} is MiniMessage with palette tags only.
 *
 * @param hidden not listed in the title menu until owned (secret achievements, events)
 */
public record TitleDef(String id, String name, String description, Source source, int order, boolean hidden) {

    /** Where a title comes from (menu grouping). Lang {@code progression.title.source.<id>}. */
    public enum Source {
        ACHIEVEMENT, REPUTATION, SEASON, QUEST, RIFT, CODEX, SPECIAL;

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
