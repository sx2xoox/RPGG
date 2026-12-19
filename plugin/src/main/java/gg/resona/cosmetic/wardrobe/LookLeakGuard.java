package gg.resona.cosmetic.wardrobe;

import gg.resona.ResonaPlugin;
import gg.resona.item.ItemService;
import gg.resona.item.render.TooltipContext;
import io.papermc.paper.event.player.PlayerItemFrameChangeEvent;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Keeps wardrobe looks on the wearer. A look is drawn onto the real (server-side) stack of an equipped item, because
 * there is no packet layer; it is cleared by the holder's next re-render once the item is no longer equipped. Every way
 * an equipped stack can leave its wearer without such a re-render goes through here and is drawn neutrally at once:
 * dropping it (Q, death), putting it in a world container (chest, barrel, minecart, donkey...), an item frame or an
 * armor stand. Only stacks whose render signature differs from the neutral one are touched (one PDC read otherwise).
 */
public final class LookLeakGuard implements Listener {

    private final ResonaPlugin plugin;
    private final Set<Inventory> pending = Collections.newSetFromMap(new IdentityHashMap<>());

    public LookLeakGuard(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    private ItemService items() {
        return plugin.services().find(ItemService.class).orElse(null);
    }

    /** Draws a gear stack for nobody in particular (no look, no holder colours). True if the stack changed. */
    private boolean neutral(ItemService items, ItemStack it) {
        if (it == null || it.isEmpty() || !items.isCustom(it)) return false;
        return items.render(it, TooltipContext.GENERIC, false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        ItemService items = items();
        if (items == null) return;
        Item drop = e.getItemDrop();
        ItemStack st = drop.getItemStack();
        if (neutral(items, st)) drop.setItemStack(st);
    }

    /** Before graves or the world take the drops. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent e) {
        ItemService items = items();
        if (items == null) return;
        for (ItemStack st : e.getDrops()) neutral(items, st);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFrame(PlayerItemFrameChangeEvent e) {
        if (e.getAction() != PlayerItemFrameChangeEvent.ItemFrameChangeAction.PLACE) return;
        ItemService items = items();
        if (items == null) return;
        ItemStack st = e.getItemStack().clone();
        if (neutral(items, st)) e.setItemStack(st);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStand(PlayerArmorStandManipulateEvent e) {
        ArmorStand stand = e.getRightClicked();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemService items = items();
            if (items == null || !stand.isValid()) return;
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (!stand.canUseEquipmentSlot(slot)) continue;
                ItemStack st = stand.getEquipment().getItem(slot);
                if (neutral(items, st)) stand.getEquipment().setItem(slot, st);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        queue(e.getView().getTopInventory());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        queue(e.getView().getTopInventory());
    }

    /** World containers only (blocks, double chests, storage entities); plugin menus and the player's own grid never. */
    static boolean worldContainer(InventoryHolder h) {
        if (h instanceof BlockInventoryHolder || h instanceof DoubleChest) return true;
        return h instanceof Entity && !(h instanceof Player);
    }

    private void queue(Inventory top) {
        if (top == null || !worldContainer(top.getHolder(false))) return;
        boolean first = pending.isEmpty();
        pending.add(top);
        if (first) plugin.getServer().getScheduler().runTask(plugin, this::flush);
    }

    private void flush() {
        ItemService items = items();
        Inventory[] invs = pending.toArray(Inventory[]::new);
        pending.clear();
        if (items == null) return;
        for (Inventory inv : invs) {
            ItemStack[] contents = inv.getContents();
            for (int i = 0; i < contents.length; i++) {
                if (neutral(items, contents[i])) inv.setItem(i, contents[i]);
            }
        }
    }

    public void clear() {
        pending.clear();
    }
}
