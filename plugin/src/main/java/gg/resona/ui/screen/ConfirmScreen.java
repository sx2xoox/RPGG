package gg.resona.ui.screen;

import gg.resona.core.text.Messages;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Yes/no screen: optional emblem in a medallion ({@link Builder#medallion}) or icon in an ornate frame, a
 * heading, up to three body lines, a note (lower panel on {@link Frame#FULL}, centred vertically; else
 * under the body) and two plate buttons in the bottom row. Escape = cancel.
 *
 * <pre>
 * new ConfirmScreen.Builder(player)
 *     .title(Messages.get("x.title")).icon(stack).heading(...).body(...).note(...)
 *     .confirm(Messages.get("x.ok"), Art.Style.PRIMARY, p -> ...)
 *     .cancel(Messages.get("x.cancel"), p -> ...)
 *     .build().show();
 * </pre>
 */
public final class ConfirmScreen extends Screen {

    private final Builder b;

    private ConfirmScreen(Builder b) {
        super(b.viewer, b.frame);
        this.b = b;
    }

    public static Builder builder(Player viewer) {
        return new Builder(viewer);
    }

    public static final class Builder {
        private final Player viewer;
        private Frame frame = Frame.FULL;
        private Component title;
        private ItemStack icon;
        private String medalEmblem;
        private boolean medalDanger;
        private List<Component> medalTooltip = List.of();
        private Component heading;
        private Component body;
        private Component note;
        private Component confirmLabel;
        private List<Component> confirmTooltip = List.of();
        private Art.Style confirmStyle = Art.Style.PRIMARY;
        private Consumer<Player> onConfirm;
        private Component cancelLabel;
        private Consumer<Player> onCancel;

        public Builder(Player viewer) {
            this.viewer = viewer;
        }

        public Builder frame(Frame f) {
            this.frame = f;
            return this;
        }

        public Builder title(Component t) {
            this.title = t;
            return this;
        }

        /** Item shown in the ornate frame (a GUI-only copy is made). */
        public Builder icon(ItemStack i) {
            this.icon = i;
            return this;
        }

        /**
         * Large emblem in a round medallion at the top (rows 0-2) instead of the small icon frame:
         * {@code emblemGlyph} is a 32x32 glyph placed for the medallion (e.g.
         * {@code Art.crest(id, Art.CrestAt.MEDAL)}); danger = violet studs and a red ring. The tooltip
         * shows on the medallion's centre slot (name = the heading).
         */
        public Builder medallion(String emblemGlyph, boolean danger, List<Component> tooltip) {
            this.medalEmblem = emblemGlyph;
            this.medalDanger = danger;
            this.medalTooltip = tooltip == null ? List.of() : List.copyOf(tooltip);
            return this;
        }

        public Builder heading(Component h) {
            this.heading = h;
            return this;
        }

        public Builder body(Component t) {
            this.body = t;
            return this;
        }

        public Builder note(Component t) {
            this.note = t;
            return this;
        }

        public Builder confirm(Component label, Art.Style style, Consumer<Player> action) {
            this.confirmLabel = label;
            this.confirmStyle = style;
            this.onConfirm = action;
            return this;
        }

        public Builder confirmTooltip(List<Component> lines) {
            this.confirmTooltip = List.copyOf(lines);
            return this;
        }

        /** Cancel button and Escape. */
        public Builder cancel(Component label, Consumer<Player> action) {
            this.cancelLabel = label;
            this.onCancel = action;
            return this;
        }

        public ConfirmScreen build() {
            Objects.requireNonNull(onConfirm, "confirm action");
            if (confirmLabel == null) confirmLabel = Messages.get("ui.screen.confirm");
            if (cancelLabel == null) cancelLabel = Messages.get("ui.screen.cancel");
            return new ConfirmScreen(this);
        }
    }

    private static final int CONFIRM_COL = 1;
    private static final int CANCEL_COL = 5;
    private static final int BUTTON_ROW = 5;

    @Override
    protected void compose(Canvas c) {
        header(c, b.title, null);
        int top;
        if (b.medalEmblem != null) {
            c.glyph(Art.medallion(b.medalDanger), Art.MEDAL_X);
            c.glyph(b.medalEmblem, Art.MEDAL_CREST_X);
            top = Art.MEDAL_TEXT_TOP;                   // 70, under the medallion
        } else if (b.icon != null) {
            c.glyph(Art.ornate(1), Grid.slotX(4) - Art.ORNATE_PAD);
            top = Grid.rowTop(2);                       // 58, under the frame
        } else {
            top = Grid.bodyTop(1);                      // 34
        }
        int width = Grid.TEXT_WIDTH - 40;
        if (b.heading != null) {
            c.text(fonts.body(), top, Grid.CENTER, fit(b.heading, width), Canvas.Align.CENTER);
            top += Grid.BODY_PITCH;
        }
        List<TextLayout.Line> lines = new ArrayList<>();
        if (b.body != null) lines.addAll(wrap(b.body, width));
        if (frame != Frame.FULL && b.note != null) lines.addAll(wrap(b.note, width));
        block(c, lines, top, Grid.rowTop(4), Grid.CENTER, Canvas.Align.CENTER);

        c.glyph(Art.button(3, b.confirmStyle, BUTTON_ROW), Grid.slotX(CONFIRM_COL));
        c.glyph(Art.button(3, Art.Style.NORMAL, BUTTON_ROW), Grid.slotX(CANCEL_COL));
        c.text(fonts.body(), Grid.rowTop(BUTTON_ROW), Grid.slotX(CONFIRM_COL) + 27, fit(b.confirmLabel, 48), Canvas.Align.CENTER);
        c.text(fonts.body(), Grid.rowTop(BUTTON_ROW), Grid.slotX(CANCEL_COL) + 27, fit(b.cancelLabel, 48), Canvas.Align.CENTER);

        if (frame == Frame.FULL && b.note != null) {
            List<TextLayout.Line> note = wrap(b.note, Grid.TEXT_WIDTH - 24);
            block(c, note, lowerTop(note.size()), Grid.LOWER_LAST, Grid.CENTER, Canvas.Align.CENTER);
        }
    }

    @Override
    protected void render() {
        if (b.medalEmblem != null) {
            Component name = b.heading != null ? b.heading : (b.title != null ? b.title : Component.empty());
            set(Grid.slot(1, 4), gg.resona.ui.menu.Button.display(Art.blank(name, b.medalTooltip)));
        } else if (b.icon != null) {
            set(Grid.slot(1, 4), gg.resona.ui.menu.Button.display(Art.display(b.icon)));
        }
        var yes = action(Art.blank(b.confirmLabel, b.confirmTooltip), ctx -> {
            sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.2f);
            b.onConfirm.accept(viewer);
        });
        spanRow(yes, BUTTON_ROW, CONFIRM_COL, CONFIRM_COL + 2);
        var no = action(Art.blank(b.cancelLabel, List.of()), ctx -> cancel());
        spanRow(no, BUTTON_ROW, CANCEL_COL, CANCEL_COL + 2);
    }

    private void cancel() {
        if (b.onCancel != null) b.onCancel.accept(viewer);
        else closeQuietly();
    }

    @Override
    protected void onEscape() {
        cancel();
    }
}
