package gg.resona.core.perf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cheap per-task timing for repeating module work. Wrap a scheduler task once:
 * <pre>{@code
 * Bukkit.getScheduler().runTaskTimer(plugin, TaskTimings.wrap("hud", "frame", 2_000, this::frame), 1, 2);
 * }</pre>
 * Each run costs two {@link System#nanoTime()} calls and a few field writes. Runs longer than the budget are
 * counted as overruns; the admin module's watchdog reports them ({@code /rpgadmin perf}) and logs repeated offenders.
 * Main-thread tasks only (stats are updated without locking from the thread that runs the task).
 */
public final class TaskTimings {

    /** Live counters of one task. Read by other threads only as a best-effort snapshot. */
    public static final class Timer {
        private final String module;
        private final String name;
        private final long budgetNanos;
        private volatile long runs;
        private volatile long totalNanos;
        private volatile long maxNanos;
        private volatile long overruns;
        private volatile long lastOverrunNanos;
        private volatile long lastOverrunAt;
        private volatile long reportedOverruns;

        Timer(String module, String name, long budgetNanos) {
            this.module = module;
            this.name = name;
            this.budgetNanos = budgetNanos;
        }

        void record(long nanos) {
            runs++;
            totalNanos += nanos;
            if (nanos > maxNanos) maxNanos = nanos;
            if (nanos > budgetNanos) {
                overruns++;
                lastOverrunNanos = nanos;
                lastOverrunAt = System.currentTimeMillis();
            }
        }

        public String module() {
            return module;
        }

        public String name() {
            return name;
        }

        public long budgetNanos() {
            return budgetNanos;
        }

        public Snapshot snapshot() {
            return new Snapshot(module, name, budgetNanos, runs, totalNanos, maxNanos, overruns, lastOverrunNanos, lastOverrunAt);
        }

        /** Overruns since the previous call (watchdog log throttling). */
        public long takeNewOverruns() {
            long now = overruns;
            long fresh = now - reportedOverruns;
            reportedOverruns = now;
            return fresh;
        }

        void reset() {
            runs = 0;
            totalNanos = 0;
            maxNanos = 0;
            overruns = 0;
            reportedOverruns = 0;
            lastOverrunNanos = 0;
            lastOverrunAt = 0;
        }
    }

    /** Immutable copy of a timer's counters. */
    public record Snapshot(String module, String name, long budgetNanos, long runs, long totalNanos, long maxNanos,
                           long overruns, long lastOverrunNanos, long lastOverrunAt) {
        public double averageMicros() {
            return runs == 0 ? 0 : totalNanos / 1000.0 / runs;
        }

        public double maxMicros() {
            return maxNanos / 1000.0;
        }

        public String key() {
            return module + "/" + name;
        }
    }

    private static final Map<String, Timer> TIMERS = new ConcurrentHashMap<>();

    private TaskTimings() {
    }

    /**
     * Returns a runnable that times {@code task}. The same module/name pair shares one timer (re-wrapping after a
     * reload keeps the history). {@code budgetMicros}: runs longer than this count as overruns.
     */
    public static Runnable wrap(String module, String name, long budgetMicros, Runnable task) {
        Timer t = timer(module, name, budgetMicros);
        return () -> {
            long start = System.nanoTime();
            try {
                task.run();
            } finally {
                t.record(System.nanoTime() - start);
            }
        };
    }

    /** The timer of a module/name pair, created with the given budget on first use. */
    public static Timer timer(String module, String name, long budgetMicros) {
        return TIMERS.computeIfAbsent(module + "/" + name, k -> new Timer(module, name, Math.max(1, budgetMicros) * 1000L));
    }

    /** Snapshots sorted by total time spent, highest first. */
    public static List<Snapshot> snapshots() {
        List<Snapshot> out = new ArrayList<>();
        for (Timer t : TIMERS.values()) out.add(t.snapshot());
        out.sort(Comparator.comparingLong(Snapshot::totalNanos).reversed());
        return out;
    }

    public static List<Timer> timers() {
        return List.copyOf(TIMERS.values());
    }

    public static void resetAll() {
        for (Timer t : TIMERS.values()) t.reset();
    }
}
