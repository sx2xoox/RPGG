package gg.resona.zone;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Text;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.data.ZoneCharacterData;
import gg.resona.zone.logic.Compass;
import gg.resona.zone.logic.DangerLevel;
import gg.resona.zone.logic.PointIndex;
import gg.resona.zone.logic.ZoneIndex;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneRules;
import gg.resona.zone.model.ZoneType;
import gg.resona.zone.runtime.ZoneTracker;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Zones, points of interest and hub anchors. Published through {@code plugin.services()}.
 *
 * <p>Lookups are cheap: zone candidates are cached per chunk, so {@link #zoneAt(Location)} may be called from hot paths
 * (damage, spawning, HUD). Zone ids accept aliases everywhere ({@link #canonical(String)}).
 */
public final class ZoneService {

    /** Per-character discovery and waystone progress. */
    public static final DataKey<ZoneCharacterData> DATA = DataKey.character("zone.progress", ZoneCharacterData.class,
            ZoneCharacterData::new);

    private final ResonaPlugin plugin;
    private final ContentRegistry<ZoneDef> zones;
    private final ContentRegistry<PoiDef> pois;
    private final List<Predicate<Block>> interactionWhitelist = new CopyOnWriteArrayList<>();
    private volatile ZoneConfig config;
    private volatile ZoneIndex index = ZoneIndex.empty();
    private volatile Map<String, ZoneDef> byAlias = Map.of();
    private volatile PointIndex<PoiDef> poiIndex = new PointIndex<>(List.of(), null);
    private volatile Map<String, Location> anchors = Map.of();
    private ZoneTracker tracker;

    ZoneService(ResonaPlugin plugin, ZoneConfig config, ContentRegistry<ZoneDef> zones, ContentRegistry<PoiDef> pois) {
        this.plugin = plugin;
        this.config = config;
        this.zones = zones;
        this.pois = pois;
    }

    void tracker(ZoneTracker tracker) {
        this.tracker = tracker;
    }

    void config(ZoneConfig config) {
        this.config = config;
    }

    public ZoneConfig config() {
        return config;
    }

    /** Rebuilds indexes from the current registries (after every content load). */
    void rebuild() {
        String main = plugin.mainWorld().getName();
        index = new ZoneIndex(zones.all(), main, config.cacheChunks());
        Map<String, ZoneDef> a = new HashMap<>();
        for (ZoneDef z : zones.all()) {
            a.put(z.id(), z);
            for (String alias : z.aliases()) a.putIfAbsent(alias, z);
        }
        byAlias = Map.copyOf(a);
        poiIndex = PointIndex.of(pois.all(), p -> p.world() == null ? main : p.world(), PoiDef::x, PoiDef::z, PoiDef::radius);
    }

    void anchors(Map<String, Location> anchors) {
        this.hubAnchors = new LinkedHashMap<>(anchors);
        publishAnchors();
    }

    /**
     * Anchors of structures built on the RPG continent (gg.resona.zone.build), named {@code <site>.<anchor>}, merged
     * after the hub's. Replaces the previous site anchors.
     */
    public void siteAnchors(Map<String, Location> anchors) {
        this.siteAnchors = new LinkedHashMap<>(anchors);
        publishAnchors();
    }

    private Map<String, Location> hubAnchors = new LinkedHashMap<>();
    private Map<String, Location> siteAnchors = new LinkedHashMap<>();

    private void publishAnchors() {
        Map<String, Location> all = new LinkedHashMap<>(hubAnchors);
        siteAnchors.forEach(all::putIfAbsent);
        this.anchors = Collections.unmodifiableMap(all);
    }

    // ------------------------------------------------------------------ zones

    public Collection<ZoneDef> zones() {
        return zones.all();
    }

    /** Zone by id or alias. */
    public Optional<ZoneDef> zone(String idOrAlias) {
        return idOrAlias == null ? Optional.empty() : Optional.ofNullable(byAlias.get(idOrAlias));
    }

    /** Canonical zone id for an id or alias, or null when unknown. */
    public @Nullable String canonical(String idOrAlias) {
        ZoneDef z = idOrAlias == null ? null : byAlias.get(idOrAlias);
        return z == null ? null : z.id();
    }

    /** Highest-priority zone containing the location, or null. */
    public @Nullable ZoneDef zoneAt(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        return index.resolve(loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ());
    }

    public @Nullable ZoneDef zoneAt(World world, double x, double y, double z) {
        return index.resolve(world.getName(), x, y, z);
    }

    /** Every zone containing the location, highest priority first. */
    public List<ZoneDef> stack(Location loc) {
        if (loc == null || loc.getWorld() == null) return List.of();
        return index.stack(loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ());
    }

    /** The zone the player is tracked in (updated on movement), or null. For HUDs. */
    public @Nullable ZoneDef currentZone(Player player) {
        return tracker == null ? null : tracker.current(player);
    }

    /** Effective rules at a location: the top zone's, or {@link ZoneRules#DEFAULT}. */
    public ZoneRules rules(Location loc) {
        ZoneDef z = zoneAt(loc);
        return z == null ? ZoneRules.DEFAULT : z.rules();
    }

    /** Suggested monster level at a location (0 when the zone has no level range). */
    public int levelAt(Location loc) {
        ZoneDef z = zoneAt(loc);
        return z == null ? 0 : z.levelAt(loc.getX(), loc.getZ());
    }

    public DangerLevel danger(int playerLevel, ZoneDef zone) {
        return DangerLevel.of(playerLevel, zone.levelMin(), zone.levelMax());
    }

    /** Zone name in its palette color. */
    public Component displayName(ZoneDef zone) {
        return Text.mm(zone.name()).color(Text.color(zone.color()));
    }

    /** Whether world rules (adventure mode, protection) apply in this world. */
    public boolean isRpgWorld(World world) {
        if (world == null) return false;
        if (!plugin.isPersistentWorld(world)) return true;
        String name = world.getName();
        return name.equals(plugin.mainWorld().getName()) || config.rpgWorlds().contains(name);
    }

    ZoneIndex index() {
        return index;
    }

    /** True when the chunk touches a zone players may not enter (movement there is checked on every block). */
    public boolean nearBorder(World world, int cx, int cz) {
        return index.nearBorder(world.getName(), cx, cz);
    }

    public boolean canEnter(Location loc) {
        ZoneDef z = zoneAt(loc);
        return z == null || z.rules().enterable();
    }

    /** Whether the player may break/place blocks at the location (build zones, creative, bypass permission). */
    public boolean canBuild(Player player, Location loc) {
        if (player.getGameMode() == org.bukkit.GameMode.CREATIVE || player.hasPermission("resona.zone.bypass")) return true;
        if (!isRpgWorld(loc.getWorld())) return true;
        return rules(loc).build();
    }

    // ------------------------------------------------------------------ interaction whitelist

    /**
     * Lets other modules open up blocks that world protection would otherwise deny (e.g. gathering nodes, quest
     * levers). The predicate runs on the main thread for every right-click on a block in an RPG world.
     */
    public void allowInteraction(Predicate<Block> predicate) {
        interactionWhitelist.add(predicate);
    }

    public void removeInteraction(Predicate<Block> predicate) {
        interactionWhitelist.remove(predicate);
    }

    public boolean whitelisted(Block block) {
        for (Predicate<Block> p : interactionWhitelist) {
            try {
                if (p.test(block)) return true;
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Zone interaction predicate failed: " + e);
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ discovery

    public Set<String> discoveredZones(PlayerSession s) {
        return s.hasCharacter() ? Collections.unmodifiableSet(s.character().peek(DATA).zones) : Set.of();
    }

    public boolean hasDiscovered(PlayerSession s, String zoneIdOrAlias) {
        String id = canonical(zoneIdOrAlias);
        return id != null && s.hasCharacter() && s.character().peek(DATA).zones.contains(id);
    }

    public Set<String> discoveredPois(PlayerSession s) {
        return s.hasCharacter() ? Collections.unmodifiableSet(s.character().peek(DATA).pois) : Set.of();
    }

    // ------------------------------------------------------------------ points of interest

    public Collection<PoiDef> pois() {
        return pois.all();
    }

    public Optional<PoiDef> poi(String id) {
        return pois.find(id);
    }

    /** Points of interest whose radius may cover the location (bucketed by chunk). */
    public List<PoiDef> poisNear(Location loc) {
        if (loc.getWorld() == null) return List.of();
        return poiIndex.bucket(loc.getWorld().getName(), loc.getX(), loc.getZ());
    }

    /** World of a POI as a Bukkit world (null when not loaded). */
    public @Nullable World world(PoiDef p) {
        return p.world() == null ? plugin.mainWorld() : plugin.getServer().getWorld(p.world());
    }

    // ------------------------------------------------------------------ anchors

    /** Named hub anchor (NPC spots, spawn, training dummies, ...). */
    public Optional<Location> anchor(String name) {
        Location l = anchors.get(name);
        return l == null ? Optional.empty() : Optional.of(l.clone());
    }

    /** All anchors whose name starts with {@code prefix} (e.g. "training_dummy_"), in file order. */
    public List<Location> anchors(String prefix) {
        List<Location> out = new ArrayList<>();
        for (Map.Entry<String, Location> e : anchors.entrySet()) {
            if (e.getKey().startsWith(prefix)) out.add(e.getValue().clone());
        }
        return out;
    }

    /** Every anchor by name. */
    public Map<String, Location> anchors() {
        Map<String, Location> out = new LinkedHashMap<>();
        anchors.forEach((k, v) -> out.put(k, v.clone()));
        return out;
    }

    // ------------------------------------------------------------------ compass

    /** Bearing and distance from the player to a target, relative to where the player looks. */
    public Compass.Reading bearing(Player player, Location target) {
        Location p = player.getLocation();
        return Compass.read(p.getX(), p.getY(), p.getZ(), p.getYaw(), target.getX(), target.getY(), target.getZ());
    }

    /** Zone type helper for other modules. */
    public boolean isSafe(Location loc) {
        ZoneDef z = zoneAt(loc);
        return z != null && (z.type() == ZoneType.SAFE_TOWN || !z.rules().pvp() && !z.rules().mobSpawning());
    }
}
