package gg.resona.ui.screen;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Space;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.List;

/**
 * Composes a container title that draws a whole screen: background glyphs and positioned text lines.
 *
 * <p>The title is one component drawn from the title point (chest x 8, anvil x 60; y 6). Every piece is
 * placed by moving a horizontal pen with {@link Space}; vertical position comes from the piece itself
 * (glyph ascent, or the line font of the text face). Coordinates are GUI pixels relative to the chest's
 * top-left ({@link Grid}). Widths are exact (glyphs.json and the TTF advance table), so the pen never
 * drifts. Later pieces draw over earlier ones.
 */
public final class Canvas {

    public enum Align { LEFT, CENTER, RIGHT }

    private final TextComponent.Builder out = Component.text();
    private final int originX;
    private int pen;

    private Canvas(int originX) {
        this.originX = originX;
        this.pen = originX;
    }

    /** Chest-type containers (title drawn at x 8). */
    public static Canvas chest() {
        return new Canvas(8);
    }

    /** Anvil (title drawn at x 60). */
    public static Canvas anvil() {
        return new Canvas(60);
    }

    public int originX() {
        return originX;
    }

    private void moveTo(int x) {
        int d = x - pen;
        if (d != 0) out.append(Space.of(d));
        pen = x;
    }

    /** Draws glyph {@code name} with its left edge at x (missing glyphs are skipped). */
    public Canvas glyph(String name, int x) {
        return glyph(name, x, null);
    }

    /** Tinted glyph (texture multiplied by the color). */
    public Canvas glyph(String name, int x, TextColor tint) {
        Glyphs.Glyph g = Glyphs.get(name);
        if (g.width() <= 0) return this;
        moveTo(x);
        out.append(tint == null ? g.component() : g.component(tint));
        pen += g.width();
        return this;
    }

    /** Draws a laid-out line with its left edge, centre or right edge at x. */
    public Canvas text(FontMetrics.Face face, int top, int x, TextLayout.Line line, Align align) {
        if (line == null || line.isEmpty()) return this;
        int left = switch (align) {
            case LEFT -> x;
            case CENTER -> x - line.width() / 2;
            case RIGHT -> x - line.width();
        };
        moveTo(left);
        var font = face.font(top);
        for (Span s : line.spans()) {
            out.append(Component.text(s.text())
                    .font(font)
                    .color(s.color() == null ? Palette.TEXT : s.color())
                    .decoration(TextDecoration.BOLD, s.bold())
                    .decoration(TextDecoration.ITALIC, false));
        }
        pen += line.width();
        return this;
    }

    public Canvas text(FontMetrics.Face face, int top, int x, TextLayout.Line line) {
        return text(face, top, x, line, Align.LEFT);
    }

    /** Lays out a component on one line (cut with an ellipsis at maxWidth). Returns the drawn width. */
    public int text(FontMetrics.Face face, int top, int x, Component text, Align align, int maxWidth) {
        TextLayout.Line line = TextLayout.fit(Span.of(text, Palette.TEXT), face, maxWidth);
        text(face, top, x, line, align);
        return line.width();
    }

    /**
     * Draws lines from {@code firstTop} downwards with {@code pitch}; lines whose top has no line font
     * are skipped (callers size blocks with {@link Grid}).
     */
    public Canvas lines(FontMetrics.Face face, int firstTop, int pitch, int x, List<TextLayout.Line> lines, Align align) {
        int top = firstTop;
        for (TextLayout.Line l : lines) {
            if (face.hasLine(top)) text(face, top, x, l, align);
            top += pitch;
        }
        return this;
    }

    public Component build() {
        return out.build();
    }
}
