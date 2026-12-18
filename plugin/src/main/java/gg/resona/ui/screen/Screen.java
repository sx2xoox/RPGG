package gg.resona.ui.screen;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Palette;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;

/**
 * A self-made full screen: a 6-row chest whose title draws the whole panel (frame, text, art) and whose
 * slots are the buttons. Subclasses implement {@link #compose(Canvas)} (background + text, run once per
 * open) and {@link #render()} (buttons via {@link #action}/{@link #toggle}).
 *
 * <p>Rules: open with {@link #show()} (any thread). Text can only change by reopening ({@link #reopen()});
 * items can change in place ({@link #refresh()}). Clicks pass only when the screen is the player's
 * current one, the click is a plain left/right (shift) click and the per-player cooldown allows it; an
 * {@link #action} consumes the screen so a double click never runs two actions. Escape / the inventory
 * key call {@link #onEscape()} on the next tick (default: just close). Disconnects, deaths and teleports
 * call {@link #onInterrupted(InventoryCloseEvent.Reason)}.
 */
public abstract class Screen extends Menu {

    /** Panel shapes. */
    public enum Frame {
        /** Panel covers the whole GUI incl. the player inventory: text there. Only for empty inventories (limbo). */
        FULL("screen.frame.full"),
        /** Panel above, normal player inventory below (players carrying items: NPC dialogue). */
        INVENTORY("screen.frame.inventory");

        final String glyph;

        Frame(String glyph) {
            this.glyph = glyph;
        }

        public String left() {
            return glyph + ".l";
        }

        public String right() {
            return glyph + ".r";
        }
    }

    protected final ScreenService screens;
    protected final FontMetrics fonts;
    protected final Frame frame;
    private long generation;
    private boolean consumed;
    /** Set by {@link #sound} while a button handler runs, so the generic click is skipped. */
    private boolean sounded;
    private boolean reopening;

    protected Screen(Player viewer, Frame frame) {
        super(viewer, 6);
        this.screens = ResonaPlugin.get().services().get(ScreenService.class);
        this.fonts = screens.fonts();
        this.frame = frame;
    }

    /** Background pieces and text, drawn over the frame. */
    protected abstract void compose(Canvas c);

    @Override
    protected final Component title() {
        generation = screens.begin(viewer, this);
        consumed = false;
        Canvas c = Canvas.chest();
        c.glyph(frame.left(), Grid.LEFT);
        c.glyph(frame.right(), Grid.LEFT + Grid.HALF);
        compose(c);
        return c.build();
    }

    /** Opens (or re-opens) this screen on the main thread. */
    public final void show() {
        screens.show(this);
    }

    /** Re-opens this screen so a changed text/background is drawn (keeps the cursor position). */
    protected final void reopen() {
        reopening = true;
        try {
            open();
        } finally {
            reopening = false;
        }
    }

    /** True while this screen is what the player sees. */
    public final boolean isCurrent() {
        return screens.isCurrent(viewer, this, generation);
    }

    /** Escape / inventory key. Runs one tick after the close. Default: the screen just ends. */
    protected void onEscape() {
    }

    /** Closed by the server for another reason (death, teleport, disconnect...). Default: nothing. */
    protected void onInterrupted(InventoryCloseEvent.Reason reason) {
    }

    @Override
    protected final void onClose(InventoryCloseEvent.Reason reason) {
        long gen = generation;
        if (reopening) return;
        if (reason == InventoryCloseEvent.Reason.OPEN_NEW) {
            // replaced: by another screen (it took over the session) or by a plain menu (session ends)
            screens.runLater(() -> {
                if (screens.isCurrent(viewer, this, gen) && viewer.getOpenInventory().getTopInventory().getHolder(false) != this) {
                    screens.ended(viewer, this);
                }
            });
            return;
        }
        if (reason == InventoryCloseEvent.Reason.PLAYER) {
            screens.runLater(() -> {
                if (!viewer.isOnline() || !screens.isCurrent(viewer, this, gen)) return;
                screens.ended(viewer, this);
                onEscape();
            });
            return;
        }
        if (reason == InventoryCloseEvent.Reason.PLUGIN) {
            screens.ended(viewer, this);
            return;
        }
        screens.ended(viewer, this);
        if (reason != InventoryCloseEvent.Reason.DISCONNECT) {
            screens.runLater(() -> {
                if (viewer.isOnline()) onInterrupted(reason);
            });
        }
    }

    // ------------------------------------------------------------------ buttons

    private static boolean plainClick(ClickType t) {
        return t == ClickType.LEFT || t == ClickType.RIGHT || t == ClickType.SHIFT_LEFT || t == ClickType.SHIFT_RIGHT;
    }

    private boolean pass(ClickContext ctx) {
        if (!plainClick(ctx.click()) || consumed || !isCurrent()) return false;
        return screens.tryAction(viewer);
    }

    /**
     * A button that leaves this screen (navigate, confirm, close): runs at most once per open. If the
     * handler opened no other screen, this one closes afterwards.
     */
    protected final Button action(ItemStack icon, Consumer<ClickContext> handler) {
        return Button.silent(icon, ctx -> {
            if (!pass(ctx)) return;
            consumed = true;
            sounded = false;
            handler.accept(ctx);
            clickIfSilent();
            if (isCurrent()) closeQuietly();
        });
    }

    /** A button that changes this screen in place (selection, page); may run again after the cooldown. */
    protected final Button toggle(ItemStack icon, Consumer<ClickContext> handler) {
        return Button.silent(icon, ctx -> {
            if (!pass(ctx)) return;
            sounded = false;
            handler.accept(ctx);
            clickIfSilent();
        });
    }

    /**
     * One sound per click: screen buttons are silent in {@code MenuService}; a handler that calls
     * {@link #sound} (confirm chime, page turn, deny note) replaces the generic click instead of stacking on it.
     */
    private void clickIfSilent() {
        if (!sounded) viewer.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.MASTER, 0.35f, 1.4f));
        sounded = false;
    }

    /**
     * A page arrow / "continue" button: like {@link #toggle} but answers with a page-turn sound instead of
     * the generic button click, so paging feels different from choosing.
     */
    protected final Button pager(ItemStack icon, Consumer<ClickContext> handler) {
        return Button.silent(icon, ctx -> {
            if (!pass(ctx)) return;
            sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.0f);
            handler.accept(ctx);
        });
    }

    /**
     * The greyed page arrow for the end of a paged list ({@code prev} = no earlier page): the slot keeps a
     * visible, dimmed arrow instead of an empty well, and a click answers with the "denied" note.
     */
    protected final Button noPage(boolean prev) {
        return disabled(gg.resona.ui.menu.IconState.dim(Art.icon(prev ? "gui/arrow_prev" : "gui/arrow_next",
                gg.resona.core.text.Messages.get(prev ? "ui.screen.prev" : "ui.screen.next"),
                List.of(gg.resona.core.text.Messages.get(prev ? "ui.screen.first_page" : "ui.screen.last_page")))));
    }

    /**
     * An unavailable control (disabled plate, locked slot, current choice): shows its tooltip (which should
     * say why) and answers a click with a low "denied" note instead of the generic click, so the player
     * hears that the click arrived but nothing can happen.
     */
    protected final Button disabled(ItemStack icon) {
        return Button.silent(icon, ctx -> {
            if (pass(ctx)) sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f);
        });
    }

    /** Puts the same button on several slots (wide plates / option bars). */
    protected final void span(Button b, int... slots) {
        for (int s : slots) set(s, b);
    }

    /** Puts the same button on every slot of row r from column c0 to c1 (inclusive). */
    protected final void spanRow(Button b, int row, int c0, int c1) {
        for (int c = c0; c <= c1; c++) set(Grid.slot(row, c), b);
    }

    /** Closes the screen without running {@link #onEscape()}. */
    protected final void closeQuietly() {
        consumed = true;
        screens.close(viewer);
    }

    protected final void sound(org.bukkit.Sound s, float pitch) {
        sounded = true;
        viewer.playSound(Sound.sound(s, Sound.Source.MASTER, 0.4f, pitch));
    }

    // ------------------------------------------------------------------ text helpers

    protected final List<Span> spans(Component text) {
        return Span.of(text, Palette.TEXT);
    }

    /** Wraps body text to a width. */
    protected final List<TextLayout.Line> wrap(Component text, int width) {
        return TextLayout.wrap(spans(text), fonts.body(), width);
    }

    /** One body line cut with an ellipsis. */
    protected final TextLayout.Line fit(Component text, int width) {
        return TextLayout.fit(spans(text), fonts.body(), width);
    }

    /** Header: heading centred over the panel (gold unless coloured), ornaments either side, optional small text at the right edge. */
    protected final void header(Canvas c, Component title, Component right) {
        drawHeader(c, fonts, title, right);
    }

    /** Shared by {@link TextInputScreen}. */
    static void drawHeader(Canvas c, FontMetrics fonts, Component title, Component right) {
        int rightEdge = Grid.TEXT_RIGHT;
        if (right != null) {
            TextLayout.Line r = TextLayout.fit(Span.of(right, Palette.MUTED), fonts.body(), 70);
            c.text(fonts.body(), Grid.HEAD_SMALL_TOP, Grid.TEXT_RIGHT, r, Canvas.Align.RIGHT);
            if (!r.isEmpty()) rightEdge = Grid.TEXT_RIGHT - r.width() - 6;
        }
        if (title == null) return;
        TextLayout.Line t = TextLayout.fit(Span.of(title, Palette.PRIMARY), fonts.heading(), Grid.TEXT_WIDTH - 80);
        int left = Grid.CENTER - t.width() / 2;
        int end = left + t.width();
        int room = Math.min(left - Art.FLOURISH_GAP - Grid.TEXT_LEFT, rightEdge - end - Art.FLOURISH_GAP);
        if (room >= FLOURISH_LONG) {
            c.glyph(Art.FLOURISH_L, left - Art.FLOURISH_GAP - FLOURISH_LONG);
            c.glyph(Art.FLOURISH_R, end + Art.FLOURISH_GAP);
        } else if (room >= FLOURISH_SHORT) {
            c.glyph(Art.FLOURISH_SHORT_L, left - Art.FLOURISH_GAP - FLOURISH_SHORT);
            c.glyph(Art.FLOURISH_SHORT_R, end + Art.FLOURISH_GAP);
        }
        c.text(fonts.heading(), Grid.HEAD_TOP, Grid.CENTER, t, Canvas.Align.CENTER);
    }

    private static final int FLOURISH_LONG = 46;
    private static final int FLOURISH_SHORT = 16;

    /** First top that centres {@code n} lines vertically in the lower panel (FULL frame), on the 12 px grid. */
    protected static int lowerTop(int n) {
        int cap = Grid.linesBetween(Grid.LOWER_FIRST, Grid.LOWER_LAST);
        return Grid.LOWER_FIRST + Grid.BODY_PITCH * Math.max(0, (cap - n) / 2);
    }

    /**
     * Draws wrapped body text on the 12 px grid between two line tops; returns the lines that did not fit.
     */
    protected final List<TextLayout.Line> block(Canvas c, List<TextLayout.Line> lines, int firstTop, int lastTop, int x,
                                                Canvas.Align align) {
        int n = Math.min(lines.size(), Grid.linesBetween(firstTop, lastTop));
        c.lines(fonts.body(), firstTop, Grid.BODY_PITCH, x, lines.subList(0, n), align);
        return lines.subList(n, lines.size());
    }
}
