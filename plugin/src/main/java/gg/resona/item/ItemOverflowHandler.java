package gg.resona.item;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Receives items that did not fit into a player's inventory during {@link ItemService#give}. The economy
 * module registers one that delivers them by mail. Called on the main thread.
 */
@FunctionalInterface
public interface ItemOverflowHandler {
    /** @return true if the handler took ownership of every item; false to fall back to a ground drop */
    boolean deliver(Player player, List<ItemStack> items);
}
