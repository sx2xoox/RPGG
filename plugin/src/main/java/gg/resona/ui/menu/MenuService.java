package gg.resona.ui.menu;

import gg.resona.ResonaPlugin;
import gg.resona.core.util.Keys;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.logging.Level;

/**
 * Global GUI guard. Cancels every interaction with a {@link Menu}, dispatches button clicks with a
 * per-player click throttle, and purges stray GUI items from player inventories.
 */
public final class MenuService implements Listener {

    private static final long CLICK_THROTTLE_MS = 120;
    private static final long STALE_CLOSE_MS = 250;
    /** Set by {@link #ownSound()} while a click handler runs: the handler made its own sound, so no generic click. */
    private static final ThreadLocal<boolean[]> OWN_SOUND = ThreadLocal.withInitial(() -> new boolean[1]);

    private final ResonaPlugin plugin;
    private final Map<UUID, Long> lastClick = new WeakHashMap<>();
    private final Map<UUID, Long> opened = new HashMap<>();

    private final gg.resona.ui.screen.ScreenService screens;
    private volatile java.util.function.ToDoubleFunction<Player> clickVolume = p -> 1.0;

    public MenuService(ResonaPlugin plugin) {
        this.plugin = plugin;
        // self-made screens (multi-line text, dialogue, text input) live on top of menus
        this.screens = new gg.resona.ui.screen.ScreenService(plugin);
        plugin.getServer().getPluginManager().registerEvents(screens, plugin);
        plugin.services().register(gg.resona.ui.screen.ScreenService.class, screens);
        plugin.commands().register(gg.resona.ui.screen.ScreenPreview.command(), "RESONA 화면 미리보기 (관리자)", "rscreen");
    }

    /**
     * Per-player volume factor (0..1) of the generic button click (the ui module's "UI sound volume" setting).
     * {@code null} restores full volume.
     */
    /**
     * Call from a menu click handler (or its sound helper) that plays its own sound: {@link MenuService} then skips
     * the generic click for this press, so a button never makes two sounds. Outside a click it does nothing.
     */
    public static void ownSound() {
        OWN_SOUND.get()[0] = true;
    }

    public void clickVolume(java.util.function.ToDoubleFunction<Player> volume) {
        this.clickVolume = volume == null ? p -> 1.0 : volume;
    }

    /** Volume factor (0..1) for UI cues of a player; modules scale their menu sounds with it. */
    public float uiVolume(Player player) {
        double v;
        try {
            v = clickVolume.applyAsDouble(player);
        } catch (RuntimeException e) {
            v = 1.0;
        }
        return (float) Math.clamp(Double.isFinite(v) ? v : 1.0, 0.0, 1.0);
    }

    /** The screen framework ({@code gg.resona.ui.screen}). */
    public gg.resona.ui.screen.ScreenService screens() {
        return screens;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) return;
        long now = System.currentTimeMillis();
        Long last = lastClick.get(player.getUniqueId());
        if (last != null && now - last < CLICK_THROTTLE_MS) return;
        lastClick.put(player.getUniqueId(), now);

        Inventory clicked = e.getClickedInventory();
        if (clicked == null) return;
        ClickContext ctx = new ClickContext(player, menu, e.getSlot(), e.getClick(), e.getHotbarButton());
        try {
            if (clicked == e.getView().getTopInventory()) {
                Button b = menu.button(e.getSlot());
                if (b != null && b.onClick() != null) {
                    // One sound per press (ART 17.4): the generic click plays after the handler, and only when the
                    // handler did not play its own (deny, page turn, success...) and announce it with ownSound().
                    boolean[] own = OWN_SOUND.get();
                    own[0] = false;
                    b.onClick().accept(ctx);
                    if (!b.silent() && !own[0]) {
                        float vol = 0.35f * uiVolume(player);
                        if (vol > 0) player.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.MASTER, vol, 1.4f));
                    }
                    own[0] = false;
                }
            } else {
                ItemStack item = e.getCurrentItem();
                menu.handlePlayerInventoryClick(ctx, e.getSlot(), item == null ? null : item.clone());
            }
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Menu click failed in " + menu.getClass().getSimpleName(), ex);
            player.closeInventory();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof Menu) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder(false) instanceof Menu menu) {
            try {
                menu.handleClose(e.getReason());
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Menu close failed", ex);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        opened.put(e.getPlayer().getUniqueId(), System.currentTimeMillis());
    }

    /**
     * The server closes whatever is open when a close message arrives, even if the player closed the window before
     * (Escape in the moment a click opens the next one, a server hiccup). The client then keeps showing the new window:
     * nothing answers its buttons and they stick to the cursor like items. A close that comes sooner than the player
     * can have seen the window is such a one, and closes the window on the client too.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onStaleClose(InventoryCloseEvent e) {
        if (e.getReason() != InventoryCloseEvent.Reason.PLAYER || !(e.getPlayer() instanceof Player p)) return;
        Long at = opened.get(p.getUniqueId());
        if (at == null || System.currentTimeMillis() - at > STALE_CLOSE_MS + p.getPing()) return;
        // two ticks: a screen that answers Escape by opening another one has done so by then
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder(false) == p) p.closeInventory();
        }, 2);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        opened.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (isMenuItem(e.getItemDrop().getItemStack())) e.getItemDrop().remove();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        purge(e.getPlayer());
    }

    public static boolean isMenuItem(ItemStack item) {
        return item != null && !item.isEmpty()
                && item.getPersistentDataContainer().has(Keys.MENU_ITEM, PersistentDataType.BYTE);
    }

    /** Removes any GUI-only items that leaked into a player's inventory. */
    public static void purge(Player p) {
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (isMenuItem(contents[i])) p.getInventory().setItem(i, null);
        }
        if (isMenuItem(p.getItemOnCursor())) p.setItemOnCursor(null);
    }
}
