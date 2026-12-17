package gg.resona.hud.layout;

import gg.resona.core.text.Glyphs;

/**
 * Pixel-font numerals for the HUD ({@code hud.font.*} 4×5 bold and {@code hud.small.*} 3×5, ART.md §13.1).
 *
 * <p>Maps a string to glyph names character by character, measures it and draws it centred or right-aligned.
 * Glyph cells carry a 1 px outline, so every glyph is followed by a {@code kern} of −2 (outlines overlap, bodies
 * keep a 1 px gap). Variants place the same bitmap at another height: {@code @bar} (inside HP/MP bars),
 * {@code @skill} (cooldown seconds on a skill icon), {@code @stack} (status stacks), {@code @boss} (boss bar).
 * Characters: {@code 0-9 , / K M B . % + - : x s} (letters case-insensitive except {@code x}/{@code s} which are
 * already lower case).
 */
public final class HudText {

    public enum Family {
        /** 4×5 bold numerals (cell 6×7). */
        FONT("hud.font."),
        /** 3×5 numerals (cell 5×7). */
        SMALL("hud.small.");

        final String prefix;

        Family(String prefix) {
            this.prefix = prefix;
        }

        public String prefix() {
            return prefix;
        }
    }

    private final Family family;
    private final String variant;
    private final int kern;
    private final Glyphs.Glyph[] table = new Glyphs.Glyph[128];
    private final boolean complete;

    /**
     * @param variant glyph variant without '@' (e.g. {@code bar}) or null for the base glyphs
     * @param kern    pen adjustment after every glyph (art kit: −2)
     */
    public HudText(GlyphSource src, Family family, String variant, int kern) {
        this.family = family;
        this.variant = variant;
        this.kern = kern;
        boolean all = true;
        for (char c = 0; c < 128; c++) {
            String base = baseName(c);
            if (base == null) continue;
            Glyphs.Glyph g = src.find(glyphName(c, family, variant));
            table[c] = g;
            if (g == null && (Character.isDigit(c) || c == ',' || c == '/')) all = false;
        }
        this.complete = all;
    }

    public Family family() {
        return family;
    }

    public String variant() {
        return variant;
    }

    /** True when digits, comma and slash all exist (enough for every resource readout). */
    public boolean complete() {
        return complete;
    }

    /** Suffix of a glyph name for a character, or null when the font has no such glyph. */
    public static String baseName(char c) {
        if (c >= '0' && c <= '9') return String.valueOf(c);
        return switch (c) {
            case ',' -> "comma";
            case '/' -> "slash";
            case 'K', 'k' -> "k";
            case 'M', 'm' -> "m";
            case 'B', 'b' -> "b";
            case '.' -> "dot";
            case '%' -> "percent";
            case '+' -> "plus";
            case '-' -> "minus";
            case ':' -> "colon";
            case 'x', 'X' -> "x";
            case 's', 'S' -> "s";
            default -> null;
        };
    }

    /** Full glyph name, e.g. {@code glyphName('7', SMALL, "bar") = "hud.small.7@bar"}; null if unsupported. */
    public static String glyphName(char c, Family family, String variant) {
        String base = baseName(c);
        if (base == null) return null;
        return family.prefix + base + (variant == null ? "" : "@" + variant);
    }

    /** Whether every character of s can be drawn. */
    public boolean supports(CharSequence s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ') continue;
            if (c >= 128 || table[c] == null) return false;
        }
        return true;
    }

    /**
     * Pixel width of s as drawn: the sum of advances, {@code kern} after each glyph but the last, minus the
     * trailing advance column. A space is a 2 px gap. Unsupported characters count 0. Empty = 0.
     */
    public int width(CharSequence s) {
        int sum = 0;
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ') {
                sum += 2;
                continue;
            }
            Glyphs.Glyph g = c < 128 ? table[c] : null;
            if (g == null) continue;
            sum += g.width();
            n++;
        }
        if (n == 0) return Math.max(0, sum);
        return sum + kern * (n - 1) - 1;
    }

    /** Draws s with its left pixel at x. Returns the drawn width. */
    public int draw(HudLine line, int x, CharSequence s) {
        int cx = x;
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ') {
                cx += 2;
                continue;
            }
            Glyphs.Glyph g = c < 128 ? table[c] : null;
            if (g == null) continue;
            line.glyph(cx, g);
            cx += g.width() + kern;
            n++;
        }
        return n == 0 ? 0 : cx - kern - 1 - x;
    }

    /** Draws s centred on centerX. Returns the left x. */
    public int drawCentered(HudLine line, int centerX, CharSequence s) {
        int x = HudLine.centered(centerX, width(s));
        draw(line, x, s);
        return x;
    }

    /** Draws s with its last pixel column at {@code rightX}. Returns the left x. */
    public int drawRight(HudLine line, int rightX, CharSequence s) {
        int x = rightX - width(s) + 1;
        draw(line, x, s);
        return x;
    }
}
