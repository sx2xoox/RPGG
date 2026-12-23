package gg.resona.ui.join;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import gg.resona.ResonaPlugin;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.economy.MailService;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.season.SeasonService;
import gg.resona.quest.QuestService;
import gg.resona.ui.MainMenuService;
import gg.resona.ui.UiConfig;
import gg.resona.ui.data.UiPresence;
import gg.resona.ui.data.UiSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Join experience: join/quit lines (each viewer can mute them), the returning-player welcome panel on the first
 * character load of a login (time away, daily bounty reset, next reset, optionally unread mail), presence tracking
 * ({@code ui.presence}) and the server-list MOTD. The MOTD is rebuilt on the main thread every few seconds; the ping
 * event (which may run off the main thread) only reads the cached component.
 */
public final class JoinService implements Listener {

    private static final long MOTD_REFRESH_TICKS = 100L;

    private final ResonaPlugin plugin;
    private final MainMenuService menu;
    private UiConfig config;
    private ResetClock reset = ResetClock.DEFAULT;
    /** lastSeen before this login (0 = first visit), captured once per login. */
    private final Map<UUID, Long> previousSeen = new HashMap<>();
    private final Set<UUID> welcomed = new HashSet<>();
    private volatile Component motd;
    private BukkitTask motdTask;

    public JoinService(ResonaPlugin plugin, MainMenuService menu, UiConfig config) {
        this.plugin = plugin;
        this.menu = menu;
        this.config = config;
    }

    public void start() {
        loadResetClock();
        rebuildMotd();
        if (motdTask != null) motdTask.cancel();
        motdTask = Bukkit.getScheduler().runTaskTimer(plugin, this::rebuildMotd, MOTD_REFRESH_TICKS, MOTD_REFRESH_TICKS);
        for (Player p : Bukkit.getOnlinePlayers()) {
            // After /reload-style restarts: treat online players as already welcomed.
            capture(p);
            welcomed.add(p.getUniqueId());
        }
    }

    public void stop() {
        if (motdTask != null) motdTask.cancel();
        motdTask = null;
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) touch(p, now);
    }

    public void reload(UiConfig config) {
        this.config = config;
        loadResetClock();
        rebuildMotd();
    }

    private void loadResetClock() {
        var q = plugin.moduleConfig("quest");
        reset = ResetClock.parse(q.getString("reset.zone", "Asia/Seoul"), q.getString("reset.time", "06:00"));
    }

    // ------------------------------------------------------------------ presence

    /** Captures the previous lastSeen once per login and stamps now. Returns the previous value (0 = never). */
    private long capture(Player p) {
        Long prev = previousSeen.get(p.getUniqueId());
        if (prev != null) return prev;
        PlayerSession s = plugin.sessions().get(p);
        if (s == null) return 0;
        UiPresence presence = s.account().data().get(MainMenuService.PRESENCE);
        long before = presence.lastSeen;
        previousSeen.put(p.getUniqueId(), before);
        touch(p, System.currentTimeMillis());
        return before;
    }

    private void touch(Player p, long now) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null) return;
        UiPresence presence = s.account().data().get(MainMenuService.PRESENCE);
        presence.lastSeen = now;
        s.account().data().set(MainMenuService.PRESENCE, presence);
    }

    // ------------------------------------------------------------------ join / quit

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        long before = capture(p);
        if (!config.joinBroadcast()) return;
        e.joinMessage(null);
        Component line = Messages.get(before == 0 ? "ui.join.first" : "ui.join.joined", Text.ph("name", p.getName()));
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer == p || menu.settings(viewer).joinNotices) viewer.sendMessage(line);
        }
        Bukkit.getConsoleSender().sendMessage(line);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        touch(p, System.currentTimeMillis());
        previousSeen.remove(p.getUniqueId());
        welcomed.remove(p.getUniqueId());
        if (!config.joinBroadcast()) return;
        e.quitMessage(null);
        Component line = Messages.get("ui.join.left", Text.ph("name", p.getName()));
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer != p && menu.settings(viewer).joinNotices) viewer.sendMessage(line);
        }
        Bukkit.getConsoleSender().sendMessage(line);
    }

    // ------------------------------------------------------------------ welcome panel

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        long before = capture(p);
        if (!welcomed.add(p.getUniqueId())) return;
        if (!config.welcome() || before <= 0 || e.firstTime()) return;
        UiSettings settings = menu.settings(p);
        if (!settings.welcome) return;
        long characterId = e.session().character().id();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            PlayerSession s = plugin.sessions().active(p);
            if (s == null || !p.isOnline() || s.character().id() != characterId) return;
            if (config.welcomeMail() && plugin.services().find(MailService.class).isPresent()) {
                plugin.services().get(MailService.class).unread(s.account().uuid(), n -> {
                    if (p.isOnline()) sendWelcome(p, before, n == null ? 0 : n);
                });
            } else {
                sendWelcome(p, before, -1);
            }
        }, config.welcomeDelayTicks());
    }

    /** Builds the welcome panel lines (mail = -1: omit the mail line). */
    List<Component> welcomeLines(Player p, long before, int mail) {
        long now = System.currentTimeMillis();
        List<Component> out = new ArrayList<>();
        out.add(Messages.get("ui.join.welcome.rule"));
        out.add(Messages.get("ui.join.welcome.title", Text.ph("name", p.getName())));
        Ago ago = Ago.of(now - before);
        out.add(Messages.get("ui.join.welcome.last_seen",
                Text.ph("ago", Messages.get("ui.join.ago." + ago.unit(), Text.ph("count", ago.count())))));
        if (plugin.services().find(QuestService.class).isPresent()) {
            long next = Math.max(0, (reset.nextReset(now) - now) / 1000L);
            String nextText = Formats.duration(next < 60 ? next : next - next % 60);
            if (reset.resetSince(before, now)) {
                out.add(Messages.get("ui.join.welcome.bounty_new", Text.ph("next", nextText)));
            } else {
                out.add(Messages.get("ui.join.welcome.bounty_next", Text.ph("next", nextText)));
            }
        }
        if (mail > 0) out.add(Messages.get("ui.join.welcome.mail", Text.ph("count", mail)));
        plugin.services().find(SeasonService.class).map(SeasonService::active).ifPresent(season ->
                out.add(Messages.get("ui.join.welcome.season", Text.ph("season", season.name()))));
        out.add(Messages.get(gg.resona.client.ClientLinks.linked(p.getUniqueId()) ? "ui.join.welcome.menu_mod" : "ui.join.welcome.menu"));
        out.add(Messages.get("ui.join.welcome.rule"));
        return out;
    }

    private void sendWelcome(Player p, long before, int mail) {
        for (Component c : welcomeLines(p, before, mail)) p.sendMessage(c);
    }

    // ------------------------------------------------------------------ MOTD

    private void rebuildMotd() {
        if (!config.motdEnabled()) {
            motd = null;
            return;
        }
        SeasonDef season = plugin.services().find(SeasonService.class).map(SeasonService::active).orElse(null);
        Component line1 = Messages.get("ui.motd.line1");
        Component line2 = season == null ? Messages.get("ui.motd.line2")
                : Messages.get("ui.motd.line2_season", Text.ph("season", season.name()));
        motd = Component.empty().append(line1).append(Component.newline()).append(line2);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPing(PaperServerListPingEvent e) {
        Component m = motd;
        if (m == null) return;
        e.motd(m);
        if (config.motdHidePlayers()) e.setHidePlayers(true);
    }
}
