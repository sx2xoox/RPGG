package gg.resona.item.guard;

import com.destroystokyo.paper.event.player.PlayerReadyArrowEvent;
import gg.resona.ResonaPlugin;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.WeaponType;
import org.bukkit.Bukkit;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Custom bows ({@code minecraft:bow} carrier) need something to draw, but RPG bows never use up arrows.
 * They draw only the never-consumed ammunition item ({@link ItemService#bowAmmo()}, the resonant quiver), which
 * is handed out automatically when a player holds or draws a custom bow without one. Vanilla arrows are ignored
 * by custom bows (no tipped-arrow potion effects, no arrow economy) and vanilla bows cannot draw the quiver.
 * Fired arrows can never be picked up, and the quiver cannot be dropped (no entity spam by drop/re-issue).
 */
public final class BowAmmo implements Listener {

    private static final long MESSAGE_THROTTLE_MS = 4000;

    private final ResonaPlugin plugin;
    private final ItemService items;
    private final Map<UUID, Long> lastMessage = new HashMap<>();

    public BowAmmo(ResonaPlugin plugin, ItemService items) {
        this.plugin = plugin;
        this.items = items;
    }

    private boolean isCustomBow(ItemStack stack) {
        return def(stack) instanceof ItemDef d && d.weaponType() == WeaponType.BOW;
    }

    private boolean isAmmo(ItemStack stack) {
        return def(stack) instanceof ItemDef d && d.category() == ItemCategory.AMMO;
    }

    private ItemDef def(ItemStack stack) {
        return items.defId(stack).flatMap(items::def).orElse(null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onReady(PlayerReadyArrowEvent e) {
        // The server walks offhand → inventory; a cancelled candidate is skipped and the search continues.
        if (isCustomBow(e.getBow()) != isAmmo(e.getArrow())) e.setCancelled(true);
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        if (!isAmmo(e.getConsumable())) return;
        e.setConsumeItem(false); // deprecated without a replacement for player bows
        if (e.getProjectile() instanceof AbstractArrow arrow) arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
    }

    /** Runs before the bow's own use handling, so a freshly issued quiver is drawn in the same click. */
    @EventHandler(priority = EventPriority.LOW)
    public void onDraw(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!isCustomBow(e.getItem())) return;
        ensure(e.getPlayer(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        if (!isCustomBow(p.getInventory().getItem(e.getNewSlot()))) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && isCustomBow(p.getInventory().getItemInMainHand())) ensure(p, false);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        if (isCustomBow(p.getInventory().getItemInMainHand())) ensure(p, false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (isAmmo(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        lastMessage.remove(e.getPlayer().getUniqueId());
    }

    /** Issues the quiver if the player has none. Requires an active character (no issuing in character select). */
    private void ensure(Player p, boolean drawing) {
        if (plugin.sessions().active(p) == null) return;
        ItemDef ammo = items.bowAmmo().orElse(null);
        if (ammo == null) return;
        PlayerInventory inv = p.getInventory();
        for (ItemStack it : inv.getContents()) {
            if (isAmmo(it)) return;
        }
        if (inv.firstEmpty() < 0) {
            if (drawing) message(p, "item.msg.quiver_missing");
            return;
        }
        inv.addItem(items.create(ammo.id(), 1));
        message(p, "item.msg.quiver_given", Text.ph("name", ammo.name()));
    }

    private void message(Player p, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(p.getUniqueId());
        if (last != null && now - last < MESSAGE_THROTTLE_MS) return;
        lastMessage.put(p.getUniqueId(), now);
        Messages.send(p, key, r);
    }
}
