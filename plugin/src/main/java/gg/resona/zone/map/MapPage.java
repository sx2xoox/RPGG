package gg.resona.zone.map;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Space;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Composes one page of the open-book screen as a freely placed 304 px wide drawing with per-icon tooltips and clicks.
 *
 * <p>The client wraps a book line as soon as the running width passes {@value #LINE_WIDTH} px, which would cut
 * everything right of the page. It measures the text in <em>logical</em> order but draws it in <em>visual</em> order, so
 * the page starts with a right-to-left override ({@link #RTL}, zero width in {@code resona:space}) and its pieces are
 * written last to first: the client reverses them back when drawing. The pen ends at {@link #END}, so in logical order
 * the running width at a piece is {@code END - pen}, which never reaches the limit. {@link #maxRun()} is the proof
 * the tests check.
 */
public final class MapPage {

    static final int LINE_WIDTH = 114;
    /** Pen position (text line origin = 0) after the last piece. */
    static final int END = -120;
    /** Panel x 0 in pen coordinates: the 304 px panel is centred on the screen, the line starts 60 px left of centre. */
    static final int PANEL_X = 60 - 152;
    static final String RTL = "\u202e";
    private static final Key ROWS = Key.key("resona", "map_y0");

    private record Piece(int pen, Key font, String chars, int advance, @Nullable HoverEvent<?> hover,
                         @Nullable ClickEvent click) {
    }

    private final List<Piece> pieces = new ArrayList<>();

    /** Draws a glyph whose own font carries its row, with its left edge at panel x. */
    public MapPage fixed(String glyph, int x, @Nullable HoverEvent<?> hover, @Nullable ClickEvent click) {
        Glyphs.Glyph g = Glyphs.get(glyph);
        if (g.width() > 0) pieces.add(new Piece(PANEL_X + x, g.font(), g.chars(), g.width(), hover, click));
        return this;
    }

    /** Draws a row of such glyphs, each at its own place. */
    public MapPage fixed(List<MapViews.Placed> parts, @Nullable HoverEvent<?> hover, @Nullable ClickEvent click) {
        for (MapViews.Placed p : parts) fixed(p.glyph(), p.x(), hover, click);
        return this;
    }

    /** Draws a pin or marker centred on (px, py). Rows are 2 px apart. {@code h} = icon height. */
    public MapPage pin(String glyph, double px, double py, int h, @Nullable HoverEvent<?> hover, @Nullable ClickEvent click) {
        Glyphs.Glyph g = Glyphs.get(glyph);
        if (g.width() <= 0) return this;
        int top = Math.clamp(Math.round((py - h / 2.0) / 2) * 2, 0, 190);
        int x = (int) Math.round(px - (g.width() - 1) / 2.0);
        pieces.add(new Piece(PANEL_X + x, row(top), g.chars(), g.width(), hover, click));
        return this;
    }

    static Key row(int top) {
        return top == 0 ? ROWS : Key.key("resona", "map_y" + top);
    }

    /** Largest running width the client sees while it measures the line. */
    int maxRun() {
        int run = 0, max = 0;
        int after = END;
        for (int i = pieces.size() - 1; i >= 0; i--) {
            Piece p = pieces.get(i);
            run += after - (p.pen + p.advance);
            max = Math.max(max, run);
            run += p.advance;
            max = Math.max(max, run);
            after = p.pen;
        }
        return max;
    }

    public Component build() {
        TextComponent.Builder out = Component.text().color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
        out.append(Component.text(RTL).font(Space.FONT));
        int after = END;
        for (int i = pieces.size() - 1; i >= 0; i--) {
            Piece p = pieces.get(i);
            move(out, after - (p.pen + p.advance));
            TextComponent.Builder c = Component.text().content(p.chars).font(p.font);
            if (p.hover != null) c.hoverEvent(p.hover);
            if (p.click != null) c.clickEvent(p.click);
            out.append(c.build());
            after = p.pen;
        }
        move(out, after);
        return out.build();
    }

    private static void move(TextComponent.Builder out, int px) {
        if (px != 0) out.append(Space.of(px));
    }
}
