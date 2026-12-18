package gg.resona.hud.dialogue;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Palette;
import gg.resona.hud.layout.HudLine;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Lays out one frame of the HUD dialogue box (docs/modules/hud_dialogue.md §4) as a list of {@link Piece}s, then turns
 * the pieces into one zero-width action-bar line ({@link HudLine}). The layout step is pure (font metrics and glyph
 * pixel widths are passed in) so tests can check every coordinate.
 */
public final class DialogueRenderer {

    /** One drawn thing: a glyph or a run of text in a line font. */
    public sealed interface Piece permits GlyphPiece, TextPiece {
        int x();

        /** Rightmost pixel column the piece paints. */
        int right();
    }

    /** A bitmap glyph with its left edge at x ({@code pixelWidth} wide). */
    public record GlyphPiece(String name, int x, int pixelWidth) implements Piece {
        @Override
        public int right() {
            return x + pixelWidth - 1;
        }
    }

    /**
     * Text drawn in the line font of {@code face} whose Hangul top is at H − b ({@code top = 78 − b}).
     *
     * @param width the text advance (the last glyph's 1 px spacing included)
     */
    public record TextPiece(String face, int b, int x, List<Span> spans, int width) implements Piece {
        public int top() {
            return DialogueLayout.fontTop(b);
        }

        @Override
        public int right() {
            return x + Math.max(1, width - 1) - 1;
        }
    }

    public enum Arrow { NONE, NEXT, END }

    /** One choice row as shown (top to bottom order in {@link View#rows()}). */
    public record Row(List<Span> label, boolean selected, boolean locked, boolean danger) {
    }

    /** One hint group: chip glyph name and label (null = chip only). */
    public record Hint(String chip, @Nullable String label) {
    }

    /** A quest card line: marker glyph name (may be missing from the pack) and text. */
    public record CardLine(@Nullable String marker, List<Span> text) {
    }

    /**
     * Everything one frame shows.
     *
     * @param portrait    the {@code @dlg} portrait glyph name, or null (no-portrait layout)
     * @param lines       body lines of the page already cut by the typewriter (ignored when {@code card} is set)
     * @param card        the quest card page (three lines with markers) or null
     * @param description lock reason / tip of the highlighted choice (replaces all hints but the confirm chip)
     */
    public record View(List<Span> name, @Nullable List<Span> place, @Nullable String portrait, List<TextLayout.Line> lines,
                       @Nullable List<CardLine> card, Arrow arrow, int arrowPhase, List<Row> rows, List<Hint> hints,
                       @Nullable List<Span> description, boolean descriptionLocked) {
    }

    private final FontMetrics.Face body;
    private final FontMetrics.Face heading;
    private final ToIntFunction<String> pixelWidth;

    /**
     * @param pixelWidth pixel width of a glyph image by name (advance − 1), 0 when the glyph is missing
     */
    public DialogueRenderer(FontMetrics.Face body, FontMetrics.Face heading, ToIntFunction<String> pixelWidth) {
        this.body = body;
        this.heading = heading;
        this.pixelWidth = pixelWidth;
    }

    public FontMetrics.Face body() {
        return body;
    }

    public FontMetrics.Face heading() {
        return heading;
    }

    // ------------------------------------------------------------------ layout

    public List<Piece> layout(View v) {
        List<Piece> out = new ArrayList<>(48);
        boolean portrait = v.portrait() != null;
        glyph(out, DialogueGlyphs.BOX_L, DialogueLayout.BOX_L_X);
        glyph(out, DialogueGlyphs.BOX_R, DialogueLayout.BOX_R_X);
        if (portrait) {
            glyph(out, DialogueGlyphs.PORTRAIT_FRAME, DialogueLayout.PORTRAIT_FRAME_X);
            glyph(out, v.portrait(), DialogueLayout.PORTRAIT_X);
        }
        tab(out, v, portrait);
        int bx = DialogueLayout.bodyX(portrait);
        if (v.card() != null) {
            for (int i = 0; i < v.card().size() && i < DialogueLayout.LINES_PER_PAGE; i++) {
                CardLine cl = v.card().get(i);
                int b = DialogueLayout.BODY_B[i];
                boolean mark = cl.marker() != null && pixelWidth.applyAsInt(cl.marker()) > 0;
                if (mark) glyph(out, cl.marker(), bx);
                int tx = mark ? bx + DialogueLayout.CARD_TEXT_DX : bx;
                TextLayout.Line line = TextLayout.fit(cl.text(), body, DialogueLayout.bodyWidth(portrait) - (tx - bx));
                text(out, "body", b, tx, line);
            }
        } else {
            for (int i = 0; i < v.lines().size() && i < DialogueLayout.LINES_PER_PAGE; i++) {
                text(out, "body", DialogueLayout.BODY_B[i], bx, v.lines().get(i));
            }
        }
        switch (v.arrow()) {
            case NEXT -> glyph(out, v.arrowPhase() % 2 == 0 ? DialogueGlyphs.NEXT_0 : DialogueGlyphs.NEXT_1, DialogueLayout.ARROW_X);
            case END -> glyph(out, DialogueGlyphs.END, DialogueLayout.ARROW_X);
            default -> {
            }
        }
        hints(out, v, portrait);
        choices(out, v);
        return out;
    }

    private void tab(List<Piece> out, View v, boolean portrait) {
        int left = DialogueLayout.tabLeft(portrait);
        int nx = DialogueLayout.nameX(portrait);
        int maxMid = DialogueLayout.maxTabMid(portrait);
        List<Span> name = recolor(v.name(), Palette.PRIMARY);
        List<Span> place = v.place() == null ? null : recolor(v.place(), Palette.MUTED);
        TextLayout.Line nameLine = TextLayout.line(name, heading);
        TextLayout.Line placeLine = place == null || Span.plain(place).isBlank() ? null : TextLayout.line(place, body);
        // too long: the place shrinks first (down to a few characters), then it goes and the name is cut
        if (DialogueLayout.tabMid(nameLine.width(), placeLine == null ? 0 : placeLine.width()) > maxMid && placeLine != null) {
            int room = maxMid - DialogueLayout.TAB_PAD - DialogueLayout.TAB_ROLE_GAP - nameLine.width();
            placeLine = room >= 24 ? TextLayout.fit(place, body, room) : null;
        }
        if (DialogueLayout.tabMid(nameLine.width(), placeLine == null ? 0 : placeLine.width()) > maxMid) {
            nameLine = TextLayout.fit(name, heading, maxMid - DialogueLayout.TAB_PAD);
        }
        int mid = DialogueLayout.tabMid(nameLine.width(), placeLine == null ? 0 : placeLine.width());
        glyph(out, DialogueGlyphs.TAB_LEFT, left);
        int x = nx;
        for (int run : DialogueLayout.tabRuns(mid)) {
            glyph(out, DialogueGlyphs.tabMid(run), x);
            x += run;
        }
        glyph(out, DialogueGlyphs.TAB_RIGHT, x);
        text(out, "heading", DialogueLayout.NAME_B, nx, nameLine);
        if (placeLine != null) text(out, "body", DialogueLayout.ROLE_B, nx + nameLine.width() + DialogueLayout.TAB_ROLE_GAP, placeLine);
    }

    private void hints(List<Piece> out, View v, boolean portrait) {
        List<Hint> hints = v.hints();
        if (hints.isEmpty()) return;
        List<DialogueLayout.HintGroup> groups = new ArrayList<>(hints.size());
        for (Hint h : hints) {
            groups.add(new DialogueLayout.HintGroup(h.chip(), chipWidth(h.chip()), h.label() == null ? 0 : body.width(h.label())));
        }
        List<DialogueLayout.HintPlace> places = DialogueLayout.placeHints(groups);
        for (int i = 0; i < hints.size(); i++) {
            Hint h = hints.get(i);
            DialogueLayout.HintPlace p = places.get(i);
            glyph(out, h.chip(), p.chipX());
            if (h.label() != null) {
                List<Span> s = List.of(Span.of(h.label(), Palette.MUTED));
                out.add(new TextPiece("body", DialogueLayout.HINT_TEXT_B, p.labelX(), s, body.width(h.label())));
            }
        }
        if (v.description() != null && !Span.plain(v.description()).isBlank()) {
            int w = DialogueLayout.descWidth(portrait, DialogueLayout.hintWidth(groups));
            List<Span> d = recolor(v.description(), v.descriptionLocked() ? Palette.DIM : Palette.MUTED);
            text(out, "body", DialogueLayout.HINT_TEXT_B, DialogueLayout.bodyX(portrait), TextLayout.fit(d, body, w));
        }
    }

    private int chipWidth(String chip) {
        int w = pixelWidth.applyAsInt(chip);
        if (w > 0) return w;
        return switch (chip) {
            case DialogueGlyphs.KEY_F -> DialogueGlyphs.W_F;
            case DialogueGlyphs.KEY_SHIFT -> DialogueGlyphs.W_SHIFT;
            case DialogueGlyphs.KEY_WHEEL -> DialogueGlyphs.W_WHEEL;
            case DialogueGlyphs.KEY_LMB -> DialogueGlyphs.W_LMB;
            case DialogueGlyphs.KEY_RMB -> DialogueGlyphs.W_RMB;
            case DialogueGlyphs.KEY_1_4 -> DialogueGlyphs.W_1_4;
            default -> 0;
        };
    }

    private void choices(List<Piece> out, View v) {
        int n = Math.min(DialogueLayout.CHOICE_ROWS, v.rows().size());
        if (n == 0) return;
        glyph(out, DialogueGlyphs.CHOICES_BOTTOM, DialogueLayout.CHOICE_X);
        for (int i = 0; i < n; i++) {
            Row r = v.rows().get(i);
            int k = DialogueLayout.rowOf(i, n);
            glyph(out, DialogueGlyphs.choiceRow(k, r.selected(), r.locked()), DialogueLayout.CHOICE_X);
        }
        glyph(out, DialogueGlyphs.choiceTop(n), DialogueLayout.CHOICE_X);
        for (int i = 0; i < n; i++) {
            Row r = v.rows().get(i);
            int k = DialogueLayout.rowOf(i, n);
            int b = DialogueLayout.choiceTextB(k);
            String num = String.valueOf(i + 1);
            int nw = body.width(num);
            List<Span> ns = List.of(Span.of(num, r.locked() ? Palette.DIM : Palette.PRIMARY));
            out.add(new TextPiece("body", b, DialogueLayout.CHOICE_NUM_CX - Math.floorDiv(nw - 1, 2), ns, nw));
            TextColor c = r.locked() ? Palette.DIM : r.danger() ? Palette.ERROR : r.selected() ? Palette.PRIMARY : Palette.TEXT;
            TextLayout.Line label = TextLayout.fit(recolor(r.label(), c), body, DialogueLayout.CHOICE_LABEL_W);
            text(out, "body", b, DialogueLayout.CHOICE_X + DialogueLayout.CHOICE_LABEL_X, label);
        }
    }

    private void glyph(List<Piece> out, String name, int x) {
        out.add(new GlyphPiece(name, x, Math.max(0, pixelWidth.applyAsInt(name))));
    }

    private static void text(List<Piece> out, String face, int b, int x, TextLayout.Line line) {
        if (line == null || line.isEmpty()) return;
        out.add(new TextPiece(face, b, x, line.spans(), line.width()));
    }

    /** Same text, every run in {@code color} (bold kept). */
    static List<Span> recolor(List<Span> spans, TextColor color) {
        List<Span> out = new ArrayList<>(spans.size());
        for (Span s : spans) out.add(new Span(s.text(), color, s.bold()));
        return out;
    }

    // ------------------------------------------------------------------ to a component

    /** Builds the action-bar line; pieces whose glyph or line font is missing are skipped. */
    public Component build(List<Piece> pieces, HudLine line, Function<String, Glyphs.Glyph> glyphs) {
        line.reset();
        for (Piece p : pieces) {
            switch (p) {
                case GlyphPiece g -> {
                    Glyphs.Glyph gl = glyphs.apply(g.name());
                    if (gl != null) line.glyph(g.x(), gl);
                }
                case TextPiece t -> {
                    FontMetrics.Face f = t.face().equals("heading") ? heading : body;
                    int top = t.top();
                    if (!f.hasLine(top)) continue;
                    Key font = f.font(top);
                    line.text(t.x(), font, t.spans(), t.width());
                }
            }
        }
        return line.build();
    }
}
