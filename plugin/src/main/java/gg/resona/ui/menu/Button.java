package gg.resona.ui.menu;

import org.bukkit.inventory.ItemStack;

import java.util.function.Consumer;

/**
 * A slot in a menu: an icon and an optional click handler. {@code silent}: {@link MenuService} does not
 * play its generic click sound (the handler gives its own feedback, e.g. a "denied" note on a disabled
 * control).
 */
public record Button(ItemStack icon, Consumer<ClickContext> onClick, boolean silent) {

    public Button(ItemStack icon, Consumer<ClickContext> onClick) {
        this(icon, onClick, false);
    }

    public static Button display(ItemStack icon) {
        return new Button(icon, null);
    }

    public static Button of(ItemStack icon, Consumer<ClickContext> onClick) {
        return new Button(icon, onClick);
    }

    /** A button whose handler plays its own sound instead of the generic click. */
    public static Button silent(ItemStack icon, Consumer<ClickContext> onClick) {
        return new Button(icon, onClick, true);
    }
}
