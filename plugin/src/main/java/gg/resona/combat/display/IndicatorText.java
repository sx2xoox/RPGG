package gg.resona.combat.display;

import gg.resona.combat.Element;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Space;
import gg.resona.core.util.Formats;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.Locale;

/**
 * Renders combat numbers in the pack's slanted numerals ({@code font.damage.<look>.*}, coloured in full, see docs/ART.md
 * "전투 숫자"). Without them it falls back to the HUD digit font, then to bold vanilla text, so the server stays readable
 * before the pack is built.
 */
public final class IndicatorText {

    /** Colouring of the numerals; {@code rims} outlines decide how far they overlap (KERN in damage_font.py). */
    public enum Look {
        PHYSICAL(1, Palette.TEXT), FIRE(1, TextColor.color(0xFF7A3D)), FROST(1, TextColor.color(0x8FDCFF)),
        LIGHTNING(1, TextColor.color(0xFFE45C)), VOID(1, TextColor.color(0xA978FF)), HOLY(1, TextColor.color(0xFFF2B0)),
        CRIT(2, Palette.PRIMARY), HURT(2, Palette.HP), HEAL(1, Palette.SUCCESS);

        final int kerning;
        final TextColor fallback;

        Look(int rims, TextColor fallback) {
            this.kerning = rims == 1 ? -3 : -4;
            this.fallback = fallback;
        }

        String prefix() {
            return "font.damage." + name().toLowerCase(Locale.ROOT) + ".";
        }

        /** Look of a hit of {@code element}. */
        public static Look of(Element element) {
            for (Look l : values()) if (l.name().equals(element.name())) return l;
            return PHYSICAL;
        }
    }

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
    public static Component number(String s, Look look) {
        if (drawable(look.prefix(), s)) return glyphs(look.prefix(), s, null, look.kerning);
        if (drawable(DIGITS, s)) return glyphs(DIGITS, s, look.fallback, -1);
        return Component.text(s, look.fallback).decorate(TextDecoration.BOLD);
    }

    /** Critical number on its jagged plate. The plate is drawn first and the pen stepped back over it. */
    public static Component crit(String s) {
        Look look = Look.CRIT;
        Component num = number(s, look);
        if (!drawable(look.prefix(), s)) return num;
        int width = width(look.prefix(), s, look.kerning);
        String plate = width > WIDE_CRIT ? "font.damage.burst_l" : "font.damage.burst_s";
        if (!Glyphs.has(plate)) return num;
        int over = Glyphs.get(plate).width() - width;
        int left = over / 2;
        return Component.text().append(Glyphs.get(plate).component())
                .append(Space.of(-(width + over - left))).append(num).append(Space.of(over - left)).build();
    }

    /** Numbers wider than this take the long plate. */
    private static final int WIDE_CRIT = 36;

    static int width(String prefix, String s, int kerning) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) w += Glyphs.get(prefix + suffix(s.charAt(i))).width() + (i > 0 ? kerning : 0);
        return w;
    }

    private static Component glyphs(String prefix, String s, TextColor color, int kerning) {
        TextComponent.Builder b = Component.text();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && kerning != 0) b.append(Space.of(kerning));
            var g = Glyphs.get(prefix + suffix(s.charAt(i)));
            b.append(color == null ? g.component() : g.component(color));
        }
        return b.build();
    }
}
