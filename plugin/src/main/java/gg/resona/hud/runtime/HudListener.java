package gg.resona.hud.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** Player lifecycle for the HUD: join/quit, character switches, respawns, resource pack status, vanilla XP. */
public final class HudListener implements Listener {

    private final ResonaPlugin plugin;
    private final HudRuntime runtime;

    public HudListener(ResonaPlugin plugin, HudRuntime runtime) {
        this.plugin = plugin;
        this.runtime = runtime;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        runtime.join(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        runtime.quit(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        runtime.join(p);
        runtime.characterChanged(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterUnload(CharacterUnloadEvent e) {
        if (e.reason() == CharacterUnloadEvent.Reason.SWITCH) runtime.characterChanged(e.session().player());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        // the client rebuilds its HUD after the respawn packet: resend everything a tick later
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) runtime.reshow(p);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent e) {
        runtime.reshow(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPack(PlayerResourcePackStatusEvent e) {
        PlayerHud.PackState state = switch (e.getStatus()) {
            case SUCCESSFULLY_LOADED -> PlayerHud.PackState.LOADED;
            case DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED -> PlayerHud.PackState.FAILED;
            default -> null;
        };
        if (state != null) runtime.packStatus(e.getPlayer(), state);
    }

    /** The vanilla XP bar shows the RPG level: vanilla experience (orbs, smelting) is not collected. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onExp(PlayerExpChangeEvent e) {
        if (runtime.config().xpBar) e.setAmount(0);
    }
}
