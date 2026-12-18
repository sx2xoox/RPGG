package gg.resona.npc.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.text.Messages;
import gg.resona.npc.NpcConfig;
import gg.resona.profile.PlayerSession;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Right-click to talk, and keeps NPC entities out of every other interaction. */
public final class NpcListener implements Listener {

    private final ResonaPlugin plugin;
    private final DialogueRunner runner;
    private final QuestMarkers markers;
    private final Supplier<NpcConfig> config;
    private final Map<UUID, Long> lastTalk = new HashMap<>();

    public NpcListener(ResonaPlugin plugin, DialogueRunner runner, QuestMarkers markers, Supplier<NpcConfig> config) {
        this.plugin = plugin;
        this.runner = runner;
        this.markers = markers;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEntityEvent e) {
        Entity target = e.getRightClicked();
        if (!NpcEntities.isNpcEntity(target)) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (gg.resona.hud.dialogue.HudDialogues.talking(e.getPlayer())) return; // the HUD box takes the click
        String id = NpcEntities.npcId(target);
        if (id == null) return;
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        Long last = lastTalk.get(p.getUniqueId());
        if (last != null && now - last < config.get().interactCooldownMs()) return;
        lastTalk.put(p.getUniqueId(), now);
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) {
            Messages.send(p, "npc.interact.no_character");
            return;
        }
        if (s.isDead()) return;
        if (p.getLocation().distanceSquared(target.getLocation()) > sq(config.get().maxDistance())) return;
        runner.start(p, id, null, null, target);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteractAt(PlayerInteractAtEntityEvent e) {
        if (NpcEntities.isNpcEntity(e.getRightClicked())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (NpcEntities.isNpcEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent e) {
        if (NpcEntities.isNpcEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (e.getTarget() != null && NpcEntities.isNpcEntity(e.getTarget())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeash(PlayerLeashEntityEvent e) {
        if (NpcEntities.isNpcEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        lastTalk.remove(id);
        runner.end(id);
        markers.forget(e.getPlayer());
    }

    @EventHandler
    public void onCharacterUnload(CharacterUnloadEvent e) {
        Player p = e.session().player();
        runner.end(p.getUniqueId());
        markers.forget(p);
    }

    private static double sq(double d) {
        return d * d;
    }
}
