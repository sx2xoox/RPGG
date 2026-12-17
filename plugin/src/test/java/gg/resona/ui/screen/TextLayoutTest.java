package gg.resona.ui.screen;

import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Width table (generated from the Galmuri TTFs by tools/pack) and the wrapping rules. */
class TextLayoutTest {

    private static final FontMetrics FONTS = FontMetrics.bundled();
    private static final FontMetrics.Face BODY = FONTS.body();
    private static final FontMetrics.Face HEAD = FONTS.heading();

    private static List<Span> s(String t) {
        return List.of(Span.of(t, null));
    }

    @Test
    void widthTableMatchesTheFont() {
        // Galmuri9 at 10 px: Hangul 10, Latin capitals and digits 6, space 4 (advances incl. spacing)
        assertEquals(10, BODY.advance('가'));
        assertEquals(10, BODY.advance('힣'));
        assertEquals(4, BODY.advance(' '));
        assertEquals(BODY.advance('A'), BODY.advance('B'));
        assertTrue(BODY.advance('i') < BODY.advance('m'));
        // Galmuri11 at 12 px: Hangul 12
        assertEquals(12, HEAD.advance('한'));
        // every Hangul syllable is covered
        for (int cp = 0xAC00; cp <= 0xD7A3; cp++) assertTrue(BODY.supports(cp) && HEAD.supports(cp), Integer.toHexString(cp));
        // bold adds one pixel per glyph, spaces included
        assertEquals(BODY.width("가 나") + 3, BODY.width("가 나", true));
        // unsupported code points measure like '?'
        assertFalse(BODY.supports(0x2713));
        assertEquals(BODY.advance('?'), BODY.advance(0x2713, false));
    }

    @Test
    void lineFontsCoverTheLayoutGrid() {
        for (int top = Grid.BODY_FIRST; top <= Grid.BODY_LAST_UPPER; top += Grid.BODY_PITCH) assertTrue(BODY.hasLine(top), "body " + top);
        for (int top = Grid.LOWER_FIRST; top <= Grid.LOWER_LAST; top += Grid.BODY_PITCH) assertTrue(BODY.hasLine(top), "lower " + top);
        for (int r = 0; r < Grid.ROWS; r++) assertTrue(BODY.hasLine(Grid.rowTop(r)), "row " + r);
        assertTrue(BODY.hasLine(Grid.HEAD_SMALL_TOP));
        assertTrue(HEAD.hasLine(Grid.HEAD_TOP));
        assertTrue(HEAD.hasLine(Grid.CONTENT_HEADING_TOP));
        assertEquals("resona:screen/body_22", BODY.font(22).asString());
    }

    @Test
    void widthIsExactAndTrailingSpacesDoNotCount() {
        TextLayout.Line l = TextLayout.line(s("안녕 하세요  "), BODY);
        assertEquals(5 * 10 + 4, l.width());
        assertEquals("안녕 하세요", l.plain());
    }

    @Test
    void wrapsKoreanAtSpaces() {
        // 10 px per syllable, 4 px space: "가나다 라마바 사아" = 30 + 4 + 30 + 4 + 20
        List<TextLayout.Line> lines = TextLayout.wrap(s("가나다 라마바 사아"), BODY, 60);
        assertEquals(List.of("가나다", "라마바 사아"), lines.stream().map(TextLayout.Line::plain).toList());
        for (TextLayout.Line l : lines) assertTrue(l.width() <= 60);
        assertEquals(List.of("가나다 라마바", "사아"), TextLayout.wrap(s("가나다 라마바 사아"), BODY, 64).stream().map(TextLayout.Line::plain).toList());
    }

    @Test
    void breaksLongWordsBetweenSyllables() {
        List<TextLayout.Line> lines = TextLayout.wrap(s("가나다라마바사아자차"), BODY, 40);
        assertEquals(List.of("가나다라", "마바사아", "자차"), lines.stream().map(TextLayout.Line::plain).toList());
    }

    @Test
    void keepsClosingPunctuationOffTheLineStart() {
        // "가나다라." in 40 px would put '.' first on line two; the break moves one syllable back
        List<TextLayout.Line> lines = TextLayout.wrap(s("가나다라."), BODY, 40);
        assertFalse(lines.get(1).plain().startsWith("."), lines.toString());
        assertEquals("가나다라.", String.join("", lines.stream().map(TextLayout.Line::plain).toList()));
    }

    @Test
    void hardBreaksAndEmptyLines() {
        List<TextLayout.Line> lines = TextLayout.wrap(s("가\n\n나"), BODY, 100);
        assertEquals(List.of("가", "", "나"), lines.stream().map(TextLayout.Line::plain).toList());
        assertEquals(List.of(), TextLayout.wrap(s(""), BODY, 100));
    }

    @Test
    void keepsStylesAcrossBreaks() {
        Component c = Component.text("빨간 ", NamedTextColor.RED)
                .append(Component.text("파란색 글자", NamedTextColor.BLUE).decorate(TextDecoration.BOLD));
        List<TextLayout.Line> lines = TextLayout.wrap(Span.of(c, NamedTextColor.WHITE), BODY, 50);
        assertEquals("빨간", lines.get(0).plain());
        Span blue = lines.get(1).spans().getFirst();
        assertEquals(NamedTextColor.BLUE, blue.color());
        assertTrue(blue.bold());
        for (TextLayout.Line l : lines) assertEquals(TextLayout.width(l.spans(), BODY), l.width());
    }

    @Test
    void fitCutsWithAnEllipsis() {
        TextLayout.Line l = TextLayout.fit(s("가나다라마바사"), BODY, 45);
        assertTrue(l.width() <= 45, l.toString());
        assertTrue(l.plain().endsWith("…"));
        assertEquals("가나", TextLayout.fit(s("가나"), BODY, 45).plain());
    }

    @Test
    void ellipsizeMarksACutLine() {
        TextLayout.Line l = TextLayout.ellipsize(TextLayout.line(s("가나다"), BODY), BODY, 100);
        assertEquals("가나다…", l.plain());
        TextLayout.Line cut = TextLayout.ellipsize(TextLayout.line(s("가나다라마"), BODY), BODY, 40);
        assertTrue(cut.width() <= 40 && cut.plain().endsWith("…"), cut.toString());
    }

    @Test
    void paginates() {
        List<TextLayout.Line> lines = TextLayout.wrap(s("가\n나\n다\n라\n마"), BODY, 100);
        var pages = TextLayout.paginate(lines, 2);
        assertEquals(3, pages.size());
        assertEquals(1, pages.get(2).size());
    }

    @Test
    void dialoguePagesLeaveRoomForResponses() {
        assertEquals(7, DialogueScreen.finalCapacity(0));
        assertEquals(DialogueScreen.finalCapacity(1), DialogueScreen.finalCapacity(0));
        assertTrue(DialogueScreen.finalCapacity(4) < DialogueScreen.finalCapacity(2));
        List<TextLayout.Line> lines = TextLayout.wrap(s("가\n나\n다\n라\n마\n바\n사\n아\n자\n차"), BODY, 100);
        var pages = DialogueScreen.paginate(lines, 4);
        int cap = DialogueScreen.finalCapacity(4);
        assertTrue(pages.getLast().size() <= cap && !pages.getLast().isEmpty());
        assertEquals(10, pages.stream().mapToInt(List::size).sum());
    }

    @Test
    void dialoguePagesBreakAtSentenceEnds() {
        // 9 lines, sentence ends after lines 5 and 9: the first page stops after the full stop on line 5
        List<TextLayout.Line> lines = TextLayout.wrap(s("가\n나\n다\n라\n마.\n바\n사\n아\n자."), BODY, 100);
        var pages = DialogueScreen.paginate(lines, 0);
        assertEquals(5, pages.getFirst().size());
        assertEquals("마.", pages.getFirst().getLast().plain());
        assertEquals(9, pages.stream().mapToInt(List::size).sum());
    }
}
