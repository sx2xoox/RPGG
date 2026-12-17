package gg.resona.profession.menu;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Open crafting menus per player, refreshed when their queue changes. Main thread. */
public final class OpenMenus {

    private final Map<UUID, CraftingMenu> crafting = new HashMap<>();

    void opened(Player p, CraftingMenu m) {
        crafting.put(p.getUniqueId(), m);
    }

    void closed(Player p, CraftingMenu m) {
        crafting.remove(p.getUniqueId(), m);
    }

    public void refresh(Player p) {
        CraftingMenu m = crafting.get(p.getUniqueId());
        if (m != null && p.getOpenInventory().getTopInventory().getHolder() == m) m.refresh();
    }

    public void refreshAll() {
        for (CraftingMenu m : crafting.values().toArray(CraftingMenu[]::new)) {
            Player p = m.viewer();
            if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() == m) m.refresh();
        }
    }

    /** Refreshes the menus of players whose queue is running (progress display). */
    public void refreshCrafting(java.util.function.Predicate<Player> crafting) {
        for (CraftingMenu m : this.crafting.values().toArray(CraftingMenu[]::new)) {
            Player p = m.viewer();
            if (p.isOnline() && crafting.test(p) && p.getOpenInventory().getTopInventory().getHolder() == m) m.refresh();
        }
    }

    public void forget(UUID player) {
        crafting.remove(player);
    }
}
