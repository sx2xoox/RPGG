package gg.resona.ui.menu;

import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

/** A slot in a menu: an icon and an optional click handler. */
public record Button(ItemStack icon, Consumer<ClickContext> onClick) {

    public static Button display(ItemStack icon) {
        return new Button(icon, null);
    }

    public static Button of(ItemStack icon, Consumer<ClickContext> onClick) {
        return new Button(icon, onClick);
    }
}
