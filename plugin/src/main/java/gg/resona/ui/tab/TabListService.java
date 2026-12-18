package gg.resona.ui.tab;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.perf.TaskTimings;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.UiConfig;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tab list: branded header, footer with player count / ping / zone, and list names "glyph name Lv.N" sorted by
 * level. Each player's header, footer and name are only re-sent when they changed. Main thread.
 */
public final class TabListService implements Listener {

    private record Sent(Component header, Component footer, Component name, int order) {
    }

    private final ResonaPlugin plugin;
    private UiConfig config;
    private final Map<UUID, Sent> sent = new HashMap<>();
    private BukkitTask task;

    public TabListService(ResonaPlugin plugin, UiConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void start() {
        stop();
        if (!config.tabEnabled()) return;
        task = Bukkit.getScheduler().runTaskTimer(plugin,
                TaskTimings.wrap("ui", "tab_list", 2_000, this::updateAll), 20L, config.tabIntervalTicks());
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }

    /** Applies a reloaded config: restarts the timer, clears everything when the tab list was turned off. */
    public void reload(UiConfig config) {
        boolean wasEnabled = this.config.tabEnabled();
        this.config = config;
        if (wasEnabled && !config.tabEnabled()) clearAll();
        sent.clear();
        start();
    }

    /** Resets names, headers and order to vanilla for everyone (module disable or tab list turned off). */
    public void clearAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
            p.playerListName(null);
            p.setPlayerListOrder(0);
        }
        sent.clear();
    }

    public void updateAll() {
        if (!config.tabEnabled()) return;
        int online = Bukkit.getOnlinePlayers().size();
        int max = Bukkit.getMaxPlayers();
        Component header = header();
        for (Player p : Bukkit.getOnlinePlayers()) update(p, header, online, max);
    }

    private void update(Player p, Component header, int online, int max) {
        PlayerSession s = plugin.sessions().get(p);
        Sent prev = sent.get(p.getUniqueId());
        Component footer = footer(p, online, max);
        Component name = config.tabNames() ? name(p, s) : null;
        int order = config.tabSort() ? TabFormat.order(s != null && s.hasCharacter(), s == null ? 0 : s.level(),
                s == null || !s.hasCharacter() ? 0 : s.character().paragon()) : 0;
        if (prev == null || !prev.header().equals(header) || !prev.footer().equals(footer)) {
            p.sendPlayerListHeaderAndFooter(header, footer);
        }
        if (prev == null || !java.util.Objects.equals(prev.name(), name)) p.playerListName(name);
        if (prev == null || prev.order() != order) p.setPlayerListOrder(order);
        sent.put(p.getUniqueId(), new Sent(header, footer, name, order));
    }

    private Component header() {
        String logo = config.tabLogoGlyph();
        Component top = logo != null && !logo.isEmpty() && Glyphs.has(logo)
                ? Glyphs.of(logo) : Messages.get("ui.tab.header_text");
        return Component.empty().append(Component.newline()).append(top).append(Component.newline())
                .append(Messages.get("ui.tab.tagline")).append(Component.newline());
    }

    private Component footer(Player p, int online, int max) {
        int ping = p.getPing();
        String palette = TabFormat.pingPalette(ping);
        Component pingText = Text.mm("<c:" + palette + ">" + Math.max(0, ping) + "ms</c:" + palette + ">");
        Component zone = plugin.services().find(ZoneService.class).map(z -> {
            ZoneDef def = z.currentZone(p);
            return def == null ? null : z.displayName(def);
        }).orElse(null);
        Component line = zone == null
                ? Messages.get("ui.tab.footer", Text.ph("online", online), Text.ph("max", max), Text.ph("ping", pingText))
                : Messages.get("ui.tab.footer_zone", Text.ph("online", online), Text.ph("max", max), Text.ph("ping", pingText),
                Text.ph("zone", zone));
        return Component.empty().append(Component.newline()).append(line).append(Component.newline());
    }

    private Component name(Player p, PlayerSession s) {
        if (s == null || !s.hasCharacter()) {
            return Messages.get("ui.tab.name_selecting", Text.ph("name", p.getName()));
        }
        String glyph = "";
        ClassDef def = plugin.services().find(ClassService.class).flatMap(c -> c.classOf(s)).orElse(null);
        if (def != null && Glyphs.has(def.inlineIcon())) glyph = "<glyph:" + def.inlineIcon() + "> ";
        int paragon = s.character().paragon();
        return paragon > 0
                ? Messages.get("ui.tab.name_paragon", Text.ph("glyph", Text.mm(glyph)), Text.ph("name", p.getName()),
                Text.ph("level", s.level()), Text.ph("paragon", paragon))
                : Messages.get("ui.tab.name", Text.ph("glyph", Text.mm(glyph)), Text.ph("name", p.getName()),
                Text.ph("level", s.level()));
    }

    // ------------------------------------------------------------------ events

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        sent.remove(e.getPlayer().getUniqueId());
        if (config.tabEnabled()) Bukkit.getScheduler().runTask(plugin, this::updateAll);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        sent.remove(e.getPlayer().getUniqueId());
        if (config.tabEnabled()) Bukkit.getScheduler().runTask(plugin, this::updateAll);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        // The login character load fires inside PlayerJoinEvent, before clients know the joining player's list
        // entry (they log "Ignoring player info update for unknown player"); onJoin schedules the first update for
        // the next tick instead. Later loads (character switch) refresh at once.
        if (p == null || !sent.containsKey(p.getUniqueId())) return;
        refresh(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(CharacterUnloadEvent e) {
        if (e.reason() == CharacterUnloadEvent.Reason.SWITCH) {
            Bukkit.getScheduler().runTask(plugin, () -> refresh(e.session().player()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevel(LevelUpEvent e) {
        refresh(e.session().player());
    }

    private void refresh(Player p) {
        if (!config.tabEnabled() || p == null || !p.isOnline()) return;
        update(p, header(), Bukkit.getOnlinePlayers().size(), Bukkit.getMaxPlayers());
    }
}
