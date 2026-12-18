package gg.resona.zone.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.zone.ZoneConfig;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BuildQueue;
import gg.resona.zone.worldgen.BuiltState;
import gg.resona.zone.worldgen.HubPlanner;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Generates the starter hub once per world and keeps the hub anchors: {@code plugins/Resona/zone/hub_anchors.yml} is
 * written from the plan and is authoritative afterwards (edit it when a hand-built map replaces the generated hub).
 * Also points {@code world.spawn} / {@code world.limbo} of the plugin config at the hub.
 */
public final class HubManager {

    /** Bump when the hub plan changes in a way existing worlds should receive (rebuilt in place on next start). */
    public static final int VERSION = 5;

    private final ResonaPlugin plugin;
    private final BuildQueue queue;
    private final Logger log;
    private final File anchorFile;
    private final Consumer<Map<String, Location>> publish;

    public HubManager(ResonaPlugin plugin, BuildQueue queue, Consumer<Map<String, Location>> publish) {
        this.plugin = plugin;
        this.queue = queue;
        this.log = plugin.getLogger();
        this.anchorFile = new File(plugin.getDataFolder(), "zone/hub_anchors.yml");
        this.publish = publish;
    }

    public World world(ZoneConfig cfg) {
        if (cfg.hubWorld() != null && !cfg.hubWorld().isBlank()) {
            World w = plugin.getServer().getWorld(cfg.hubWorld());
            if (w != null) return w;
            log.warning("modules/zone.yml hub.world '" + cfg.hubWorld() + "' is not loaded; using the main world");
        }
        return plugin.mainWorld();
    }

    /**
     * Loads anchors and queues generation when the world has no hub (or an older hub version).
     *
     * @return completes when the hub is ready (immediately when nothing had to be built)
     */
    public CompletableFuture<Void> start(ZoneConfig cfg, boolean force) {
        World world = world(cfg);
        BuiltState state = BuiltState.load(world);
        Map<String, Location> fileAnchors = readAnchors();
        boolean built = state.hub != null;
        boolean needsBuild = cfg.hubGenerate() && (force || !built || state.hub.version < VERSION || state.hub.builtAt == 0);
        if (!needsBuild) {
            Map<String, Location> anchors = fileAnchors;
            if (anchors.isEmpty() && built) {
                anchors = toLocations(world, HubPlanner.plan(state.hub.x, state.hub.baseY, state.hub.z, world.getMinHeight(),
                        world.getMaxHeight()));
                writeAnchors(world, anchors);
            }
            apply(cfg, anchors);
            return CompletableFuture.completedFuture(null);
        }
        int cx = built ? state.hub.x : cfg.hubX();
        int cz = built ? state.hub.z : cfg.hubZ();
        Integer knownBase = built ? state.hub.baseY : null;
        if (!fileAnchors.isEmpty()) apply(cfg, fileAnchors);
        return queue.submit("hub", world, cx, cz, w -> {
            // sampled 10 south of the center: off the bell (r 5.4) and the limbo room's footprint (17×17)
            int base = knownBase != null ? knownBase : groundBelowRooms(w, cx, cz + 10);
            base = Math.clamp(base, w.getMinHeight() + 4, w.getMaxHeight() - 64);
            BlockPlan plan = HubPlanner.plan(cx, base, cz, w.getMinHeight(), w.getMaxHeight());
            Map<String, Location> anchors = toLocations(w, plan);
            writeAnchors(w, anchors);
            apply(cfg, anchors);
            log.info("Generating hub at " + cx + "," + base + "," + cz + " (" + plan.cells().size() + " blocks planned)");
            BuiltState s = BuiltState.load(w);
            BuiltState.Hub h = new BuiltState.Hub();
            h.x = cx;
            h.z = cz;
            h.baseY = base;
            h.version = VERSION;
            h.builtAt = 0;
            s.hub = h;
            // The hub terrain pass resets every column it covers, so shrines standing on it must be placed again.
            double reach = HubPlanner.RADIUS + 1.0;
            for (BuiltState.Shrine r : s.shrines.values()) {
                if (Math.hypot(r.x - cx, r.z - cz) <= reach) r.signature = null;
            }
            s.save(w);
            return plan;
        }).thenAccept(plan -> {
            BuiltState s = BuiltState.load(world);
            if (s.hub != null) {
                s.hub.builtAt = System.currentTimeMillis();
                s.save(world);
            }
        });
    }

    /**
     * Ground height near the hub center, skipping floating rooms. A hub whose record was lost (server killed before the
     * world saved its PDC) still has its limbo room high above the plaza and the bell above the plinth; the plain height
     * map at the center then put the new hub on the limbo roof (seen: hub rebuilt at Y 256). The caller samples a column
     * off both, and any solid run with an air gap of 16+ below it is skipped as well.
     */
    static int groundBelowRooms(World w, int x, int z) {
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        int min = w.getMinHeight();
        while (y > min + 16) {
            int bottom = y;
            while (bottom > min && !w.getBlockAt(x, bottom - 1, z).isEmpty()) bottom--;
            int gap = 0;
            while (bottom - 1 - gap > min && w.getBlockAt(x, bottom - 1 - gap, z).isEmpty()) gap++;
            if (gap < 16 || bottom - 1 - gap <= min) return y;
            y = bottom - 1 - gap;
        }
        return y;
    }

    private static Map<String, Location> toLocations(World w, BlockPlan plan) {
        Map<String, Location> out = new LinkedHashMap<>();
        for (BlockPlan.Anchor a : plan.anchors().values()) {
            out.put(a.name(), new Location(w, a.x(), a.y(), a.z(), a.yaw(), a.pitch()));
        }
        return out;
    }

    private void apply(ZoneConfig cfg, Map<String, Location> anchors) {
        publish.accept(anchors);
        if (!cfg.manageSpawn()) return;
        boolean changed = false;
        Location spawn = anchors.get("spawn");
        Location limbo = anchors.get("limbo");
        if (spawn != null) {
            changed |= writeLocation("world.spawn", spawn);
            World w = spawn.getWorld();
            if (w != null && w.equals(plugin.mainWorld())) w.setSpawnLocation(spawn);
        }
        if (limbo != null) changed |= writeLocation("world.limbo", limbo);
        if (changed) plugin.saveConfig();
    }

    private boolean writeLocation(String path, Location l) {
        ConfigurationSection cur = plugin.getConfig().getConfigurationSection(path);
        if (cur != null && Math.abs(cur.getDouble("x") - l.getX()) < 1e-6 && Math.abs(cur.getDouble("y") - l.getY()) < 1e-6
                && Math.abs(cur.getDouble("z") - l.getZ()) < 1e-6 && Math.abs(cur.getDouble("yaw") - l.getYaw()) < 1e-3
                && Math.abs(cur.getDouble("pitch") - l.getPitch()) < 1e-3) {
            return false;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", l.getX());
        m.put("y", l.getY());
        m.put("z", l.getZ());
        m.put("yaw", (double) l.getYaw());
        m.put("pitch", (double) l.getPitch());
        plugin.getConfig().set(path, null);
        plugin.getConfig().createSection(path, m);
        return true;
    }

    // ------------------------------------------------------------------ anchor file

    public File anchorFile() {
        return anchorFile;
    }

    /** Anchors from the file; empty when it does not exist or names no loaded world. */
    public Map<String, Location> readAnchors() {
        Map<String, Location> out = new LinkedHashMap<>();
        if (!anchorFile.isFile()) return out;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(anchorFile);
        String worldName = y.getString("world", "");
        World w = worldName.isEmpty() ? plugin.mainWorld() : plugin.getServer().getWorld(worldName);
        if (w == null) {
            log.warning(anchorFile.getName() + ": world '" + worldName + "' is not loaded");
            return out;
        }
        ConfigurationSection sec = y.getConfigurationSection("anchors");
        if (sec == null) return out;
        for (String name : sec.getKeys(false)) {
            ConfigurationSection a = sec.getConfigurationSection(name);
            if (a == null) continue;
            out.put(name, new Location(w, a.getDouble("x"), a.getDouble("y"), a.getDouble("z"),
                    (float) a.getDouble("yaw"), (float) a.getDouble("pitch")));
        }
        return out;
    }

    private void writeAnchors(World w, Map<String, Location> anchors) {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(
                "RESONA 허브 앵커 (zone 모듈). NPC·스폰·훈련 허수아비 위치.",
                "허브 자동 생성 시 기록되며, 이후에는 이 파일이 기준이다. 실제 맵을 쓰면 좌표를 직접 고친다.",
                "/rpgzone rebuild hub 는 이 파일을 다시 쓴다."));
        y.set("world", w.getName());
        for (Map.Entry<String, Location> e : anchors.entrySet()) {
            Location l = e.getValue();
            String p = "anchors." + e.getKey();
            y.set(p + ".x", round(l.getX()));
            y.set(p + ".y", round(l.getY()));
            y.set(p + ".z", round(l.getZ()));
            y.set(p + ".yaw", round(l.getYaw()));
            y.set(p + ".pitch", round(l.getPitch()));
        }
        try {
            File dir = anchorFile.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create " + dir);
            y.save(anchorFile);
        } catch (IOException e) {
            log.warning("Cannot write " + anchorFile + ": " + e.getMessage());
        }
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
