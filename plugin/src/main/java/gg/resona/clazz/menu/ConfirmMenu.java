package gg.resona.clazz.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.util.ItemBuilder;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Yes/no confirmation ({@code menu.bg.confirm}): 11 confirm, 13 subject, 15 cancel. */
final class ConfirmMenu extends Menu {

    private final Component title;
    private final ItemStack subject;
    private final Runnable onConfirm;
    private final Runnable onCancel;
    private boolean decided;

    ConfirmMenu(Player viewer, Component title, ItemStack subject, Runnable onConfirm, Runnable onCancel) {
        super(viewer, 3);
        this.title = title;
        this.subject = subject;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    @Override
    protected Component title() {
        return Menu.title("menu.bg.confirm", title);
    }

    @Override
    protected void render() {
        set(11, Button.of(ItemBuilder.of(Material.PAPER).model("gui/confirm").name(Messages.item("clazz.menu.confirm.accept"))
                .hideVanillaTooltip().menuItem().build(), ctx -> decide(onConfirm)));
        set(13, Button.display(subject));
        set(15, Button.of(ItemBuilder.of(Material.PAPER).model("gui/cancel").name(Messages.item("clazz.menu.confirm.cancel"))
                .hideVanillaTooltip().menuItem().build(), ctx -> decide(onCancel)));
    }

    private void decide(Runnable action) {
        if (decided) return;
        decided = true;
        viewer.closeInventory();
        action.run();
    }
}
