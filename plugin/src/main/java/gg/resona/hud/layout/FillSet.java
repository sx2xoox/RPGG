package gg.resona.hud.layout;

import gg.resona.core.text.Glyphs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A bar fill drawn from power-of-two run glyphs {@code <prefix><n>} (n = 1, 2, 4 … 128) plus an optional one-pixel
 * edge column. A run of n pixels advances n + 1, so consecutive runs are placed explicitly at {@code x + n}
 * (ART.md §13.1). Any width up to the sum of the runs is drawn with at most one glyph per run size.
 */
public final class FillSet {

    private final int[] lengths;          // descending
    private final Glyphs.Glyph[] runs;
    private final Glyphs.Glyph edge;

    private FillSet(int[] lengths, Glyphs.Glyph[] runs, Glyphs.Glyph edge) {
        this.lengths = lengths;
        this.runs = runs;
        this.edge = edge;
    }

    /**
     * Resolves {@code prefix + n} for every n in {@code sizes}. Returns null unless every run glyph exists (a partial
     * set cannot draw arbitrary widths); a missing edge glyph only drops the edge.
     */
    public static FillSet resolve(GlyphSource src, String prefix, int[] sizes, String edgeName) {
        return resolve(src, prefix, sizes, edgeName, null);
    }

    /**
     * Like {@link #resolve(GlyphSource, String, int[], String)} for a glyph variant: run {@code n} is looked up as
     * {@code prefix + n + "@" + variant} (and the edge as {@code edgeName + "@" + variant}); null variant = base.
     */
    public static FillSet resolve(GlyphSource src, String prefix, int[] sizes, String edgeName, String variant) {
        String suffix = variant == null ? "" : "@" + variant;
        int[] sorted = sizes.clone();
        Arrays.sort(sorted);
        int n = sorted.length;
        int[] desc = new int[n];
        Glyphs.Glyph[] glyphs = new Glyphs.Glyph[n];
        for (int i = 0; i < n; i++) {
            int len = sorted[n - 1 - i];
            Glyphs.Glyph g = src.find(prefix + len + suffix);
            if (g == null) return null;
            desc[i] = len;
            glyphs[i] = g;
        }
        return new FillSet(desc, glyphs, edgeName == null ? null : src.find(edgeName + suffix));
    }

    /** Widest fill this set can draw. */
    public int maxWidth() {
        int s = 0;
        for (int l : lengths) s += l;
        return s;
    }

    /** Run lengths used for {@code width} pixels, widest first (greedy, matches the art kit's reference). */
    public static List<Integer> decompose(int width, int[] lengthsDesc) {
        List<Integer> out = new ArrayList<>();
        int rem = Math.max(0, width);
        for (int len : lengthsDesc) {
            while (rem >= len) {
                out.add(len);
                rem -= len;
            }
        }
        return out;
    }

    /**
     * Draws {@code width} pixels starting at x. The edge column is drawn over the last pixel (or the first one when
     * {@code edgeAtLeft}, for fills that grow leftwards) when the fill is at least 2 px wide.
     *
     * @return the number of pixels drawn (clamped to {@link #maxWidth()})
     */
    public int draw(HudLine line, int x, int width, boolean edgeAtLeft) {
        int w = Math.min(Math.max(0, width), maxWidth());
        if (w == 0) return 0;
        int cx = x;
        int rem = w;
        for (int i = 0; i < lengths.length && rem > 0; i++) {
            int len = lengths[i];
            while (rem >= len) {
                line.glyph(cx, runs[i]);
                cx += len;
                rem -= len;
            }
        }
        if (edge != null && w >= 2) line.glyph(edgeAtLeft ? x : x + w - 1, edge);
        return w;
    }
}
