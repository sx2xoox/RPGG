package gg.resona.combat.display;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Space;
import gg.resona.core.util.Formats;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Renders damage numbers. Preference order:
 * <ol>
 *   <li>the dedicated damage font ({@code font.damage.*}, bold outlined digits, −1 px kerning),</li>
 *   <li>the HUD digit font ({@code font.digits.*}, drawn with −1 px kerning so outlines overlap),</li>
 *   <li>bold vanilla text, so the server stays readable before the pack is built.</li>
 * </ol>
 * Digit glyphs are white/two-tone and tinted with the element or feedback color.
 */
public final class IndicatorText {

    private static final String DAMAGE = "font.damage.";
    private static final String DIGITS = "font.digits.";

    private IndicatorText() {
    }

    /** Glyph suffix for one character of a formatted number, or null if the character has no glyph. */
    static String suffix(char c) {
        if (c >= '0' && c <= '9') return String.valueOf(c);
        return switch (c) {
            case ',' -> "comma";
            case '.' -> "dot";
            case 'K' -> "k";
            case 'M' -> "m";
            case 'B' -> "b";
            case '+' -> "plus";
            case '-' -> "minus";
            default -> null;
        };
    }

    /** Number formatting used by indicators: grouped integer below 10,000, compact (12.3K) above. */
    public static String format(double amount) {
        if (amount > 0 && amount < 1) return "1";
        return Formats.compact(amount);
    }

    /** True when every character of {@code s} has a glyph under {@code prefix}. */
    static boolean drawable(String prefix, String s) {
        for (int i = 0; i < s.length(); i++) {
            String g = suffix(s.charAt(i));
            if (g == null || !Glyphs.has(prefix + g)) return false;
        }
        return true;
    }

    /** Number component in the best available pixel font, or bold fallback text. */
    public static Component number(String s, TextColor color) {
        if (drawable(DAMAGE, s)) return glyphs(DAMAGE, s, color, -1);
        if (drawable(DIGITS, s)) return glyphs(DIGITS, s, color, -1);
        return Component.text(s, color).decorate(TextDecoration.BOLD);
    }

    private static Component glyphs(String prefix, String s, TextColor color, int kerning) {
        TextComponent.Builder b = Component.text();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && kerning != 0) b.append(Space.of(kerning));
            b.append(Glyphs.get(prefix + suffix(s.charAt(i))).component(color));
        }
        return b.build();
    }

    /** Optional prefix glyph (crit burst, element icon) followed by a 1 px gap; empty when absent from the pack. */
    public static Component glyphOrEmpty(String name) {
        if (!Glyphs.has(name)) return Component.empty();
        return Component.empty().append(Glyphs.get(name).component()).append(Space.of(1));
    }
}
