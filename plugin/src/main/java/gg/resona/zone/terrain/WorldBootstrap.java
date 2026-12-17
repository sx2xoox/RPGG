package gg.resona.zone.terrain;

import gg.resona.ResonaPlugin;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;

import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Creates or loads the RESONA continent world (docs/WORLD.md §5.1) before the modules start, and decides whether it
 * is the plugin's main world. Settings: {@code modules/zone.yml → terrain}.
 *
 * <ul>
 *   <li>{@code make-main: auto} — the RPG world becomes the main world unless the server's default world is a
 *       superflat test world (the shared test server stays flat); {@code true}/{@code false} force it.</li>
 *   <li>The world is created only when it is (or will be) the main world, or when its folder already exists, or
 *       {@code terrain.always-load: true}. A flat test server therefore pays nothing.</li>
 *   <li>A frozen world: weather fixed clear, no random ticks (no leaf decay, ice/snow change, grass spread),
 *       ice and snow never form or melt — the generated look stays as built.</li>
 * </ul>
 */
public final class WorldBootstrap implements Listener {

    private static volatile String mainOverride;
    private static volatile TerrainService service;

    private final String worldName;

    private WorldBootstrap(String worldName) {
        this.worldName = worldName;
    }

    /** Name the plugin should treat as {@code world.main}, or {@code fallback} when the RPG world is not main. */
    public static String mainWorldName(String fallback) {
        String o = mainOverride;
        return o != null ? o : fallback;
    }

    /** The terrain service of the loaded RPG world, or null when it is not loaded. */
    public static TerrainService service() {
        return service;
    }

    public static void ensure(ResonaPlugin plugin) {
        Logger log = plugin.getLogger();
        ConfigurationSection cfg = plugin.moduleConfig("zone").getConfigurationSection("terrain");
        if (cfg == null || !cfg.getBoolean("enabled", true)) return;
        String name = cfg.getString("world", "resona");
        World def = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().getFirst();
        String mm = String.valueOf(cfg.get("make-main", "auto")).toLowerCase(java.util.Locale.ROOT);
        boolean makeMain = switch (mm) {
            case "true", "yes", "on" -> true;
            case "false", "no", "off" -> false;
            default -> def == null || def.getWorldType() != WorldType.FLAT;
        };
        boolean exists = Bukkit.getWorld(name) != null || new File(Bukkit.getWorldContainer(), name).isDirectory();
        if (!makeMain && !exists && !cfg.getBoolean("always-load", false)) {
            log.info("[terrain] RPG world '" + name + "' not loaded (default world is flat, make-main: " + mm
                    + "). Set modules/zone.yml terrain.make-main: true to use it.");
            return;
        }
        try {
            long t0 = System.nanoTime();
            WorldLayout layout = WorldLayout.bundled();
            TerrainModel model = new TerrainModel(layout);
            TerrainRaster raster = TerrainRaster.cached(model, new File(plugin.getDataFolder(), "terrain/raster.bin").toPath());
            ResonaBiomeProvider biomes = new ResonaBiomeProvider(model, raster, log);
            if (!biomes.complete() && !cfg.getBoolean("allow-missing-biomes", false)) {
                log.severe("[terrain] the resona_world datapack biomes are missing; not creating '" + name
                        + "' (chunks would be saved with wrong biomes). Check the bootstrapper log line.");
                return;
            }
            ResonaChunkGenerator gen = new ResonaChunkGenerator(model, raster);
            long tModel = (System.nanoTime() - t0) / 1_000_000;
            World w = Bukkit.getWorld(name);
            if (w == null) {
                // FLAT: Paper 26.4 runs a custom generator's generateNoise only when the world's own (delegate)
                // generator is not noise based; with a noise-based delegate the vanilla terrain is generated instead.
                // The flat layers are never used (shouldGenerateNoise() is false).
                w = new WorldCreator(name).seed(layout.seed).environment(World.Environment.NORMAL).type(WorldType.FLAT)
                        .generator(gen).biomeProvider(biomes).generateStructures(false).createWorld();
            }
            if (w == null) {
                log.severe("[terrain] could not create world '" + name + "'");
                return;
            }
            if (!(w.getGenerator() instanceof ResonaChunkGenerator)) {
                log.warning("[terrain] world '" + name + "' was loaded by someone else without the RESONA generator; "
                        + "new chunks will not be RESONA terrain");
            }
            applyRules(w, cfg);
            Bukkit.getPluginManager().registerEvents(new WorldBootstrap(name), plugin);
            service = new TerrainService(plugin, w, model, raster, gen, biomes);
            service.registerCommands();
            if (makeMain) mainOverride = name;
            log.info(String.format("[terrain] world '%s' ready (%s): layout %s, model+raster %d ms (raster %d ms, %.1f MB), main=%s",
                    name, w.getGenerator() instanceof ResonaChunkGenerator ? "RESONA generator" : "foreign generator",
                    layout.hash, tModel, raster.buildMillis, raster.bytes() / 1048576.0, makeMain));
        } catch (Exception e) {
            log.log(Level.SEVERE, "[terrain] failed to set up the RPG world", e);
        }
    }

    private static void applyRules(World w, ConfigurationSection cfg) {
        if (cfg.getBoolean("freeze-world", true)) {
            w.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
            w.setGameRule(GameRules.ADVANCE_WEATHER, false);
            w.setGameRule(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT, 0);
            w.setStorm(false);
            w.setThundering(false);
        }
        int vd = cfg.getInt("view-distance", 0), sd = cfg.getInt("simulation-distance", 0);
        if (vd > 0) w.setViewDistance(vd);
        if (sd > 0) w.setSimulationDistance(sd);
    }

    // ------------------------------------------------------------------ frozen world

    private boolean ours(World w) {
        return w.getName().equals(worldName);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onForm(BlockFormEvent e) {
        if (!ours(e.getBlock().getWorld())) return;
        Material m = e.getNewState().getType();
        // weather freezing and snowfall; entity-made blocks (frost walker, snow golems) are left alone
        if ((m == Material.ICE || m == Material.SNOW) && !(e instanceof org.bukkit.event.block.EntityBlockFormEvent)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) {
        if (!ours(e.getBlock().getWorld())) return;
        Material m = e.getBlock().getType();
        if (m == Material.ICE || m == Material.SNOW || m == Material.SNOW_BLOCK || m == Material.PACKED_ICE) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) {
        if (!ours(e.getBlock().getWorld())) return;
        if (e.getSource().getType() == Material.FIRE || e.getNewState().getType() == Material.FIRE) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) {
        if (ours(e.getBlock().getWorld())) e.setCancelled(true);
    }
}
