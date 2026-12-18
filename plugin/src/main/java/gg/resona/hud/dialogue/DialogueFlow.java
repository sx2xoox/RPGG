package gg.resona.hud.dialogue;

import java.util.ArrayList;
import java.util.List;

/**
 * State machine of one HUD dialogue scene (docs/modules/hud_dialogue.md §6, §7.1): typewriter, page turning, the
 * choice box with its pages, and the input timing rules. Pure logic: time is the server tick passed in, the caller
 * acts on the returned {@link Effect}. Not thread-safe.
 *
 * <pre>
 *   TYPING ─ all shown ─▶ WAITING ─ confirm (more pages) ─▶ TYPING
 *     │ confirm = show all      └ confirm (last page) ─▶ NEXT (continue) / END
 *     └ last page with choices ─▶ CHOOSING ─ confirm ─▶ PICK(i) / LOCKED / more-page
 *   PAUSED: a feature screen is open (nothing drawn); resume() goes back to WAITING/CHOOSING without typing.
 * </pre>
 */
public final class DialogueFlow {

    public enum State { TYPING, WAITING, CHOOSING, PAUSED, CLOSED }

    /** Where a confirm came from (each has its own repeat gap). */
    public enum Source { KEY, RIGHT_CLICK, LEFT_CLICK }

    public enum Kind {
        /** Nothing to do. */
        NONE,
        /** Draw again. */
        REDRAW,
        /** The choice {@link Effect#index()} was confirmed. */
        PICK,
        /** A locked choice was confirmed (deny sound, nothing else). */
        LOCKED,
        /** The last page of a scene without choices was confirmed and the scene continues ({@code next}). */
        NEXT,
        /** The last page of a scene without choices and without a continuation was confirmed. */
        END,
        /** No input for the idle timeout. */
        TIMEOUT
    }

    /** What the caller should do; {@code sound} = play the typewriter tick. */
    public record Effect(Kind kind, int index, boolean sound) {
        public static final Effect NONE = new Effect(Kind.NONE, -1, false);
        public static final Effect REDRAW = new Effect(Kind.REDRAW, -1, false);

        static Effect of(Kind k) {
            return k == Kind.NONE ? NONE : k == Kind.REDRAW ? REDRAW : new Effect(k, -1, false);
        }
    }

    /** Text of the pages, for typing (spaces cost nothing, punctuation pauses). */
    public interface Text {
        int pages();

        int length(int page);

        int codePointAt(int page, int index);
    }

    /** Timing settings in ticks; {@code cps} 0 = no typing. */
    public record Timing(double cps, int typeInterval, int idleTimeout, int confirmGuard, int inputGap, int clickGap,
                         int sneakGrace, int punctuationPause) {
        public static final Timing DEFAULT = new Timing(35, 1, 180 * 20, 6, 4, 8, 10, 4);
    }

    /** Row entry for the "다른 용건" (next choice page) row. */
    public static final int ROW_MORE = -1;
    /** Row entry for the "이전" (first choice page) row. */
    public static final int ROW_PREV = -2;

    private static final String PAUSE_AFTER = ",.?!…";
    private static final int SOUND_EVERY = 4;

    private final Text text;
    private final boolean[] locked;
    private final boolean hasNext;
    private final Timing timing;

    private State state = State.TYPING;
    private State beforePause = State.WAITING;
    private int page;
    private int shown;
    private double budget;
    private int pause;
    private int sinceSound;
    private int choicePage;
    private int selected;
    private List<Integer> rows = List.of();

    private long openedAt;
    private long activeAt;
    private long choicesAt = Long.MIN_VALUE / 2;
    private long lastConfirm = Long.MIN_VALUE / 2;
    private long lastLeft = Long.MIN_VALUE / 2;
    private long lastRight = Long.MIN_VALUE / 2;
    private long lastNumberAt = Long.MIN_VALUE / 2;
    private int lastNumber = -1;
    private long lastWheelAt = Long.MIN_VALUE / 2;

    /**
     * @param locked  one entry per choice (true = shown locked)
     * @param hasNext the scene continues when its last page is confirmed (no choices)
     * @param initial first highlighted choice (index into the choices)
     */
    public DialogueFlow(Text text, boolean[] locked, boolean hasNext, Timing timing, int initial) {
        this.text = text;
        this.locked = locked.clone();
        this.hasNext = hasNext;
        this.timing = timing;
        int n = locked.length;
        if (n > DialogueLayout.CHOICE_ROWS && initial >= 0 && initial < n) choicePage = initial / 3;
        rows = buildRows();
        selected = Math.max(0, rows.indexOf(Math.clamp(initial, 0, Math.max(0, n - 1))));
    }

    // ------------------------------------------------------------------ queries

    public State state() {
        return state;
    }

    public int page() {
        return page;
    }

    public int pages() {
        return text.pages();
    }

    public boolean lastPage() {
        return page >= text.pages() - 1;
    }

    /** Code points shown on the current page. */
    public int shown() {
        return shown;
    }

    public int choices() {
        return locked.length;
    }

    /** Rows of the visible choice page, top to bottom: choice indexes, {@link #ROW_MORE} or {@link #ROW_PREV}. */
    public List<Integer> rows() {
        return rows;
    }

    /** Highlighted row (index into {@link #rows()}). */
    public int selectedRow() {
        return selected;
    }

    /** The highlighted entry ({@link #rows()} value), or -3 when there are no rows. */
    public int selectedEntry() {
        return rows.isEmpty() ? -3 : rows.get(selected);
    }

    /** Choices remaining after the visible choice page (for the "다른 용건 · n" label). */
    public int remainingAfterPage() {
        return Math.max(0, locked.length - 3 * (choicePage + 1));
    }

    public boolean hasNext() {
        return hasNext;
    }

    public long openedAt() {
        return openedAt;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Starts the scene at {@code now}; {@code instant} skips typing on every page. */
    public void start(long now, boolean instant) {
        openedAt = now;
        activeAt = now;
        // the right click that opened the box (or picked the choice that led here) is still held for a moment and
        // the client repeats it every 4 ticks: only a fresh click after a pause counts
        lastRight = now;
        page = 0;
        enterPage(now, instant);
    }

    /** A feature screen took over: nothing is drawn until {@link #resume}. */
    public void pause() {
        if (state == State.PAUSED || state == State.CLOSED) return;
        beforePause = state == State.TYPING ? State.WAITING : state;
        if (state == State.TYPING) shown = text.length(page);
        state = State.PAUSED;
    }

    /** Back from a feature screen: the current page fully shown, choices without the confirm guard reset. */
    public void resume(long now) {
        if (state != State.PAUSED) return;
        activeAt = now;
        state = beforePause == State.CHOOSING || (lastPage() && locked.length > 0) ? State.CHOOSING : State.WAITING;
        if (state == State.CHOOSING) choicesAt = now;
    }

    public void close() {
        state = State.CLOSED;
    }

    private void enterPage(long now, boolean instant) {
        shown = 0;
        budget = 0;
        pause = 0;
        int len = text.length(page);
        if (instant || timing.cps() <= 0 || len == 0) {
            shown = len;
            finishPage(now);
        } else {
            state = State.TYPING;
            skipSpaces();
        }
    }

    private void finishPage(long now) {
        shown = text.length(page);
        if (lastPage() && locked.length > 0) {
            state = State.CHOOSING;
            choicesAt = now;
        } else {
            state = State.WAITING;
        }
    }

    private void skipSpaces() {
        int len = text.length(page);
        while (shown < len && text.codePointAt(page, shown) == ' ') shown++;
    }

    // ------------------------------------------------------------------ time

    /** One server tick. */
    public Effect tick(long now) {
        switch (state) {
            case TYPING -> {
                return type(now);
            }
            case WAITING, CHOOSING -> {
                if (timing.idleTimeout() > 0 && now - activeAt >= timing.idleTimeout()) return Effect.of(Kind.TIMEOUT);
                return Effect.NONE;
            }
            default -> {
                return Effect.NONE;
            }
        }
    }

    private Effect type(long now) {
        if (pause > 0) {
            pause--;
            return Effect.NONE;
        }
        int len = text.length(page);
        budget += timing.cps() / 20.0;
        boolean changed = false;
        boolean sound = false;
        while (budget >= 1 && shown < len) {
            int cp = text.codePointAt(page, shown);
            shown++;
            budget -= 1;
            changed = true;
            if (++sinceSound >= SOUND_EVERY) {
                sinceSound = 0;
                sound = true;
            }
            skipSpaces();
            if (PAUSE_AFTER.indexOf(cp) >= 0 && shown < len) {
                pause = timing.punctuationPause();
                budget = 0;
                break;
            }
        }
        if (shown >= len) {
            finishPage(now);
            return new Effect(Kind.REDRAW, -1, sound);
        }
        if (!changed) return Effect.NONE;
        boolean send = timing.typeInterval() <= 1 || (now - openedAt) % timing.typeInterval() == 0;
        return send ? new Effect(Kind.REDRAW, -1, sound) : (sound ? new Effect(Kind.NONE, -1, true) : Effect.NONE);
    }

    // ------------------------------------------------------------------ input

    /** F, right click on the NPC, left click. */
    public Effect confirm(Source src, long now) {
        if (src == Source.LEFT_CLICK || src == Source.RIGHT_CLICK) {
            // a held mouse button repeats every 4 ticks: clicks count only after a gap without any
            long prev = src == Source.LEFT_CLICK ? lastLeft : lastRight;
            if (src == Source.LEFT_CLICK) lastLeft = now;
            else lastRight = now;
            if (now - prev < timing.clickGap()) return Effect.NONE;
            // picking needs a longer quiet gap: the repeats of a held button arrive unevenly (client lag, network
            // jitter) and one late repeat must not pick a choice; skipping text on such a repeat costs nothing
            if (state == State.CHOOSING && now - prev < pickGap()) return Effect.NONE;
        }
        if (now - lastConfirm < timing.inputGap()) return Effect.NONE;
        switch (state) {
            case TYPING -> {
                lastConfirm = now;
                activeAt = now;
                finishPage(now);
                return Effect.REDRAW;
            }
            case WAITING -> {
                lastConfirm = now;
                activeAt = now;
                if (!lastPage()) {
                    page++;
                    enterPage(now, false);
                    return Effect.REDRAW;
                }
                return Effect.of(hasNext ? Kind.NEXT : Kind.END);
            }
            case CHOOSING -> {
                if (now - choicesAt < timing.confirmGuard()) return Effect.NONE;
                lastConfirm = now;
                activeAt = now;
                return activate(now);
            }
            default -> {
                return Effect.NONE;
            }
        }
    }

    private Effect activate(long now) {
        if (rows.isEmpty()) return Effect.NONE;
        int e = rows.get(selected);
        if (e == ROW_MORE) {
            choicePage++;
            rows = buildRows();
            selected = 0;
            choicesAt = now;
            return Effect.REDRAW;
        }
        if (e == ROW_PREV) {
            choicePage = 0;
            rows = buildRows();
            selected = 0;
            choicesAt = now;
            return Effect.REDRAW;
        }
        if (locked[e]) return new Effect(Kind.LOCKED, e, false);
        return new Effect(Kind.PICK, e, false);
    }

    /** Number key 1–4 ({@code row} 0–3): highlight that row; the same number again confirms. */
    public Effect number(int row, long now) {
        if (state != State.CHOOSING || row < 0 || row >= rows.size()) return Effect.NONE;
        activeAt = now;
        boolean again = selected == row && lastNumber == row && now - lastNumberAt >= timing.inputGap()
                && lastWheelAt < lastNumberAt;
        lastNumber = row;
        lastNumberAt = now;
        if (again) {
            if (now - choicesAt < timing.confirmGuard() || now - lastConfirm < timing.inputGap()) return Effect.NONE;
            lastConfirm = now;
            return activate(now);
        }
        if (selected == row) return Effect.NONE;
        selected = row;
        return Effect.REDRAW;
    }

    /** Highlights row {@code row} and confirms it at once (chat answers: no highlight to look at, no guards). */
    public Effect pickRow(int row, long now) {
        if (state != State.CHOOSING || row < 0 || row >= rows.size()) return Effect.NONE;
        if (now - lastConfirm < timing.inputGap()) return Effect.NONE;
        selected = row;
        lastConfirm = now;
        activeAt = now;
        return activate(now);
    }

    /** Mouse wheel: +1 = down, −1 = up (wraps). */
    public Effect wheel(int dir, long now) {
        lastWheelAt = now;
        if (state != State.CHOOSING || rows.isEmpty() || dir == 0) return Effect.NONE;
        activeAt = now;
        int n = rows.size();
        int next = Math.floorMod(selected + Integer.signum(dir), n);
        if (next == selected) return Effect.NONE;
        selected = next;
        return Effect.REDRAW;
    }

    /** Quiet ticks before a mouse click may confirm a choice (twice the click gap). */
    private int pickGap() {
        return Math.max(timing.clickGap() * 2, timing.clickGap() + 4);
    }

    /** Shift pressed: true when the player may leave now (not in the first ticks after opening). */
    public boolean mayLeave(long now) {
        return now - openedAt >= timing.sneakGrace();
    }

    // ------------------------------------------------------------------ choice pages (§6.4)

    private List<Integer> buildRows() {
        int n = locked.length;
        List<Integer> out = new ArrayList<>(DialogueLayout.CHOICE_ROWS);
        if (n <= DialogueLayout.CHOICE_ROWS) {
            for (int i = 0; i < n; i++) out.add(i);
            return List.copyOf(out);
        }
        int from = 3 * choicePage;
        if (from >= n) {
            choicePage = 0;
            from = 0;
        }
        int to = Math.min(n, from + 3);
        for (int i = from; i < to; i++) out.add(i);
        out.add(to < n ? ROW_MORE : ROW_PREV);
        return List.copyOf(out);
    }
}
