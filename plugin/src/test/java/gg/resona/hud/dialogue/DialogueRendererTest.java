package gg.resona.hud.dialogue;

import gg.resona.hud.dialogue.DialogueRenderer.Arrow;
import gg.resona.hud.dialogue.DialogueRenderer.GlyphPiece;
import gg.resona.hud.dialogue.DialogueRenderer.Hint;
import gg.resona.hud.dialogue.DialogueRenderer.Piece;
import gg.resona.hud.dialogue.DialogueRenderer.Row;
import gg.resona.hud.dialogue.DialogueRenderer.TextPiece;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Frames of the box stay inside the drawable band with the §16 glyph sizes, whatever the text. */
class DialogueRendererTest {

    private static final FontMetrics M = FontMetrics.bundled();
    private static final Set<Integer> BODY_TOPS = Arrays.stream(DialogueLayout.BODY_TOPS).boxed().collect(Collectors.toSet());
    private static final Set<Integer> HEADING_TOPS = Arrays.stream(DialogueLayout.HEADING_TOPS).boxed().collect(Collectors.toSet());

    /** Pixel widths of the §16 contract. */
    static int width(String name) {
        String p = DialogueGlyphs.PREFIX;
        if (name.startsWith("screen.portrait.")) return 48;
        if (name.equals(DialogueGlyphs.BOX_L) || name.equals(DialogueGlyphs.BOX_R)) return 158;
        if (name.equals(DialogueGlyphs.PORTRAIT_FRAME)) return 56;
        if (name.equals(DialogueGlyphs.TAB_LEFT)) return 8;
        if (name.equals(DialogueGlyphs.TAB_RIGHT)) return 14;
        if (name.startsWith(p + "tab.mid_")) return Integer.parseInt(name.substring((p + "tab.mid_").length()));
        if (name.equals(DialogueGlyphs.NEXT_0) || name.equals(DialogueGlyphs.NEXT_1) || name.equals(DialogueGlyphs.END)) return 9;
        if (name.startsWith(p + "choices.")) return 158;
        if (name.startsWith(p + "card.")) return 9;
        return switch (name) {
            case DialogueGlyphs.KEY_F -> 11;
            case DialogueGlyphs.KEY_SHIFT -> 26;
            case DialogueGlyphs.KEY_1_4 -> 18;
            case DialogueGlyphs.KEY_WHEEL, DialogueGlyphs.KEY_LMB, DialogueGlyphs.KEY_RMB -> 9;
            default -> 0;
        };
    }

    private static final DialogueRenderer R = new DialogueRenderer(M.body(), M.heading(), DialogueRendererTest::width);

    private static List<Span> s(String t) {
        return List.of(Span.of(t, NamedTextColor.WHITE));
    }

    private static List<TextLayout.Line> body(String t, boolean portrait) {
        return DialoguePages.paginate(s(t), M.body(), DialogueLayout.bodyWidth(portrait)).getFirst();
    }

    private static final List<Hint> CHOOSE_HINTS = List.of(
            new Hint(DialogueGlyphs.KEY_WHEEL, "고르기"), new Hint(DialogueGlyphs.KEY_1_4, null),
            new Hint(DialogueGlyphs.KEY_F, "확인"), new Hint(DialogueGlyphs.KEY_SHIFT, "떠나기"));

    private static List<Row> rows(int n, String label) {
        return java.util.stream.IntStream.range(0, n)
                .mapToObj(i -> new Row(s(label + " " + (i + 1)), i == 0, i == n - 1 && n > 2, i == 1)).toList();
    }

    private static void checkBounds(List<Piece> pieces) {
        assertFalse(pieces.isEmpty());
        for (Piece p : pieces) {
            assertTrue(p.x() >= DialogueLayout.MIN_X, p + " left");
            assertTrue(p.right() <= DialogueLayout.MAX_X, p + " right");
            if (p instanceof TextPiece t) {
                Set<Integer> tops = t.face().equals("heading") ? HEADING_TOPS : BODY_TOPS;
                assertTrue(tops.contains(t.top()), t.face() + " top " + t.top() + " has no line font");
            }
            if (p instanceof GlyphPiece g) assertTrue(g.pixelWidth() > 0, "unknown glyph " + g.name());
        }
        GlyphPiece tabRight = (GlyphPiece) pieces.stream()
                .filter(p -> p instanceof GlyphPiece g && g.name().equals(DialogueGlyphs.TAB_RIGHT)).findFirst().orElseThrow();
        assertTrue(tabRight.right() <= DialogueLayout.TAB_MAX_RIGHT, "tab right " + tabRight.right());
    }

    @Test
    void fourChoicesWithPortraitAndLongTab() {
        DialogueRenderer.View v = new DialogueRenderer.View(
                s("등대지기 미라벨라 아스테리온"), s("루멘 항구 등대 꼭대기, 바람이 가장 센 곳의 작은 방"),
                "screen.portrait.mira@dlg", body("배에서 막 내렸어요? 얼굴이 하얗네. 첫 배는 다들 그래요. 바닥이 안 흔들려서 오히려 어지럽죠.", true),
                null, Arrow.NONE, 0, rows(4, "아주 길게 늘어지는 선택지 문구가 상자 폭을 넘어가는 경우"), CHOOSE_HINTS, null, false);
        List<Piece> pieces = R.layout(v);
        checkBounds(pieces);
        long rowsDrawn = pieces.stream().filter(p -> p instanceof GlyphPiece g && g.name().contains("choices.row_")).count();
        assertEquals(4, rowsDrawn);
        assertTrue(pieces.stream().anyMatch(p -> p instanceof GlyphPiece g && g.name().equals(DialogueGlyphs.choiceTop(4))));
        // choice labels stay inside the choice box
        for (Piece p : pieces) {
            if (p instanceof TextPiece t && t.b() >= DialogueLayout.choiceTextB(0)) {
                assertTrue(t.x() >= DialogueLayout.CHOICE_X && t.right() <= DialogueLayout.CHOICE_X + DialogueLayout.CHOICE_W - 1, t.toString());
            }
        }
        // the hint row ends at x 149
        int hintRight = pieces.stream().filter(p -> p instanceof TextPiece t && t.b() == DialogueLayout.HINT_TEXT_B)
                .mapToInt(Piece::right).max().orElseThrow();
        assertEquals(DialogueLayout.HINT_END - 1, hintRight, "label advance includes 1 px spacing");
    }

    @Test
    void noPortraitWaitingWithArrow() {
        DialogueRenderer.View v = new DialogueRenderer.View(s("기록"), null, null,
                body("안개가 걷히자 부두 끝에 낡은 배 한 척이 보였다. 돛은 찢어졌고, 이름은 지워져 있었다. 누군가 일부러 긁어낸 것처럼.", false),
                null, Arrow.NEXT, 1, List.of(),
                List.of(new Hint(DialogueGlyphs.KEY_F, "다음"), new Hint(DialogueGlyphs.KEY_SHIFT, "떠나기")), null, false);
        List<Piece> pieces = R.layout(v);
        checkBounds(pieces);
        assertTrue(pieces.stream().noneMatch(p -> p instanceof GlyphPiece g && g.name().equals(DialogueGlyphs.PORTRAIT_FRAME)));
        assertTrue(pieces.stream().anyMatch(p -> p instanceof GlyphPiece g && g.name().equals(DialogueGlyphs.NEXT_1)));
        assertTrue(pieces.stream().anyMatch(p -> p instanceof TextPiece t && t.x() == DialogueLayout.BODY_X_NO_PORTRAIT));
    }

    @Test
    void absurdNameIsCutToTheTab() {
        for (String portrait : new String[]{"screen.portrait.x@dlg", null}) {
            DialogueRenderer.View v = new DialogueRenderer.View(s("가".repeat(60)), s("나".repeat(60)), portrait,
                    List.of(), null, Arrow.END, 0, List.of(), List.of(new Hint(DialogueGlyphs.KEY_F, "닫기")), null, false);
            checkBounds(R.layout(v));
        }
    }

    @Test
    void lockedDescriptionAndCard() {
        DialogueRenderer.View v = new DialogueRenderer.View(s("브리타"), s("대장간"), "screen.portrait.brita@dlg", List.of(),
                List.of(new DialogueRenderer.CardLine(DialogueGlyphs.card("side"), s("무너진 다리의 쇠못")),
                        new DialogueRenderer.CardLine(DialogueGlyphs.CARD_OBJECTIVE, s("녹슨 쇠못 모으기 0/12 +1")),
                        new DialogueRenderer.CardLine(DialogueGlyphs.CARD_REWARD, s("경험치 1,200 · 340 골드 · 물건 2개"))),
                Arrow.NONE, 0, rows(2, "맡는다"),
                List.of(new Hint(DialogueGlyphs.KEY_F, "확인")), s("레벨 12 이상, 아주 긴 잠금 이유가 붙어도 안내 줄 앞에서 잘려야 한다"), true);
        List<Piece> pieces = R.layout(v);
        checkBounds(pieces);
        long marks = pieces.stream().filter(p -> p instanceof GlyphPiece g && g.name().contains(".card.")).count();
        assertEquals(3, marks);
        TextPiece desc = (TextPiece) pieces.stream()
                .filter(p -> p instanceof TextPiece t && t.b() == DialogueLayout.HINT_TEXT_B && t.x() == DialogueLayout.BODY_X)
                .findFirst().orElseThrow();
        int hintStart = pieces.stream().filter(p -> p instanceof GlyphPiece g && g.name().equals(DialogueGlyphs.KEY_F))
                .mapToInt(Piece::x).min().orElseThrow();
        assertTrue(desc.right() < hintStart - 1, "description stops before the hint row");
    }

    @Test
    void missingCardMarkersFallBackToPlainLines() {
        DialogueRenderer r = new DialogueRenderer(M.body(), M.heading(), n -> n.contains(".card.") ? 0 : width(n));
        DialogueRenderer.View v = new DialogueRenderer.View(s("브리타"), null, null, List.of(),
                List.of(new DialogueRenderer.CardLine(DialogueGlyphs.card("main"), s("제목"))), Arrow.NONE, 0, List.of(),
                List.of(), null, false);
        List<Piece> pieces = r.layout(v);
        assertNotNull(pieces.stream().filter(p -> p instanceof TextPiece t && t.x() == DialogueLayout.BODY_X_NO_PORTRAIT)
                .findFirst().orElse(null));
        assertTrue(pieces.stream().noneMatch(p -> p instanceof GlyphPiece g && g.name().contains(".card.")));
    }
}
