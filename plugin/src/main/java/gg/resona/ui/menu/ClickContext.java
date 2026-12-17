package gg.resona.ui.menu;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

public record ClickContext(Player player, Menu menu, int slot, ClickType click) {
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
