package gg.resona.ui.screen;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A list of choices, five per page. Each choice is a full-width bar (the whole slot row is clickable)
 * with an icon, a label, an optional right-aligned value and a hover tooltip. Bottom row: back, page
 * arrows and page number. The intro text sits in the lower panel ({@link Frame#FULL}) or, with the
 * inventory frame, in the back button's tooltip.
 */
public final class ChoiceScreen extends Screen {

    /** One entry. {@code icon} null = option bullet. */
    public record Option(ItemStack icon, Component label, Component value, List<Component> tooltip, Consumer<Player> onPick) {
        public Option {
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(onPick, "onPick");
            tooltip = tooltip == null ? List.of() : List.copyOf(tooltip);
        }
    }

    public static final int PER_PAGE = 5;
    private static final int NAV_ROW = 5;
    /** Page arrows at columns 6 and 8, page number in column 7 (like the class list). */
    private static final int PREV_COL = 6;
    private static final int NEXT_COL = 8;
    private static final int LABEL_X = Grid.slotX(1) + 3;         // 28
    private static final int VALUE_RIGHT = Grid.slotX(9) - 4;      // 166

    private final Component titleText;
    private final Component intro;
    private final List<Option> options;
    private final Consumer<Player> onBack;
    private int page;

    public ChoiceScreen(Player viewer, Frame frame, Component title, Component intro, List<Option> options, Consumer<Player> onBack) {
        super(viewer, frame);
        this.titleText = title;
        this.intro = intro;
        this.options = List.copyOf(options);
        this.onBack = onBack;
    }

    public int pages() {
        return Math.max(1, (options.size() + PER_PAGE - 1) / PER_PAGE);
    }

    public ChoiceScreen page(int p) {
        this.page = Math.clamp(p, 0, pages() - 1);
        return this;
    }

    private List<Option> visible() {
        int from = page * PER_PAGE;
        return options.subList(Math.min(from, options.size()), Math.min(options.size(), from + PER_PAGE));
    }

    @Override
    protected void compose(Canvas c) {
        header(c, titleText, null);
        c.glyph(Art.WING, Art.WING_LEFT_X);
        c.glyph(Art.WING, Art.WING_RIGHT_X);
        List<Option> vis = visible();
        for (int r = 0; r < vis.size(); r++) {
            Option o = vis.get(r);
            c.glyph(Art.option(r), Art.OPTION_X);
            int valueW = 0;
            if (o.value() != null) {
                TextLayout.Line v = fit(o.value(), 60);
                valueW = v.width() + 6;
                c.text(fonts.body(), Grid.rowTop(r), VALUE_RIGHT, v, Canvas.Align.RIGHT);
            }
            c.text(fonts.body(), Grid.rowTop(r), LABEL_X, fit(o.label(), VALUE_RIGHT - LABEL_X - valueW), Canvas.Align.LEFT);
        }
        c.glyph(Art.navbar(NAV_ROW), Art.OPTION_X);
        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(0));
        c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(1) + 4, backLabel(), Canvas.Align.LEFT,
                Grid.slotX(PREV_COL) - Grid.slotX(1) - 8);
        if (pages() > 1) {
            // arrows only where they lead somewhere; the page number sits between them
            if (page > 0) c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(PREV_COL));
            if (page + 1 < pages()) c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(NEXT_COL));
            c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(PREV_COL + 1) + 9,
                    Messages.get("ui.screen.page_short", Text.ph("page", page + 1), Text.ph("pages", pages())), Canvas.Align.CENTER, 18);
        }
        if (frame == Frame.FULL && intro != null) {
            block(c, wrap(intro, Grid.TEXT_WIDTH - 24), Grid.LOWER_FIRST, Grid.LOWER_LAST, Grid.CENTER, Canvas.Align.CENTER);
        }
    }

    @Override
    protected void render() {
        List<Option> vis = visible();
        for (int r = 0; r < vis.size(); r++) {
            Option o = vis.get(r);
            List<Component> tip = o.tooltip();
            ItemStack icon = o.icon() != null ? Art.display(o.icon()) : Art.icon(Art.OPTION_MODEL, o.label(), tip);
            Button main = action(icon, ctx -> o.onPick().accept(viewer));
            set(Grid.slot(r, 0), main);
            Button rest = action(Art.blank(o.label(), tip), ctx -> o.onPick().accept(viewer));
            spanRow(rest, r, 1, 8);
        }
        List<Component> backTip = frame != Frame.FULL && intro != null ? List.of(intro) : List.of();
        Component backName = backLabel();
        var back = action(Art.icon(onBack != null ? "gui/back" : "gui/close", backName, backTip), ctx -> back());
        set(Grid.slot(NAV_ROW, 0), back);
        var backLabel = action(Art.blank(backName, backTip), ctx -> back());
        spanRow(backLabel, NAV_ROW, 1, PREV_COL - 1);
        if (pages() > 1) {
            if (page > 0) set(Grid.slot(NAV_ROW, PREV_COL), pager(Art.icon("gui/arrow_prev", Messages.get("ui.screen.prev"), List.of()), ctx -> {
                page--;
                reopen();
            }));
            else set(Grid.slot(NAV_ROW, PREV_COL), noPage(true));
            if (page + 1 < pages()) set(Grid.slot(NAV_ROW, NEXT_COL), pager(Art.icon("gui/arrow_next", Messages.get("ui.screen.next"), List.of()), ctx -> {
                page++;
                reopen();
            }));
            else set(Grid.slot(NAV_ROW, NEXT_COL), noPage(false));
        }
    }

    /** "뒤로" with a previous screen, "닫기" without. */
    private Component backLabel() {
        return Messages.get(onBack != null ? "ui.screen.back" : "ui.screen.close");
    }

    private void back() {
        if (onBack != null) onBack.accept(viewer);
        else closeQuietly();
    }

    @Override
    protected void onEscape() {
        if (onBack != null) onBack.accept(viewer);
    }

    /** Convenience for option tooltips. */
    public static List<Component> lines(Component... c) {
        return new ArrayList<>(List.of(c));
    }
}
