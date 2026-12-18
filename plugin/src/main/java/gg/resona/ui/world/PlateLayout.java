package gg.resona.ui.world;

import gg.resona.mob.logic.GlyphLine;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.format.TextColor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Lays out one world plate on a single text line (pure): the back layer (caps + body runs) and the front layer (gems,
 * icons and Galmuri text in line fonts). Both layers end at the plate width, so two centred text displays line up.
 * Pixel model: docs/modules/npc_presentation.md §4.1 and {@code tools/pack/gen/plates.py}.
 */
public final class PlateLayout {

    private PlateLayout() {
    }

    /** One row of a plate: optional inline icon glyph, then text spans in a line font. */
    public record Row(FontMetrics.Face face, int top, List<Span> spans, String icon) {
        public Row {
            spans = List.copyOf(spans);
        }

        /** Name row (heading face). */
        public static Row name(FontMetrics fm, List<Span> spans, String icon) {
            return new Row(fm.heading(), PlateStyle.HEADING_TOP, spans, icon);
        }

        /** Second row of a tall plate (body face). */
        public static Row second(FontMetrics fm, List<Span> spans, String icon) {
            return new Row(fm.body(), PlateStyle.BODY_SECOND_TOP, spans, icon);
        }

        /** Only row of a short plate in the body face (item names). */
        public static Row body(FontMetrics fm, List<Span> spans) {
            return new Row(fm.body(), PlateStyle.BODY_SINGLE_TOP, spans, null);
        }
    }

    /**
     * What a plate shows.
     *
     * @param size     tall (two rows) or short (one row)
     * @param first    name row
     * @param second   second row (tall only), may be null
     * @param gem      gem glyph shown at both ends, may be null
     * @param minWidth smallest content width (keeps live text from resizing the plate)
     * @param pointer  pointer glyph hung under the middle of the bottom rim, may be null
     */
    public record Spec(PlateStyle.Size size, Row first, Row second, String gem, int minWidth, String pointer) {
        public Spec(PlateStyle.Size size, Row first, Row second, String gem, int minWidth) {
            this(size, first, second, gem, minWidth, null);
        }
    }

    /** Front layer pieces. */
    public sealed interface Piece permits Shift, Glyph, Text {
    }

    public record Shift(int px) implements Piece {
    }

    public record Glyph(String name) implements Piece {
    }

    public record Text(String text, TextColor color, Key font) implements Piece {
    }

    /** Laid out plate: width, back layer operations (glyphs and shifts) and front pieces. */
    public record Result(PlateStyle.Size size, int width, List<GlyphLine.Op> back, List<Piece> front) {
    }

    /** Width of a row's content in pixels. */
    public static int rowWidth(Row r, ToIntFunction<String> glyphWidth) {
        if (r == null) return 0;
        int w = textWidth(r);
        if (r.icon() != null) w += PlateStyle.ICON_WIDTH + (w > 0 ? PlateStyle.ICON_GAP : 0);
        return w;
    }

    private static int textWidth(Row r) {
        int w = 0;
        for (Span s : r.spans()) w += r.face().width(s.text());
        return w;
    }

    /** Plate width for a spec. */
    public static int width(Spec spec, ToIntFunction<String> glyphWidth) {
        int content = Math.max(rowWidth(spec.first(), glyphWidth), rowWidth(spec.second(), glyphWidth));
        content = Math.max(content, spec.minWidth());
        return Math.max(PlateStyle.MIN_WIDTH, content + 2 * PlateStyle.PAD);
    }

    public static Result layout(Spec spec, ToIntFunction<String> glyphWidth) {
        return layout(spec, width(spec, glyphWidth), glyphWidth);
    }

    /** Lays out a spec at a fixed plate width (live text keeps the plate it was given). */
    public static Result layout(Spec spec, int width, ToIntFunction<String> glyphWidth) {
        PlateStyle.Size size = spec.size();
        GlyphLine back = new GlyphLine(glyphWidth);
        back.place(0, size.glyph("left"));
        back.runs(PlateStyle.CAP, width - 2 * PlateStyle.CAP, size.glyph("run_"), PlateStyle.RUNS);
        back.place(width - PlateStyle.CAP, size.glyph("right"));

        // front: text pieces are registered as pseudo glyphs so GlyphLine does the pen arithmetic
        Map<String, Piece> pseudo = new HashMap<>();
        Map<String, Integer> pseudoWidth = new HashMap<>();
        ToIntFunction<String> fw = n -> {
            Integer w = pseudoWidth.get(n);
            return w != null ? w : glyphWidth.applyAsInt(n);
        };
        GlyphLine front = new GlyphLine(fw);
        if (spec.gem() != null) front.place(PlateStyle.GEM_X, spec.gem());
        row(front, spec.first(), width, pseudo, pseudoWidth);
        if (size == PlateStyle.Size.TALL) row(front, spec.second(), width, pseudo, pseudoWidth);
        if (spec.gem() != null) front.place(width - PlateStyle.GEM_X - PlateStyle.GEM_SIZE, spec.gem());
        if (spec.pointer() != null) front.place((width - PlateStyle.POINTER_WIDTH) / 2, spec.pointer());

        List<Piece> pieces = new ArrayList<>();
        for (GlyphLine.Op op : front.finish(width)) {
            if (op.glyph() == null) pieces.add(new Shift(op.shift()));
            else pieces.add(pseudo.getOrDefault(op.glyph(), new Glyph(op.glyph())));
        }
        return new Result(size, width, back.finish(width), List.copyOf(pieces));
    }

    private static void row(GlyphLine line, Row r, int width, Map<String, Piece> pseudo, Map<String, Integer> pseudoWidth) {
        if (r == null) return;
        int tw = textWidth(r);
        int rw = tw + (r.icon() != null ? PlateStyle.ICON_WIDTH + (tw > 0 ? PlateStyle.ICON_GAP : 0) : 0);
        int x = (width - rw) / 2;
        if (r.icon() != null) {
            line.place(x, r.icon());
            x += PlateStyle.ICON_WIDTH + PlateStyle.ICON_GAP;
        }
        Key font = r.face().font(r.top());
        for (Span s : r.spans()) {
            if (s.text().isEmpty()) continue;
            String key = "\u0000" + pseudo.size();
            pseudo.put(key, new Text(s.text(), s.color(), font));
            int w = r.face().width(s.text());
            pseudoWidth.put(key, w);
            line.place(x, key);
            x += w;
        }
    }
}
