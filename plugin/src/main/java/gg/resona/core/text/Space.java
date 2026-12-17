package gg.resona.core.text;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

/**
 * Horizontal spacing using the pack's {@code resona:space} font (a "space" provider).
 * Code points: U+F800 + n advances n pixels left (n in 1..1024) and U+F000 + n advances right.
 * Must stay in sync with {@code tools/pack/fonts.py}.
 */
public final class Space {

    public static final Key FONT = Key.key("resona", "space");
    private static final int MAX = 1024;

    private Space() {
    }

    /** Returns a component that moves the cursor by {@code px} pixels (negative = left). */
    public static Component of(int px) {
        return Component.text(chars(px)).font(FONT);
    }

    public static String chars(int px) {
        if (px == 0) return "";
        StringBuilder sb = new StringBuilder();
        int remaining = Math.abs(px);
        int base = px < 0 ? 0xF800 : 0xF000;
        while (remaining > 0) {
            int step = Math.min(remaining, MAX);
            sb.appendCodePoint(base + step);
            remaining -= step;
        }
        return sb.toString();
    }
}
