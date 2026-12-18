package gg.resona.ui.hub;

import java.util.Locale;

/**
 * What a hub tile opens, written {@code open: <builtin>}, {@code open: action:<prefix>[:<arg>]} or
 * {@code open: command:<command line without slash>} in {@code content/main_menu}.
 */
public sealed interface HubTarget {

    /** A screen the ui module opens itself (with a back button to the hub where the target supports it). */
    record Builtin(Builtin.Id id) implements HubTarget {
        public enum Id {
            CHARACTER, EQUIPMENT, SKILLS, TALENTS, JOURNAL, WAYSTONES, MARKET, MAIL, BANK, BANK_SHARED, PROFESSIONS,
            TUTORIAL, SETTINGS, CHARACTER_SELECT;

            public String id() {
                return name().toLowerCase(Locale.ROOT);
            }

            public static Id parse(String raw) {
                try {
                    return valueOf(raw.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
        }
    }

    /** An {@code ActionRegistry} action published by another module ({@code codex}, {@code guild}, ...). */
    record Action(String action) implements HubTarget {
    }

    /** A player command run as the player (for screens only reachable through a command). */
    record Command(String line) implements HubTarget {
    }

    /** Parses the {@code open} value; null when the syntax is wrong (unknown builtin, empty action or command). */
    static HubTarget parse(String raw) {
        if (raw == null) return null;
        String v = raw.trim();
        if (v.regionMatches(true, 0, "action:", 0, 7)) {
            String a = v.substring(7).trim();
            return a.isEmpty() ? null : new Action(a);
        }
        if (v.regionMatches(true, 0, "command:", 0, 8)) {
            String c = v.substring(8).trim();
            if (c.startsWith("/")) c = c.substring(1).trim();
            return c.isEmpty() ? null : new Command(c);
        }
        Builtin.Id id = Builtin.Id.parse(v);
        return id == null ? null : new Builtin(id);
    }
}
