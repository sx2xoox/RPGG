package gg.resona.profession.gather;

import gg.resona.ResonaPlugin;
import gg.resona.profession.ContentView;
import gg.resona.profession.model.NodeDef;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * Finds promoted nodes in loaded chunks: snapshots are captured on the main thread (a few per tick), scanned on one
 * background thread, and the result is applied on the main thread. Results of an older content generation or of a
 * chunk that unloaded meanwhile are dropped.
 */
public final class ChunkScanner {

    private final ResonaPlugin plugin;
    private final ZoneService zones;
    private final NodeIndex index;
    private final Supplier<ContentView> view;
    private final IntSupplier band;
    private final IntSupplier perTick;
    private final BiConsumer<World, NodeIndex.ChunkKey> onReady;
    private final Set<NodeIndex.ChunkKey> pending = new LinkedHashSet<>();
    private final Set<NodeIndex.ChunkKey> inFlight = new java.util.HashSet<>();
    /** Requested again while a scan was running: scanned once more when it lands. */
    private final Set<NodeIndex.ChunkKey> again = new java.util.HashSet<>();
    private final ExecutorService worker;
    private BukkitTask task;

    public ChunkScanner(ResonaPlugin plugin, ZoneService zones, NodeIndex index, Supplier<ContentView> view, IntSupplier band,
                        IntSupplier perTick, BiConsumer<World, NodeIndex.ChunkKey> onReady) {
        this.plugin = plugin;
        this.zones = zones;
        this.index = index;
        this.view = view;
        this.band = band;
        this.perTick = perTick;
        this.onReady = onReady;
        this.worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Resona-ProfessionScan");
            t.setDaemon(true);
            return t;
        });
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::drain, 1L, 1L);
    }

    public void stop() {
        if (task != null) task.cancel();
        pending.clear();
        again.clear();
        worker.shutdownNow();
        try {
            worker.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Queues a chunk of an RPG world (no-op elsewhere or without promoted node content). */
    public void request(World world, int cx, int cz) {
        if (!zones.isRpgWorld(world) || !view.get().anyIndexed()) return;
        pending.add(new NodeIndex.ChunkKey(world.getUID(), cx, cz));
    }

    public void forget(NodeIndex.ChunkKey key) {
        pending.remove(key);
    }

    /** Drops the index and queues every loaded chunk of the RPG worlds. */
    public void rescanAll() {
        index.clear();
        pending.clear();
        again.addAll(inFlight);
        for (World w : Bukkit.getWorlds()) {
            if (!zones.isRpgWorld(w)) continue;
            for (Chunk c : w.getLoadedChunks()) request(w, c.getX(), c.getZ());
        }
    }

    public int pendingCount() {
        return pending.size() + inFlight.size();
    }

    private void drain() {
        if (pending.isEmpty()) return;
        int budget = perTick.getAsInt();
        ContentView v = view.get();
        Iterator<NodeIndex.ChunkKey> it = pending.iterator();
        while (it.hasNext() && budget > 0) {
            NodeIndex.ChunkKey key = it.next();
            it.remove();
            World w = Bukkit.getWorld(key.world());
            if (w == null || !w.isChunkLoaded(key.x(), key.z())) continue;
            if (inFlight.contains(key)) {
                again.add(key);
                continue;
            }
            budget--;
            ChunkSnapshot snap = w.getChunkAt(key.x(), key.z()).getChunkSnapshot(true, false, false);
            inFlight.add(key);
            int minY = w.getMinHeight(), maxY = w.getMaxHeight();
            long salt = salt(w);
            int b = band.getAsInt();
            worker.execute(() -> {
                Map<Integer, NodeDef> found;
                try {
                    found = scan(snap, w, v, salt, minY, maxY, b);
                } catch (RuntimeException e) {
                    plugin.getLogger().log(Level.WARNING, "Profession node scan failed for chunk " + key, e);
                    found = Map.of();
                }
                Map<Integer, NodeDef> result = found;
                if (!plugin.isEnabled()) return;
                try {
                    Bukkit.getScheduler().runTask(plugin, () -> apply(w, key, result, v.generation()));
                } catch (org.bukkit.plugin.IllegalPluginAccessException ignored) {
                    // the plugin is disabling; the index is discarded anyway
                }
            });
        }
    }

    private void apply(World w, NodeIndex.ChunkKey key, Map<Integer, NodeDef> nodes, int generation) {
        inFlight.remove(key);
        if (generation != view.get().generation() || again.remove(key)) {
            if (w.isChunkLoaded(key.x(), key.z())) request(w, key.x(), key.z());
            return;
        }
        if (!w.isChunkLoaded(key.x(), key.z())) return;
        index.put(key, nodes, generation);
        onReady.accept(w, key);
    }

    private Map<Integer, NodeDef> scan(ChunkSnapshot snap, World w, ContentView v, long salt, int minY, int maxY, int band) {
        Map<Integer, NodeDef> out = new HashMap<>();
        int bx = snap.getX() << 4, bz = snap.getZ() << 4;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int top = Math.min(maxY - 1, snap.getHighestBlockYAt(lx, lz));
                int bottom = Math.max(minY, top - band);
                for (int y = top; y >= bottom; y--) {
                    Material m = snap.getBlockType(lx, y, lz);
                    if (!v.indexed(m)) continue;
                    int wx = bx + lx, wz = bz + lz;
                    ZoneDef zone = zones.zoneAt(w, wx + 0.5, y, wz + 0.5);
                    if (zone == null) continue;
                    List<NodeDef> cands = v.candidates(zone.id(), m);
                    if (cands.isEmpty()) continue;
                    final int fx = lx, fy = y, fz = lz;
                    NodeDef def = NodeSelector.select(cands, salt, wx, y, wz, (dx, dy, dz) -> {
                        int nx = fx + dx, ny = fy + dy, nz = fz + dz;
                        if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || ny < minY || ny >= maxY) return null;
                        return snap.getBlockType(nx, ny, nz).isOccluding();
                    });
                    if (def != null && (def.promoted() || def.sparkle())) out.put(NodeIndex.pack(wx, y, wz), def);
                }
            }
        }
        return out;
    }

    /** Per-world salt of the node hash: node layouts differ between worlds but never between restarts. */
    public static long salt(World w) {
        return w.getSeed() ^ 0x5245534F4E41L;
    }
}
