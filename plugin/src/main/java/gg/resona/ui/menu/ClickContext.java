package gg.resona.ui.menu;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

/** @param hotbar 0-based hotbar index of a number-key click, else -1 */
public record ClickContext(Player player, Menu menu, int slot, ClickType click, int hotbar) {
    public boolean left() {
        return click.isLeftClick();
    }

    public boolean right() {
        return click.isRightClick();
    }

    public boolean shift() {
        return click.isShiftClick();
    }
}
