package gg.resona.progression.codex;

import java.util.List;
import java.util.Locale;

/**
 * A lore entry of the codex ({@code content/codex/*.yml}, {@code type: lore}). Unlocked account-wide by any of its
 * {@code unlocks}, or directly when a point of interest names it ({@code codex:} in zone content).
 *
 * @param source  who tells it (shown under the title), may be empty
 * @param text    paragraphs (MiniMessage, palette tags only)
 */
public record LoreDef(String id, String title, Category category, String source, String portrait, int order,
                      List<String> text, List<Unlock> unlocks) {

    public enum Category {
        HISTORY, PLACES, PEOPLE, FACTIONS, RUMORS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Category parse(String raw) {
            if (raw == null) return null;
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    /** Unlock trigger kinds. {@code value} is the id; {@code min} applies to flags. */
    public enum UnlockKind { POI, ZONE, FLAG, QUEST, ITEM, KILL, TALK }

    public record Unlock(UnlockKind kind, String value, int min) {
    }

    public LoreDef {
        text = List.copyOf(text);
        unlocks = List.copyOf(unlocks);
    }
}
