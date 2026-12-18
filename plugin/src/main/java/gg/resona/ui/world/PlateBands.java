package gg.resona.ui.world;

import gg.resona.ResonaPlugin;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Distance bands of world plates: every 10 ticks each player is shown, for every plate within reach, the plate built
 * for their distance band ({@code visibleByDefault = false}, {@code showEntity}); one display per band is shared by
 * every player in that band. Band edges have hysteresis so a player standing on an edge does not flicker
 * (docs/modules/npc_presentation.md §4.3, §8). Main thread only.
 */
public final class PlateBands implements Listener {

    /** Called when a player's band for an entry changes ({@code -1} = out of reach). */
    public interface BandListener {
        void changed(Player p, int from, int to);
    }

    /**
     * A banded plate set. {@code edges} has bands + 1 ascending distances: band i covers [edges[i], edges[i+1]).
     * {@code plates[i]} is shown in band i (null = nothing). A band beyond {@code plates.length} shows nothing but is
     * still reported to the listener (quest markers past the last plate band).
     */
    public static final class Entry {
        final String key;
        final double[] edges;
        final double hysteresis;
        final BandListener listener;
        Location at;
        WorldPlate[] plates;
        int generation;
        long cell;

        public Entry(String key, Location at, double[] edges, double hysteresis, WorldPlate[] plates, BandListener listener) {
            this.key = key;
            this.at = at.clone();
            this.edges = edges.clone();
            this.hysteresis = hysteresis;
            this.plates = plates.clone();
            this.listener = listener;
        }

        public String key() {
            return key;
        }

        double reach() {
            return edges[edges.length - 1] + hysteresis;
        }
    }

    private record Seen(int band, int generation) {
    }

    private static final int PERIOD = 10;

    private final ResonaPlugin plugin;
    private final Map<String, Entry> entries = new HashMap<>();
    /** world → chunk cell → entries. */
    private final Map<String, Map<Long, List<Entry>>> index = new HashMap<>();
    private final Map<UUID, Map<Entry, Seen>> seen = new HashMap<>();
    private double maxReach = 0;
    private BukkitTask task;

    private PlateBands(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    /** The plugin's shared instance (created and started on first use). */
    public static PlateBands shared(ResonaPlugin plugin) {
        PlateBands b = plugin.services().find(PlateBands.class).orElse(null);
        if (b != null) return b;
        b = new PlateBands(plugin);
        plugin.services().register(PlateBands.class, b);
        plugin.getServer().getPluginManager().registerEvents(b, plugin);
        b.task = plugin.getServer().getScheduler().runTaskTimer(plugin, b::tick, PERIOD, PERIOD);
        return b;
    }

    // ------------------------------------------------------------------ band arithmetic (pure)

    /**
     * Band of a distance. {@code current} (or -1) is kept while the distance stays within its band widened by
     * {@code hysteresis} on both sides; otherwise the band whose range holds the distance. -1 beyond the last edge.
     */
    public static int band(double d, double[] edges, int current, double hysteresis) {
        int n = edges.length - 1;
        if (current >= 0 && current < n) {
            double lo = current == 0 ? Double.NEGATIVE_INFINITY : edges[current] - hysteresis;
            double hi = edges[current + 1] + hysteresis;
            if (d >= lo && d < hi) return current;
        }
        for (int i = 0; i < n; i++) {
            if (d >= edges[i] && d < edges[i + 1]) return i;
        }
        if (d < edges[0]) return 0;
        // past the last edge: still inside its hysteresis if we were in the last band
        if (current == n - 1 && d < edges[n] + hysteresis) return current;
        return -1;
    }

    // ------------------------------------------------------------------ registry

    public void register(Entry e) {
        unregister(e.key);
        entries.put(e.key, e);
        indexAdd(e);
        maxReach = Math.max(maxReach, e.reach());
    }

    /** Removes an entry and hides its plates from everyone (the caller removes the entities). */
    public void unregister(String key) {
        Entry e = entries.remove(key);
        if (e == null) return;
        indexRemove(e);
        for (Map.Entry<UUID, Map<Entry, Seen>> pe : seen.entrySet()) {
            Seen s = pe.getValue().remove(e);
            if (s == null) continue;
            Player p = plugin.getServer().getPlayer(pe.getKey());
            if (p != null && s.band() >= 0) {
                hide(p, e, s.band());
                if (e.listener != null) e.listener.changed(p, s.band(), -1);
            }
        }
    }

    public boolean has(String key) {
        return entries.containsKey(key);
    }

    /** New plate entities for an entry: everyone in range is re-shown on the next pass. */
    public void replace(String key, WorldPlate[] plates) {
        Entry e = entries.get(key);
        if (e == null) return;
        e.plates = plates.clone();
        e.generation++;
    }

    public void move(String key, Location at) {
        Entry e = entries.get(key);
        if (e == null) return;
        indexRemove(e);
        e.at = at.clone();
        indexAdd(e);
    }

    /** The band the player is currently shown for an entry, or -1. */
    public int band(Player p, String key) {
        Entry e = entries.get(key);
        if (e == null) return -1;
        Map<Entry, Seen> m = seen.get(p.getUniqueId());
        Seen s = m == null ? null : m.get(e);
        return s == null ? -1 : s.band();
    }

    /** Recomputes one player right away (teleport, join). */
    public void refresh(Player p) {
        update(p);
    }

    private static long cell(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xffffffffL);
    }

    private void indexAdd(Entry e) {
        e.cell = cell(e.at.getBlockX() >> 4, e.at.getBlockZ() >> 4);
        index.computeIfAbsent(e.at.getWorld().getName(), k -> new HashMap<>()).computeIfAbsent(e.cell, k -> new ArrayList<>()).add(e);
    }

    private void indexRemove(Entry e) {
        Map<Long, List<Entry>> w = index.get(e.at.getWorld().getName());
        if (w == null) return;
        List<Entry> l = w.get(e.cell);
        if (l == null) return;
        l.remove(e);
        if (l.isEmpty()) w.remove(e.cell);
    }

    // ------------------------------------------------------------------ per player

    private void tick() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            try {
                update(p);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "[plates] band update failed for " + p.getName(), ex);
            }
        }
    }

    private void update(Player p) {
        Location l = p.getLocation();
        World w = l.getWorld();
        Map<Entry, Seen> mine = seen.computeIfAbsent(p.getUniqueId(), k -> new IdentityHashMap<>());
        Set<Entry> candidates = new HashSet<>(mine.keySet());
        Map<Long, List<Entry>> cells = index.get(w.getName());
        if (cells != null && !cells.isEmpty()) {
            int r = (int) Math.ceil(maxReach / 16.0);
            int cx = l.getBlockX() >> 4, cz = l.getBlockZ() >> 4;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    List<Entry> list = cells.get(cell(cx + dx, cz + dz));
                    if (list != null) candidates.addAll(list);
                }
            }
        }
        for (Entry e : candidates) {
            Seen was = mine.get(e);
            int cur = was == null ? -1 : was.band();
            int want = -1;
            if (e.at.getWorld() == w && entries.get(e.key) == e) {
                want = band(e.at.distance(l), e.edges, cur, e.hysteresis);
            }
            boolean sameGen = was != null && was.generation() == e.generation;
            if (want == cur && (sameGen || want < 0)) continue;
            if (cur >= 0 && sameGen) hide(p, e, cur);
            if (want >= 0) show(p, e, want);
            if (want < 0) mine.remove(e);
            else mine.put(e, new Seen(want, e.generation));
            if (want != cur && e.listener != null) e.listener.changed(p, cur, want);
        }
    }

    private void show(Player p, Entry e, int band) {
        WorldPlate wp = band < e.plates.length ? e.plates[band] : null;
        if (wp == null || !wp.valid()) return;
        p.showEntity(plugin, wp.back());
        p.showEntity(plugin, wp.front());
    }

    private void hide(Player p, Entry e, int band) {
        WorldPlate wp = band < e.plates.length ? e.plates[band] : null;
        if (wp == null) return;
        if (wp.back().isValid()) p.hideEntity(plugin, wp.back());
        if (wp.front().isValid()) p.hideEntity(plugin, wp.front());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        seen.remove(e.getPlayer().getUniqueId());
    }

    /** Plate displays are never saved; anything tagged that comes back with a chunk is a leftover. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) if (WorldPlate.isPlate(en)) en.remove();
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }
}
