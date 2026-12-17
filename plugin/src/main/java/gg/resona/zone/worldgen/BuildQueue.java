package gg.resona.zone.worldgen;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Applies {@link BlockPlan}s to worlds a slice per tick. Jobs run one after another: the job's chunks are loaded
 * asynchronously and held with plugin chunk tickets, the plan is computed on the main thread (so it can read the
 * terrain), terrain passes run column by column, then cells are placed without physics. Blocks that already match are
 * skipped, which makes rebuilding a finished structure cheap and idempotent.
 */
public final class BuildQueue {

    /** Work item: {@code planner} runs on the main thread once the {@code probe} chunk is loaded. */
    private record Job(String name, World world, int probeX, int probeZ, Function<World, BlockPlan> planner,
                       CompletableFuture<BlockPlan> result) {
    }

    private final Plugin plugin;
    private final Logger log;
    private final long budgetNanos;
    private final ArrayDeque<Job> queue = new ArrayDeque<>();
    private final Map<String, BlockData> dataCache = new HashMap<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    private Job active;
    private Runner runner;
    private boolean closed;

    public BuildQueue(Plugin plugin, Logger log, int millisPerTick) {
        this.plugin = plugin;
        this.log = log;
        this.budgetNanos = Math.max(1, millisPerTick) * 1_000_000L;
    }

    /**
     * Queues a build. The future completes on the main thread with the applied plan, or exceptionally when the
     * planner fails or the queue is closed.
     */
    public CompletableFuture<BlockPlan> submit(String name, World world, int probeX, int probeZ, Function<World, BlockPlan> planner) {
        CompletableFuture<BlockPlan> f = new CompletableFuture<>();
        if (closed) {
            f.completeExceptionally(new IllegalStateException("build queue closed"));
            return f;
        }
        queue.add(new Job(name, world, probeX, probeZ, planner, f));
        if (active == null) next();
        return f;
    }

    public boolean busy() {
        return active != null || !queue.isEmpty();
    }

    public int pending() {
        return queue.size() + (active != null ? 1 : 0);
    }

    /** Name of the running job, or null. */
    public String current() {
        return active != null ? active.name() : null;
    }

    /** Cancels everything and releases chunk tickets. */
    public void close() {
        closed = true;
        if (runner != null) runner.stop();
        if (active != null) active.result().completeExceptionally(new IllegalStateException("cancelled"));
        for (Job j : queue) j.result().completeExceptionally(new IllegalStateException("cancelled"));
        queue.clear();
        active = null;
    }

    private void next() {
        active = queue.poll();
        if (active == null || closed) return;
        Job job = active;
        job.world().getChunkAtAsync(job.probeX() >> 4, job.probeZ() >> 4).whenComplete((chunk, err) -> plugin.getServer()
                .getScheduler().runTask(plugin, () -> {
                    if (job != active) return;
                    if (err != null) {
                        fail(job, err);
                        return;
                    }
                    BlockPlan plan;
                    try {
                        plan = job.planner().apply(job.world());
                    } catch (RuntimeException e) {
                        fail(job, e);
                        return;
                    }
                    if (plan == null) {
                        finish(job, null);
                        return;
                    }
                    load(job, plan);
                }));
    }

    private void load(Job job, BlockPlan plan) {
        int[] b = plan.bounds();
        if (b == null) {
            finish(job, plan);
            return;
        }
        List<long[]> chunks = new ArrayList<>();
        for (int cx = b[0] >> 4; cx <= b[2] >> 4; cx++) {
            for (int cz = b[1] >> 4; cz <= b[3] >> 4; cz++) chunks.add(new long[]{cx, cz});
        }
        List<CompletableFuture<Chunk>> loads = new ArrayList<>();
        for (long[] c : chunks) loads.add(job.world().getChunkAtAsync((int) c[0], (int) c[1]));
        CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new)).whenComplete((v, err) -> plugin.getServer()
                .getScheduler().runTask(plugin, () -> {
                    if (job != active) return;
                    if (err != null) {
                        fail(job, err);
                        return;
                    }
                    for (long[] c : chunks) job.world().addPluginChunkTicket((int) c[0], (int) c[1], plugin);
                    runner = new Runner(job, plan, chunks);
                    runner.start();
                }));
    }

    private void fail(Job job, Throwable err) {
        log.warning("Build '" + job.name() + "' failed: " + err);
        job.result().completeExceptionally(err);
        active = null;
        if (!closed) next();
    }

    private void finish(Job job, BlockPlan plan) {
        job.result().complete(plan);
        active = null;
        runner = null;
        if (!closed) next();
    }

    BlockData data(BlockSpec spec) {
        String key = spec.material() + spec.dataString();
        BlockData d = dataCache.get(key);
        if (d != null) return d;
        Material m = Material.matchMaterial(spec.material());
        if (m == null || !m.isBlock()) {
            if (warned.add(spec.material())) log.warning("Unknown block material in plan: " + spec.material());
            m = Material.AIR;
        }
        try {
            d = spec.state().isEmpty() ? m.createBlockData() : Bukkit.createBlockData(m, spec.dataString());
        } catch (IllegalArgumentException e) {
            if (warned.add(key)) log.warning("Invalid block state in plan: " + key);
            d = m.createBlockData();
        }
        dataCache.put(key, d);
        return d;
    }

    /** Ticking applier of one job. */
    private final class Runner implements Runnable {
        private final Job job;
        private final BlockPlan plan;
        private final List<long[]> chunks;
        private final Iterator<BlockPlan.TerrainOp> ops;
        private BlockPlan.TerrainOp op;
        private int colX;
        private int colZ;
        private Iterator<Map.Entry<Long, BlockSpec>> cells;
        private BukkitTask task;
        private long placed;

        Runner(Job job, BlockPlan plan, List<long[]> chunks) {
            this.job = job;
            this.plan = plan;
            this.chunks = chunks;
            this.ops = plan.terrain().iterator();
        }

        void start() {
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this, 1L, 1L);
        }

        void stop() {
            if (task != null) task.cancel();
            release();
        }

        private void release() {
            for (long[] c : chunks) job.world().removePluginChunkTicket((int) c[0], (int) c[1], plugin);
        }

        @Override
        public void run() {
            long deadline = System.nanoTime() + budgetNanos;
            World w = job.world();
            try {
                while (System.nanoTime() < deadline) {
                    if (cells == null) {
                        if (op == null || !advanceColumn()) {
                            if (!ops.hasNext()) {
                                cells = plan.cells().entrySet().iterator();
                                continue;
                            }
                            op = ops.next();
                            colX = op.x0();
                            colZ = op.z0() - 1;
                            continue;
                        }
                        if (op.contains(colX, colZ)) terrainColumn(w, op, colX, colZ);
                        continue;
                    }
                    if (!cells.hasNext()) {
                        task.cancel();
                        release();
                        log.info("Build '" + job.name() + "' done: " + placed + " blocks changed");
                        finish(job, plan);
                        return;
                    }
                    for (int i = 0; i < 64 && cells.hasNext(); i++) {
                        Map.Entry<Long, BlockSpec> e = cells.next();
                        long k = e.getKey();
                        put(w.getBlockAt(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k)), e.getValue());
                    }
                }
            } catch (RuntimeException e) {
                task.cancel();
                release();
                fail(job, e);
            }
        }

        /** Moves to the next column of {@link #op}; false when the op is exhausted. */
        private boolean advanceColumn() {
            colZ++;
            if (colZ > op.z1()) {
                colZ = op.z0();
                colX++;
            }
            return colX <= op.x1();
        }

        private void terrainColumn(World w, BlockPlan.TerrainOp t, int x, int z) {
            int min = w.getMinHeight(), max = w.getMaxHeight();
            int top = Math.min(max - 1, t.baseY() + t.clearUp());
            for (int y = t.baseY() + 1; y <= top; y++) {
                if (plan.get(x, y, z) != null) continue;
                Block b = w.getBlockAt(x, y, z);
                if (!b.getType().isAir()) put(b, BlockSpec.AIR);
            }
            if (t.baseY() < min || t.baseY() >= max) return;
            if (plan.get(x, t.baseY(), z) == null) put(w.getBlockAt(x, t.baseY(), z), t.surface());
            int y = t.baseY() - 1;
            for (int i = 0; i < t.subDepth() && y >= min; i++, y--) {
                if (plan.get(x, y, z) != null) continue;
                Block b = w.getBlockAt(x, y, z);
                if (!b.getType().isSolid() || b.getType() == Material.GRASS_BLOCK) put(b, t.subsurface());
            }
            for (int i = 0; i < t.maxFill() && y >= min; i++, y--) {
                if (plan.get(x, y, z) != null) continue;
                Block b = w.getBlockAt(x, y, z);
                if (b.getType().isSolid()) break;
                put(b, t.filler());
            }
        }

        private void put(Block b, BlockSpec spec) {
            BlockData d = data(spec);
            if (b.getBlockData().equals(d)) return;
            b.setBlockData(d, false);
            placed++;
        }
    }
}
