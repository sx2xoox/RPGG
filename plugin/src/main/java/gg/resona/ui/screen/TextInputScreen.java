package gg.resona.ui.screen;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.util.ItemBuilder;
import gg.resona.ui.menu.MenuService;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.view.AnvilView;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Text input on the anvil: the player types into the anvil's rename field, the title draws the panel
 * (heading, prompt, validation message) over the vanilla anvil. Slot 0 shows the subject, slot 1 is
 * cancel, slot 2 (result) is confirm and doubles as live validation: a check mark when the text is
 * valid, a cross with the reason in its tooltip otherwise. Confirming invalid text re-opens with the
 * error line, keeping what was typed. Escape = cancel.
 *
 * <p>The anvil never holds real items: all three are GUI-only copies, cleared before the anvil can hand
 * them back on close. The experience cost is forced to 0 (no cost label).
 */
public final class TextInputScreen {

    /** Validation: null = valid, else the message shown to the player. */
    public interface Validator extends Function<String, Component> {
    }

    private static final int SUBJECT = 0;
    private static final int CANCEL = 1;
    private static final int RESULT = 2;
    private static final int MAX_LENGTH = 50;
    /** Anvil GUI: rename field (62, 24) 103 x 12, slots at (27|76|134, 47), inventory label (8, 72). */
    private static final int PROMPT_FIRST = 94;
    private static final int PROMPT_LAST = 142;          // lower tray y 82..161
    private static final int LABEL_TOP = 22;

    private final Player viewer;
    private final ScreenService screens;
    private final FontMetrics fonts;
    private final Builder b;
    private String text;
    private Component error;
    private AnvilView view;
    private long generation;
    private boolean consumed;
    private boolean reopening;

    private TextInputScreen(Builder b) {
        this.viewer = b.viewer;
        this.b = b;
        this.screens = ResonaPlugin.get().services().get(ScreenService.class);
        this.fonts = screens.fonts();
        this.text = b.initial == null ? "" : b.initial;
    }

    public static Builder builder(Player viewer) {
        return new Builder(viewer);
    }

    public static final class Builder {
        private final Player viewer;
        private boolean full = true;
        private Component title;
        private Component label;
        private Component prompt;
        private ItemStack subject;
        private String initial = "";
        private Validator validator = s -> null;
        private Component confirmLabel;
        private Component cancelLabel;
        private BiConsumer<Player, String> onSubmit;
        private Consumer<Player> onCancel;

        Builder(Player viewer) {
            this.viewer = viewer;
        }

        /** true (default) = panel covers the player inventory (limbo); false = inventory stays visible. A viewer carrying items always gets the inventory variant. */
        public Builder coverInventory(boolean cover) {
            this.full = cover;
            return this;
        }

        public Builder title(Component t) {
            this.title = t;
            return this;
        }

        /** Short label left of the text field. */
        public Builder label(Component l) {
            this.label = l;
            return this;
        }

        /** Instructions (wrapped, lower panel). */
        public Builder prompt(Component p) {
            this.prompt = p;
            return this;
        }

        /** Item shown in the first anvil slot (tooltip describes what is being edited). */
        public Builder subject(ItemStack s) {
            this.subject = s;
            return this;
        }

        public Builder initial(String s) {
            this.initial = s;
            return this;
        }

        public Builder validator(Validator v) {
            this.validator = Objects.requireNonNull(v);
            return this;
        }

        public Builder confirmLabel(Component c) {
            this.confirmLabel = c;
            return this;
        }

        public Builder cancelLabel(Component c) {
            this.cancelLabel = c;
            return this;
        }

        /** Called with the (stripped) text when the player confirms valid text. */
        public Builder onSubmit(BiConsumer<Player, String> s) {
            this.onSubmit = s;
            return this;
        }

        /** Cancel button and Escape. */
        public Builder onCancel(Consumer<Player> c) {
            this.onCancel = c;
            return this;
        }

        public TextInputScreen build() {
            Objects.requireNonNull(onSubmit, "onSubmit");
            // the covering panel only works over an empty inventory: carried items would draw on top of its text
            if (full && !inventoryEmpty(viewer)) full = false;
            if (confirmLabel == null) confirmLabel = Messages.get("ui.screen.confirm");
            if (cancelLabel == null) cancelLabel = Messages.get("ui.screen.cancel");
            return new TextInputScreen(this);
        }
    }

    public Player viewer() {
        return viewer;
    }

    private static boolean inventoryEmpty(Player p) {
        for (ItemStack it : p.getInventory().getStorageContents()) if (it != null && !it.isEmpty()) return false;
        return true;
    }

    InventoryView view() {
        return view;
    }

    public void show() {
        screens.show(this);
    }

    /** Anvil views opened by this class (marked by the GUI-only subject item). */
    static boolean isInputView(InventoryView v) {
        if (!(v instanceof AnvilView)) return false;
        ItemStack s = v.getTopInventory().getItem(SUBJECT);
        return MenuService.isMenuItem(s);
    }

    // ------------------------------------------------------------------ open / draw

    void open() {
        generation = screens.begin(viewer, this);
        consumed = false;
        AnvilView v = MenuType.ANVIL.create(viewer, title());
        v.setRepairCost(0);
        v.setMaximumRepairCost(MAX_LENGTH * 1000);
        v.getTopInventory().setItem(SUBJECT, subjectItem());
        v.getTopInventory().setItem(CANCEL, Art.icon("gui/cancel", b.cancelLabel, List.of()));
        v.getTopInventory().setItem(RESULT, resultItem(text));
        reopening = view != null;
        try {
            view = v;
            viewer.openInventory(v);
        } finally {
            reopening = false;
        }
    }

    private Component title() {
        Canvas c = Canvas.anvil();
        String base = b.full ? Art.INPUT_FULL : Art.INPUT_INVENTORY;
        c.glyph(base + ".l", Grid.LEFT);
        c.glyph(base + ".r", Grid.LEFT + Grid.HALF);
        Screen.drawHeader(c, fonts, b.title, null);
        if (b.label != null) {
            c.text(fonts.body(), LABEL_TOP, 52, TextLayout.fit(Span.of(b.label, Palette.MUTED), fonts.body(), 100), Canvas.Align.RIGHT);
        }
        if (b.full) {
            int top = PROMPT_FIRST;
            if (error != null) {
                for (TextLayout.Line l : wrap(error)) {
                    if (top > PROMPT_LAST) break;
                    c.text(fonts.body(), top, Grid.CENTER, l, Canvas.Align.CENTER);
                    top += Grid.BODY_PITCH;
                }
            }
            if (b.prompt != null) {
                for (TextLayout.Line l : wrap(b.prompt)) {
                    if (top > PROMPT_LAST) break;
                    c.text(fonts.body(), top, Grid.CENTER, l, Canvas.Align.CENTER);
                    top += Grid.BODY_PITCH;
                }
            }
        }
        return c.build();
    }

    private List<TextLayout.Line> wrap(Component t) {
        return TextLayout.wrap(Span.of(t, Palette.TEXT), fonts.body(), Grid.TEXT_WIDTH - 24);
    }

    private ItemStack subjectItem() {
        ItemStack base = b.subject != null ? b.subject.clone() : ItemStack.of(Material.PAPER);
        ItemBuilder ib = ItemBuilder.of(base);
        // without a subject the inventory variant shows an info plate (hover = prompt) instead of an empty frame
        if (b.subject == null) ib.model(b.full || b.prompt == null ? Art.BLANK_MODEL : "gui/info");
        ItemStack s = ib.hideVanillaTooltip().menuItem().build();
        // the rename field starts with the item's hover name: the typed text (or nothing)
        s.setData(DataComponentTypes.CUSTOM_NAME, Component.text(text));
        if (!b.full && b.prompt != null) {
            var lore = new java.util.ArrayList<Component>();
            if (error != null) lore.add(error);
            lore.add(b.prompt);
            s.setData(DataComponentTypes.LORE, io.papermc.paper.datacomponent.item.ItemLore.lore(lore.stream()
                    .map(gg.resona.core.text.Text::noItalic).toList()));
        }
        return s;
    }

    private ItemStack resultItem(String current) {
        Component problem = b.validator.apply(current == null ? "" : current.strip());
        if (problem == null) return Art.icon("gui/confirm", b.confirmLabel, List.of());
        return gg.resona.ui.menu.IconState.dim(Art.icon("gui/confirm", Messages.get("ui.screen.input.invalid"), List.of(problem)));
    }

    // ------------------------------------------------------------------ events (ScreenService)

    void handlePrepare(PrepareAnvilEvent e) {
        String typed = e.getView().getRenameText();
        if (typed != null) text = typed;
        e.setResult(resultItem(text));
        e.getView().setRepairCost(0);
    }

    void handleClick(InventoryClickEvent e) {
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        ClickType t = e.getClick();
        if (t != ClickType.LEFT && t != ClickType.RIGHT && t != ClickType.SHIFT_LEFT && t != ClickType.SHIFT_RIGHT) return;
        if (consumed || !screens.isCurrent(viewer, this, generation) || !screens.tryAction(viewer)) return;
        if (e.getRawSlot() == CANCEL) {
            consumed = true;
            cancel(true);
        } else if (e.getRawSlot() == RESULT) {
            String typed = view.getRenameText();
            if (typed != null) text = typed;
            String value = text.strip();
            Component problem = b.validator.apply(value);
            if (problem != null) {
                error = problem;
                viewer.playSound(net.kyori.adventure.sound.Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS,
                        net.kyori.adventure.sound.Sound.Source.MASTER, 0.5f, 0.7f));
                open();     // redraw with the message; the typed text stays in the field
                return;
            }
            consumed = true;
            screens.ended(viewer, this);
            view.getTopInventory().clear();
            viewer.closeInventory();
            b.onSubmit.accept(viewer, value);
        }
    }

    private void cancel(boolean close) {
        screens.ended(viewer, this);
        if (close) {
            view.getTopInventory().clear();
            viewer.closeInventory();
        }
        if (b.onCancel != null) b.onCancel.accept(viewer);
    }

    void handleClose(InventoryCloseEvent.Reason reason) {
        if (reopening) return;                                   // redraw
        long gen = generation;
        if (reason == InventoryCloseEvent.Reason.OPEN_NEW) {
            // replaced: by another screen (it took over the session) or by a plain inventory (session ends)
            InventoryView mine = view;
            screens.runLater(() -> {
                if (screens.isCurrent(viewer, this, gen) && viewer.getOpenInventory() != mine) screens.ended(viewer, this);
            });
            return;
        }
        if (reason == InventoryCloseEvent.Reason.PLAYER) {
            screens.runLater(() -> {
                if (!viewer.isOnline() || consumed || !screens.isCurrent(viewer, this, gen)) return;
                consumed = true;
                cancel(false);
            });
            return;
        }
        screens.ended(viewer, this);
    }
}
