package gg.resona.progression.ui;

import gg.resona.ResonaPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Refreshes open progression menus one tick after a change, once per player however many changes happened (a single
 * kill can touch the codex, achievements and the season at once, and a render may itself sync data).
 */
public final class MenuRefresher {

    private final ResonaPlugin plugin;
    private final Set<UUID> pending = new HashSet<>();
    private boolean scheduled;

    public MenuRefresher(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    public void request(Player p) {
        if (!pending.add(p.getUniqueId()) || scheduled) return;
        scheduled = true;
        Bukkit.getScheduler().runTask(plugin, this::flush);
    }

    private void flush() {
        scheduled = false;
        List<UUID> ids = List.copyOf(pending);
        pending.clear();
        for (UUID id : ids) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            InventoryHolder h = p.getOpenInventory().getTopInventory().getHolder(false);
            if (h instanceof ProgressionMenu m) m.refresh();
        }
    }
}
