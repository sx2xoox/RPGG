package gg.resona.npc.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.npc.NpcConfig;
import gg.resona.npc.hook.QuestMarker;
import gg.resona.npc.hook.QuestMarkerProvider;
import gg.resona.npc.logic.NpcGrid;
import gg.resona.profile.PlayerSession;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * Per-player quest markers ("!", "?", "…") above NPCs. Each NPC has at most one hidden display per marker state and
 * distance band (docs/modules/npc_presentation.md §4.4); each player is shown the one matching their quest state and
 * their name plate band (Player#showEntity), so hundreds of players share a handful of entities. A sweep once a second recomputes markers for NPCs within range of each player and only
 * sends show/hide when the state changed.
 */
public final class QuestMarkers {

    /** What a player is shown for one NPC (marker of {@code band}); {@code stale} = recompute on the next sweep. */
    private record Seen(QuestMarker marker, int band, int generation, boolean stale) {
        Seen markStale() {
            return new Seen(marker, band, generation, true);
        }
    }

    private final ResonaPlugin plugin;
    private final NpcRuntime runtime;
    private final Supplier<NpcConfig> config;
    private volatile QuestMarkerProvider provider;
    /** player → npc id → what the player is being shown. */
    private final Map<UUID, Map<String, Seen>> shown = new HashMap<>();
    private BukkitTask task;

    public QuestMarkers(ResonaPlugin plugin, NpcRuntime runtime, Supplier<NpcConfig> config) {
        this.plugin = plugin;
        this.runtime = runtime;
        this.config = config;
        runtime.bandListener(this::onBand);
    }

    public void provider(QuestMarkerProvider p) {
        this.provider = p;
        invalidateAll();
    }

    public QuestMarkerProvider provider() {
        return provider;
    }

    public void start() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::sweep, 40L, 20L);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        shown.clear();
    }

    /** Recomputes the player's markers on the next sweep (quest accepted, completed ...). */
    public void invalidate(Player p) {
        Map<String, Seen> m = shown.get(p.getUniqueId());
        if (m != null) m.replaceAll((k, v) -> v.markStale());
    }

    public void invalidateAll() {
        for (Map<String, Seen> m : shown.values()) m.replaceAll((k, v) -> v.markStale());
    }

    /** Character switch / quit: hide everything this player was shown and forget them. */
    public void forget(Player p) {
        Map<String, Seen> m = shown.remove(p.getUniqueId());
        if (m == null || !p.isOnline()) return;
        for (Map.Entry<String, Seen> e : m.entrySet()) {
            NpcHandle h = runtime.handle(e.getKey());
            if (h == null) continue;
            TextDisplay t = runtime.existingMarker(h, e.getValue().marker(), e.getValue().band());
            if (t != null) p.hideEntity(plugin, t);
        }
    }

    private void sweep() {
        QuestMarkerProvider prov = provider;
        if (prov == null) return;
        NpcConfig c = config.get();
        Set<NpcHandle> visible = new HashSet<>();
        for (PlayerSession s : plugin.sessions().all()) {
            if (!s.hasCharacter() || !s.isOnline()) continue;
            Player p = s.player();
            try {
                sweep(p, s, prov, c.markerRange(), visible);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "[npc] quest marker update failed for " + p.getName(), ex);
            }
        }
        if (c.markerBob() && !visible.isEmpty()) runtime.bob(visible);
    }

    private void sweep(Player p, PlayerSession s, QuestMarkerProvider prov, double range, Set<NpcHandle> visible) {
        Location l = p.getLocation();
        Map<String, Seen> mine = shown.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        for (NpcGrid.Entry<NpcHandle> e : runtime.grid().near(l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), range)) {
            NpcHandle h = e.value();
            if (!h.spawned()) continue;
            QuestMarker want = prov.marker(s, h.id());
            if (want == null) want = QuestMarker.NONE;
            int band = runtime.band(p, h);
            Seen was = mine.get(h.id());
            boolean sameEntities = was != null && was.generation() == h.generation;
            if (sameEntities && !was.stale() && was.marker() == want && was.band() == band) {
                if (want != QuestMarker.NONE && band >= 0) visible.add(h);
                continue;
            }
            if (sameEntities) hide(p, h, was);
            Seen now = new Seen(want, band, h.generation, false);
            if (show(p, h, now)) visible.add(h);
            mine.put(h.id(), now);
        }
    }

    /** The player moved to another distance band of an NPC: swap the marker display for that band's. */
    private void onBand(Player p, NpcHandle h, int from, int to) {
        Map<String, Seen> mine = shown.get(p.getUniqueId());
        Seen was = mine == null ? null : mine.get(h.id());
        if (was == null || was.generation() != h.generation || was.band() == to) return;
        hide(p, h, was);
        Seen now = new Seen(was.marker(), to, was.generation(), was.stale());
        show(p, h, now);
        mine.put(h.id(), now);
    }

    private void hide(Player p, NpcHandle h, Seen s) {
        if (s.marker() == QuestMarker.NONE || s.band() < 0) return;
        TextDisplay t = runtime.existingMarker(h, s.marker(), s.band());
        if (t != null) p.hideEntity(plugin, t);
    }

    private boolean show(Player p, NpcHandle h, Seen s) {
        if (s.marker() == QuestMarker.NONE || s.band() < 0) return false;
        TextDisplay t = runtime.marker(h, s.marker(), s.band());
        if (t == null) return false;
        p.showEntity(plugin, t);
        return true;
    }
}
