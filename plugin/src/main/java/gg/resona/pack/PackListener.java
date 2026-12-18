package gg.resona.pack;

import com.destroystokyo.paper.event.player.PlayerConnectionCloseEvent;
import gg.resona.core.event.CharacterLoadEvent;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/** Connection lifecycle hooks for {@link PackService}. */
final class PackListener implements Listener {

    private final PackService service;

    PackListener(PackService service) {
        this.service = service;
    }

    /** Async; Paper holds the connection in the configuration phase until this returns. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onConfigure(AsyncPlayerConnectionConfigureEvent e) {
        service.configure(e.getConnection());
    }

    /** After ProfileService (LOWEST) created the session, before gameplay listeners. */
    @EventHandler(priority = EventPriority.LOW)
    public void onJoin(PlayerJoinEvent e) {
        service.join(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        service.quit(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(PlayerConnectionCloseEvent e) {
        service.connectionClosed(e.getPlayerUniqueId());
    }

    /** Character switches clear session attachments; restore the pack flag first so later listeners see it. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCharacterLoad(CharacterLoadEvent e) {
        service.characterLoaded(e.session());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onStatus(PlayerResourcePackStatusEvent e) {
        service.status(e.getPlayer(), e.getID(), e.getStatus());
    }
}
