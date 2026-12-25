package gg.resona.client;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.menu.SkillMenu;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.hud.HudService;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.MarkerView;
import gg.resona.hud.dialogue.HudDialogues;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.MainMenuService;
import gg.resona.zone.map.WorldMapService;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server half of the optional client mod (client-mod/, docs/modules/client.md): direct skill keys, keys that open
 * screens, and the icons of the minimap. Every request goes through the same checks as the vanilla input, so the mod
 * can do nothing a player without it cannot.
 */
public final class ClientModule implements RpgModule, Listener, PluginMessageListener {

    private static final int MAP_TICKS = 10, PLACES_EVERY = 4;
    /** Messages a client may send per second; a held-down key repeats well below this. */
    private static final int RATE = 30;
    private static final int RANGE = 260;

    private static final class Link {
        long window;
        int used;
        byte[] lastMap;
        int beat;
        List<ClientProtocol.Dot> places = List.of();
    }

    private final Map<UUID, Link> links = new HashMap<>();
    private ResonaPlugin plugin;
    private BukkitTask task;

    @Override
    public String id() {
        return "client";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, ClientProtocol.CHANNEL, this);
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, ClientProtocol.CHANNEL);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::sendMaps, MAP_TICKS, MAP_TICKS);
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (task != null) task.cancel();
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, ClientProtocol.CHANNEL);
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, ClientProtocol.CHANNEL);
        links.clear();
        ClientLinks.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        links.remove(e.getPlayer().getUniqueId());
        ClientLinks.remove(e.getPlayer().getUniqueId());
    }

    @Override
    public void onPluginMessageReceived(String channel, Player p, byte[] data) {
        if (!channel.equals(ClientProtocol.CHANNEL)) return;
        Link link = links.computeIfAbsent(p.getUniqueId(), k -> new Link());
        long second = System.currentTimeMillis() / 1000;
        if (link.window != second) {
            link.window = second;
            link.used = 0;
        }
        if (++link.used > RATE) return;
        switch (ClientProtocol.read(data)) {
            case null -> {
            }
            case ClientProtocol.Hello h -> {
                if (h.version() != ClientProtocol.VERSION) return; // an older mod stays unlinked: plain vanilla play
                ClientLinks.put(p.getUniqueId(), h.keys());
                link.lastMap = null;
                p.sendPluginMessage(plugin, ClientProtocol.CHANNEL, ClientProtocol.welcome());
            }
            case ClientProtocol.Open o -> open(p, o.target());
            case ClientProtocol.Cast c -> cast(p, c.slot());
            case ClientProtocol.Assign a -> {
                if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof SkillMenu m) m.assign(a.topSlot(), a.barSlot());
            }
        }
    }

    private PlayerSession playing(Player p) {
        if (!ClientLinks.linked(p.getUniqueId())) return null;
        PlayerSession s = plugin.sessions().active(p);
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        // a cutscene or a character screen hides the HUD and takes no input
        return s == null || !s.hasCharacter() || s.isLoading() || p.isDead() || hud != null && !hud.showing(p)
                || HudDialogues.talking(p) ? null : s;
    }

    private void open(Player p, ClientProtocol.Target target) {
        if (playing(p) == null) return;
        switch (target) {
            case MAP -> ActionRegistry.of(plugin.services()).run(p, "map");
            case JOURNAL -> ActionRegistry.of(plugin.services()).run(p, "journal");
            case SKILLS -> plugin.services().find(SkillService.class).ifPresent(s -> s.openSkillMenu(p, null));
            case HUB -> plugin.services().find(MainMenuService.class).ifPresent(m -> m.openHub(p));
        }
    }

    /** A skill key without the stance: the same cast as a stance number key, with a class weapon in the hand. */
    private void cast(Player p, int slot) {
        PlayerSession s = playing(p);
        SkillService skills = plugin.services().find(SkillService.class).orElse(null);
        ClassService classes = plugin.services().find(ClassService.class).orElse(null);
        if (s == null || skills == null || classes == null || p.getGameMode() == GameMode.SPECTATOR) return;
        if (classes.heldFamily(s) == null) return;
        skills.engine().state(s).markActivity();
        skills.cast(s, slot);
    }

    // ------------------------------------------------------------------ minimap

    private void sendMaps() {
        for (Map.Entry<UUID, Link> e : links.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || !ClientLinks.linked(e.getKey())) continue;
            Link link = e.getValue();
            byte[] now = map(p, link);
            if (Arrays.equals(now, link.lastMap)) continue;
            link.lastMap = now;
            p.sendPluginMessage(plugin, ClientProtocol.CHANNEL, now);
        }
    }

    private byte[] map(Player p, Link link) {
        PlayerSession s = plugin.sessions().active(p);
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        if (s == null || !s.hasCharacter() || s.isLoading() || hud == null || !hud.showing(p)) {
            return ClientProtocol.map(false, false, List.of());
        }
        if (link.beat++ % PLACES_EVERY == 0) {
            List<ClientProtocol.Dot> places = new ArrayList<>();
            plugin.services().find(WorldMapService.class).ifPresent(m -> m.nearby(p, s, RANGE, (icon, at) ->
                    places.add(new ClientProtocol.Dot(icon, at.getBlockX(), at.getBlockZ(), null))));
            link.places = places;
        }
        List<ClientProtocol.Dot> dots = new ArrayList<>(link.places);
        for (MarkerView m : hud.markerViews(p)) {
            Location at = m.location();
            if (at.getWorld() != p.getWorld()) continue;
            // the icons sit in the mod jar and released mods have none for a world boss
            MarkerKind kind = m.kind() == MarkerKind.WORLD_BOSS ? MarkerKind.DANGER : m.kind();
            dots.add(new ClientProtocol.Dot("marker_" + kind.id(), at.getBlockX(), at.getBlockZ(), m.entity()));
        }
        boolean armed = plugin.services().find(ClassService.class).map(c -> c.heldFamily(s) != null).orElse(false);
        return ClientProtocol.map(true, armed, dots);
    }
}
