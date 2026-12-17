package gg.resona.quest.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.api.PartyHook;
import gg.resona.quest.logic.PartyShare;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Feeds the engine: every {@link RpgActivityEvent} (the only source of objective progress), kill sharing within a
 * party, character loads, level-ups and a periodic scan for what no event reports (items leaving the inventory,
 * standing inside a zone when a reach objective starts, board resets).
 */
public final class QuestListener implements Listener {

    private static final long BOARD_CHECK_MS = 60_000;

    private final ResonaPlugin plugin;
    private final QuestEngine engine;
    private final QuestPresenter presenter;
    private final List<PartyShare.Credit> kills = new ArrayList<>();
    private final Map<String, Map<String, String>> killContext = new HashMap<>();
    private boolean flushQueued;
    private BukkitTask scan;
    private long lastBoardCheck;

    public QuestListener(ResonaPlugin plugin, QuestEngine engine, QuestPresenter presenter) {
        this.plugin = plugin;
        this.engine = engine;
        this.presenter = presenter;
    }

    public void start() {
        if (scan != null) scan.cancel();
        int every = engine.config().scanTicks();
        scan = plugin.getServer().getScheduler().runTaskTimer(plugin, this::scan, every, every);
    }

    public void stop() {
        if (scan != null) scan.cancel();
        scan = null;
        kills.clear();
        killContext.clear();
    }

    // ------------------------------------------------------------------ activities

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        Player p = e.player();
        if (p == null || !p.isOnline()) return;
        try {
            engine.activity(p, e.activity(), e.key(), e.amount(), e.context(), false);
            if (e.activity() == Activity.KILL) queueShare(p, e);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "[quest] activity " + e.activity() + " " + e.key() + " failed", ex);
        }
    }

    private void queueShare(Player p, RpgActivityEvent e) {
        PartyHook hook = engine.party();
        if (hook == null || !engine.config().partyShare()) return;
        kills.add(new PartyShare.Credit(p.getUniqueId(), e.key(), (int) Math.clamp(e.amount(), 1, 1000)));
        killContext.putIfAbsent(e.key(), e.context());
        if (flushQueued) return;
        flushQueued = true;
        plugin.getServer().getScheduler().runTask(plugin, this::flushShares);
    }

    private void flushShares() {
        flushQueued = false;
        if (kills.isEmpty()) return;
        List<PartyShare.Credit> batch = List.copyOf(kills);
        Map<String, Map<String, String>> ctx = Map.copyOf(killContext);
        kills.clear();
        killContext.clear();
        PartyHook hook = engine.party();
        if (hook == null) return;
        Map<UUID, Map<String, Integer>> shares = PartyShare.shares(batch, id -> nearby(hook, id));
        for (Map.Entry<UUID, Map<String, Integer>> e : shares.entrySet()) {
            Player m = plugin.getServer().getPlayer(e.getKey());
            if (m == null) continue;
            for (Map.Entry<String, Integer> k : e.getValue().entrySet()) {
                try {
                    engine.activity(m, Activity.KILL, k.getKey(), k.getValue(), ctx.getOrDefault(k.getKey(), Map.of()), true);
                } catch (RuntimeException ex) {
                    plugin.getLogger().log(Level.SEVERE, "[quest] shared kill failed", ex);
                }
            }
        }
    }

    private Collection<UUID> nearby(PartyHook hook, UUID source) {
        Player p = plugin.getServer().getPlayer(source);
        if (p == null) return List.of();
        Collection<Player> members;
        try {
            members = hook.members(p);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "[quest] party hook failed", ex);
            return List.of();
        }
        if (members == null || members.isEmpty()) return List.of();
        double r = engine.config().partyRadius();
        Location at = p.getLocation();
        List<UUID> out = new ArrayList<>();
        for (Player m : members) {
            if (m == null || m.equals(p) || !m.isOnline() || m.getWorld() != p.getWorld()) continue;
            if (m.getLocation().distanceSquared(at) > r * r) continue;
            if (engine.session(m) == null) continue;
            out.add(m.getUniqueId());
        }
        return out;
    }

    // ------------------------------------------------------------------ characters

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        PlayerSession s = e.session();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!s.isOnline() || !s.hasCharacter()) return;
            try {
                engine.refreshBoards(s);
                engine.flushPending(s);
                engine.autoAccept(s);
                engine.recount(s);
                engine.tickTimers(s, System.currentTimeMillis());
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "[quest] character load handling failed", ex);
            }
            // the HUD clears tracker and markers on a character change; draw ours after it
            presenter.redraw(s);
        }, 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevelUp(LevelUpEvent e) {
        PlayerSession s = e.session();
        if (s == null || !s.hasCharacter()) return;
        engine.autoAccept(s);
        engine.changed(s);
    }

    // ------------------------------------------------------------------ periodic

    private void scan() {
        long now = System.currentTimeMillis();
        boolean boards = now - lastBoardCheck >= BOARD_CHECK_MS;
        if (boards) lastBoardCheck = now;
        for (PlayerSession s : plugin.sessions().all()) {
            if (!s.isOnline() || !s.hasCharacter() || s.isLoading()) continue;
            try {
                if (boards) engine.refreshBoards(s);
                if (engine.needsScan(s)) engine.recount(s);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "[quest] scan failed for " + s.player().getName(), ex);
            }
        }
    }
}
