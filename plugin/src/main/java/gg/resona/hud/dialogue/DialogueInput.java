package gg.resona.hud.dialogue;

import gg.resona.core.event.CharacterUnloadEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Keys and endings of the HUD dialogue (docs/modules/hud_dialogue.md §7, §6.7, §9). Input events are cancelled at
 * LOWEST so handlers that skip cancelled events (stance, skills, menus, social) never see them; the five handlers that
 * do not skip cancelled events check {@link HudDialogueService#isTalking} themselves.
 */
final class DialogueInput implements Listener {

    private final HudDialogueService svc;
    private final Logger log;

    DialogueInput(HudDialogueService svc, Logger log) {
        this.svc = svc;
        this.log = log;
    }

    private void safe(Player p, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException ex) {
            log.log(Level.SEVERE, "HUD dialogue input failed for " + p.getName(), ex);
            svc.close(p, "error");
        }
    }

    // ------------------------------------------------------------------ keys

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        DialogueSession s = svc.session(e.getPlayer());
        if (s == null) return;
        e.setCancelled(true);
        safe(e.getPlayer(), () -> svc.confirm(e.getPlayer(), s, DialogueFlow.Source.KEY));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHeld(PlayerItemHeldEvent e) {
        DialogueSession s = svc.session(e.getPlayer());
        if (s == null || s.paused) return;
        e.setCancelled(true);
        safe(e.getPlayer(), () -> svc.held(e.getPlayer(), s, e.getNewSlot()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSneak(PlayerToggleSneakEvent e) {
        DialogueSession s = svc.session(e.getPlayer());
        if (s == null || s.paused) return;
        e.setCancelled(true);
        if (e.isSneaking()) safe(e.getPlayer(), () -> svc.sneak(e.getPlayer(), s));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        DialogueSession s = svc.session(e.getPlayer());
        if (s == null) return;
        e.setCancelled(true);
        if (s.paused || e.getHand() != EquipmentSlot.HAND) return;
        // only the NPC being talked to advances; other entities (players, mounts, frames) are just blocked
        if (s.anchorEntity != null && s.anchorEntity.equals(e.getRightClicked().getUniqueId())) {
            safe(e.getPlayer(), () -> svc.confirm(e.getPlayer(), s, DialogueFlow.Source.RIGHT_CLICK));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractAt(PlayerInteractAtEntityEvent e) {
        if (svc.session(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        DialogueSession s = svc.session(e.getPlayer());
        if (s == null || s.paused) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setUseItemInHand(Event.Result.DENY);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            safe(e.getPlayer(), () -> svc.confirm(e.getPlayer(), s, DialogueFlow.Source.LEFT_CLICK));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        DialogueSession s = svc.session(e.getPlayer());
        if (s == null) return;
        e.setCancelled(true);
        if (!s.paused) safe(e.getPlayer(), () -> svc.confirm(e.getPlayer(), s, DialogueFlow.Source.LEFT_CLICK));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (svc.session(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        DialogueSession s = svc.session(p);
        // the player's own inventory (E) while the box is up: no swaps, no number-key moves
        if (s != null && !s.paused && e.getView().getType() == InventoryType.CRAFTING) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        DialogueSession s = svc.session(p);
        if (s != null && !s.paused && e.getView().getType() == InventoryType.CRAFTING) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        DialogueSession s = svc.session(p);
        if (s != null) safe(p, () -> svc.inventoryOpened(p, s));
    }

    // ------------------------------------------------------------------ endings

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && svc.session(p) != null) svc.close(p, "damage");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (e.getTarget() instanceof Player p && e.getEntity() instanceof Enemy && svc.session(p) != null) svc.close(p, "target");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (svc.session(p) == null) return;
        if (e.getFrom().getWorld() != e.getTo().getWorld()) svc.close(p, "world");
        else if (e.getFrom().distanceSquared(e.getTo()) > 0.01) svc.close(p, "teleport");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent e) {
        svc.close(e.getPlayer(), "world");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent e) {
        svc.close(e.getPlayer(), "death");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent e) {
        svc.close(e.getPlayer(), "gamemode");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent e) {
        if (e.isGliding() && e.getEntity() instanceof Player p) svc.close(p, "glide");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVehicle(VehicleEnterEvent e) {
        if (e.getEntered() instanceof Player p) svc.close(p, "vehicle");
    }

    /**
     * Same tick as the unload: right after this event the profile module stores the held slot with the character, so
     * the parked slot must be gone by then (docs/modules/hud_dialogue.md §6.7).
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUnload(CharacterUnloadEvent e) {
        svc.close(e.session().player(), "unload");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKick(PlayerKickEvent e) {
        svc.close(e.getPlayer(), "kick");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        svc.close(e.getPlayer(), "quit");
    }
}
