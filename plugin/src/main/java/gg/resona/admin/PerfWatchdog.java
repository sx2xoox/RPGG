package gg.resona.admin;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import gg.resona.ResonaPlugin;
import gg.resona.core.debug.DebugFlags;
import gg.resona.core.perf.TaskTimings;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Performance watchdog. A daemon thread samples the main thread's stack every few milliseconds, but only while a
 * tick has already run longer than {@code sample-after-ms}; each sample is attributed to the RESONA module whose code
 * is on top of the stack ({@code gg.resona.<module>}, core packages count as {@code core}, anything else as
 * {@code server}). A tick longer than {@code tick-budget-ms} becomes a slow-tick record with that breakdown; records
 * are logged at most every {@code log-interval-seconds} together with tasks that exceeded their {@link TaskTimings}
 * budget. Subscribers of the {@code perf} debug flag get every slow tick in chat.
 */
public final class PerfWatchdog implements Listener {

    /** Packages of the plugin core (not modules). */
    private static final Set<String> CORE = Set.of("core", "profile", "stat", "data", "balance");

    /** One slow tick: number, duration and sample counts per module. */
    public record SlowTick(int tick, double millis, Map<String, Integer> samples, long at) {
        /** The module with the most samples, or "unknown" without samples. */
        public String top() {
            return samples.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("unknown");
        }
    }

    /** Watchdog settings ({@code modules/admin.yml} {@code watchdog.*}). */
    public record Settings(boolean enabled, double tickBudgetMs, int sampleAfterMs, int sampleIntervalMs,
                           int logIntervalSeconds, int startupGraceSeconds, int history) {
    }

    private final ResonaPlugin plugin;
    private volatile Settings settings;
    private final Thread mainThread;
    private volatile long tickStartNanos;
    private volatile boolean inTick;
    /** Bumped at every tick start and end so a sample taken across a tick boundary is dropped. */
    private volatile long generation;
    private final Map<String, Integer> current = new ConcurrentHashMap<>();
    private final Deque<SlowTick> recent = new ArrayDeque<>();
    private final Map<String, Integer> pendingByModule = new HashMap<>();
    private int pendingSlow;
    private double pendingWorst;
    private long lastLog;
    private final long startedAt = System.currentTimeMillis();
    private Thread sampler;
    private volatile boolean running;

    public PerfWatchdog(ResonaPlugin plugin, Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
        this.mainThread = Thread.currentThread();
    }

    public void settings(Settings s) {
        this.settings = s;
    }

    public Settings settings() {
        return settings;
    }

    public void start() {
        if (running) return;
        running = true;
        sampler = Thread.ofPlatform().daemon().name("resona-watchdog").unstarted(this::sampleLoop);
        sampler.start();
    }

    public void stop() {
        running = false;
        if (sampler != null) sampler.interrupt();
        sampler = null;
    }

    /** Recent slow ticks, newest first. Main thread. */
    public List<SlowTick> recent() {
        return List.copyOf(recent);
    }

    public void clear() {
        recent.clear();
        pendingByModule.clear();
        pendingSlow = 0;
        pendingWorst = 0;
    }

    // ------------------------------------------------------------------ attribution (pure)

    /** Module of a class name: the package segment after {@code gg.resona}; core packages map to "core". */
    public static String moduleOfClass(String className) {
        if (className == null || !className.startsWith("gg.resona.")) return null;
        String rest = className.substring("gg.resona.".length());
        int dot = rest.indexOf('.');
        if (dot < 0) return "core"; // gg.resona.ResonaPlugin, Modules
        String seg = rest.substring(0, dot);
        if (seg.equals("ui") && rest.startsWith("ui.menu.")) return "core"; // core menu framework
        return CORE.contains(seg) ? "core" : seg;
    }

    /**
     * Module responsible for a stack: the innermost frame of a RESONA module (shared core helpers such as text
     * formatting or stat recomputation are charged to the module that called them), else "core" when only core
     * code is on the stack, else "server" when no plugin code is.
     */
    public static String moduleOf(StackTraceElement[] stack) {
        boolean core = false;
        for (StackTraceElement e : stack) {
            String cls = e.getClassName();
            if (cls.startsWith("gg.resona.admin.PerfWatchdog") || cls.startsWith("gg.resona.core.perf.")) continue;
            String m = moduleOfClass(cls);
            if (m == null) continue;
            if (!m.equals("core")) return m;
            core = true;
        }
        return core ? "core" : "server";
    }

    // ------------------------------------------------------------------ sampling

    private void sampleLoop() {
        while (running) {
            Settings s = settings;
            try {
                Thread.sleep(Math.max(1, s.sampleIntervalMs()));
            } catch (InterruptedException e) {
                return;
            }
            long gen = generation;
            if (!s.enabled() || !inTick) continue;
            long elapsedMs = (System.nanoTime() - tickStartNanos) / 1_000_000L;
            if (elapsedMs < s.sampleAfterMs()) continue;
            StackTraceElement[] st = mainThread.getStackTrace();
            if (!inTick || generation != gen) continue;
            current.merge(moduleOf(st), 1, Integer::sum);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTickStart(ServerTickStartEvent e) {
        generation++;
        current.clear();
        tickStartNanos = System.nanoTime();
        inTick = true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTickEnd(ServerTickEndEvent e) {
        inTick = false;
        generation++;
        Settings s = settings;
        if (!s.enabled()) return;
        double ms = e.getTickDuration();
        long now = System.currentTimeMillis();
        boolean grace = now - startedAt < s.startupGraceSeconds() * 1000L;
        if (ms > s.tickBudgetMs() && !grace) {
            SlowTick slow = new SlowTick(e.getTickNumber(), ms, sorted(current), now);
            recent.addFirst(slow);
            while (recent.size() > Math.max(1, s.history())) recent.removeLast();
            pendingSlow++;
            pendingWorst = Math.max(pendingWorst, ms);
            slow.samples().forEach((k, v) -> pendingByModule.merge(k, v, Integer::sum));
            notifySubscribers(slow);
        }
        if (grace) {
            // World loading, class loading and JIT warm-up make the first runs of every task slow: drop the
            // overruns counted during the grace period so the first summary only reports steady-state offenders.
            for (TaskTimings.Timer t : TaskTimings.timers()) t.takeNewOverruns();
            return;
        }
        if (now - lastLog >= s.logIntervalSeconds() * 1000L && (pendingSlow > 0 || hasOverruns())) {
            lastLog = now;
            logSummary();
        }
    }

    private static Map<String, Integer> sorted(Map<String, Integer> m) {
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        l.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> en : l) out.put(en.getKey(), en.getValue());
        return java.util.Collections.unmodifiableMap(out);
    }

    private boolean hasOverruns() {
        for (TaskTimings.Timer t : TaskTimings.timers()) if (t.snapshot().overruns() > 0) return true;
        return false;
    }

    private void logSummary() {
        StringBuilder sb = new StringBuilder();
        int total = 0, resona = 0;
        for (Map.Entry<String, Integer> en : pendingByModule.entrySet()) {
            total += en.getValue();
            if (!en.getKey().equals("server")) resona += en.getValue();
        }
        if (pendingSlow > 0) {
            sb.append(pendingSlow).append(" slow tick(s), worst ").append(String.format("%.1f", pendingWorst)).append(" ms");
            if (total > 0) sb.append("; samples by module: ").append(sorted(pendingByModule));
        }
        List<String> over = new ArrayList<>();
        for (TaskTimings.Timer t : TaskTimings.timers()) {
            long n = t.takeNewOverruns();
            if (n > 0) {
                TaskTimings.Snapshot snap = t.snapshot();
                over.add(snap.key() + " x" + n + " (max " + Math.round(snap.maxMicros()) + " us, budget "
                        + snap.budgetNanos() / 1000 + " us)");
            }
        }
        if (!over.isEmpty()) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append("tasks over budget: ").append(String.join(", ", over));
        }
        if (sb.isEmpty()) return;
        // Server-side lag (world gen, chunk IO, other plugins) is informational; lag in plugin code is a warning.
        boolean ours = total > 0 && resona * 2 >= total;
        plugin.getLogger().log(ours ? Level.WARNING : Level.INFO, "[watchdog] " + sb);
        pendingByModule.clear();
        pendingSlow = 0;
        pendingWorst = 0;
    }

    private void notifySubscribers(SlowTick slow) {
        Set<UUID> subs = DebugFlags.subscribers(AdminModule.FLAG_PERF);
        if (subs.isEmpty()) return;
        var line = Messages.get("admin.debug.perf_tick", Text.ph("tick", slow.tick()),
                Text.ph("ms", String.format("%.1f", slow.millis())), Text.ph("top", slow.top()),
                Text.ph("samples", slow.samples().isEmpty() ? "-" : slow.samples().toString()));
        for (UUID u : subs) {
            if (u.equals(DebugFlags.CONSOLE)) Bukkit.getConsoleSender().sendMessage(line);
            else {
                Player p = Bukkit.getPlayer(u);
                if (p != null) p.sendMessage(line);
            }
        }
    }
}
