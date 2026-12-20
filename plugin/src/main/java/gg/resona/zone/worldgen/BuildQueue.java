package gg.resona.zone.worldgen;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Tag;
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
                       CompletableFuture<BlockPlan> result, Options options) {
    }

    /**
     * Per-job options: {@code resumeCells} skips that many leading cells (a resumed build whose plan is unchanged —
     * the restore, sweep and terrain passes are skipped too when it is positive); {@code progress} is called on the
     * main thread about every two seconds and once at the end with the number of cells handled so far.
     */
    public record Options(long resumeCells, java.util.function.LongConsumer progress) {
        public static final Options NONE = new Options(0, null);
    }

    private final Plugin plugin;
    private final Logger log;
    private final long budgetNanos;
    private java.util.function.IntSupplier budgetMillis;
    private final ArrayDeque<Job> queue = new ArrayDeque<>();
    /** Resolved block data per spec; {@code plain} = the data has no properties, so a type check is enough. */
    private record CachedData(BlockData data, boolean plain) {
    }

    private final Map<BlockSpec, CachedData> dataCache = new HashMap<>();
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
        return submit(name, world, probeX, probeZ, planner, Options.NONE);
    }

    public CompletableFuture<BlockPlan> submit(String name, World world, int probeX, int probeZ, Function<World, BlockPlan> planner,
                                               Options options) {
        CompletableFuture<BlockPlan> f = new CompletableFuture<>();
        if (closed) {
            f.completeExceptionally(new IllegalStateException("build queue closed"));
            return f;
        }
        queue.add(new Job(name, world, probeX, probeZ, planner, f, options == null ? Options.NONE : options));
        if (active == null) next();
        return f;
    }

    /**
     * Replaces the fixed per-tick budget with a supplier read every tick (e.g. less while players are online,
     * docs/WORLD.md §8). Null restores the configured budget.
     */
    public void budget(java.util.function.IntSupplier millis) {
        this.budgetMillis = millis;
    }

    /** Names of queued (not yet running) jobs, in order. */
    public List<String> queued() {
        List<String> out = new ArrayList<>();
        for (Job j : queue) out.add(j.name());
        return out;
    }

    /** Cells handled by the running job so far and its total, or null when idle. */
    public long[] progress() {
        Runner r = runner;
        return r == null ? null : new long[]{r.index, r.plan.cells().size()};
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
        List<long[]> chunks = chunksOf(plan, b);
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

    /**
     * The chunks a plan touches: those holding cells and restored columns, plus the whole area of every sweep (with its
     * reach) and terrain operation. A sparse plan spread over a wide box (sky bridges, long roads) loads and holds only
     * what it writes instead of every chunk of its bounding box.
     */
    static List<long[]> chunksOf(BlockPlan plan, int[] b) {
        java.util.Set<Long> keys = new java.util.LinkedHashSet<>();
        java.util.function.BiConsumer<Integer, Integer> add = (cx, cz) -> keys.add(((long) cx << 32) ^ (cz & 0xffffffffL));
        for (long k : plan.cells().keySet()) add.accept(BlockPlan.keyX(k) >> 4, BlockPlan.keyZ(k) >> 4);
        for (BlockPlan.TerrainOp t : plan.terrain()) {
            for (int cx = t.x0() >> 4; cx <= t.x1() >> 4; cx++) for (int cz = t.z0() >> 4; cz <= t.z1() >> 4; cz++) add.accept(cx, cz);
        }
        for (BlockPlan.SweepOp t : plan.sweeps()) {
            for (int cx = (t.x0() - t.reach()) >> 4; cx <= (t.x1() + t.reach()) >> 4; cx++) {
                for (int cz = (t.z0() - t.reach()) >> 4; cz <= (t.z1() + t.reach()) >> 4; cz++) add.accept(cx, cz);
            }
        }
        for (BlockPlan.RestoreOp r : plan.restores()) {
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) if (r.covers(x, z)) add.accept(x >> 4, z >> 4);
            }
        }
        List<long[]> out = new ArrayList<>(keys.size());
        for (long k : keys) out.add(new long[]{(int) (k >> 32), (int) k});
        return out;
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

    /** Plants and trees a sweep removes (never terrain, water or placed structure blocks). */
    static boolean vegetation(Material m) {
        if (Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m) || Tag.FLOWERS.isTagged(m) || Tag.SAPLINGS.isTagged(m)) return true;
        return switch (m) {
            case SHORT_GRASS, TALL_GRASS, FERN, LARGE_FERN, DEAD_BUSH, BUSH, FIREFLY_BUSH, LEAF_LITTER, VINE, SWEET_BERRY_BUSH,
                 BROWN_MUSHROOM, RED_MUSHROOM, BEE_NEST, SHORT_DRY_GRASS, TALL_DRY_GRASS, MOSS_CARPET, PINK_PETALS, WILDFLOWERS,
                 GLOW_LICHEN, HANGING_ROOTS, SNOW -> true;
            default -> false;
        };
    }

    CachedData data(BlockSpec spec) {
        CachedData cached = dataCache.get(spec);
        if (cached != null) return cached;
        Material m = Material.matchMaterial(spec.material());
        if (m == null || !m.isBlock()) {
            if (warned.add(spec.material())) log.warning("Unknown block material in plan: " + spec.material());
            m = Material.AIR;
        }
        BlockData d;
        try {
            d = spec.state().isEmpty() ? m.createBlockData() : Bukkit.createBlockData(m, spec.dataString());
        } catch (IllegalArgumentException e) {
            if (warned.add(spec.material() + spec.dataString())) {
                log.warning("Invalid block state in plan: " + spec.material() + spec.dataString());
            }
            d = m.createBlockData();
        }
        cached = new CachedData(d, !d.getAsString().contains("["));
        dataCache.put(spec, cached);
        return cached;
    }

    /** Ticking applier of one job: restore → sweep → terrain → cells. */
    private final class Runner implements Runnable {
        private final Job job;
        private final BlockPlan plan;
        private final List<long[]> chunks;
        private final Iterator<BlockPlan.TerrainOp> ops;
        private final Iterator<BlockPlan.RestoreOp> restores;
        private final Iterator<BlockPlan.SweepOp> sweeps;
        private BlockPlan.TerrainOp op;
        private BlockPlan.RestoreOp rop;
        private BlockPlan.SweepOp sop;
        private int colX;
        private int colZ;
        private int rx, rz;
        private int sx, sz;
        private Iterator<Map.Entry<Long, BlockSpec>> cells;
        private BukkitTask task;
        private Chunk lastChunk;
        private long placed;
        long index;
        private long lastReport;

        Runner(Job job, BlockPlan plan, List<long[]> chunks) {
            this.job = job;
            this.plan = plan;
            this.chunks = chunks;
            boolean resumed = job.options().resumeCells() > 0;
            this.ops = resumed ? java.util.Collections.emptyIterator() : plan.terrain().iterator();
            this.restores = resumed ? java.util.Collections.emptyIterator() : plan.restores().iterator();
            this.sweeps = resumed ? java.util.Collections.emptyIterator() : plan.sweeps().iterator();
        }

        void start() {
            lastReport = System.nanoTime();
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this, 1L, 1L);
        }

        void stop() {
            if (task != null) task.cancel();
            release();
        }

        private void release() {
            for (long[] c : chunks) job.world().removePluginChunkTicket((int) c[0], (int) c[1], plugin);
        }

        private long budget() {
            java.util.function.IntSupplier b = budgetMillis;
            return b == null ? budgetNanos : Math.max(1, b.getAsInt()) * 1_000_000L;
        }

        @Override
        public void run() {
            long now = System.nanoTime();
            long deadline = now + budget();
            World w = job.world();
            try {
                while (System.nanoTime() < deadline) {
                    if (restores.hasNext() || rop != null) {
                        if (rop == null) {
                            rop = restores.next();
                            rx = rop.x0();
                            rz = rop.z0();
                        }
                        restoreColumn(w, rop, rx, rz);
                        if (++rz > rop.z1()) {
                            rz = rop.z0();
                            if (++rx > rop.x1()) rop = null;
                        }
                        continue;
                    }
                    if (sweeps.hasNext() || sop != null) {
                        if (sop == null) {
                            sop = sweeps.next();
                            sx = sop.x0();
                            sz = sop.z0();
                        }
                        if (sop.contains(sx, sz)) sweepColumn(w, sop, sx, sz);
                        if (++sz > sop.z1()) {
                            sz = sop.z0();
                            if (++sx > sop.x1()) sop = null;
                        }
                        continue;
                    }
                    if (cells == null) {
                        if (op == null || !advanceColumn()) {
                            if (!ops.hasNext()) {
                                cells = plan.cells().entrySet().iterator();
                                long skip = job.options().resumeCells();
                                while (index < skip && cells.hasNext()) {
                                    cells.next();
                                    index++;
                                }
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
                        report();
                        log.info("Build '" + job.name() + "' done: " + placed + " blocks changed");
                        finish(job, plan);
                        return;
                    }
                    for (int i = 0; i < 64 && cells.hasNext(); i++) {
                        Map.Entry<Long, BlockSpec> e = cells.next();
                        long k = e.getKey();
                        put(w, BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k), e.getValue());
                        index++;
                    }
                }
                if (System.nanoTime() - lastReport > 2_000_000_000L) {
                    lastReport = System.nanoTime();
                    report();
                }
            } catch (RuntimeException e) {
                task.cancel();
                release();
                fail(job, e);
            }
        }

        private void report() {
            java.util.function.LongConsumer p = job.options().progress();
            if (p != null && cells != null) p.accept(index);
        }

        private void restoreColumn(World w, BlockPlan.RestoreOp r, int x, int z) {
            if (!r.covers(x, z)) return;
            int lo = Math.max(w.getMinHeight(), r.y0()), hi = Math.min(w.getMaxHeight() - 1, r.y1());
            for (int y = lo; y <= hi; y++) put(w, x, y, z, r.source().at(x, y, z));
        }

        private void sweepColumn(World w, BlockPlan.SweepOp t, int x, int z) {
            int lo = Math.max(w.getMinHeight(), t.yMin()), hi = Math.min(w.getMaxHeight() - 1, t.yMax());
            for (int y = lo; y <= hi; y++) {
                Block b = block(w, x, y, z);
                Material m = b.getType();
                if (m.isAir() || !vegetation(m)) continue;
                if (plan.get(x, y, z) != null) continue;
                if (Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m)) fellTree(w, t, x, y, z);
                else put(w, x, y, z, BlockSpec.AIR);
            }
        }

        /** Removes the log/leaf component at (x, y, z), staying within the sweep's reach. */
        private void fellTree(World w, BlockPlan.SweepOp t, int x, int y, int z) {
            ArrayDeque<int[]> open = new ArrayDeque<>();
            java.util.HashSet<Long> seen = new java.util.HashSet<>();
            open.add(new int[]{x, y, z});
            seen.add(BlockPlan.key(x, y, z));
            int budget = 6000;
            while (!open.isEmpty() && budget-- > 0) {
                int[] p = open.poll();
                Block b = block(w, p[0], p[1], p[2]);
                Material m = b.getType();
                if (!(Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m) || m == Material.VINE || m == Material.BEE_NEST)) continue;
                if (plan.get(p[0], p[1], p[2]) != null) continue;
                if (p[1] < t.yMin()) continue;
                put(w, p[0], p[1], p[2], BlockSpec.AIR);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dy == 0 && dz == 0) continue;
                            int nx = p[0] + dx, ny = p[1] + dy, nz = p[2] + dz;
                            if (nx < t.x0() - t.reach() || nx > t.x1() + t.reach() || nz < t.z0() - t.reach() || nz > t.z1() + t.reach()) continue;
                            if (seen.add(BlockPlan.key(nx, ny, nz))) open.add(new int[]{nx, ny, nz});
                        }
                    }
                }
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
                if (!block(w, x, y, z).getType().isAir()) put(w, x, y, z, BlockSpec.AIR);
            }
            if (t.baseY() < min || t.baseY() >= max) return;
            if (plan.get(x, t.baseY(), z) == null) put(w, x, t.baseY(), z, t.surface());
            int y = t.baseY() - 1;
            for (int i = 0; i < t.subDepth() && y >= min; i++, y--) {
                if (plan.get(x, y, z) != null) continue;
                Block b = block(w, x, y, z);
                if (!b.getType().isSolid() || b.getType() == Material.GRASS_BLOCK) put(w, x, y, z, t.subsurface());
            }
            for (int i = 0; i < t.maxFill() && y >= min; i++, y--) {
                if (plan.get(x, y, z) != null) continue;
                Block b = block(w, x, y, z);
                if (b.getType().isSolid()) break;
                put(w, x, y, z, t.filler());
            }
        }

        /**
         * The block at a position, through a one-chunk cache: plans are placed in planner order, which is
         * spatially local, and every chunk of the job is already loaded and ticketed — so this skips the
         * world's chunk lookup for nearly every cell instead of paying it per block.
         */
        private Block block(World w, int x, int y, int z) {
            Chunk c = lastChunk;
            if (c == null || c.getX() != (x >> 4) || c.getZ() != (z >> 4)) {
                c = w.getChunkAt(x >> 4, z >> 4);
                lastChunk = c;
            }
            return c.getBlock(x & 15, y, z & 15);
        }

        private void put(World w, int x, int y, int z, BlockSpec spec) {
            CachedData cached = data(spec);
            Block b = block(w, x, y, z);
            // Idempotent rebuilds skip matching blocks; for property-less data a type check decides that
            // without allocating a BlockData copy of the current block for every cell.
            if (cached.plain() ? b.getType() == cached.data().getMaterial()
                    : b.getBlockData().equals(cached.data())) return;
            b.setBlockData(cached.data(), false);
            placed++;
        }
    }
}
