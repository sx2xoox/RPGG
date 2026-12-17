package gg.resona.ui.screen.text;

import java.util.ArrayList;
import java.util.List;

/**
 * Pixel-exact measuring, wrapping and truncation of screen text (pure logic, no Bukkit).
 *
 * <p>Wrapping follows Korean UI typesetting: lines break at spaces (between 어절), a word wider than the
 * line is broken between syllables/characters, a closing punctuation mark never starts a line and an
 * opening one never ends a line. {@code '\n'} forces a break; consecutive breaks make blank lines.
 * Code points the face cannot draw become {@code '?'}; control characters are dropped and tabs become
 * spaces.
 */
public final class TextLayout {

    private TextLayout() {
    }

    /** One laid-out line: styled runs and their exact width. */
    public record Line(List<Span> spans, int width) {
        public Line {
            spans = List.copyOf(spans);
        }

        public static final Line EMPTY = new Line(List.of(), 0);

        public boolean isEmpty() {
            return spans.isEmpty();
        }

        public String plain() {
            return Span.plain(spans);
        }
    }

    private static final String CLOSING = ".,!?;:)]}…·%」』》〉”’、。，．！？：；";
    private static final String OPENING = "([{「『《〈“‘";
    private static final int ELLIPSIS = '…';

    // ------------------------------------------------------------------ cells

    /** Flat code point stream with per-cell style index. */
    private static final class Cells {
        final List<Span> styles = new ArrayList<>();
        int[] cp = new int[64];
        int[] style = new int[64];
        int[] adv = new int[64];
        int n;

        void add(int c, int s, int a) {
            if (n == cp.length) {
                cp = java.util.Arrays.copyOf(cp, n * 2);
                style = java.util.Arrays.copyOf(style, n * 2);
                adv = java.util.Arrays.copyOf(adv, n * 2);
            }
            cp[n] = c;
            style[n] = s;
            adv[n] = a;
            n++;
        }

        int width(int from, int to) {
            int w = 0;
            for (int i = from; i < to; i++) w += adv[i];
            return w;
        }

        Line line(int from, int to) {
            while (to > from && cp[to - 1] == ' ') to--;   // trailing spaces never count
            List<Span> runs = new ArrayList<>();
            StringBuilder sb = new StringBuilder();
            int cur = -1;
            for (int i = from; i < to; i++) {
                if (style[i] != cur && sb.length() > 0) {
                    runs.add(styles.get(cur).with(sb.toString()));
                    sb.setLength(0);
                }
                cur = style[i];
                sb.appendCodePoint(cp[i]);
            }
            if (sb.length() > 0) runs.add(styles.get(cur).with(sb.toString()));
            return new Line(runs, width(from, to));
        }
    }

    private static Cells cells(List<Span> spans, FontMetrics.Face face) {
        Cells c = new Cells();
        for (Span s : spans) {
            int si = c.styles.size();
            c.styles.add(s);
            String t = s.text();
            for (int i = 0; i < t.length(); ) {
                int cp = t.codePointAt(i);
                i += Character.charCount(cp);
                if (cp == '\r') continue;
                if (cp == '\t') cp = ' ';
                if (cp != '\n' && (Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT)) continue;
                if (cp != '\n' && !face.supports(cp)) cp = '?';
                c.add(cp, si, cp == '\n' ? 0 : face.advance(cp, s.bold()));
            }
        }
        return c;
    }

    // ------------------------------------------------------------------ public API

    /** Exact rendered width of the spans on one line (newlines ignored). */
    public static int width(List<Span> spans, FontMetrics.Face face) {
        Cells c = cells(spans, face);
        int w = 0;
        for (int i = 0; i < c.n; i++) w += c.adv[i];
        return w;
    }

    /** One line without wrapping (newlines become spaces). */
    public static Line line(List<Span> spans, FontMetrics.Face face) {
        Cells c = cells(spans, face);
        for (int i = 0; i < c.n; i++) {
            if (c.cp[i] == '\n') {
                c.cp[i] = ' ';
                c.adv[i] = face.advance(' ', c.styles.get(c.style[i]).bold());
            }
        }
        return c.line(0, c.n);
    }

    /** Wraps to lines no wider than {@code maxWidth}. */
    public static List<Line> wrap(List<Span> spans, FontMetrics.Face face, int maxWidth) {
        Cells c = cells(spans, face);
        List<Line> out = new ArrayList<>();
        int p = 0;
        while (p <= c.n) {
            int end = p;
            while (end < c.n && c.cp[end] != '\n') end++;
            wrapParagraph(c, p, end, Math.max(1, maxWidth), out);
            if (end >= c.n) break;
            p = end + 1;
        }
        if (out.size() == 1 && out.getFirst().isEmpty() && c.n == 0) return List.of();
        return out;
    }

    private static boolean closing(int cp) {
        return CLOSING.indexOf(cp) >= 0;
    }

    private static boolean opening(int cp) {
        return OPENING.indexOf(cp) >= 0;
    }

    private static void wrapParagraph(Cells c, int from, int to, int max, List<Line> out) {
        if (from >= to) {
            out.add(Line.EMPTY);
            return;
        }
        int lineStart = from;
        int i = from;
        while (i < to) {
            // next word [i, wEnd) and the spaces after it [wEnd, sEnd)
            int wEnd = i;
            while (wEnd < to && c.cp[wEnd] != ' ') wEnd++;
            int sEnd = wEnd;
            while (sEnd < to && c.cp[sEnd] == ' ') sEnd++;
            int lineWidth = c.width(lineStart, i);          // includes spaces before this word
            int wordWidth = c.width(i, wEnd);
            if (lineWidth + wordWidth <= max || (i == lineStart && wordWidth <= max)) {
                i = sEnd;
                continue;
            }
            if (i > lineStart && wordWidth <= max) {
                // the word moves to the next line
                out.add(c.line(lineStart, i));
                lineStart = i;
                i = sEnd;
                continue;
            }
            // the word is wider than a line: fill this line, break between characters
            int k = i;
            int w = lineWidth;
            while (k < wEnd && w + c.adv[k] <= max) {
                w += c.adv[k];
                k++;
            }
            if (k == lineStart) k = lineStart + 1;          // at least one character per line
            // kinsoku: no closing mark at the start of the next line, no opening mark at the end
            while (k < wEnd && closing(c.cp[k]) && k - 1 > Math.max(lineStart, i)) k--;
            while (k - 1 > Math.max(lineStart, i) && opening(c.cp[k - 1])) k--;
            if (k <= lineStart) k = lineStart + 1;
            out.add(c.line(lineStart, k));
            lineStart = k;
            i = k;
        }
        if (lineStart < to) out.add(c.line(lineStart, to));
    }

    /**
     * One line cut to {@code maxWidth}; when cut, the tail is replaced by an ellipsis in the style of the
     * last kept character.
     */
    public static Line fit(List<Span> spans, FontMetrics.Face face, int maxWidth) {
        Line full = line(spans, face);
        if (full.width() <= maxWidth) return full;
        Cells c = cells(full.spans(), face);
        int ell = face.supports(ELLIPSIS) ? ELLIPSIS : '.';
        int k = 0;
        int w = 0;
        while (k < c.n) {
            int ellW = face.advance(ell, c.styles.get(c.style[k]).bold()) * (ell == '.' ? 3 : 1);
            if (w + c.adv[k] + ellW > maxWidth) break;
            w += c.adv[k];
            k++;
        }
        while (k > 0 && c.cp[k - 1] == ' ') k--;
        int st = k > 0 ? c.style[k - 1] : 0;
        Cells r = new Cells();
        r.styles.addAll(c.styles);
        for (int i = 0; i < k; i++) r.add(c.cp[i], c.style[i], c.adv[i]);
        int reps = ell == '.' ? 3 : 1;
        for (int i = 0; i < reps; i++) r.add(ell, st, face.advance(ell, r.styles.get(st).bold()));
        return r.line(0, r.n);
    }

    /** {@code line} marked as cut: an ellipsis (in the last span's style) appended, shortened to fit. */
    public static Line ellipsize(Line line, FontMetrics.Face face, int maxWidth) {
        List<Span> spans = new ArrayList<>(line.spans());
        Span last = spans.isEmpty() ? Span.of("", null) : spans.getLast();
        spans.add(last.with(new String(Character.toChars(face.supports(ELLIPSIS) ? ELLIPSIS : '.'))));
        return fit(spans, face, maxWidth);
    }

    /** Splits lines into pages of at most {@code perPage} lines (at least one page). */
    public static List<List<Line>> paginate(List<Line> lines, int perPage) {
        List<List<Line>> pages = new ArrayList<>();
        int per = Math.max(1, perPage);
        for (int i = 0; i < lines.size(); i += per) pages.add(List.copyOf(lines.subList(i, Math.min(lines.size(), i + per))));
        if (pages.isEmpty()) pages.add(List.of());
        return pages;
    }
}
