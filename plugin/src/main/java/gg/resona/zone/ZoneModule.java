package gg.resona.zone;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.hook.PvpRule;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.mob.MobService;
import gg.resona.mob.hook.ZoneArea;
import gg.resona.mob.hook.ZoneLookup;
import gg.resona.zone.worldgen.BuildQueue;
import gg.resona.zone.content.PoiParser;
import gg.resona.zone.content.WaystoneParser;
import gg.resona.zone.content.ZoneParser;
import gg.resona.zone.content.ZoneValidator;
import gg.resona.zone.menu.PackModels;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.core.action.ActionRegistry;
import gg.resona.zone.map.MapCommand;
import gg.resona.zone.map.MapViews;
import gg.resona.zone.map.WorldMapService;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import gg.resona.zone.logic.Compass;
import gg.resona.zone.runtime.CombatRules;
import gg.resona.zone.runtime.HubManager;
import gg.resona.zone.runtime.WorldRules;
import gg.resona.zone.runtime.ZoneTracker;
import gg.resona.zone.terrain.TerrainRaster;
import gg.resona.zone.terrain.TerrainService;
import gg.resona.zone.terrain.WorldBootstrap;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.PluginManager;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Zones, points of interest, waystones, world rules and the starter hub. Publishes {@link ZoneService} and
 * {@link WaystoneService}; registers the combat PvP/level/respawn hooks and the mob module's zone lookup.
 */
public final class ZoneModule implements RpgModule {

    /** Sockets painted on {@code menu.bg.waystones}. */
    public static final Set<Integer> MAP_SOCKETS = Set.of(2, 3, 7, 16, 13, 22, 19, 28, 24, 33, 30, 31, 36, 37, 40, 41);

    private ResonaPlugin plugin;
    private ZoneConfig config;
    private ContentRegistry<ZoneDef> zoneReg;
    private ContentRegistry<PoiDef> poiReg;
    private ContentRegistry<WaystoneDef> waystoneReg;
    private BuildQueue queue;
    private ZoneService zones;
    private WaystoneService waystones;
    private ZoneTracker tracker;
    private WorldRules rules;
    private CombatRules combatRules;
    private HubManager hub;
    private gg.resona.zone.build.StructureService structures;
    private PvpRule pvpRule;
    private WorldMapService maps;
    private boolean started;

    @Override
    public String id() {
        return "zone";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        this.plugin = plugin;
        config = ZoneConfig.load(plugin.moduleConfig("zone"), plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            PackModels.load(pack, plugin.getLogger());
        }
        zoneReg = plugin.content().register("zones", new ZoneParser(ZoneModule::isBlock, ZoneModule::isSound));
        poiReg = plugin.content().register("points_of_interest", new PoiParser());
        waystoneReg = plugin.content().register("waystones", new WaystoneParser());

        queue = new BuildQueue(plugin, plugin.getLogger(), config.buildMillisPerTick());
        zones = new ZoneService(plugin, config, zoneReg, poiReg);
        waystones = new WaystoneService(plugin, zones, waystoneReg, queue);
        tracker = new ZoneTracker(plugin, zones);
        zones.tracker(tracker);
        rules = new WorldRules(plugin, zones);
        combatRules = new CombatRules(zones);
        hub = new HubManager(plugin, queue, zones::anchors);

        plugin.services().register(ZoneService.class, zones);
        plugin.services().register(WaystoneService.class, waystones);

        PluginManager pm = plugin.getServer().getPluginManager();
        pm.registerEvents(tracker, plugin);
        pm.registerEvents(rules, plugin);
        pm.registerEvents(waystones, plugin);
        pm.registerEvents(combatRules, plugin);

        plugin.content().validator(this::onContentLoaded);
        hookCombat();
        hookMobs();
        new ZoneCommands(this, zones, waystones).register(plugin.commands());
        maps = new WorldMapService(plugin, zones, waystones, loadMapViews(plugin));
        plugin.services().register(WorldMapService.class, maps);
        new MapCommand(maps).register(plugin.commands());
        ActionRegistry.of(plugin.services()).register("map", (p, arg) -> maps.open(p), String::isEmpty, "월드맵");
        maps.start();

        tracker.start();
        waystones.start();
        rules.applyGameRules();
    }

    private static MapViews loadMapViews(ResonaPlugin plugin) throws Exception {
        try (var y = new InputStreamReader(plugin.getResource("world/map_views.yml"), StandardCharsets.UTF_8);
             var a = new InputStreamReader(plugin.getResource("world/map_art.json"), StandardCharsets.UTF_8)) {
            return MapViews.load(y, a);
        }
    }

    private static boolean isBlock(String name) {
        Material m = Material.matchMaterial(name);
        return m != null && m.isBlock();
    }

    /** Vanilla keys must name a real sound; other namespaces come from the resource pack and are accepted. */
    private static boolean isSound(String key) {
        if (key == null || !Key.parseable(key)) return false;
        Key k = Key.key(key);
        return !Key.MINECRAFT_NAMESPACE.equals(k.namespace()) || Registry.SOUNDS.get(k) != null;
    }

    private void onContentLoaded(ContentIssues issues) {
        ZoneValidator.validate(zoneReg.asMap(), waystoneReg.asMap(), poiReg.asMap(), MAP_SOCKETS,
                plugin.mainWorld().getName(), issues);
        zones.rebuild();
        waystones.rebuild();
        tracker.refreshAll();
        if (!started) {
            started = true;
            hub.start(config, false).whenComplete((v, e) -> waystones.ensureBuilt(false)
                    .whenComplete((v2, e2) -> startStructures()));
        } else {
            waystones.ensureBuilt(false);
        }
    }

    /** Continent structures (towns, statues, landmarks — docs/WORLD.md §8) once the hub and shrines are queued. */
    private void startStructures() {
        gg.resona.zone.terrain.TerrainService t = gg.resona.zone.terrain.WorldBootstrap.service();
        if (t == null || !plugin.moduleConfig("zone").getBoolean("terrain.structures.enabled", true)) return;
        if (t.world() != plugin.mainWorld() && !plugin.moduleConfig("zone").getBoolean("terrain.always-load", false)) return;
        structures = new gg.resona.zone.build.StructureService(plugin, queue, t,
                plugin.moduleConfig("zone").getInt("terrain.structures.millis-per-tick", 12),
                plugin.moduleConfig("zone").getInt("terrain.structures.millis-with-players", 6), zones::siteAnchors)
                .onlyRegions(plugin.moduleConfig("zone").getStringList("terrain.structures.regions"));
        structures.start();
    }

    private void hookCombat() {
        CombatService combat = plugin.services().find(CombatService.class).orElse(null);
        if (combat == null) return;
        pvpRule = (attacker, victim) -> zones.rules(attacker.getLocation()).pvp() && zones.rules(victim.getLocation()).pvp();
        combat.addPvpRule(pvpRule);
        combat.zoneLevelHook(zones::levelAt);
        combat.respawnPointProvider((session, death) -> waystones.respawnPoint(session));
    }

    private void hookMobs() {
        MobService mobs = plugin.services().find(MobService.class).orElse(null);
        if (mobs == null) return;
        mobs.zoneLookup(new ZoneLookup() {
            @Override
            public String zoneAt(Location location) {
                ZoneDef z = zones.zoneAt(location);
                if (z == null || z.type() == ZoneType.SAFE_TOWN || z.type() == ZoneType.UNCHARTED) return null;
                return mobId(z);
            }

            @Override
            public int levelAt(Location location) {
                return zones.levelAt(location);
            }

            @Override
            public Component fromShrine(Location at) {
                WaystoneDef best = null;
                double dist = Double.MAX_VALUE;
                for (WaystoneDef d : waystones.waystones()) {
                    if (d.world() != null ? !d.world().equals(at.getWorld().getName()) : at.getWorld() != plugin.mainWorld()) continue;
                    double r = Math.hypot(at.getX() - d.x(), at.getZ() - d.z());
                    if (r < dist) {
                        best = d;
                        dist = r;
                    }
                }
                if (best == null) return null;
                String wind = Compass.WINDS[Compass.wind8(Compass.bearing(best.x(), best.z(), at.getX(), at.getZ()))];
                return Messages.get("zone.from_shrine", Text.ph("name", Text.mm(best.name())),
                        Text.ph("direction", Messages.get("zone.compass." + wind)),
                        Text.ph("distance", Math.max(10, Math.round(dist / 10) * 10)));
            }

            @Override
            public ZoneArea area(String zone) {
                ZoneDef z = zones.zone(zone).orElse(null);
                if (z == null) return null;
                World w = z.world() == null ? plugin.mainWorld() : plugin.getServer().getWorld(z.world());
                if (w == null) return null;
                return new ZoneArea() {
                    @Override
                    public World world() {
                        return w;
                    }

                    @Override
                    public boolean contains(double x, double zz) {
                        ZoneDef top = zones.index().resolveColumn(w.getName(), x, zz);
                        return top != null && top.id().equals(z.id());
                    }

                    @Override
                    public double[] sample(RandomGenerator rng) {
                        return z.shape().sample(rng);
                    }

                    @Override
                    public double relief(double x, double zz, double radius) {
                        TerrainRaster raster = raster(w);
                        return raster == null ? 0 : raster.relief(x, zz, radius);
                    }

                    @Override
                    public boolean onGround(double x, double y, double zz) {
                        TerrainRaster raster = raster(w);
                        return raster == null
                                || Math.abs(y - raster.ground((int) Math.floor(x), (int) Math.floor(zz))) <= ON_GROUND;
                    }
                };
            }
        });
    }

    /** Blocks a floor may lie off the terrain raster (one sample per 4×4 cell) and still be the natural ground. */
    private static final int ON_GROUND = 5;

    /** The terrain raster of the main world; null for any other world. */
    private static TerrainRaster raster(World w) {
        TerrainService t = WorldBootstrap.service();
        return t != null && t.world() == w ? t.raster() : null;
    }

    /** The id the mob module knows a zone by: its first alias (spawn group ids), else the zone id. */
    static String mobId(ZoneDef z) {
        return z.aliases().isEmpty() ? z.id() : z.aliases().getFirst();
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        config = ZoneConfig.load(plugin.moduleConfig("zone"), plugin.getLogger());
        zones.config(config);
        rules.applyGameRules();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (tracker != null) tracker.stop();
        if (maps != null) maps.stop();
        if (waystones != null) waystones.stop();
        if (structures != null) structures.close();
        if (queue != null) queue.close();
        CombatService combat = plugin.services().find(CombatService.class).orElse(null);
        if (combat != null && pvpRule != null) combat.removePvpRule(pvpRule);
        if (tracker != null) HandlerList.unregisterAll(tracker);
        if (rules != null) HandlerList.unregisterAll(rules);
        if (waystones != null) HandlerList.unregisterAll(waystones);
        if (combatRules != null) HandlerList.unregisterAll(combatRules);
    }

    // ------------------------------------------------------------------ used by commands

    ResonaPlugin plugin() {
        return plugin;
    }

    BuildQueue queue() {
        return queue;
    }

    void rebuildHub() {
        hub.start(config, true).whenComplete((v, e) -> waystones.ensureBuilt(true));
    }

    void rebuildWaystones() {
        waystones.rebuild();
        waystones.ensureBuilt(true);
    }

    /** Picks up runtime waystone changes and builds what is missing. */
    void refreshWaystones() {
        waystones.rebuild();
        waystones.ensureBuilt(false);
    }
}
