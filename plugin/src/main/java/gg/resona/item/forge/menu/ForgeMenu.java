package gg.resona.item.forge.menu;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.forge.ForgeActions;
import gg.resona.item.forge.ForgeFx;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.Selection;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Shared frame of the forge stations (ART §14.2): 19 input, 25 result, 38/42 cost wells, 40 execute, tabs
 * 46/47/51/52, 45 back, 49 seat, 53 help.
 *
 * <p>Gear never leaves the player's inventory: the station keeps a {@link Selection} (slot + uid + data snapshot)
 * and every action re-resolves it at commit, so closing, quitting or a crash can neither lose nor duplicate items.
 * All clicks on the player inventory are cancelled by the menu service while a station is open.
 */
abstract class ForgeMenu extends Menu implements ForgeMenus.Marker {

    static final int INPUT = 19;
    static final int RESULT = 25;
    static final int COST_LEFT = 38;
    static final int EXECUTE = 40;
    static final int COST_RIGHT = 42;
    static final int BACK = 45;
    static final int SEAT = 49;
    static final int HELP = 53;

    protected final ForgeService forge;
    protected final ItemService items;
    protected final ForgeActions actions;
    protected final ForgeTab tab;
    protected final Runnable back;
    protected Selection selection;

    ForgeMenu(ForgeTab tab, Player viewer, ForgeService forge, Runnable back, Selection preselect) {
        super(viewer, 6);
        this.tab = tab;
        this.forge = forge;
        this.items = forge.items();
        this.actions = forge.actions();
        this.back = back;
        this.selection = preselect;
    }

    @Override
    protected final Component title() {
        Component text = Messages.get("item.forge.title." + tab.id());
        return Glyphs.has(tab.background()) ? Menu.title(tab.background(), text) : text.colorIfAbsent(Palette.DARK);
    }

    @Override
    protected final void render() {
        syncSelection();
        renderFrame();
        renderStation();
    }

    /** Station-specific slots. */
    protected abstract void renderStation();

    @Override
    public void refreshView() {
        refresh();
    }

    // ------------------------------------------------------------------ frame

    private void renderFrame() {
        boolean closes = back == null;
        set(BACK, Button.of(Ui.button(closes ? "gui/close" : "gui/back", closes ? Material.BARRIER : Material.ARROW,
                Ui.line(closes ? "item.forge.button.close" : "item.forge.button.back"), List.of()), ctx -> {
            if (!leaveAllowed()) return;
            if (closes) viewer.closeInventory();
            else back.run();
        }));
        for (ForgeTab t : ForgeTab.values()) {
            boolean current = t == tab;
            List<Component> lore = new ArrayList<>(Ui.lines("item.forge.tab_lore." + t.id()));
            lore.add(Component.empty());
            lore.add(Ui.line(current ? "item.forge.tab.current"
                    : forge.allowedHere(viewer, t) ? "item.forge.tab.open" : "item.forge.tab.town_only"));
            set(t.tabSlot(), Button.of(Ui.button(t.model(), tabFallback(t), Ui.line("item.forge.tab." + t.id()), lore, current),
                    ctx -> {
                        if (current || !leaveAllowed()) return;
                        if (!forge.allowedHere(viewer, t)) {
                            forge.denyOutsideTown(viewer);
                            return;
                        }
                        forge.open(viewer, t, back, t == ForgeTab.SALVAGE ? null : selection);
                    }));
        }
        set(HELP, Button.display(Ui.button("gui/info", Material.BOOK, Ui.line("item.forge.help.title"),
                Ui.lines("item.forge.help." + tab.id()))));
    }

    private static Material tabFallback(ForgeTab t) {
        return switch (t) {
            case ENHANCE -> Material.ANVIL;
            case GEMS -> Material.AMETHYST_SHARD;
            case REFORGE -> Material.SMITHING_TABLE;
            case SALVAGE -> Material.GRINDSTONE;
        };
    }

    /** Whether the player may leave this station now (no running animation, no unresolved choice). */
    protected boolean leaveAllowed() {
        if (forge.busy(viewer)) {
            ForgeFx.deny(viewer);
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ selection

    /**
     * Keeps the selection pointing at the same item: when the snapshot no longer matches (the item was re-rendered
     * or edited by the forge itself) the item is found again by uid with a fresh snapshot; when it is gone the
     * selection is cleared. Anything the player saw is re-rendered before the next commit can use it.
     */
    private void syncSelection() {
        if (selection == null) return;
        PlayerInventory inv = viewer.getInventory();
        if (selection.resolve(inv) != null) return;
        Selection found = null;
        for (int i = 0; i < Selection.STORAGE_SLOTS; i++) {
            ItemStack s = inv.getItem(i);
            Selection candidate = Selection.of(i, s);
            if (candidate != null && candidate.uid().equals(selection.uid()) && s.getAmount() == 1) {
                found = candidate;
                break;
            }
        }
        Selection old = selection;
        selection = found != null && gear(found) != null ? found : null;
        selectionReplaced(old, selection);
    }

    /** Hook: the selection was re-acquired ({@code now} has the same uid) or lost ({@code now} null). */
    protected void selectionReplaced(Selection old, Selection now) {
    }

    /** Live copy of the selected stack, or null. */
    protected ItemStack selectedStack() {
        return selection == null ? null : selection.resolve(viewer.getInventory());
    }

    /** View of the selected gear, or null. */
    protected RpgItemView selectedView() {
        ItemStack s = selectedStack();
        return s == null ? null : items.read(s).filter(RpgItemView::isGear).orElse(null);
    }

    private RpgItemView gear(Selection sel) {
        ItemStack s = sel.resolve(viewer.getInventory());
        return s == null ? null : items.read(s).filter(RpgItemView::isGear).orElse(null);
    }

    // ------------------------------------------------------------------ player inventory

    static boolean plainClick(ClickType click) {
        return switch (click) {
            case LEFT, RIGHT, SHIFT_LEFT, SHIFT_RIGHT -> true;
            default -> false;
        };
    }

    @Override
    protected final void onPlayerInventoryClick(ClickContext ctx, int playerSlot, ItemStack item) {
        if (!plainClick(ctx.click()) || item == null || item.isEmpty()) return;
        if (forge.busy(viewer)) {
            ForgeFx.deny(viewer);
            return;
        }
        if (ctx.click() == ClickType.SHIFT_RIGHT && toggleLockAt(playerSlot, item)) return;
        pick(ctx, playerSlot, item);
    }

    /** Shift-right-click on gear in the player inventory toggles its lock in every station. */
    private boolean toggleLockAt(int slot, ItemStack item) {
        Selection sel = Selection.of(slot, item);
        if (sel == null || items.read(item).filter(RpgItemView::isGear).isEmpty()) return false;
        if (!forge.gate(viewer)) return true;
        Selection after = actions.toggleLock(viewer, sel);
        if (after != null && selection != null && selection.uid().equals(after.uid())) selection = after;
        lockToggled(after);
        refresh();
        return true;
    }

    /** Hook: a lock was toggled from the player inventory. */
    protected void lockToggled(Selection after) {
    }

    /** A plain click on a stack in the player inventory (slot 0..35 = storage and hotbar). */
    protected abstract void pick(ClickContext ctx, int slot, ItemStack item);

    /** Default gear pick: selects the item for this station after {@link #refusal(RpgItemView)} passes. */
    protected final boolean pickGear(int slot, ItemStack item) {
        Selection sel = Selection.of(slot, item);
        Optional<RpgItemView> v = items.read(item);
        if (sel == null || v.isEmpty() || !v.get().isGear()) return false;
        Component why = refusal(v.get());
        if (why != null) {
            Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason", why));
            ForgeFx.deny(viewer);
            return true;
        }
        Selection old = selection;
        selection = sel;
        selected(old, sel);
        ForgeFx.toggle(viewer);
        refresh();
        return true;
    }

    /** Why this station cannot work on {@code view} at all (null = it can). */
    protected Component refusal(RpgItemView view) {
        return null;
    }

    /** Hook: the player selected a (new) gear item. */
    protected void selected(Selection old, Selection now) {
    }

    // ------------------------------------------------------------------ common widgets

    /** Slot 19: the selected item (click to deselect) or the empty input seat. */
    protected void renderInput(String emptyKey) {
        ItemStack s = selectedStack();
        if (s == null) {
            set(INPUT, Button.display(Ui.button("gui/slot_main_hand", Material.LIGHT_GRAY_STAINED_GLASS_PANE,
                    Ui.line(emptyKey), Ui.lines(emptyKey + "_lore"))));
            return;
        }
        set(INPUT, Button.of(Ui.display(s, items, viewer, List.of(Ui.line("item.forge.input.deselect"))), ctx -> {
            if (forge.busy(viewer)) {
                ForgeFx.deny(viewer);
                return;
            }
            Selection old = selection;
            selection = null;
            selected(old, null);
            refresh();
        }));
    }

    /** Slot 49: the lock toggle of the selected item. */
    protected void renderLockSeat() {
        RpgItemView v = selectedView();
        if (v == null) {
            set(SEAT, Button.display(Ui.button("gui/toggle_off", Material.GRAY_DYE, Ui.line("item.forge.lock.title"),
                    Ui.lines("item.forge.lock.none"))));
            return;
        }
        boolean locked = v.isLocked();
        set(SEAT, Button.of(Ui.button(locked ? "gui/toggle_on" : "gui/toggle_off", locked ? Material.LIME_DYE : Material.GRAY_DYE,
                Ui.line(locked ? "item.forge.lock.on" : "item.forge.lock.off"), Ui.lines("item.forge.lock.lore")), ctx -> {
            if (!plainClick(ctx.click()) || !forge.gate(viewer)) return;
            Selection after = actions.toggleLock(viewer, selection);
            if (after != null) selection = after;
            refresh();
        }));
    }

    /**
     * Slot 40. Enabled: confirm model with {@code lore}; disabled: cancel model listing the blockers (a click explains
     * the first blocker in chat).
     */
    protected void renderExecute(Component name, List<Component> lore, List<Component> blockers, boolean glint,
                                 Consumer<ClickContext> onClick) {
        renderExecute(name, lore, blockers, glint, true, onClick);
    }

    /** @param gated pass the click through {@link ForgeService#gate} first (false when the action gates itself) */
    protected void renderExecute(Component name, List<Component> lore, List<Component> blockers, boolean glint,
                                 boolean gated, Consumer<ClickContext> onClick) {
        if (blockers.isEmpty()) {
            set(EXECUTE, Button.of(Ui.button("gui/confirm", Material.LIME_STAINED_GLASS_PANE, name, lore, glint), ctx -> {
                // only deliberate mouse clicks commit: number keys, Q, F, double-click and middle-click over the button do nothing
                if (!plainClick(ctx.click())) return;
                if (!gated || forge.gate(viewer)) onClick.accept(ctx);
            }));
            return;
        }
        List<Component> l = new ArrayList<>(lore);
        if (!l.isEmpty()) l.add(Component.empty());
        l.add(Ui.line("item.forge.execute.blocked"));
        for (Component b : blockers) l.add(Ui.line("item.forge.execute.blocker", Text.ph("reason", b)));
        // same anvil-confirm button, greyed: a red X here read as "cancel" (ART §17.9 / uiux critique 3)
        set(EXECUTE, Button.of(gg.resona.ui.menu.IconState.dim(Ui.button("gui/confirm", Material.RED_STAINED_GLASS_PANE, name, l)), ctx -> {
            Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason", blockers.getFirst()));
            ForgeFx.deny(viewer);
        }));
    }

    /** Slot 40 while nothing can be done yet (no item chosen): a hint, not an error. */
    protected void renderIdleExecute(String hintKey) {
        set(EXECUTE, Button.display(gg.resona.ui.menu.IconState.dim(Ui.button("gui/confirm", Material.GRAY_STAINED_GLASS_PANE,
                Ui.line("item.forge.execute.idle"), Ui.lines(hintKey)))));
    }

    protected boolean stillOpen() {
        return viewer.isOnline() && viewer.getOpenInventory().getTopInventory().getHolder(false) == this;
    }
}
