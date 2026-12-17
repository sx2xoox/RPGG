package gg.resona.item.equip;

import gg.resona.ResonaPlugin;
import gg.resona.item.ItemService;
import gg.resona.item.model.BindRule;
import gg.resona.item.render.TooltipContext;
import gg.resona.profile.PlayerSession;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Debounced per-player re-render of inventory items with the holder's context (requirements in red, set
 * pieces highlighted, bound state). Stacks whose render signature already matches are skipped, so a refresh
 * of an unchanged inventory only reads PDC. Also applies bind-on-pickup. Budgeted per tick.
 */
public final class TooltipRefresher {

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final EquipmentManager equipment;
    private final int playersPerTick;
    private final Set<UUID> queue = new LinkedHashSet<>();

    public TooltipRefresher(ResonaPlugin plugin, ItemService items, EquipmentManager equipment, int playersPerTick) {
        this.plugin = plugin;
        this.items = items;
        this.equipment = equipment;
        this.playersPerTick = Math.max(1, playersPerTick);
    }

    public void queue(Player p) {
        queue.add(p.getUniqueId());
    }

    public void tick() {
        int n = 0;
        for (Iterator<UUID> it = queue.iterator(); it.hasNext() && n < playersPerTick; n++) {
            UUID id = it.next();
            it.remove();
            Player p = plugin.getServer().getPlayer(id);
            if (p != null) refresh(p);
        }
    }

    public void refresh(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return;
        TooltipContext ctx = equipment.tooltipContext(s);
        UUID account = s.account().uuid();
        PlayerInventory inv = p.getInventory();
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (!items.isCustom(it)) continue;
            boolean changed = items.bindIfNeeded(it, account, BindRule.ON_PICKUP, null);
            changed |= items.render(it, ctx, false);
            if (changed) inv.setItem(i, it);
        }
    }

    public void forget(UUID id) {
        queue.remove(id);
    }
}
