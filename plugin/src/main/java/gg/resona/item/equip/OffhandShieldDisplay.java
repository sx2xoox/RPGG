package gg.resona.item.equip;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import gg.resona.ResonaPlugin;
import gg.resona.item.HeldWeapon;
import gg.resona.item.render.ItemModels;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shows the shield of a sword-and-shield weapon, or the second fan of twin fans, in the wielder's off-hand
 * (docs/ART.md "검과 방패 보조손 방패").
 *
 * <p>The weapon item is a sword in every hand context; its shield is a separate display-only model
 * ({@code <model>_offhand}, {@link OffhandShieldRules}). The server never puts that item anywhere: every viewer that
 * tracks the wielder, and the wielder's own client (F5 / first person, not in creative), get a per-viewer equipment
 * packet ({@link Player#sendEquipmentChange}) for the empty off-hand slot. A real off-hand item always wins (vanilla
 * broadcasts it and the rule shows nothing then). Packets are refreshed when the main or off-hand changes, when a
 * viewer starts tracking the wielder, on join, respawn, world and game mode changes, after inventory clicks, and by a
 * 2-second sweep; swapping the weapon away sends the real (empty) off-hand back.
 *
 * <p>Exploits: nothing is created server-side, so there is nothing to drop, pick up or save. A client that clicks the
 * shown stack in its inventory is corrected by the server's own slot state. The creative inventory could send the
 * stack back as a new item, so creative players never get it and a marked stack arriving from the creative inventory
 * is deleted.
 */
public final class OffhandShieldDisplay implements Listener {

    private static final long SWEEP_TICKS = 40L;

    private final ResonaPlugin plugin;
    private final NamespacedKey mark;
    /** Wielder → display model sent to the viewers. */
    private final Map<UUID, String> shown = new HashMap<>();
    /** Wielders whose own client holds the display. */
    private final Set<UUID> self = new HashSet<>();
    private final Set<UUID> pending = new HashSet<>();
    private final Map<String, ItemStack> stacks = new HashMap<>();
    private BukkitTask sweep;

    public OffhandShieldDisplay(ResonaPlugin plugin) {
        this.plugin = plugin;
        this.mark = new NamespacedKey(plugin, "offhand_display");
    }

    public void start() {
        if (sweep == null) sweep = Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, SWEEP_TICKS, SWEEP_TICKS);
    }

    /** Stops the sweep and gives every viewer the real off-hand back. */
    public void stop() {
        if (sweep != null) sweep.cancel();
        sweep = null;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (shown.containsKey(p.getUniqueId()) || self.contains(p.getUniqueId())) clear(p);
        }
        shown.clear();
        self.clear();
        pending.clear();
    }

    /** Whether {@code stack} is a display shield (never legitimately on the server). */
    public boolean isDisplay(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && Boolean.TRUE.equals(stack.getPersistentDataContainer().get(mark, PersistentDataType.BOOLEAN));
    }

    // ------------------------------------------------------------------ refresh

    /** Re-evaluates {@code p} at the end of this tick (after vanilla has broadcast its own equipment changes). */
    public void queue(Player p) {
        if (!pending.add(p.getUniqueId())) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            pending.remove(p.getUniqueId());
            refresh(p);
        });
    }

    private void queueLater(Player p, long ticks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> refresh(p), ticks);
    }

    void refresh(Player p) {
        UUID id = p.getUniqueId();
        if (!p.isOnline()) {
            shown.remove(id);
            self.remove(id);
            return;
        }
        // in stance the selection parks on an empty slot; the sword stays in its own slot (HeldWeapon)
        PlayerSession s = plugin.sessions().get(p);
        ItemStack main = s == null ? p.getInventory().getItemInMainHand() : HeldWeapon.stack(s);
        String model = OffhandShieldRules.displayModel(mainModel(main),
                p.getInventory().getItemInOffHand().isEmpty(), ItemModels::has);
        if (model == null) {
            if (shown.containsKey(id) || self.contains(id)) clear(p);
            shown.remove(id);
            self.remove(id);
            return;
        }
        shown.put(id, model);
        ItemStack stack = stack(model);
        for (Player v : p.getTrackedBy()) v.sendEquipmentChange(p, EquipmentSlot.OFF_HAND, stack);
        if (OffhandShieldRules.showToSelf(p.getGameMode(), p.isDead())) {
            p.sendEquipmentChange(p, EquipmentSlot.OFF_HAND, stack);
            self.add(id);
        } else if (self.remove(id)) {
            p.sendEquipmentChange(p, EquipmentSlot.OFF_HAND, p.getInventory().getItemInOffHand());
        }
    }

    /** Sends the real off-hand to every viewer and the wielder. */
    private void clear(Player p) {
        ItemStack real = p.getInventory().getItemInOffHand();
        for (Player v : p.getTrackedBy()) v.sendEquipmentChange(p, EquipmentSlot.OFF_HAND, real);
        if (self.contains(p.getUniqueId())) p.sendEquipmentChange(p, EquipmentSlot.OFF_HAND, real);
    }

    private void sweep() {
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
    }

    private static String mainModel(ItemStack main) {
        if (main == null || main.isEmpty()) return null;
        Key k = main.getData(DataComponentTypes.ITEM_MODEL);
        return k != null && "resona".equals(k.namespace()) ? k.value() : null;
    }

    private ItemStack stack(String model) {
        return stacks.computeIfAbsent(model, m -> {
            ItemStack s = ItemStack.of(Material.PAPER);
            s.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", m));
            OffhandShieldRules.Kind kind = OffhandShieldRules.kind(m);
            String name = switch (kind) {
                case FAN -> "쌍선 한 짝";
                case DAGGER -> "단검 한 자루";
                case SHIELD -> "방패";
            };
            String with = switch (kind) {
                case FAN -> "쌍선을";
                case DAGGER -> "단검을";
                case SHIELD -> "검과 방패를";
            };
            s.setData(DataComponentTypes.ITEM_NAME, Component.text(name, NamedTextColor.GRAY));
            s.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                    Component.text(with + " 든 동안 보조손에 보인다.", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("보조손에 다른 물건을 들면 그 물건이 보인다.", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false))));
            s.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
            s.editPersistentDataContainer(pdc -> pdc.set(mark, PersistentDataType.BOOLEAN, true));
            return s;
        });
    }

    // ------------------------------------------------------------------ triggers

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEquipment(EntityEquipmentChangedEvent e) {
        if (e.getEntity() instanceof Player p
                && (e.getEquipmentChanges().containsKey(EquipmentSlot.HAND) || e.getEquipmentChanges().containsKey(EquipmentSlot.OFF_HAND))) {
            queue(p);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        queue(e.getPlayer());
    }

    /** The tracking event fires before the spawn packets: the display follows a tick later. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrack(PlayerTrackEntityEvent e) {
        if (!(e.getEntity() instanceof Player wielder) || !shown.containsKey(wielder.getUniqueId())) return;
        Player viewer = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            String model = shown.get(wielder.getUniqueId());
            if (model != null && viewer.isOnline() && wielder.isOnline() && wielder.isTrackedBy(viewer)
                    && wielder.getInventory().getItemInOffHand().isEmpty()) {
                viewer.sendEquipmentChange(wielder, EquipmentSlot.OFF_HAND, stack(model));
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // a display stack can only reach the server through the creative inventory; never keep one
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            if (isDisplay(p.getInventory().getItem(i))) p.getInventory().setItem(i, null);
        }
        queueLater(p, 10L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerPostRespawnEvent e) {
        queueLater(e.getPlayer(), 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent e) {
        queueLater(e.getPlayer(), 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent e) {
        queue(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && self.contains(p.getUniqueId())) queue(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p && self.contains(p.getUniqueId())) queue(p);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCreative(InventoryCreativeEvent e) {
        if (isDisplay(e.getCursor())) {
            e.setCursor(ItemStack.empty());
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        shown.remove(id);
        self.remove(id);
        pending.remove(id);
    }
}
