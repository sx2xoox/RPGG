package gg.resona.zone.build;

import gg.resona.zone.terrain.ResonaChunkGenerator;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.TerrainService;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.BuildQueue;
import gg.resona.zone.worldgen.BuiltState;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Builds the continent's structures (docs/WORLD.md §8): every layout site with a registered {@link SitePlanner} is
 * planned off the main thread (plans are pure functions of the layout), queued on the zone {@link BuildQueue} and
 * recorded in the world's {@link BuiltState}. A structure is built once; a changed signature (planner version, layout
 * hash, generator version) restores the old footprint to generated terrain and builds the new plan; an interrupted
 * build resumes from its saved cell cursor. Nothing runs per tick once the queue is empty.
 */
public final class StructureService {

    private static volatile StructureService current;

    private final Plugin plugin;
    private final Logger log;
    private final BuildQueue queue;
    private final TerrainService terrain;
    private final Consumer<Map<String, Location>> anchorSink;
    private final ExecutorService planner = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "resona-site-planner");
        t.setDaemon(true);
        return t;
    });
    private final Map<String, String> status = new LinkedHashMap<>();
    private final int millisPerTick;
    private final int millisWithPlayers;
    private boolean closed;
    private java.util.Set<String> onlyRegions = java.util.Set.of();

    public StructureService(Plugin plugin, BuildQueue queue, TerrainService terrain, int millisPerTick, int millisWithPlayers,
                            Consumer<Map<String, Location>> anchorSink) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.queue = queue;
        this.terrain = terrain;
        this.anchorSink = anchorSink;
        this.millisPerTick = millisPerTick;
        this.millisWithPlayers = millisWithPlayers;
        current = this;
    }

    /** The running service (null when the RPG world is not loaded). Used by {@code /rpgworld build}. */
    public static StructureService current() {
        return current;
    }

    public World world() {
        return terrain.world();
    }

    public void close() {
        closed = true;
        planner.shutdownNow();
        if (current == this) current = null;
    }

    /**
     * Limits automatic builds to these region ids (empty = every region). Test servers set
     * {@code terrain.structures.regions} so a private world only builds the region under review.
     */
    public StructureService onlyRegions(java.util.Collection<String> regions) {
        onlyRegions = regions == null ? java.util.Set.of() : java.util.Set.copyOf(regions);
        return this;
    }

    /** Signature of a site's plan: planner version + layout + generator version (docs/WORLD.md §8). */
    public static String signature(SitePlanner p, TerrainModel model) {
        return p.site() + ":" + p.version() + ":" + model.layout.hash + ":" + TerrainModel.VERSION;
    }

    /** Publishes recorded anchors and queues every site that is missing, outdated or unfinished. */
    public void start() {
        World w = world();
        queue.budget(() -> w.getPlayers().isEmpty() ? millisPerTick : millisWithPlayers);
        publishAnchors();
        ensure(null, false);
    }

    /**
     * Queues the matching sites. {@code filter} null = all; else a site id, a region id or "all".
     *
     * @param force rebuild even when the recorded signature matches
     * @return number of sites queued
     */
    public int ensure(String filter, boolean force) {
        World w = world();
        TerrainModel model = terrain.model();
        BuiltState state = BuiltState.load(w);
        int n = 0;
        for (SitePlanner p : Planners.all()) {
            WorldLayout.Site site = model.layout.site(p.site());
            if (site == null) {
                log.warning("Site planner " + p.site() + " has no layout site");
                continue;
            }
            if (filter != null && !filter.equals("all") && !filter.equals(site.id()) && !filter.equals(site.region())) continue;
            if (filter == null && !onlyRegions.isEmpty() && !onlyRegions.contains(site.region())) continue;
            String sig = signature(p, model);
            BuiltState.Structure rec = state.structures.get(site.id());
            boolean same = rec != null && sig.equals(rec.signature);
            if (!force && same && "done".equals(rec.phase)) {
                status.put(site.id(), "done");
                if (!anchors.containsKey(site.id())) recoverAnchors(p, site);
                continue;
            }
            long resume = !force && same && "building".equals(rec.phase) ? rec.cells : 0;
            BuiltState.Structure old = rec != null && (!same || force) && rec.bbox != null ? rec : null;
            schedule(p, site, sig, resume, old);
            n++;
        }
        return n;
    }

    private void schedule(SitePlanner p, WorldLayout.Site site, String sig, long resume, BuiltState.Structure old) {
        World w = world();
        TerrainModel model = terrain.model();
        int minY = w.getMinHeight(), maxY = w.getMaxHeight();
        status.put(site.id(), "planning");
        CompletableFuture.supplyAsync(() -> {
            long t0 = System.nanoTime();
            BlockPlan plan = p.plan(new SiteContext(site, model, minY, maxY));
            plan.connect();
            log.info(String.format(Locale.ROOT, "Planned %s: %d cells in %.0f ms", site.id(), plan.size(), (System.nanoTime() - t0) / 1e6));
            return plan;
        }, planner).whenComplete((plan, err) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (closed) return;
            if (err != null) {
                status.put(site.id(), "plan failed: " + err);
                log.warning("Planning " + site.id() + " failed: " + err);
                return;
            }
            if (old != null) plan.restore(restoreOp(old));
            int[] b = plan.bounds();
            int[] yr = plan.yRange();
            BuiltState s = BuiltState.load(w);
            BuiltState.Structure rec = new BuiltState.Structure();
            rec.planner = p.getClass().getSimpleName();
            rec.version = p.version();
            rec.signature = sig;
            rec.bbox = b;
            rec.minY = yr == null ? 0 : yr[0];
            rec.maxY = yr == null ? 0 : yr[1];
            if (old != null) {
                rec.minY = Math.min(rec.minY, old.minY);
                rec.maxY = Math.max(rec.maxY, old.maxY);
            }
            rec.footprint = b == null ? null : footprint(plan, b, old);
            rec.phase = "building";
            rec.cells = resume;
            rec.total = plan.size();
            s.structures.put(site.id(), rec);
            s.save(w);
            status.put(site.id(), resume > 0 ? "queued (resume " + resume + ")" : "queued");
            int px = (int) Math.floor(site.x()), pz = (int) Math.floor(site.z());
            BuildQueue.Options opt = new BuildQueue.Options(resume, done -> progress(site.id(), done));
            queue.submit("site:" + site.id(), w, px, pz, world -> plan, opt).whenComplete((applied, e2) -> {
                if (e2 != null) {
                    status.put(site.id(), "failed: " + e2.getMessage());
                    return;
                }
                BuiltState st = BuiltState.load(w);
                BuiltState.Structure r = st.structures.get(site.id());
                if (r != null) {
                    r.phase = "done";
                    r.cells = r.total;
                    r.builtAt = System.currentTimeMillis();
                    st.save(w);
                }
                status.put(site.id(), "done");
                anchors(site.id(), plan);
            });
        }));
    }

    /** Last progress-cursor save per site (millis); the cursor only bounds how much an interrupted build rechecks. */
    private final Map<String, Long> progressSavedAt = new java.util.HashMap<>();

    private void progress(String site, long done) {
        // The queue reports about every two seconds, and each save re-reads and re-writes the whole built
        // state (every site's footprint) on the main thread. Saving the resume cursor every ten seconds is
        // plenty: cells between saves are simply rechecked on resume, and matching blocks are skipped.
        long now = System.currentTimeMillis();
        Long last = progressSavedAt.get(site);
        if (last != null && now - last < 10_000) return;
        progressSavedAt.put(site, now);
        World w = world();
        BuiltState st = BuiltState.load(w);
        BuiltState.Structure r = st.structures.get(site);
        if (r == null || !"building".equals(r.phase)) return;
        r.cells = done;
        st.save(w);
        status.put(site, "building " + done + "/" + r.total);
    }

    // ------------------------------------------------------------------ anchors

    private final Map<String, Map<String, double[]>> anchors = new LinkedHashMap<>();

    private void anchors(String site, BlockPlan plan) {
        Map<String, double[]> m = new LinkedHashMap<>();
        for (BlockPlan.Anchor a : plan.anchors().values()) m.put(a.name(), new double[]{a.x(), a.y(), a.z(), a.yaw(), a.pitch()});
        anchors.put(site, m);
        saveAnchors();
        publishAnchors();
    }

    private java.io.File anchorFile() {
        return new java.io.File(plugin.getDataFolder(), "zone/site_anchors.yml");
    }

    private void saveAnchors() {
        org.bukkit.configuration.file.YamlConfiguration y = new org.bukkit.configuration.file.YamlConfiguration();
        y.options().setHeader(List.of("RESONA 대륙 구조물 앵커 (zone.build). 구조물을 지을 때 다시 쓴다. 이름: <부지>.<앵커>"));
        y.set("world", world().getName());
        anchors.forEach((site, m) -> m.forEach((name, v) -> {
            String p = "anchors." + site + "." + name;
            for (int i = 0; i < 5; i++) y.set(p + "." + "xyzwp".charAt(i), Math.round(v[i] * 100) / 100.0);
        }));
        try {
            java.io.File f = anchorFile();
            f.getParentFile().mkdirs();
            y.save(f);
        } catch (java.io.IOException e) {
            log.warning("Cannot write " + anchorFile() + ": " + e.getMessage());
        }
    }

    /** Anchors of one site. Names may hold dots ("door.store"), which YAML paths store as nested sections. */
    static Map<String, double[]> readAnchors(org.bukkit.configuration.ConfigurationSection site) {
        Map<String, double[]> m = new LinkedHashMap<>();
        for (String name : site.getKeys(true)) {
            if (!site.isConfigurationSection(name) || !site.contains(name + ".y")) continue;
            m.put(name, new double[]{site.getDouble(name + ".x"), site.getDouble(name + ".y"), site.getDouble(name + ".z"),
                    site.getDouble(name + ".w"), site.getDouble(name + ".p")});
        }
        return m;
    }

    /**
     * Anchors of a finished site that the anchor file does not hold (file lost, or the site was built before anchors
     * were recorded): plans it again off the main thread, without building anything. NPCs stand on these anchors.
     */
    private void recoverAnchors(SitePlanner p, WorldLayout.Site site) {
        World w = world();
        TerrainModel model = terrain.model();
        int minY = w.getMinHeight(), maxY = w.getMaxHeight();
        CompletableFuture.supplyAsync(() -> p.plan(new SiteContext(site, model, minY, maxY)), planner)
                .whenComplete((plan, err) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (closed) return;
                    if (err != null) log.warning("Recovering anchors of " + site.id() + " failed: " + err);
                    else if (!plan.anchors().isEmpty()) anchors(site.id(), plan);
                }));
    }

    private void publishAnchors() {
        if (anchors.isEmpty()) {
            java.io.File f = anchorFile();
            if (f.isFile()) {
                org.bukkit.configuration.file.YamlConfiguration y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f);
                org.bukkit.configuration.ConfigurationSection sec = y.getConfigurationSection("anchors");
                if (sec != null) {
                    for (String site : sec.getKeys(false)) {
                        Map<String, double[]> m = new LinkedHashMap<>();
                        org.bukkit.configuration.ConfigurationSection ss = sec.getConfigurationSection(site);
                        if (ss == null) continue;
                        m.putAll(readAnchors(ss));
                        anchors.put(site, m);
                    }
                }
            }
        }
        Map<String, Location> out = new LinkedHashMap<>();
        World w = world();
        anchors.forEach((site, m) -> m.forEach((name, v) ->
                out.put(site + "." + name, new Location(w, v[0], v[1], v[2], (float) v[3], (float) v[4]))));
        anchorSink.accept(out);
    }

    // ------------------------------------------------------------------ restore

    /**
     * The columns a build writes (its cells and terrain ops) plus the previous build's own footprint (a rebuild that
     * is interrupted before its restore finished still knows what to put back), as a bit set over {@code b}.
     */
    static String footprint(BlockPlan plan, int[] b, BuiltState.Structure old) {
        int w = b[2] - b[0] + 1;
        java.util.BitSet bits = new java.util.BitSet();
        for (long k : plan.cells().keySet()) bits.set((BlockPlan.keyZ(k) - b[1]) * w + (BlockPlan.keyX(k) - b[0]));
        for (BlockPlan.TerrainOp op : plan.terrain()) {
            for (int x = op.x0(); x <= op.x1(); x++) {
                for (int z = op.z0(); z <= op.z1(); z++) if (op.contains(x, z)) bits.set((z - b[1]) * w + (x - b[0]));
            }
        }
        if (old != null && old.footprint != null && old.bbox != null) {
            java.util.BitSet ob = java.util.BitSet.valueOf(java.util.Base64.getDecoder().decode(old.footprint));
            int ow = old.bbox[2] - old.bbox[0] + 1;
            for (int i = ob.nextSetBit(0); i >= 0; i = ob.nextSetBit(i + 1)) {
                int x = old.bbox[0] + i % ow, z = old.bbox[1] + i / ow;
                if (x >= b[0] && x <= b[2] && z >= b[1] && z <= b[3]) bits.set((z - b[1]) * w + (x - b[0]));
            }
        }
        return java.util.Base64.getEncoder().encodeToString(bits.toByteArray());
    }

    /**
     * Restore filter for a previous build: its recorded footprint; for records from before footprints existed, the
     * whole box except the hub town's disc (the hub is built and recorded by {@code HubManager}, not by a site).
     */
    static BlockPlan.ColumnFilter restoreColumns(BuiltState.Structure old) {
        if (old.footprint == null) {
            double r = TerrainModel.HUB_RADIUS + 1;
            return (x, z) -> Math.hypot(x + 0.5, z + 0.5) > r;
        }
        java.util.BitSet mask = java.util.BitSet.valueOf(java.util.Base64.getDecoder().decode(old.footprint));
        int x0 = old.bbox[0], z0 = old.bbox[1], w = old.bbox[2] - old.bbox[0] + 1;
        return (x, z) -> mask.get((z - z0) * w + (x - x0));
    }

    private BlockPlan.RestoreOp restoreOp(BuiltState.Structure old) {
        ResonaChunkGenerator gen = terrain.generator();
        World w = world();
        int minH = w.getMinHeight(), maxH = w.getMaxHeight();
        int y0 = Math.max(minH + 1, old.minY - 1), y1 = Math.min(maxH - 1, old.maxY + 2);
        Map<String, BlockSpec> specs = new java.util.HashMap<>();
        int[] lastXZ = {Integer.MIN_VALUE, Integer.MIN_VALUE};
        Material[][] col = new Material[1][];
        BlockPlan.Restorer src = (x, y, z) -> {
            if (x != lastXZ[0] || z != lastXZ[1]) {
                col[0] = gen.column(x, z, y0, y1, minH, maxH);
                lastXZ[0] = x;
                lastXZ[1] = z;
            }
            Material m = y < y0 || y > y1 ? Material.AIR : col[0][y - y0];
            return specs.computeIfAbsent(m.name(), BlockSpec::of);
        };
        return new BlockPlan.RestoreOp(old.bbox[0], old.bbox[1], old.bbox[2], old.bbox[3], y0, y1, src, restoreColumns(old));
    }

    // ------------------------------------------------------------------ status

    public List<String> statusLines() {
        List<String> out = new ArrayList<>();
        BuiltState s = BuiltState.load(world());
        for (SitePlanner p : Planners.all()) {
            BuiltState.Structure r = s.structures.get(p.site());
            String st = status.getOrDefault(p.site(), r == null ? "not built" : r.phase);
            out.add(String.format(Locale.ROOT, "%s v%d: %s%s", p.site(), p.version(), st,
                    r != null && r.bbox != null ? String.format(Locale.ROOT, " [%d,%d..%d,%d y%d..%d, %d cells]", r.bbox[0], r.bbox[1],
                            r.bbox[2], r.bbox[3], r.minY, r.maxY, r.total) : ""));
        }
        String cur = queue.current();
        if (cur != null) {
            long[] pr = queue.progress();
            out.add("running: " + cur + (pr != null ? " " + pr[0] + "/" + pr[1] : "") + ", queued " + queue.queued());
        }
        return out;
    }
}
