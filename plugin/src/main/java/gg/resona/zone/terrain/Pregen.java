package gg.resona.zone.terrain;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongPredicate;

/**
 * Chunk pre-generation (docs/WORLD.md §10): asks Paper for chunks asynchronously in region-file order, keeping a few
 * dozen requests in flight and adapting to the tick time (fewer requests when MSPT rises). Generated chunks are
 * skipped, so a job is idempotent and can be resumed after a restart from the saved cursor
 * ({@code plugins/Resona/terrain/pregen.yml}). Main thread work per tick: issuing requests only (≤ 2 ms).
 */
final class Pregen {

    private final Plugin plugin;
    private final World world;
    private final ResonaChunkGenerator gen;
    private final File file;

    private String spec;
    private long[] chunks;
    private int cursor;
    private final AtomicInteger inflight = new AtomicInteger();
    private final AtomicInteger done = new AtomicInteger();
    private int skipped;
    private int limit = 16;
    private int maxInflight;
    private boolean paused;
    private BukkitTask task;
    private long startNanos, lastReport, lastSave;
    private int doneAtStart;
    private UUID reporter;

    /** Turns a job spec (e.g. "land", "region rustwood", "radius 300 0 0") into chunk keys, deterministically. */
    interface Planner {
        long[] plan(String spec);
    }

    private final Planner planner;

    Pregen(Plugin plugin, World world, ResonaChunkGenerator gen, int maxInflight, Planner planner) {
        this.planner = planner;
        this.plugin = plugin;
        this.world = world;
        this.gen = gen;
        this.maxInflight = Math.max(4, maxInflight);
        this.file = new File(plugin.getDataFolder(), "terrain/pregen.yml");
    }

    boolean running() {
        return task != null;
    }

    /** Order chunk keys in region-file order (32×32 chunk tiles, rows inside each tile). */
    static long[] regionOrder(int cx0, int cz0, int cx1, int cz1, LongPredicate filter) {
        int n = 0;
        long[] buf = new long[(cx1 - cx0 + 1) * (cz1 - cz0 + 1)];
        for (int rz = Math.floorDiv(cz0, 32); rz <= Math.floorDiv(cz1, 32); rz++) {
            for (int rx = Math.floorDiv(cx0, 32); rx <= Math.floorDiv(cx1, 32); rx++) {
                for (int z = Math.max(cz0, rz * 32); z <= Math.min(cz1, rz * 32 + 31); z++) {
                    for (int x = Math.max(cx0, rx * 32); x <= Math.min(cx1, rx * 32 + 31); x++) {
                        long k = pack(x, z);
                        if (filter.test(k)) buf[n++] = k;
                    }
                }
            }
        }
        return Arrays.copyOf(buf, n);
    }

    /** Starts (replacing any current job) the job described by {@code spec}. */
    void start(String spec, CommandSender by) {
        // planning a region job tests every chunk of the bounds against the raster (tens of millions of lookups) — that
        // stalled the main thread past the 10 s watchdog, so plan off-thread (the planner reads only immutable data)
        stop(false);
        msg(by, "pregen " + spec + ": planning…");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            long[] planned = planner.plan(spec);
            Bukkit.getScheduler().runTask(plugin, () -> begin(spec, planned, by));
        });
    }

    private void begin(String spec, long[] planned, CommandSender by) {
        stop(false);
        this.chunks = planned;
        this.spec = spec;
        this.cursor = 0;
        this.done.set(0);
        this.skipped = 0;
        this.paused = false;
        this.reporter = by instanceof Player p ? p.getUniqueId() : null;
        save();
        run();
        msg(by, "pregen " + spec + ": " + chunks.length + " chunks queued");
    }

    /** Resumes the saved job (after pause or restart). */
    boolean resume(CommandSender by) {
        if (task != null) {
            paused = false;
            return true;
        }
        if (chunks == null && !load()) return false;
        paused = false;
        reporter = by instanceof Player p ? p.getUniqueId() : null;
        run();
        return true;
    }

    void pause() {
        paused = true;
        save();
    }

    void cancel() {
        stop(true);
    }

    private void stop(boolean forget) {
        if (task != null) task.cancel();
        task = null;
        if (forget) {
            chunks = null;
            spec = null;
            file.delete();
        } else if (chunks != null) save();
    }

    private void run() {
        startNanos = System.nanoTime();
        doneAtStart = done.get();
        lastReport = lastSave = System.currentTimeMillis();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        if (now - lastSave > 10_000) {
            lastSave = now;
            save();
        }
        if (now - lastReport > 5_000) {
            lastReport = now;
            report();
        }
        if (paused) return;
        // adapt to the server: MSPT > 45 → back off, < 30 → allow more
        double mspt = Bukkit.getAverageTickTime();
        if (mspt > 45) limit = Math.max(2, limit - 4);
        else if (mspt < 30) limit = Math.min(maxInflight, limit + 1);
        long budget = System.nanoTime() + 2_000_000;
        while (cursor < chunks.length && inflight.get() < limit && System.nanoTime() < budget) {
            long k = chunks[cursor++];
            int x = (int) (k >> 32), z = (int) k;
            if (world.isChunkGenerated(x, z)) {
                skipped++;
                done.incrementAndGet();
                continue;
            }
            inflight.incrementAndGet();
            world.getChunkAtAsync(x, z, true).whenComplete((c, e) -> {
                inflight.decrementAndGet();
                done.incrementAndGet();
            });
        }
        if (cursor >= chunks.length && inflight.get() == 0) {
            report();
            plugin.getLogger().info("[terrain] pregen " + spec + " finished: " + chunks.length + " chunks (" + skipped + " already generated)");
            Player p = reporter == null ? null : Bukkit.getPlayer(reporter);
            if (p != null) p.sendMessage(Component.text("[RESONA] pregen " + spec + " 완료: " + chunks.length + " 청크"));
            stop(true);
        }
    }

    String status() {
        if (chunks == null && !file.isFile()) return "pregen: idle";
        if (chunks == null) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
            return "pregen: saved job '" + y.getString("spec") + "' at " + y.getInt("cursor") + "/" + y.getInt("total")
                    + " — /rpgworld pregen resume";
        }
        int d = done.get();
        double secs = Math.max(0.001, (System.nanoTime() - startNanos) / 1e9);
        double rate = (d - doneAtStart) / secs;
        int left = chunks.length - d;
        return String.format("pregen %s%s: %d/%d (%.1f%%), %.0f chunks/s, in flight %d/%d, ETA %s, terrain %.2f ms/chunk, MSPT %.1f",
                spec, paused ? " [paused]" : "", d, chunks.length, 100.0 * d / Math.max(1, chunks.length), rate, inflight.get(), limit,
                rate > 0 ? eta(left / rate) : "-", gen.meanChunkMillis(), Bukkit.getAverageTickTime());
    }

    private void report() {
        String s = status();
        plugin.getLogger().info("[terrain] " + s);
        Player p = reporter == null ? null : Bukkit.getPlayer(reporter);
        if (p != null) p.sendActionBar(Component.text(s));
    }

    private static String eta(double s) {
        int t = (int) s;
        return t >= 3600 ? (t / 3600) + "h" + (t % 3600 / 60) + "m" : t >= 60 ? (t / 60) + "m" + (t % 60) + "s" : t + "s";
    }

    private void save() {
        if (chunks == null) return;
        YamlConfiguration y = new YamlConfiguration();
        y.set("spec", spec);
        y.set("world", world.getName());
        y.set("total", chunks.length);
        // resume a little before the cursor: requests in flight at shutdown are re-checked (generated ones are skipped)
        y.set("cursor", Math.max(0, cursor - limit));
        try {
            file.getParentFile().mkdirs();
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("[terrain] could not save pregen cursor: " + e.getMessage());
        }
    }

    private boolean load() {
        if (!file.isFile()) return false;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        if (!world.getName().equals(y.getString("world")) || y.getString("spec") == null) return false;
        spec = y.getString("spec");
        chunks = planner.plan(spec);
        cursor = Math.min(chunks.length, y.getInt("cursor"));
        done.set(cursor);
        skipped = 0;
        return true;
    }

    static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private static void msg(CommandSender s, String m) {
        if (s != null) s.sendMessage(Component.text("[RESONA] " + m));
    }
}
