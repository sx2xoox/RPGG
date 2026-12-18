package gg.resona.hud.dialogue;

import gg.resona.hud.dialogue.DialogueFlow.Effect;
import gg.resona.hud.dialogue.DialogueFlow.Kind;
import gg.resona.hud.dialogue.DialogueFlow.Source;
import gg.resona.hud.dialogue.DialogueFlow.State;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dialogue state machine: typing, pages, choices, guards, choice pages, pause, timeout. */
class DialogueFlowTest {

    private static final DialogueFlow.Timing T = DialogueFlow.Timing.DEFAULT;

    private static DialogueFlow.Text pages(String... pages) {
        return new DialogueFlow.Text() {
            @Override public int pages() { return pages.length; }
            @Override public int length(int page) { return pages[page].codePointCount(0, pages[page].length()); }
            @Override public int codePointAt(int page, int i) {
                String s = pages[page];
                return i < length(page) ? s.codePointAt(s.offsetByCodePoints(0, i)) : -1;
            }
        };
    }

    private static DialogueFlow flow(DialogueFlow.Text t, int choices, boolean hasNext) {
        return new DialogueFlow(t, new boolean[choices], hasNext, T, 0);
    }

    /** Ticks until typing ends; returns the tick reached. */
    private static long typeOut(DialogueFlow f, long now) {
        int guard = 0;
        while (f.state() == State.TYPING && guard++ < 10_000) f.tick(++now);
        return now;
    }

    @Test
    void typesAtTheConfiguredSpeedAndSpacesAreFree() {
        DialogueFlow f = flow(pages("가나다라 마바사아"), 0, false);
        f.start(0, false);
        assertEquals(State.TYPING, f.state());
        // 35 cps = 1.75 characters per tick
        f.tick(1);
        assertEquals(1, f.shown());
        f.tick(2);
        assertEquals(3, f.shown());
        long end = typeOut(f, 2);
        assertEquals(State.WAITING, f.state());
        assertEquals(9, f.shown());
        assertTrue(end <= 8, "9 characters, one free space: done by tick " + end);
    }

    @Test
    void punctuationPauses() {
        DialogueFlow a = flow(pages("가나다라마바"), 0, false);
        DialogueFlow b = flow(pages("가나.다라마바"), 0, false);
        a.start(0, false);
        b.start(0, false);
        long ta = typeOut(a, 0);
        long tb = typeOut(b, 0);
        assertTrue(tb >= ta + T.punctuationPause(), ta + " vs " + tb);
    }

    @Test
    void confirmSkipsTypingThenTurnsPagesThenEnds() {
        DialogueFlow f = flow(pages("첫 쪽입니다", "둘째 쪽"), 0, false);
        f.start(0, false);
        assertEquals(Kind.REDRAW, f.confirm(Source.KEY, 10).kind());
        assertEquals(State.WAITING, f.state());
        assertEquals(Kind.NONE, f.confirm(Source.KEY, 11).kind(), "input gap");
        assertEquals(Kind.REDRAW, f.confirm(Source.KEY, 20).kind());
        assertEquals(1, f.page());
        assertEquals(State.TYPING, f.state());
        f.confirm(Source.KEY, 30);
        assertTrue(f.lastPage());
        assertEquals(Kind.END, f.confirm(Source.KEY, 40).kind());
        DialogueFlow n = flow(pages("가"), 0, true);
        n.start(0, true);
        assertEquals(Kind.NEXT, n.confirm(Source.KEY, 10).kind());
    }

    @Test
    void choicesHaveAConfirmGuardAndNumbersNeedTwoPresses() {
        DialogueFlow f = flow(pages("고르시오"), 3, false);
        f.start(0, true);
        assertEquals(State.CHOOSING, f.state());
        assertEquals(Kind.NONE, f.confirm(Source.KEY, 2).kind(), "guard right after choices appear");
        assertEquals(new Effect(Kind.PICK, 0, false), f.confirm(Source.KEY, T.confirmGuard()));

        DialogueFlow g = flow(pages("고르시오"), 3, false);
        g.start(0, true);
        assertEquals(Kind.REDRAW, g.number(2, 10).kind());
        assertEquals(2, g.selectedRow());
        assertEquals(Kind.NONE, g.number(2, 11).kind(), "second press inside the input gap");
        assertEquals(new Effect(Kind.PICK, 2, false), g.number(2, 20));
    }

    @Test
    void wheelBetweenNumberPressesCancelsTheSecondPressConfirm() {
        DialogueFlow f = flow(pages("가"), 3, false);
        f.start(0, true);
        f.number(1, 10);
        f.wheel(1, 12);
        f.wheel(-1, 13);
        assertEquals(1, f.selectedRow());
        assertEquals(Kind.NONE, f.number(1, 20).kind());
        assertEquals(Kind.PICK, f.number(1, 30).kind());
    }

    @Test
    void wheelWrapsAndLockedChoicesDeny() {
        DialogueFlow f = new DialogueFlow(pages("가"), new boolean[]{false, true}, false, T, 0);
        f.start(0, true);
        assertEquals(Kind.REDRAW, f.wheel(-1, 10).kind());
        assertEquals(1, f.selectedRow());
        assertEquals(new Effect(Kind.LOCKED, 1, false), f.confirm(Source.KEY, 20));
        assertEquals(Kind.REDRAW, f.wheel(1, 30).kind());
        assertEquals(0, f.selectedRow());
    }

    @Test
    void leftClicksHaveTheirOwnGap() {
        DialogueFlow f = flow(pages("가", "나", "다"), 0, false);
        f.start(0, true);
        assertEquals(Kind.REDRAW, f.confirm(Source.LEFT_CLICK, 10).kind());
        assertEquals(Kind.NONE, f.confirm(Source.LEFT_CLICK, 16).kind(), "click gap 8");
        assertEquals(Kind.NONE, f.confirm(Source.LEFT_CLICK, 20).kind(), "gap counts from the last click");
        assertEquals(Kind.REDRAW, f.confirm(Source.LEFT_CLICK, 30).kind());
    }

    @Test
    void heldRightClickNeitherSkipsTheOpeningPageNorRepeats() {
        DialogueFlow f = flow(pages("가", "나", "다"), 0, false);
        f.start(100, true);
        // the opening click is still held: the client repeats it every 4 ticks
        for (long t = 104; t <= 140; t += 4) assertEquals(Kind.NONE, f.confirm(Source.RIGHT_CLICK, t).kind(), "repeat at " + t);
        assertEquals(0, f.page());
        // let go, click again
        assertEquals(Kind.REDRAW, f.confirm(Source.RIGHT_CLICK, 150).kind());
        assertEquals(1, f.page());
        assertEquals(Kind.NONE, f.confirm(Source.RIGHT_CLICK, 154).kind());
        assertEquals(Kind.REDRAW, f.confirm(Source.KEY, 156).kind(), "F is not held back by the mouse");
    }

    /**
     * Seen in the real client (flow_1280x720_g2, Garon): a held right button whose repeats arrived unevenly picked the
     * first choice. A late repeat may still skip text, but a pick needs a quiet gap of twice the click gap.
     */
    @Test
    void unevenHeldRepeatsNeverPick() {
        DialogueFlow f = flow(pages("가"), 2, false);
        f.start(0, true);
        long t = 0; // the click that opened the box is still held
        for (int gap : new int[]{4, 5, 9, 4, 4, 10, 5, 4, 12, 4}) {
            t += gap;
            assertTrue(f.confirm(Source.RIGHT_CLICK, t).kind() != Kind.PICK, "repeat after a gap of " + gap);
        }
        assertEquals(Kind.PICK, f.confirm(Source.RIGHT_CLICK, t + 16).kind(), "a fresh click after letting go picks");
        DialogueFlow g = flow(pages("가"), 2, false);
        g.start(0, true);
        assertEquals(Kind.PICK, g.confirm(Source.KEY, 20).kind(), "F is not held back");
    }

    @Test
    void wheelStepsWhileAButtonIsHeld() {
        DialogueFlow f = flow(pages("가"), 3, false);
        f.start(0, true);
        long t = 0;
        int[] wheel = {1, 1, -1};
        int[] expect = {1, 2, 1};
        int w = 0;
        for (int i = 1; i <= 60; i++) {
            t += 4;
            f.confirm(Source.RIGHT_CLICK, t); // a held right button keeps repeating
            if (i % 15 == 0 && w < wheel.length) {
                assertEquals(Kind.REDRAW, f.wheel(wheel[w], t + 1).kind());
                assertEquals(expect[w], f.selectedRow(), "after wheel step " + w);
                w++;
            }
        }
        assertEquals(State.CHOOSING, f.state());
    }

    @Test
    void moreThanFourChoicesArePaged() {
        DialogueFlow f = flow(pages("가"), 7, false);
        f.start(0, true);
        assertEquals(List.of(0, 1, 2, DialogueFlow.ROW_MORE), f.rows());
        assertEquals(4, f.remainingAfterPage());
        f.number(3, 10);
        assertEquals(Kind.REDRAW, f.number(3, 20).kind());
        assertEquals(List.of(3, 4, 5, DialogueFlow.ROW_MORE), f.rows());
        f.number(3, 30);
        f.number(3, 40);
        assertEquals(List.of(6, DialogueFlow.ROW_PREV), f.rows());
        f.number(1, 50);
        f.number(1, 60);
        assertEquals(List.of(0, 1, 2, DialogueFlow.ROW_MORE), f.rows());
        assertTrue(f.rows().size() <= DialogueLayout.CHOICE_ROWS);
    }

    @Test
    void initialChoiceIsHighlightedOnItsPage() {
        DialogueFlow f = new DialogueFlow(pages("가"), new boolean[2], false, T, 1);
        f.start(0, true);
        assertEquals(1, f.selectedEntry());
        DialogueFlow g = new DialogueFlow(pages("가"), new boolean[6], false, T, 4);
        g.start(0, true);
        assertEquals(4, g.selectedEntry());
    }

    @Test
    void pauseAndResume() {
        DialogueFlow f = flow(pages("가나다라마바사"), 2, false);
        f.start(0, false);
        f.tick(1);
        f.pause();
        assertEquals(State.PAUSED, f.state());
        assertEquals(Kind.NONE, f.confirm(Source.KEY, 20).kind());
        assertEquals(Kind.NONE, f.tick(5000).kind(), "no timeout while paused");
        f.resume(100);
        assertEquals(State.CHOOSING, f.state());
        assertEquals(7, f.shown());
        assertEquals(Kind.NONE, f.confirm(Source.KEY, 101).kind(), "guard again after resume");
        assertEquals(Kind.PICK, f.confirm(Source.KEY, 100 + T.confirmGuard()).kind());
    }

    @Test
    void idleTimeoutAndSneakGrace() {
        DialogueFlow f = flow(pages("가"), 0, false);
        f.start(0, true);
        assertFalse(f.mayLeave(T.sneakGrace() - 1));
        assertTrue(f.mayLeave(T.sneakGrace()));
        assertEquals(Kind.NONE, f.tick(T.idleTimeout() - 1).kind());
        assertEquals(Kind.TIMEOUT, f.tick(T.idleTimeout()).kind());
        f.close();
        assertEquals(State.CLOSED, f.state());
        assertEquals(Kind.NONE, f.confirm(Source.KEY, T.idleTimeout() + 100).kind());
    }

    @Test
    void typingTickSoundEveryFewCharacters() {
        DialogueFlow f = flow(pages("가나다라마바사아자차카타파하"), 0, false);
        f.start(0, false);
        int sounds = 0;
        for (long t = 1; f.state() == State.TYPING && t < 200; t++) if (f.tick(t).sound()) sounds++;
        assertTrue(sounds >= 3 && sounds <= 4, "sounds " + sounds);
    }
}
