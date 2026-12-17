package gg.resona.mob.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Lays out bitmap glyphs at absolute pixel positions on one text line (pure). The result is a list of operations
 * (pixel shift or glyph) whose total advance equals {@link #finish(int)}'s width, so a centered text line (TextDisplay)
 * stays centered. Mirrors {@code tools/pack/hud_preview.py HudLine}.
 */
public final class GlyphLine {

    /** {@code glyph == null} means a pixel shift of {@code shift}. */
    public record Op(String glyph, int shift) {
        static Op glyph(String g) {
            return new Op(g, 0);
        }

        static Op shift(int px) {
            return new Op(null, px);
        }
    }

    private final ToIntFunction<String> width;
    private final List<Op> ops = new ArrayList<>();
    private int pen;

    /** @param width advance of a glyph in pixels (glyphs.json width) */
    public GlyphLine(ToIntFunction<String> width) {
        this.width = width;
    }

    /** Places a glyph with its left edge at {@code x}. */
    public GlyphLine place(int x, String glyph) {
        move(x);
        ops.add(Op.glyph(glyph));
        pen = x + width.applyAsInt(glyph);
        return this;
    }

    /**
     * Fills {@code px} pixels starting at {@code x} with power-of-two run glyphs {@code prefix + n}. Run n advances
     * n + 1 (one transparent column), so the next run starts at x + n.
     */
    public GlyphLine runs(int x, int px, String prefix, int[] sizesDescending) {
        int cx = x;
        int rem = px;
        for (int n : sizesDescending) {
            while (rem >= n) {
                place(cx, prefix + n);
                cx += n;
                rem -= n;
            }
        }
        return this;
    }

    private void move(int x) {
        int d = x - pen;
        if (d != 0) ops.add(Op.shift(d));
        pen = x;
    }

    /** Ends the line at {@code totalWidth} and returns the operations. */
    public List<Op> finish(int totalWidth) {
        move(totalWidth);
        return merge(ops);
    }

    /** Pixel position of the pen. */
    public int pen() {
        return pen;
    }

    private static List<Op> merge(List<Op> in) {
        List<Op> out = new ArrayList<>(in.size());
        for (Op o : in) {
            if (o.glyph() == null && !out.isEmpty() && out.getLast().glyph() == null) {
                int s = out.removeLast().shift() + o.shift();
                if (s != 0) out.add(Op.shift(s));
            } else if (o.glyph() != null || o.shift() != 0) {
                out.add(o);
            }
        }
        return out;
    }

    /** Pixels of a bar {@code width} wide for a 0..1 fraction; any positive value shows at least one pixel. */
    public static int barPixels(double fraction, int width) {
        if (!(fraction > 0)) return 0;
        if (fraction >= 1) return width;
        return Math.clamp((int) Math.round(fraction * width), 1, width);
    }
}
