package gg.resona.hud.dialogue;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Layout constants of docs/modules/hud_dialogue.md §3–§5 and §16 agree with each other. */
class DialogueLayoutTest {

    @Test
    void glyphAscentsMatchTheContract() {
        // §16: ascent = b − 65
        assertEquals(47, DialogueLayout.glyphAscent(DialogueLayout.BOX_TOP_B));
        assertEquals(40, DialogueLayout.glyphAscent(DialogueLayout.PORTRAIT_FRAME_B));
        assertEquals(36, DialogueLayout.glyphAscent(DialogueLayout.PORTRAIT_B));
        assertEquals(55, DialogueLayout.glyphAscent(DialogueLayout.TAB_B));
        assertEquals(-1, DialogueLayout.glyphAscent(DialogueLayout.ARROW_B));
        assertEquals(-2, DialogueLayout.glyphAscent(DialogueLayout.ARROW_B_UP));
        assertEquals(-10, DialogueLayout.glyphAscent(DialogueLayout.HINT_B));
        assertEquals(61, DialogueLayout.glyphAscent(DialogueLayout.CHOICE_BOTTOM_B));
        int[] tops = {80, 94, 108, 122};
        for (int n = 1; n <= 4; n++) assertEquals(tops[n - 1], DialogueLayout.glyphAscent(DialogueLayout.choiceTopB(n)), "top_" + n);
        for (int k = 0; k < 4; k++) assertEquals(75 + 14 * k, DialogueLayout.glyphAscent(DialogueLayout.choiceRowB(k)), "row_" + k);
        // card markers sit on body lines 1..3
        assertEquals(36, DialogueLayout.glyphAscent(DialogueLayout.BODY_B[0]));
        assertEquals(23, DialogueLayout.glyphAscent(DialogueLayout.BODY_B[1]));
        assertEquals(10, DialogueLayout.glyphAscent(DialogueLayout.BODY_B[2]));
    }

    @Test
    void lineFontTopsAreExactlyTheOnesTheLayoutUses() {
        Set<Integer> body = new TreeSet<>();
        for (int b : DialogueLayout.BODY_B) body.add(DialogueLayout.fontTop(b));
        body.add(DialogueLayout.fontTop(DialogueLayout.ROLE_B));
        body.add(DialogueLayout.fontTop(DialogueLayout.HINT_TEXT_B));
        for (int k = 0; k < 4; k++) body.add(DialogueLayout.fontTop(DialogueLayout.choiceTextB(k)));
        assertEquals(Arrays.stream(DialogueLayout.BODY_TOPS).boxed().collect(Collectors.toCollection(TreeSet::new)), body);
        assertEquals(Set.of(DialogueLayout.fontTop(DialogueLayout.NAME_B)),
                Arrays.stream(DialogueLayout.HEADING_TOPS).boxed().collect(Collectors.toSet()));
        assertEquals(-23, DialogueLayout.fontTop(101));
        assertEquals(-60, DialogueLayout.fontTop(DialogueLayout.choiceTextB(0)));
    }

    @Test
    void choiceRowsStackUpFromTheBottomPiece() {
        // bottom piece 5 px high below row 0, each row 14 px, lid 5 px on the top row
        assertEquals(DialogueLayout.CHOICE_BOTTOM_B + 14, DialogueLayout.choiceRowB(0));
        for (int n = 1; n <= 4; n++) assertEquals(DialogueLayout.choiceRowB(n - 1) + 5, DialogueLayout.choiceTopB(n));
        assertTrue(DialogueLayout.choiceTopB(4) <= DialogueLayout.MAX_B);
        assertEquals(3, DialogueLayout.rowOf(0, 4));
        assertEquals(0, DialogueLayout.rowOf(1, 2));
    }

    @Test
    void tabRunsAddUpAndStayInside() {
        for (int w = 0; w <= DialogueLayout.TAB_MAX_MID; w++) {
            assertEquals(w, DialogueLayout.tabRuns(w).stream().mapToInt(Integer::intValue).sum(), "width " + w);
        }
        for (boolean portrait : new boolean[]{true, false}) {
            int right = DialogueLayout.nameX(portrait) + DialogueLayout.maxTabMid(portrait) + DialogueLayout.TAB_RIGHT_W - 1;
            assertTrue(right <= DialogueLayout.TAB_MAX_RIGHT, "tab right " + right);
            assertTrue(DialogueLayout.tabLeft(portrait) >= DialogueLayout.MIN_X);
        }
        assertEquals(-84, DialogueLayout.nameX(true));
        assertEquals(List.of(128, 8, 1), DialogueLayout.tabRuns(137));
    }

    @Test
    void hintRowEndsAt149() {
        List<DialogueLayout.HintGroup> g = List.of(
                new DialogueLayout.HintGroup("wheel", 9, 20),
                new DialogueLayout.HintGroup("1_4", 18, 0),
                new DialogueLayout.HintGroup("f", 11, 14),
                new DialogueLayout.HintGroup("shift", 26, 20));
        List<DialogueLayout.HintPlace> p = DialogueLayout.placeHints(g);
        int w = DialogueLayout.hintWidth(g);
        assertEquals(9 + 3 + 20 + 6 + 18 + 6 + 11 + 3 + 14 + 6 + 26 + 3 + 20, w);
        assertEquals(DialogueLayout.HINT_END + 1 - w, p.getFirst().chipX());
        assertEquals(DialogueLayout.HINT_END, p.getLast().labelX() + 20 - 1);
        assertEquals(p.get(1).chipX() + 18, p.get(1).labelX());
        assertTrue(DialogueLayout.descWidth(true, w) > 0);
    }

    @Test
    void bodyFitsTheBox() {
        for (boolean portrait : new boolean[]{true, false}) {
            int right = DialogueLayout.bodyX(portrait) + DialogueLayout.bodyWidth(portrait) - 1;
            assertTrue(right <= DialogueLayout.MAX_X);
            // a full line (the third one included) keeps a right margin inside the frame: advance ends at
            // x 144, so the last glyph and its shadow stay clear of the frame and the hint row's right edge
            assertEquals(144, DialogueLayout.bodyX(portrait) + DialogueLayout.bodyWidth(portrait));
            assertTrue(right + 1 < DialogueLayout.HINT_END);
        }
        assertTrue(DialogueLayout.BODY_X > DialogueLayout.PORTRAIT_FRAME_X + 56 - 1);
    }
}
