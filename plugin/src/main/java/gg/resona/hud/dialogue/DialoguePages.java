package gg.resona.hud.dialogue;

import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Pages of the HUD dialogue body (docs/modules/hud_dialogue.md §6.2) and the typewriter cut (§6.3). Pure logic.
 *
 * <p>The whole text is wrapped once with the exact Galmuri advances ({@link TextLayout#wrap}: breaks at spaces, a word
 * wider than the line breaks between syllables, kinsoku for punctuation), then split into pages of
 * {@link DialogueLayout#LINES_PER_PAGE} lines. Blank lines never start a page and a page of only blank lines is
 * dropped. Because line breaks are fixed before any character is revealed, revealing more characters never moves a
 * character to the next line.
 */
public final class DialoguePages {

    private DialoguePages() {
    }

    /** Wraps {@code text} to {@code width} and pages it; at least one (possibly empty) page. */
    public static List<List<TextLayout.Line>> paginate(List<Span> text, FontMetrics.Face face, int width) {
        List<TextLayout.Line> lines = TextLayout.wrap(text, face, width);
        List<List<TextLayout.Line>> pages = new ArrayList<>();
        List<TextLayout.Line> cur = new ArrayList<>(DialogueLayout.LINES_PER_PAGE);
        for (TextLayout.Line l : lines) {
            if (cur.isEmpty() && l.isEmpty()) continue;
            cur.add(l);
            if (cur.size() == DialogueLayout.LINES_PER_PAGE) {
                pages.add(trimTail(cur));
                cur = new ArrayList<>(DialogueLayout.LINES_PER_PAGE);
            }
        }
        if (!cur.isEmpty()) pages.add(trimTail(cur));
        pages.removeIf(List::isEmpty);
        if (pages.isEmpty()) pages.add(List.of());
        return pages;
    }

    private static List<TextLayout.Line> trimTail(List<TextLayout.Line> page) {
        int n = page.size();
        while (n > 0 && page.get(n - 1).isEmpty()) n--;
        return List.copyOf(page.subList(0, n));
    }

    /** Code points on a page (spaces included). */
    public static int length(List<TextLayout.Line> page) {
        int n = 0;
        for (TextLayout.Line l : page) {
            String p = l.plain();
            n += p.codePointCount(0, p.length());
        }
        return n;
    }

    /** The code point at {@code index} of the page text (lines concatenated), or -1 past the end. */
    public static int codePointAt(List<TextLayout.Line> page, int index) {
        int i = index;
        for (TextLayout.Line l : page) {
            String p = l.plain();
            int n = p.codePointCount(0, p.length());
            if (i < n) return p.codePointAt(p.offsetByCodePoints(0, i));
            i -= n;
        }
        return -1;
    }

    /** Lines of the page with only the first {@code shown} code points visible (styles kept, widths re-measured). */
    public static List<TextLayout.Line> cut(List<TextLayout.Line> page, int shown, FontMetrics.Face face) {
        List<TextLayout.Line> out = new ArrayList<>(page.size());
        int left = shown;
        for (TextLayout.Line l : page) {
            if (left <= 0) break;
            String p = l.plain();
            int n = p.codePointCount(0, p.length());
            if (left >= n) {
                out.add(l);
            } else {
                List<Span> spans = new ArrayList<>();
                int rem = left;
                for (Span s : l.spans()) {
                    if (rem <= 0) break;
                    int sn = s.text().codePointCount(0, s.text().length());
                    if (rem >= sn) {
                        spans.add(s);
                        rem -= sn;
                    } else {
                        spans.add(s.with(s.text().substring(0, s.text().offsetByCodePoints(0, rem))));
                        rem = 0;
                    }
                }
                out.add(new TextLayout.Line(spans, TextLayout.width(spans, face)));
            }
            left -= n;
        }
        return out;
    }
}
