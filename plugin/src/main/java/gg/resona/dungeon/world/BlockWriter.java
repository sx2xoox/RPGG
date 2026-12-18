package gg.resona.dungeon.world;

import gg.resona.dungeon.build.BuildPlan;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Places and removes rift blocks within a per-tick budget shared by every instance, so a busy server never stalls on a
 * rift opening or closing. Chunks are loaded asynchronously and held with plugin tickets for the life of the instance.
 * Main thread.
 */
public final class BlockWriter {

    /** Chunks held by one instance. */
    public static final class Tickets {
        private final World world;
        private final Set<Long> chunks = new HashSet<>();

        Tickets(World world) {
            this.world = world;
        }

        public int size() {
            return chunks.size();
        }

        void release(Plugin plugin) {
            if (world == null || Bukkit.getWorld(world.getUID()) == null) return;
            for (long c : chunks) world.removePluginChunkTicket((int) (c >> 32), (int) c, plugin);
            chunks.clear();
        }
    }

    private final class BuildJob {
        final World world;
        final BuildPlan plan;
        final int ox, oy, oz;
        final Tickets tickets;
        final Consumer<Boolean> done;
        BlockData[] palette;
        int pending = -1;
        int index;
        boolean failed;

        BuildJob(World world, BuildPlan plan, int ox, int oy, int oz, Consumer<Boolean> done) {
            this.world = world;
            this.plan = plan;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.tickets = new Tickets(world);
            this.done = done;
        }

        void requestChunks() {
            Set<Long> need = new HashSet<>();
            for (int i = 0; i < plan.size(); i++) {
                long k = plan.key(i);
                need.add(chunkKey((ox + BuildPlan.x(k)) >> 4, (oz + BuildPlan.z(k)) >> 4));
            }
            pending = need.size();
            for (long c : need) {
                int cx = (int) (c >> 32), cz = (int) c;
                world.getChunkAtAsync(cx, cz).whenComplete((chunk, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (err != null || chunk == null || Bukkit.getWorld(world.getUID()) == null) {
                        failed = true;
                    } else {
                        world.addPluginChunkTicket(cx, cz, plugin);
                        tickets.chunks.add(c);
                    }
                    pending--;
                }));
            }
        }
    }

    private final class ClearJob {
        final World world;
        final long[] keys;
        final List<int[]> extra;
        final int ox, oy, oz;
        final Tickets tickets;
        final Runnable done;
        int index;

        ClearJob(World world, long[] keys, List<int[]> extra, int ox, int oy, int oz, Tickets tickets, Runnable done) {
            this.world = world;
            this.keys = keys;
            this.extra = extra;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.tickets = tickets;
            this.done = done;
        }
    }

    private final Plugin plugin;
    private final Logger log;
    private final Deque<BuildJob> builds = new ArrayDeque<>();
    private final Deque<ClearJob> clears = new ArrayDeque<>();
    private int buildBudget;
    private int clearBudget;

    public BlockWriter(Plugin plugin, int buildBudget, int clearBudget) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        budgets(buildBudget, clearBudget);
    }

    public void budgets(int build, int clear) {
        this.buildBudget = build;
        this.clearBudget = clear;
    }

    static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xffffffffL);
    }

    /**
     * Queues a build. {@code done} gets true on success, false when the palette or a chunk failed (nothing usable).
     * Returns the ticket holder of the instance (also needed for clearing).
     */
    public Tickets build(World world, BuildPlan plan, int ox, int oy, int oz, Consumer<Boolean> done) {
        BuildJob job = new BuildJob(world, plan, ox, oy, oz, done);
        List<String> pal = plan.palette();
        job.palette = new BlockData[pal.size()];
        for (int i = 0; i < pal.size(); i++) {
            try {
                job.palette[i] = Bukkit.createBlockData(pal.get(i));
            } catch (IllegalArgumentException e) {
                log.warning("Rift palette block '" + pal.get(i) + "' is invalid; using stone");
                job.palette[i] = Material.STONE.createBlockData();
            }
        }
        job.requestChunks();
        builds.add(job);
        return job.tickets;
    }

    /** Queues removal of the given blocks (and extra cells such as door seals), then releases the chunk tickets. */
    public void clear(World world, long[] keys, List<int[]> extra, int ox, int oy, int oz, Tickets tickets, Runnable done) {
        clears.add(new ClearJob(world, keys, extra, ox, oy, oz, tickets, done));
    }

    public int queued() {
        return builds.size() + clears.size();
    }

    /** Runs every tick. */
    public void tick() {
        int budget = buildBudget;
        Iterator<BuildJob> it = builds.iterator();
        while (it.hasNext() && budget > 0) {
            BuildJob j = it.next();
            if (j.pending != 0) continue;
            if (j.failed) {
                it.remove();
                j.tickets.release(plugin);
                finish(j, false);
                continue;
            }
            int end = Math.min(j.plan.size(), j.index + budget);
            for (int i = j.index; i < end; i++) {
                long k = j.plan.key(i);
                j.world.getBlockAt(j.ox + BuildPlan.x(k), j.oy + BuildPlan.y(k), j.oz + BuildPlan.z(k))
                        .setBlockData(j.palette[j.plan.paletteId(i)], false);
            }
            budget -= end - j.index;
            j.index = end;
            if (j.index >= j.plan.size()) {
                it.remove();
                finish(j, true);
            }
        }
        budget = clearBudget;
        BlockData air = Material.AIR.createBlockData();
        while (!clears.isEmpty() && budget > 0) {
            ClearJob c = clears.peekFirst();
            if (Bukkit.getWorld(c.world.getUID()) == null) {
                clears.pollFirst();
                c.done.run();
                continue;
            }
            int end = Math.min(c.keys.length, c.index + budget);
            for (int i = c.index; i < end; i++) {
                long k = c.keys[i];
                c.world.getBlockAt(c.ox + BuildPlan.x(k), c.oy + BuildPlan.y(k), c.oz + BuildPlan.z(k)).setBlockData(air, false);
            }
            budget -= end - c.index;
            c.index = end;
            if (c.index >= c.keys.length) {
                for (int[] e : c.extra) c.world.getBlockAt(c.ox + e[0], c.oy + e[1], c.oz + e[2]).setBlockData(air, false);
                clears.pollFirst();
                c.tickets.release(plugin);
                c.done.run();
            }
        }
    }

    private void finish(BuildJob j, boolean ok) {
        try {
            j.done.accept(ok);
        } catch (Exception e) {
            log.log(java.util.logging.Level.SEVERE, "Rift build callback failed", e);
        }
    }

    /** Server stop: drops queued work and releases every held chunk. Blocks stay; the world is discarded. */
    public void shutdown() {
        for (BuildJob j : builds) j.tickets.release(plugin);
        for (ClearJob c : clears) c.tickets.release(plugin);
        builds.clear();
        clears.clear();
    }
}
