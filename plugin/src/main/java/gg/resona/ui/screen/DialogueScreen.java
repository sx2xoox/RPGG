package gg.resona.ui.screen;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * NPC conversation: speaker name on a name plate in the header, portrait in the left wing, the line of dialogue paged
 * over as many pages as needed ("계속" bar), then 1-4 responses as bars at the bottom. Without
 * responses the last page shows a close bar. Escape calls {@code onClose} (default: the screen ends).
 *
 * <p>Default frame is {@link Frame#INVENTORY} (the player's inventory stays visible below). Text capacity
 * per page: 7 lines of ~22 Hangul syllables; the last page holds 7/7/5/4/2 lines with 0/1/2/3/4
 * responses. Response labels are one line (~13 syllables, longer ones end with "…" and show in full in
 * the tooltip).
 */
public final class DialogueScreen extends Screen {

    /** A player response. {@code icon} null = option bullet. */
    public record Response(Component label, List<Component> tooltip, ItemStack icon, Consumer<Player> onPick) {
        public Response {
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(onPick, "onPick");
            tooltip = tooltip == null ? List.of() : List.copyOf(tooltip);
        }

        public static Response of(Component label, Consumer<Player> onPick) {
            return new Response(label, List.of(), null, onPick);
        }

        /** "계속" that only moves the talk on: the same arrow button as the page-turn bar, so both read alike. */
        public static Response advance(Consumer<Player> onPick) {
            Component label = Messages.get("ui.screen.dialogue.continue");
            return new Response(label, List.of(), Art.icon("gui/arrow_next", label, List.of()), onPick);
        }
    }

    public static final int MAX_RESPONSES = 4;
    /** Body text left edge (right of the portrait) and width. */
    public static final int BODY_X = 2;
    public static final int BODY_WIDTH = Grid.TEXT_RIGHT - BODY_X;
    private static final int FULL_PAGE = 7;
    private static final int LABEL_X = Grid.slotX(1) + 3;
    private static final int LABEL_RIGHT = Grid.slotX(9) - 4;

    private final Component speaker;
    private final Component role;
    private final String portrait;
    private final List<Response> responses;
    private final Consumer<Player> onClose;
    private final List<List<TextLayout.Line>> pages;
    private int page;

    private DialogueScreen(Builder b) {
        super(b.viewer, b.frame);
        this.speaker = b.speaker;
        this.role = b.role;
        this.portrait = b.portrait;
        this.responses = List.copyOf(b.responses);
        this.onClose = b.onClose;
        this.pages = paginate(spans(b.text == null ? Component.empty() : b.text), fonts.body(), BODY_WIDTH, responses.size());
    }

    public static Builder builder(Player viewer) {
        return new Builder(viewer);
    }

    public static final class Builder {
        private final Player viewer;
        private Frame frame = Frame.INVENTORY;
        private Component speaker;
        private Component role;
        private String portrait;
        private Component text;
        private final List<Response> responses = new ArrayList<>();
        private Consumer<Player> onClose;

        Builder(Player viewer) {
            this.viewer = viewer;
        }

        public Builder frame(Frame f) {
            this.frame = f;
            return this;
        }

        /** Speaker name (header, heading face). */
        public Builder speaker(Component name) {
            this.speaker = name;
            return this;
        }

        /** Small text at the right of the header (title, place). */
        public Builder role(Component r) {
            this.role = r;
            return this;
        }

        /** Portrait id: glyph {@code screen.portrait.<id>} (48x48). Missing glyph = silhouette. */
        public Builder portrait(String id) {
            this.portrait = id;
            return this;
        }

        /** The spoken text; {@code <newline>} starts a new paragraph. */
        public Builder text(Component t) {
            this.text = t;
            return this;
        }

        public Builder response(Response r) {
            if (responses.size() >= MAX_RESPONSES) throw new IllegalStateException("at most " + MAX_RESPONSES + " responses");
            responses.add(r);
            return this;
        }

        /** Escape and the close bar. */
        public Builder onClose(Consumer<Player> c) {
            this.onClose = c;
            return this;
        }

        public DialogueScreen build() {
            return new DialogueScreen(this);
        }
    }

    /** Body lines the last page can hold with n responses. */
    static int finalCapacity(int responses) {
        int firstRow = 6 - Math.max(1, responses);
        int lastTop = Grid.BODY_FIRST + Grid.BODY_PITCH * ((18 * firstRow - 15) / Grid.BODY_PITCH);
        return Grid.linesBetween(Grid.BODY_FIRST, lastTop);
    }

    /** Fewest lines a page that is not the last one keeps when it breaks early at a sentence end. */
    private static final int MIN_BREAK = 4;
    private static final String SENTENCE_END = ".?!…~\"”’)」』";

    /** True when the line ends a sentence (a page may end there without cutting one in two). */
    static boolean endsSentence(TextLayout.Line l) {
        String t = l.plain().strip();
        return !t.isEmpty() && SENTENCE_END.indexOf(t.charAt(t.length() - 1)) >= 0;
    }

    /**
     * Splits lines into pages: pages of up to {@link #FULL_PAGE} lines that end at a sentence end when one
     * falls in their last lines, then the last page, which leaves room for the responses. Blank lines never
     * start a page.
     */
    static List<List<TextLayout.Line>> paginate(List<TextLayout.Line> lines, int responses) {
        int cap = finalCapacity(responses);
        List<List<TextLayout.Line>> out = new ArrayList<>();
        int i = 0;
        while (true) {
            while (i < lines.size() - 1 && lines.get(i).isEmpty()) i++;
            int rem = lines.size() - i;
            if (rem <= cap) break;
            int take = Math.min(FULL_PAGE, rem - 1);
            for (int n = take; n >= MIN_BREAK; n--) {
                if (endsSentence(lines.get(i + n - 1)) && rem - n >= 1) {
                    take = n;
                    break;
                }
            }
            out.add(List.copyOf(lines.subList(i, i + take)));
            i += take;
        }
        out.add(List.copyOf(lines.subList(i, lines.size())));
        return out;
    }

    /**
     * Sentence-aware paging: while the text does not fit the last page, the next page takes the longest run
     * of whole sentences that fits {@link #FULL_PAGE} lines (a sentence may end mid-line, so each page is
     * wrapped on its own). Only a single sentence longer than a page falls back to the line cut of
     * {@link #paginate(List, int)}.
     */
    static List<List<TextLayout.Line>> paginate(List<Span> text, gg.resona.ui.screen.text.FontMetrics.Face face,
                                                int width, int responses) {
        int cap = finalCapacity(responses);
        List<List<TextLayout.Line>> out = new ArrayList<>();
        List<Span> rest = stripLeading(text);
        while (true) {
            List<TextLayout.Line> lines = TextLayout.wrap(rest, face, width);
            if (lines.size() <= cap) {
                out.add(List.copyOf(lines));
                return out;
            }
            String plain = Span.plain(rest);
            List<TextLayout.Line> best = null;
            int bestEnd = -1;
            for (int k = 0; k < plain.length() - 1; k++) {
                if (SENTENCE_END.indexOf(plain.charAt(k)) < 0 || !Character.isWhitespace(plain.charAt(k + 1))) continue;
                if (plain.substring(k + 1).isBlank()) break;
                List<TextLayout.Line> head = TextLayout.wrap(slice(rest, 0, k + 1), face, width);
                if (head.size() > FULL_PAGE) break;
                best = head;
                bestEnd = k + 1;
            }
            if (best == null || best.size() < 2) {
                out.addAll(paginate(lines, responses));
                return out;
            }
            out.add(List.copyOf(best));
            rest = stripLeading(slice(rest, bestEnd, plain.length()));
        }
    }

    /** The characters [from, to) of a span list, styles kept. */
    static List<Span> slice(List<Span> spans, int from, int to) {
        List<Span> out = new ArrayList<>();
        int pos = 0;
        for (Span sp : spans) {
            int a = Math.max(from, pos), z = Math.min(to, pos + sp.text().length());
            if (a < z) out.add(sp.with(sp.text().substring(a - pos, z - pos)));
            pos += sp.text().length();
        }
        return out;
    }

    private static List<Span> stripLeading(List<Span> spans) {
        String plain = Span.plain(spans);
        int i = 0;
        while (i < plain.length() && Character.isWhitespace(plain.charAt(i))) i++;
        return i == 0 ? spans : slice(spans, i, plain.length());
    }

    public int pages() {
        return pages.size();
    }

    private boolean lastPage() {
        return page >= pages.size() - 1;
    }

    @Override
    protected void compose(Canvas c) {
        if (speaker != null) {
            c.glyph(Art.SPEAKER, Art.SPEAKER_X);
            c.text(fonts.heading(), Grid.HEAD_TOP, Art.SPEAKER_TEXT_X,
                    TextLayout.fit(Span.of(speaker, gg.resona.core.text.Palette.PRIMARY), fonts.heading(), Art.SPEAKER_TEXT_WIDTH),
                    Canvas.Align.LEFT);
        }
        // The page count is never clipped: a long role is shortened first.
        TextLayout.Line right = role == null ? null : fit(role, 120);
        if (pages.size() > 1) {
            Component pg = Messages.get("ui.screen.page", Text.ph("page", page + 1), Text.ph("pages", pages.size()));
            if (role != null) pg = Messages.get("ui.screen.separator").append(pg);
            TextLayout.Line pgLine = fit(pg, 120);
            if (role == null) right = pgLine;
            else {
                TextLayout.Line r = fit(role, Math.max(0, 120 - pgLine.width()));
                List<Span> both = new ArrayList<>(r.spans());
                both.addAll(pgLine.spans());
                right = new TextLayout.Line(both, r.width() + pgLine.width());
            }
        }
        if (right != null) c.text(fonts.body(), Grid.HEAD_SMALL_TOP, Grid.TEXT_RIGHT, right, Canvas.Align.RIGHT);

        c.glyph(Art.PORTRAIT_FRAME, Art.PORTRAIT_X);
        String pg = portrait != null && gg.resona.core.text.Glyphs.has(Art.portrait(portrait)) ? Art.portrait(portrait) : Art.PORTRAIT_UNKNOWN;
        c.glyph(pg, Art.PORTRAIT_INNER_X);

        c.lines(fonts.body(), Grid.BODY_FIRST, Grid.BODY_PITCH, BODY_X, pages.get(page), Canvas.Align.LEFT);

        if (!lastPage()) {
            bar(c, 5, Messages.get("ui.screen.dialogue.continue"));
        } else if (responses.isEmpty()) {
            bar(c, 5, Messages.get("ui.screen.dialogue.close"));
        } else {
            int r0 = 6 - responses.size();
            for (int k = 0; k < responses.size(); k++) bar(c, r0 + k, responses.get(k).label());
        }
    }

    private void bar(Canvas c, int row, Component label) {
        c.glyph(Art.option(row), Art.OPTION_X);
        c.text(fonts.body(), Grid.rowTop(row), LABEL_X, fit(label, LABEL_RIGHT - LABEL_X), Canvas.Align.LEFT);
    }

    @Override
    protected void render() {
        if (!lastPage()) {
            Component label = Messages.get("ui.screen.dialogue.continue");
            set(Grid.slot(5, 0), toggle(Art.icon("gui/arrow_next", label, List.of()), ctx -> next()));
            spanRow(toggle(Art.blank(label, List.of()), ctx -> next()), 5, 1, 8);
            return;
        }
        if (responses.isEmpty()) {
            Component label = Messages.get("ui.screen.dialogue.close");
            set(Grid.slot(5, 0), action(Art.icon("gui/close", label, List.of()), ctx -> close()));
            spanRow(action(Art.blank(label, List.of()), ctx -> close()), 5, 1, 8);
            return;
        }
        int r0 = 6 - responses.size();
        for (int k = 0; k < responses.size(); k++) {
            Response resp = responses.get(k);
            List<Component> tip = resp.tooltip();   // the item name is the full label
            ItemStack icon = resp.icon() != null ? Art.display(resp.icon()) : Art.icon(Art.OPTION_MODEL, resp.label(), tip);
            Button main = action(icon, ctx -> resp.onPick().accept(viewer));
            set(Grid.slot(r0 + k, 0), main);
            spanRow(action(Art.blank(resp.label(), tip), ctx -> resp.onPick().accept(viewer)), r0 + k, 1, 8);
        }
    }

    private void next() {
        if (page + 1 < pages.size()) {
            page++;
            sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.5f);
            reopen();
        }
    }

    private void close() {
        closeQuietly();
        if (onClose != null) onClose.accept(viewer);
    }

    @Override
    protected void onEscape() {
        if (onClose != null) onClose.accept(viewer);
    }
}
