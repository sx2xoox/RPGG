package gg.resona.ui.screen;

import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sentence-aware dialogue paging: pages end on a sentence, never in the middle of one. */
class DialoguePagingTest {

    private static final FontMetrics.Face BODY = FontMetrics.bundled().body();

    private static List<List<TextLayout.Line>> pages(String text, int responses) {
        return DialogueScreen.paginate(List.of(Span.of(text, null)), BODY, DialogueScreen.BODY_WIDTH, responses);
    }

    private static String plain(List<TextLayout.Line> page) {
        StringBuilder b = new StringBuilder();
        for (TextLayout.Line l : page) b.append(l.plain()).append(' ');
        return b.toString().strip();
    }

    @Test
    void shortTextIsOnePage() {
        assertEquals(1, pages("짧은 인사. 반갑다.", 2).size());
    }

    @Test
    void pagesEndOnSentences() {
        // the boatswain's arrival line from the live client (5 wrapped lines, 3 responses -> last page holds 4)
        String text = "다 왔어. 저기 저 불 보이지? 루멘 등대야. 항구 사람들은 이백 년째 안 꺼졌다고 우기는데, 나는 안 믿어. "
                + "하여간 첫 배로 온 사람은 등대 밑에 미라를 찾아가면 돼. 그 양반이 다 알려 줘. 짐은 내가 내려 줄게.";
        var p = pages(text, 3);
        assertTrue(p.size() >= 2);
        for (int i = 0; i < p.size() - 1; i++) {
            String t = plain(p.get(i));
            assertTrue(".?!".indexOf(t.charAt(t.length() - 1)) >= 0, "page " + i + " ends mid-sentence: " + t);
            assertTrue(p.get(i).size() <= 7);
        }
        assertTrue(p.getLast().size() <= DialogueScreen.finalCapacity(3));
        // nothing is lost: all syllables survive the split
        StringBuilder all = new StringBuilder();
        for (var page : p) all.append(plain(page)).append(' ');
        assertEquals(text.replace(" ", ""), all.toString().replace(" ", ""));
    }

    @Test
    void oneHugeSentenceFallsBackToLineCut() {
        String text = "끝없이 이어지는 문장 ".repeat(30);
        var p = pages(text, 0);
        assertTrue(p.size() >= 2);
        for (var page : p) assertTrue(page.size() <= 7);
    }
}
