package gg.resona.ui.menu;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Space;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Base class for every chest GUI.
 *
 * <p>Subclasses implement {@link #render()} which calls {@link #set(int, Button)}. Call
 * {@link #refresh()} after state changes; it re-renders in place without reopening (no cursor jump).
 * All clicks are cancelled by {@link MenuService}; only {@link Button} handlers and the optional
 * {@link #onPlayerInventoryClick} hook run. Never put real (tradeable) items into a menu inventory;
 * menus show copies and act through services.
 *
 * <p>Title backgrounds: {@link #title(String, Component)} composes a full-size textured background
 * glyph (from the pack) with the title text, aligned to the container's top-left.
 */
public abstract class Menu implements InventoryHolder {

    protected final Player viewer;
    private final int rows;
    private Inventory inventory;
    private final Map<Integer, Button> buttons = new HashMap<>();

    protected Menu(Player viewer, int rows) {
        this.viewer = viewer;
        this.rows = Math.clamp(rows, 1, 6);
    }

    /** The title shown at the top of the container. */
    protected abstract Component title();

    /** Populate slots via {@link #set}. Called on open and on {@link #refresh()}. */
    protected abstract void render();

    /** Called when the player clicks an item in their own inventory while this menu is open. */
    protected void onPlayerInventoryClick(ClickContext ctx, int playerSlot, ItemStack item) {
    }

    /** Called when the menu closes for any reason. */
    protected void onClose() {
    }

    /**
     * Called when the menu closes, with the reason (player pressed Escape, another inventory opened,
     * plugin close, disconnect...). Defaults to {@link #onClose()}.
     */
    protected void onClose(InventoryCloseEvent.Reason reason) {
        onClose();
    }

    public final void open() {
        inventory = Bukkit.createInventory(this, rows * 9, title());
        renderAll();
        viewer.openInventory(inventory);
    }

    public final void refresh() {
        if (inventory == null) return;
        renderAll();
    }

    private void renderAll() {
        buttons.clear();
        inventory.clear();
        render();
    }

    protected final void set(int slot, Button button) {
        if (slot < 0 || slot >= rows * 9) return;
        buttons.put(slot, button);
        inventory.setItem(slot, button.icon());
    }

    protected final void set(int row, int col, Button button) {
        set(row * 9 + col, button);
    }

    protected final void clear(int slot) {
        buttons.remove(slot);
        inventory.setItem(slot, null);
    }

    public final int rows() {
        return rows;
    }

    public final Player viewer() {
        return viewer;
    }

    Button button(int slot) {
        return buttons.get(slot);
    }

    void handlePlayerInventoryClick(ClickContext ctx, int playerSlot, ItemStack item) {
        onPlayerInventoryClick(ctx, playerSlot, item);
    }

    void handleClose(InventoryCloseEvent.Reason reason) {
        onClose(reason);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    /**
     * Builds a title with a textured background glyph. The glyph texture must be authored so its
     * left edge aligns with the container's left edge when drawn at x = -8 (see tools/pack).
     */
    public static Component title(String backgroundGlyph, Component text) {
        Glyphs.Glyph bg = Glyphs.get(backgroundGlyph);
        if (bg.width() == 0) return text.colorIfAbsent(NamedTextColor.DARK_GRAY);
        return Component.empty()
                .append(Space.of(-8))
                .append(bg.component())
                .append(Space.of(-bg.width() + 8))
                .append(text.colorIfAbsent(NamedTextColor.WHITE));
    }
}
