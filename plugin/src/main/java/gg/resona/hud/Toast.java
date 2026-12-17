package gg.resona.hud;

import net.kyori.adventure.text.Component;

import java.util.Objects;

/**
 * A HUD notification (no vanilla title): a framed one-line strip stacked in the action bar above the skill bar
 * (newest lowest; on the top title lines when the pack lacks the action-bar rows), shown for a few seconds, up to
 * three at once. Build with {@link #of} and the {@code with*} methods, show with {@link HudService#notify}.
 *
 * @param kind     frame style and sigil (art {@code hud.toast.left_<kind>})
 * @param text     one line; colour and bold are kept, inline glyphs are dropped (glyph HUD)
 * @param icon     optional inline glyph drawn before the text (e.g. {@code icon.currency.gold}), or null. In the
 *                 action bar the row variant {@code <icon>@toast<r>} is used; without it the icon is left out
 * @param priority display priority
 * @param key      merge key: a notification with the same key replaces the shown one and restarts its timer;
 *                 null never merges
 * @param millis   display time; 0 = the configured default
 */
public record Toast(Kind kind, Component text, String icon, Priority priority, String key, long millis) {

    /** Strip styles of the art kit (ART.md §13.2 {@code hud.toast.left_<kind>}). */
    public enum Kind {
        /** Cyan, "i". General information. */
        INFO,
        /** Orange, "!". Quest updates. */
        QUEST,
        /** Violet, sparkle. Item and currency pickups. */
        LOOT,
        /** Green, "^". Levels and progression. */
        LEVEL,
        /** Red, "×". Failures, warnings. */
        WARN,
        /** Rose, crown. Achievements and titles. */
        ACHIEVE;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Display priority. A higher priority replaces a lower one when the stack is full; equal ones wait. */
    public enum Priority {
        LOW, NORMAL, HIGH, CRITICAL
    }

    public Toast {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(priority, "priority");
        millis = Math.max(0, millis);
    }

    public static Toast of(Kind kind, Component text) {
        return new Toast(kind, text, null, Priority.NORMAL, null, 0);
    }

    public Toast withIcon(String glyph) {
        return new Toast(kind, text, glyph, priority, key, millis);
    }

    public Toast withPriority(Priority p) {
        return new Toast(kind, text, icon, p, key, millis);
    }

    public Toast withKey(String mergeKey) {
        return new Toast(kind, text, icon, priority, mergeKey, millis);
    }

    public Toast withMillis(long ms) {
        return new Toast(kind, text, icon, priority, key, ms);
    }
}
