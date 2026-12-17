package gg.resona.item.guard;

import gg.resona.item.ItemService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.BrewingStandFuelEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.Set;

/**
 * Keeps custom items out of vanilla systems: no placing, crafting, anvils, smithing, grindstones, enchanting,
 * smelting, fuel, brewing or tool block actions (stripping, path making, tilling). Custom item base materials
 * are only a carrier for components.
 */
public final class VanillaGuard implements Listener {

    private static final Set<InventoryType> BLOCKED_CONTAINERS = EnumSet.of(InventoryType.FURNACE, InventoryType.BLAST_FURNACE,
            InventoryType.SMOKER, InventoryType.BREWING, InventoryType.BEACON, InventoryType.LOOM, InventoryType.CARTOGRAPHY,
            InventoryType.STONECUTTER, InventoryType.COMPOSTER, InventoryType.DISPENSER, InventoryType.DROPPER,
            InventoryType.CRAFTER);

    private final ItemService items;

    public VanillaGuard(ItemService items) {
        this.items = items;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (items.isCustom(e.getItemInHand())) e.setCancelled(true);
    }

    /** Axe/shovel/hoe carriers (bellhammers) must not strip logs, flatten paths or till soil. */
    @EventHandler(priority = EventPriority.LOW)
    public void onToolUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getItem() == null) return;
        String type = e.getItem().getType().name();
        if (!type.endsWith("_AXE") && !type.endsWith("_SHOVEL") && !type.endsWith("_HOE")) return;
        if (items.isCustom(e.getItem())) e.setUseItemInHand(Event.Result.DENY);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack it : e.getInventory().getMatrix()) {
            if (items.isCustom(it)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent e) {
        for (ItemStack it : e.getInventory().getContents()) {
            if (items.isCustom(it)) {
                e.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSmithing(PrepareSmithingEvent e) {
        for (ItemStack it : e.getInventory().getContents()) {
            if (items.isCustom(it)) {
                e.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onGrindstone(PrepareGrindstoneEvent e) {
        for (ItemStack it : e.getInventory().getContents()) {
            if (items.isCustom(it)) {
                e.setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEnchant(PrepareItemEnchantEvent e) {
        if (items.isCustom(e.getItem())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(FurnaceBurnEvent e) {
        if (items.isCustom(e.getFuel())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSmelt(FurnaceSmeltEvent e) {
        if (items.isCustom(e.getSource())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBrewFuel(BrewingStandFuelEvent e) {
        if (items.isCustom(e.getFuel())) e.setCancelled(true);
    }

    /** Blocks moving custom items into processing containers (furnaces, brewing stands, beacons, ...). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onContainerClick(InventoryClickEvent e) {
        InventoryType top = e.getView().getTopInventory().getType();
        if (!BLOCKED_CONTAINERS.contains(top)) return;
        boolean intoTop = e.getClickedInventory() == e.getView().getTopInventory();
        ItemStack moving = null;
        if (intoTop) {
            moving = switch (e.getClick()) {
                case NUMBER_KEY -> e.getView().getBottomInventory().getItem(e.getHotbarButton());
                case SWAP_OFFHAND -> e.getWhoClicked().getInventory().getItemInOffHand();
                default -> e.getCursor();
            };
        } else if (e.isShiftClick()) {
            moving = e.getCurrentItem();
        }
        if (items.isCustom(moving)) e.setCancelled(true);
    }

    /** Hoppers must not feed custom items into blocked containers either (e.g. a dispenser firing ammo). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(org.bukkit.event.inventory.InventoryMoveItemEvent e) {
        if (BLOCKED_CONTAINERS.contains(e.getDestination().getType()) && items.isCustom(e.getItem())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onContainerDrag(org.bukkit.event.inventory.InventoryDragEvent e) {
        if (!BLOCKED_CONTAINERS.contains(e.getView().getTopInventory().getType())) return;
        if (!items.isCustom(e.getOldCursor())) return;
        int topSize = e.getView().getTopInventory().getSize();
        for (int raw : e.getRawSlots()) {
            if (raw < topSize) {
                e.setCancelled(true);
                return;
            }
        }
    }
}
