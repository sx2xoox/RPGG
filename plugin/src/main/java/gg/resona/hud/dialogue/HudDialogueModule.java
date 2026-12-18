package gg.resona.hud.dialogue;

import gg.resona.ResonaPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.logging.Logger;

/**
 * Wiring of the HUD dialogue inside the HUD module: the service, its listeners, the tick task and the commands. The
 * join cleanup of a movement lock left by a crash is registered even when {@code dialogue.enabled} is false.
 */
public final class HudDialogueModule {

    private HudDialogueService service;
    private DialogueInput input;
    private ChatHold chatHold;
    private Listener joinCleanup;
    private BukkitTask task;

    public void enable(ResonaPlugin plugin) {
        Logger log = plugin.getLogger();
        DialogueConfig cfg = DialogueConfig.load(plugin.moduleConfig("hud"), msg -> log.warning("modules/hud.yml: " + msg));
        joinCleanup = new Listener() {
            @EventHandler(priority = EventPriority.LOWEST)
            public void onJoin(PlayerJoinEvent e) {
                MovementLock.cleanup(e.getPlayer());
            }
        };
        Bukkit.getPluginManager().registerEvents(joinCleanup, plugin);
        for (Player p : Bukkit.getOnlinePlayers()) MovementLock.cleanup(p);
        service = new HudDialogueService(plugin, cfg);
        service.activate();
        input = new DialogueInput(service, log);
        chatHold = new ChatHold(service);
        Bukkit.getPluginManager().registerEvents(input, plugin);
        Bukkit.getPluginManager().registerEvents(chatHold, plugin);
        plugin.services().register(HudDialogueService.class, service);
        new DialogueCommands(plugin, service).register(plugin.commands());
        task = Bukkit.getScheduler().runTaskTimer(plugin, service::tick, 1, 1);
        report(log, service);
    }

    public void reload(ResonaPlugin plugin) {
        if (service == null) return;
        Logger log = plugin.getLogger();
        service.configure(DialogueConfig.load(plugin.moduleConfig("hud"), msg -> log.warning("modules/hud.yml: " + msg)));
        report(log, service);
    }

    public void disable() {
        if (task != null) task.cancel();
        task = null;
        if (service != null) service.deactivate();
        if (input != null) HandlerList.unregisterAll(input);
        if (chatHold != null) HandlerList.unregisterAll(chatHold);
        if (joinCleanup != null) HandlerList.unregisterAll(joinCleanup);
        service = null;
    }

    private static void report(Logger log, HudDialogueService s) {
        if (!s.config().enabled) {
            log.info("HUD dialogue: disabled (dialogue.enabled: false), NPC talk uses the chest screen");
        } else if (s.unavailableReason() != null) {
            log.warning("hud dialogue disabled: " + s.unavailableReason() + " (chest screen for pack users, chat lines without the pack)");
        } else {
            log.info("HUD dialogue: ready (lock=" + s.config().lock.name().toLowerCase(java.util.Locale.ROOT) + ", "
                    + s.config().textCps + " cps)");
        }
    }
}
