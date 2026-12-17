package gg.resona.hud.layout;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Space;
import gg.resona.ui.screen.text.Span;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.List;
import java.util.Objects;

/**
 * One HUD text line (action bar or a boss-bar title) assembled from glyphs and text placed at pixel x positions.
 *
 * <p>The client centres such a line on the screen ({@code x0 = W/2 - width/2}). The line always ends with the
 * pen moved back to x 0, so its total advance is zero and every x given here is relative to the screen centre,
 * at any GUI scale. Vertical placement is carried by the glyph's font (ascent), never by this class. Pieces are
 * drawn in call order (later on top). Consecutive pieces in the same font and colour share one text child, so a
 * line stays small on the wire.
 *
 * <p>Reusable: {@link #build()} returns the component and resets the line. Not thread-safe.
 */
public final class HudLine {

    private final boolean spacesInGlyphFonts;
    private final StringBuilder run = new StringBuilder(64);
    private TextComponent.Builder out;
    private Key runFont;
    private TextColor runColor;
    private boolean runBold;
    private int pen;
    private int pieces;

    /**
     * @param spacesInGlyphFonts the pack adds the {@code resona:space} code points to every HUD font, so pen moves
     *                           can stay in the current glyph font (fewer components); false = always use
     *                           {@link Space#FONT}
     */
    public HudLine(boolean spacesInGlyphFonts) {
        this.spacesInGlyphFonts = spacesInGlyphFonts;
        reset();
    }

    public HudLine() {
        this(false);
    }

    /** Clears everything placed so far. */
    public void reset() {
        out = Component.text().color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
        run.setLength(0);
        runFont = null;
        runColor = null;
        runBold = false;
        pen = 0;
        pieces = 0;
    }

    /** Current pen x (relative to the screen centre). */
    public int pen() {
        return pen;
    }

    /** Number of glyphs/text pieces placed since the last reset. */
    public int pieces() {
        return pieces;
    }

    public boolean isEmpty() {
        return pieces == 0;
    }

    /** Moves the pen to x (no drawing). */
    public void moveTo(int x) {
        int d = x - pen;
        if (d == 0) return;
        String chars = Space.chars(d);
        if (spacesInGlyphFonts && runFont != null && !runFont.equals(Space.FONT) && run.length() > 0) {
            run.append(chars);
        } else {
            append(Space.FONT, null, false, chars);
        }
        pen = x;
    }

    /** Draws a glyph with its left edge at x. Null glyphs are ignored. */
    public void glyph(int x, Glyphs.Glyph g) {
        glyph(x, g, null);
    }

    /** Draws a glyph tinted by {@code tint} (texture multiplied; null = untinted). */
    public void glyph(int x, Glyphs.Glyph g, TextColor tint) {
        if (g == null || g.chars().isEmpty()) return;
        moveTo(x);
        append(g.font(), tint, false, g.chars());
        pen += g.width();
        pieces++;
    }

    /**
     * Draws pre-measured text spans in {@code font} with the left edge at x.
     *
     * @param width the exact advance of the spans in that font (from its metrics)
     */
    public void text(int x, Key font, List<Span> spans, int width) {
        if (spans.isEmpty()) return;
        moveTo(x);
        for (Span s : spans) {
            if (s.text().isEmpty()) continue;
            append(font, s.color(), s.bold(), s.text());
        }
        pen += width;
        pieces++;
    }

    /**
     * Appends a styled component in the default font with the pen advanced by {@code width} (text-mode lines are
     * built from whole components and never need exact widths; pass 0 to leave the pen where it is).
     */
    public void component(Component c, int width) {
        flush();
        out.append(c);
        pen += width;
        pieces++;
    }

    private void append(Key font, TextColor color, boolean bold, String chars) {
        if (!Objects.equals(font, runFont) || !Objects.equals(color, runColor) || bold != runBold) {
            flush();
            runFont = font;
            runColor = color;
            runBold = bold;
        }
        run.append(chars);
    }

    private void flush() {
        if (run.length() == 0) return;
        TextComponent.Builder c = Component.text().content(run.toString()).font(runFont);
        if (runColor != null) c.color(runColor);
        if (runBold) c.decoration(TextDecoration.BOLD, true);
        out.append(c.build());
        run.setLength(0);
    }

    /** Ends the line with the pen back at 0 (zero total advance), returns it and resets this line. */
    public Component build() {
        moveTo(0);
        flush();
        Component c = out.build();
        reset();
        return c;
    }

    // ------------------------------------------------------------------ layout helpers

    /** Left edge for content of {@code width} centred on {@code centerX} (floor, like the client). */
    public static int centered(int centerX, int width) {
        return centerX - Math.floorDiv(width, 2);
    }

    /** Pixel width of a glyph image from its advance (advance = rightmost opaque column + 2). */
    public static int pixelWidth(Glyphs.Glyph g) {
        return g == null ? 0 : Math.max(0, g.width() - 1);
    }
}
