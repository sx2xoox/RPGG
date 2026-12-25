package gg.resona.npc.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import gg.resona.npc.NpcConfig;
import gg.resona.npc.hook.QuestMarker;
import gg.resona.npc.logic.GroundFinder;
import gg.resona.npc.logic.LookMath;
import gg.resona.npc.logic.NpcGrid;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.Placement;
import gg.resona.ui.world.PlateBands;
import gg.resona.ui.world.WorldPlate;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.WaystoneDef;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * Keeps every NPC standing where its content says: resolves placements (hub anchors, waystones, landmarks, ground),
 * spawns non-persistent mannequins in loaded chunks, respawns missing ones, removes orphans, and animates heads
 * and idle gestures for NPCs with players nearby. Main thread only.
 */
public final class NpcRuntime implements Listener {

    private final ResonaPlugin plugin;
    private final NpcEntities entities;
    private NpcConfig config;
    private final Map<String, NpcHandle> handles = new LinkedHashMap<>();
    private final Map<Long, List<NpcHandle>> byChunk = new HashMap<>();
    private final NpcGrid<NpcHandle> grid = new NpcGrid<>();
    private final List<BukkitTask> tasks = new ArrayList<>();
    private Consumer<NpcHandle> onSpawn = h -> {
    };
    private Consumer<NpcHandle> onDespawn = h -> {
    };
    /** NPCs that are elsewhere for now (a duelist in a duel): not spawned until they are back. */
    private final java.util.Set<String> away = new java.util.HashSet<>();
    private long tick;

    public NpcRuntime(ResonaPlugin plugin, NpcConfig config, PackTextures textures) {
        this.plugin = plugin;
        this.config = config;
        this.entities = new NpcEntities(() -> this.config, textures,
                () -> plugin.services().find(ItemService.class).orElse(null),
                id -> plugin.services().find(gg.resona.mob.MobService.class).flatMap(s -> s.def(id))
                        .map(gg.resona.mob.model.MobDef::body).orElse(null), plugin.getLogger());
    }

    void listeners(Consumer<NpcHandle> onSpawn, Consumer<NpcHandle> onDespawn) {
        this.onSpawn = onSpawn;
        this.onDespawn = onDespawn;
    }

    NpcEntities entities() {
        return entities;
    }

    public void config(NpcConfig c) {
        boolean restartTasks = c.lookInterval() != config.lookInterval() || c.respawnInterval() != config.respawnInterval();
        boolean replate = !c.bands().equals(config.bands()) || !c.plateOverrides().equals(config.plateOverrides())
                || c.plateHeight() != config.plateHeight() || c.plateHysteresis() != config.plateHysteresis()
                || !c.headLift().equals(config.headLift());
        this.config = c;
        if (replate && !handles.isEmpty()) respawn(null);
        if (restartTasks && !tasks.isEmpty()) {
            stopTasks();
            start();
        }
    }

    public void start() {
        tasks.add(plugin.getServer().getScheduler().runTaskTimer(plugin, this::maintain, 20L, config.respawnInterval()));
        tasks.add(plugin.getServer().getScheduler().runTaskTimer(plugin, this::animate, 5L, config.lookInterval()));
        removeOrphans();
    }

    private void stopTasks() {
        for (BukkitTask t : tasks) t.cancel();
        tasks.clear();
    }

    public void stop() {
        stopTasks();
        for (NpcHandle h : handles.values()) despawn(h);
        handles.clear();
        byChunk.clear();
        grid.clear();
    }

    // ------------------------------------------------------------------ content

    /** Applies freshly loaded definitions: unchanged NPCs stay, changed ones are rebuilt, removed ones vanish. */
    public void reconcile(Collection<NpcDef> defs) {
        Map<String, NpcDef> next = new LinkedHashMap<>();
        for (NpcDef d : defs) next.put(d.id(), d);
        for (var it = handles.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, NpcHandle> e = it.next();
            NpcDef d = next.get(e.getKey());
            if (d == null || !d.equals(e.getValue().def)) {
                despawn(e.getValue());
                it.remove();
            }
        }
        for (NpcDef d : next.values()) handles.computeIfAbsent(d.id(), k -> new NpcHandle(d));
        // keep content order
        Map<String, NpcHandle> ordered = new LinkedHashMap<>();
        for (NpcDef d : next.values()) ordered.put(d.id(), handles.get(d.id()));
        handles.clear();
        handles.putAll(ordered);
        reindex();
        maintain();
    }

    public Collection<NpcHandle> handles() {
        return handles.values();
    }

    NpcHandle handle(String id) {
        return handles.get(id);
    }

    NpcGrid<NpcHandle> grid() {
        return grid;
    }

    /** Despawns and respawns NPCs (all when id is null). Placements are resolved again. */
    public int respawn(String id) {
        int n = 0;
        for (NpcHandle h : handles.values()) {
            if (id != null && !id.equals(h.id())) continue;
            despawn(h);
            h.home = null;
            h.warnedUnresolved = false;
            n++;
        }
        reindex();
        maintain();
        return n;
    }

    /** Re-applies skins (after the pack texture list was re-read). */
    public int refreshSkins() {
        int n = 0;
        for (NpcHandle h : handles.values()) {
            if (!h.spawned()) continue;
            h.entity.setProfile(entities.profile(h.def));
            n++;
        }
        return n;
    }

    private void reindex() {
        byChunk.clear();
        grid.clear();
        for (NpcHandle h : handles.values()) {
            if (h.home == null) continue;
            byChunk.computeIfAbsent(chunkKey(h.home.getWorld().getName(), h.chunkX(), h.chunkZ()), k -> new ArrayList<>()).add(h);
            grid.put(h.home.getWorld().getName(), h, h.home.getX(), h.home.getY(), h.home.getZ());
        }
    }

    private static long chunkKey(String world, int cx, int cz) {
        return (((long) cx) << 32 ^ (cz & 0xffffffffL)) * 31 + world.hashCode();
    }

    // ------------------------------------------------------------------ placement

    /** Resolves the standing location, or null while it cannot be known yet. Never loads chunks. */
    private Location resolve(NpcHandle h) {
        Placement p = h.def.placement();
        ZoneService zones = plugin.services().find(ZoneService.class).orElse(null);
        switch (p.kind()) {
            case ANCHOR -> {
                if (zones == null) return null;
                Location a = zones.anchor(p.ref()).orElse(null);
                if (a == null || a.getWorld() == null) return null;
                if (p.groundSnap()) {
                    Location g = ground(h, a.getWorld(), a.getX(), a.getZ(), a.getBlockY(), p);
                    if (g != null && !p.hasYaw()) g.setYaw(a.getYaw());
                    return g;
                }
                Location l = a.clone().add(p.x(), p.y(), p.z());
                if (p.hasYaw()) l.setYaw(p.yaw());
                l.setPitch(0);
                return l;
            }
            case WAYSTONE -> {
                WaystoneService ws = plugin.services().find(WaystoneService.class).orElse(null);
                if (ws == null) return null;
                WaystoneDef w = ws.waystone(p.ref()).orElse(null);
                WaystoneService.Site site = ws.site(p.ref()).orElse(null);
                if (w == null || site == null) return null;
                World world = plugin.getServer().getWorld(site.world());
                return ground(h, world, w.x() + 0.5, w.z() + 0.5, site.floorY() == null ? null : site.floorY() + 1, p);
            }
            case POI -> {
                if (zones == null) return null;
                PoiDef poi = zones.poi(p.ref()).orElse(null);
                if (poi == null) return null;
                return ground(h, zones.world(poi), poi.x(), poi.z(), null, p);
            }
            case COORDS -> {
                World world = p.world() == null ? plugin.mainWorld() : plugin.getServer().getWorld(p.world());
                if (world == null) return null;
                if (!p.groundSnap()) {
                    Location l = new Location(world, p.x(), p.y(), p.z(), p.hasYaw() ? p.yaw() : 0, 0);
                    return l;
                }
                return ground(h, world, p.x(), p.z(), null, p);
            }
        }
        return null;
    }

    /**
     * Ground spot near (refX + dx, refZ + dz), facing the reference point unless a yaw is given. {@code refY} (feet
     * height of the reference) keeps the search near the reference's level; null = topmost surface.
     */
    private Location ground(NpcHandle h, World world, double refX, double refZ, Integer refY, Placement p) {
        if (world == null) return null;
        double tx = p.kind() == Placement.Kind.COORDS ? p.x() : refX + p.x();
        double tz = p.kind() == Placement.Kind.COORDS ? p.z() : refZ + p.z();
        int bx = (int) Math.floor(tx), bz = (int) Math.floor(tz);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) return null;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!world.isChunkLoaded((bx >> 4) + dx, (bz >> 4) + dz)) return null;
            }
        }
        GroundFinder.Spot spot = GroundFinder.find(new GroundFinder.Columns() {
            @Override
            public int surface(int x, int z) {
                return world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            }

            @Override
            public boolean standable(int x, int y, int z) {
                return NpcRuntime.standable(world.getBlockAt(x, y, z));
            }

            @Override
            public boolean passable(int x, int y, int z) {
                Block b = world.getBlockAt(x, y, z);
                return b.isPassable() && !b.isLiquid();
            }
        }, bx, bz, refY);
        if (spot == null) {
            if (!h.warnedUnresolved) {
                h.warnedUnresolved = true;
                plugin.getLogger().warning("[npc] " + h.id() + ": no ground to stand on near " + bx + "," + bz + " in " + world.getName());
            }
            return null;
        }
        double x = spot.x() + 0.5, z = spot.z() + 0.5;
        float yaw = p.hasYaw() ? p.yaw()
                : p.kind() == Placement.Kind.COORDS ? 0 : LookMath.yawTo(x, z, refX, refZ);
        return new Location(world, x, spot.y(), z, yaw, 0);
    }

    static boolean standable(Block b) {
        Material m = b.getType();
        if (!m.isSolid() || b.isLiquid()) return false;
        return !Tag.LOGS.isTagged(m) && !Tag.LEAVES.isTagged(m) && m != Material.CACTUS && m != Material.MAGMA_BLOCK
                && m != Material.CAMPFIRE && m != Material.SOUL_CAMPFIRE && !Tag.FENCES.isTagged(m) && !Tag.WALLS.isTagged(m)
                && !Tag.FENCE_GATES.isTagged(m) && m != Material.POWDER_SNOW;
    }

    // ------------------------------------------------------------------ spawning

    /** Periodic: resolve placements, spawn NPCs whose chunk is loaded, repair lost plates. */
    private void maintain() {
        boolean moved = false;
        for (NpcHandle h : handles.values()) {
            try {
                if (h.home == null) {
                    h.home = resolve(h);
                    if (h.home == null) continue;
                    moved = true;
                }
                if (!h.home.getWorld().isChunkLoaded(h.chunkX(), h.chunkZ())) {
                    if (h.entity != null && !h.entity.isValid()) forget(h);
                    continue;
                }
                if (away.contains(h.id())) continue;
                if (!h.spawned()) spawn(h);
                else if (!h.platesValid()) mountPlate(h);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "[npc] " + h.id() + " maintenance failed", ex);
            }
        }
        if (moved) reindex();
    }

    /** Takes an NPC off its place, or puts it back. */
    public void away(String id, boolean gone) {
        if (!(gone ? away.add(id) : away.remove(id))) return;
        NpcHandle h = handles.get(id);
        if (h == null) return;
        if (gone) despawn(h);
        else if (h.home != null && h.home.getWorld().isChunkLoaded(h.chunkX(), h.chunkZ())) spawn(h);
    }

    private void spawn(NpcHandle h) {
        forget(h);
        if (away.contains(h.id())) return;
        h.entity = entities.spawn(h);
        h.body = entities.body(h);
        h.nextBreath = tick;
        h.generation++;
        h.yaw = h.homeYaw();
        h.pitch = 0;
        long now = tick;
        h.nextSwing = now + swingDelay(h);
        h.nextGlance = now + 60 + ThreadLocalRandom.current().nextInt(120);
        mountPlate(h);
        onSpawn.accept(h);
    }

    private void mountPlate(NpcHandle h) {
        for (WorldPlate p : h.plates) if (p != null) p.remove();
        h.plates = entities.plates(h);
        PlateBands b = bands();
        if (b.has(h.bandKey())) {
            b.replace(h.bandKey(), h.plates);
        } else {
            b.register(new PlateBands.Entry(h.bandKey(), h.entity.getLocation(), config.bandEdges(), config.plateHysteresis(),
                    h.plates, (p, from, to) -> bandListener.changed(p, h, from, to)).weight(2));
        }
    }

    /** Distance-band changes of a player for an NPC (quest markers follow the plate band). */
    interface NpcBandListener {
        void changed(org.bukkit.entity.Player p, NpcHandle h, int from, int to);
    }

    private NpcBandListener bandListener = (p, h, from, to) -> {
    };

    void bandListener(NpcBandListener l) {
        this.bandListener = l;
    }

    PlateBands bands() {
        return PlateBands.shared(plugin);
    }

    /** The player's current distance band for an NPC, or -1. */
    int band(org.bukkit.entity.Player p, NpcHandle h) {
        return bands().band(p, h.bandKey());
    }

    /** Spawns (or returns) the marker display of one state in one distance band. */
    TextDisplay marker(NpcHandle h, QuestMarker q, int band) {
        if (band < 0 || band >= config.bands().size()) return null;
        TextDisplay[] arr = h.markers.computeIfAbsent(q, k -> new TextDisplay[config.bands().size()]);
        if (band >= arr.length) return null;
        TextDisplay t = arr[band];
        if (t != null && t.isValid()) return t;
        if (!h.spawned()) return null;
        t = entities.marker(h, q, band);
        arr[band] = t;
        return t;
    }

    /** The marker display of one state and band if it exists. */
    TextDisplay existingMarker(NpcHandle h, QuestMarker q, int band) {
        TextDisplay[] arr = h.markers.get(q);
        if (arr == null || band < 0 || band >= arr.length) return null;
        TextDisplay t = arr[band];
        return t != null && t.isValid() ? t : null;
    }

    /** Drops references to entities that are gone (chunk unloaded: non-persistent entities were discarded). */
    private void forget(NpcHandle h) {
        boolean had = h.entity != null;
        removeEntities(h);
        if (had) onDespawn.accept(h);
    }

    private void despawn(NpcHandle h) {
        boolean had = h.entity != null;
        removeEntities(h);
        if (had) onDespawn.accept(h);
    }

    private void removeEntities(NpcHandle h) {
        if (h.plates.length > 0) bands().unregister(h.bandKey());
        for (WorldPlate p : h.plates) if (p != null) p.remove();
        h.plates = new WorldPlate[0];
        for (TextDisplay[] arr : h.markers.values()) for (TextDisplay t : arr) if (t != null && t.isValid()) t.remove();
        h.markers.clear();
        for (var b : h.body) if (b.isValid()) b.remove();
        h.body = new org.bukkit.entity.ItemDisplay[0];
        if (h.entity != null && h.entity.isValid()) h.entity.remove();
        h.entity = null;
    }

    private int swingDelay(NpcHandle h) {
        var g = h.def.gestures();
        if (!g.swings()) return Integer.MAX_VALUE / 2;
        return g.swingMin() + ThreadLocalRandom.current().nextInt(Math.max(1, g.swingMax() - g.swingMin() + 1));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        List<NpcHandle> list = byChunk.get(chunkKey(e.getWorld().getName(), e.getChunk().getX(), e.getChunk().getZ()));
        if (list == null || list.isEmpty()) return;
        // entities of the chunk may still be loading; spawn on the next tick
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (NpcHandle h : list) {
                if (h.home != null && !h.spawned() && h.home.getWorld().isChunkLoaded(h.chunkX(), h.chunkZ())) {
                    try {
                        spawn(h);
                    } catch (RuntimeException ex) {
                        plugin.getLogger().log(Level.SEVERE, "[npc] " + h.id() + " spawn failed", ex);
                    }
                }
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) if (orphan(en)) en.remove();
    }

    /** An NPC entity that no live handle owns (saved by an older build or left behind by a crash). */
    private boolean orphan(Entity en) {
        if (!NpcEntities.isNpcEntity(en)) return false;
        String id = en.getPersistentDataContainer().get(Keys.NPC_ID, PersistentDataType.STRING);
        if (id == null) id = en.getPersistentDataContainer().get(NpcEntities.PLATE, PersistentDataType.STRING);
        NpcHandle h = id == null ? null : handles.get(id);
        if (h == null) return true;
        if (en instanceof Mannequin) return h.entity == null || !h.entity.getUniqueId().equals(en.getUniqueId());
        return !h.ownsDisplay(en.getUniqueId());
    }

    private void removeOrphans() {
        int n = 0;
        for (World w : plugin.getServer().getWorlds()) {
            for (Entity en : w.getEntities()) {
                if (orphan(en)) {
                    en.remove();
                    n++;
                }
            }
        }
        if (n > 0) plugin.getLogger().info("[npc] removed " + n + " stale NPC entities");
    }

    // ------------------------------------------------------------------ animation

    /** Head tracking and idle gestures, only for NPCs with a player in idle range. */
    private void animate() {
        tick += config.lookInterval();
        double idle = config.idleRange();
        double look = config.lookRange();
        for (NpcHandle h : handles.values()) {
            if (!h.spawned()) continue;
            Mannequin m = h.entity;
            if (h.nodUntil != 0 && tick >= h.nodUntil) {
                // end the nod even when the talker left right away (teleport): others may still see the NPC
                h.nodUntil = 0;
                if (h.def.pose().equals("standing")) m.setPose(Pose.STANDING, false);
            }
            if (!m.isTicking()) continue;
            Location at = m.getLocation();
            Player nearest = null;
            Player talker = null;
            double best = Double.MAX_VALUE;
            boolean anyone = false;
            for (Player p : at.getNearbyPlayers(idle)) {
                if (p.getGameMode() == GameMode.SPECTATOR || !p.canSee(m)) continue;
                anyone = true;
                double d = p.getLocation().distanceSquared(at);
                if (d < best) {
                    best = d;
                    nearest = p;
                }
                // the player talking with this NPC in the HUD box is looked at first (hud_dialogue.md §11)
                if (talker == null && gg.resona.hud.dialogue.HudDialogues.talkingTo(p, m.getUniqueId())) talker = p;
            }
            if (!anyone) continue;
            if (talker != null) {
                nearest = talker;
                best = Math.min(talker.getLocation().distanceSquared(at), config.lookRange() * config.lookRange());
            }
            try {
                animate(h, m, at, best <= look * look ? nearest : null);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "[npc] " + h.id() + " animation failed", ex);
            }
        }
    }

    private void animate(NpcHandle h, Mannequin m, Location at, Player target) {
        boolean fixedPose = !h.def.pose().equals("standing");
        float wantYaw = h.homeYaw();
        float wantPitch = 0;
        if (target != null && h.def.lookAt() && !fixedPose) {
            Location eye = target.getEyeLocation();
            double ey = at.getY() + m.getEyeHeight();
            wantYaw = LookMath.yawTo(at.getX(), at.getZ(), eye.getX(), eye.getZ());
            wantPitch = Math.clamp(LookMath.pitchTo(ey, eye.getY(), Math.hypot(eye.getX() - at.getX(), eye.getZ() - at.getZ())),
                    -config.pitchLimit(), config.pitchLimit());
            h.glanceYaw = Float.NaN;
        } else if (h.def.gestures().glance() && !fixedPose) {
            if (!Float.isNaN(h.glanceYaw) && tick < h.glanceUntil) {
                wantYaw = h.glanceYaw;
            } else if (!Float.isNaN(h.glanceYaw)) {
                h.glanceYaw = Float.NaN;
                h.nextGlance = tick + 80 + ThreadLocalRandom.current().nextInt(160);
            } else if (tick >= h.nextGlance) {
                h.glanceYaw = LookMath.wrap(h.homeYaw() + (ThreadLocalRandom.current().nextFloat() * 2 - 1) * 45f);
                h.glanceUntil = tick + 30 + ThreadLocalRandom.current().nextInt(40);
                wantYaw = h.glanceYaw;
            }
        }
        if (!fixedPose) {
            float ny = LookMath.step(h.yaw, wantYaw, config.lookStep());
            float np = LookMath.step(h.pitch, wantPitch, config.lookStep());
            if (Math.abs(LookMath.wrap(ny - h.yaw)) > 0.5f || Math.abs(np - h.pitch) > 0.5f) {
                h.yaw = ny;
                h.pitch = np;
                m.setRotation(ny, np);
                for (var b : h.body) b.setRotation(ny, 0);
            }
        }
        if (h.body.length > 0 && tick >= h.nextBreath) {
            h.nextBreath = tick + 34;
            entities.breathe(h, h.breathIn = !h.breathIn, 34);
        }
        if (tick >= h.nextSwing) {
            h.nextSwing = tick + swingDelay(h);
            if (h.nodUntil == 0) m.swingMainHand();
        }
    }

    /** Short crouch nod when a conversation starts. */
    public void nod(String npcId) {
        NpcHandle h = handles.get(npcId);
        if (h == null || !h.spawned() || !h.def.gestures().nod() || !h.def.pose().equals("standing")) return;
        h.entity.setPose(Pose.SNEAKING, true);
        h.nodUntil = tick + Math.max(4, config.lookInterval() * 2L);
    }

    /** Turns the NPC toward a player right away (conversation start). */
    public void face(String npcId, Player p) {
        NpcHandle h = handles.get(npcId);
        if (h == null || !h.spawned() || !h.def.lookAt() || !h.def.pose().equals("standing")) return;
        Location at = h.entity.getLocation();
        h.yaw = LookMath.yawTo(at.getX(), at.getZ(), p.getX(), p.getZ());
        h.entity.setRotation(h.yaw, h.pitch);
        for (var b : h.body) b.setRotation(h.yaw, 0);
    }

    /** Gentle up/down drift of visible quest markers (Display interpolation; one packet per marker per second). */
    void bob(Iterable<NpcHandle> visible) {
        for (NpcHandle h : visible) {
            h.bobUp = !h.bobUp;
            for (TextDisplay[] arr : h.markers.values()) {
                for (int band = 0; band < arr.length; band++) {
                    TextDisplay t = arr[band];
                    if (t == null || !t.isValid()) continue;
                    float scale = config.bands().get(band).markerScale();
                    float y = entities.markerY(h, band) + (h.bobUp ? BOB * scale / 2.4f : 0f);
                    Transformation tr = t.getTransformation();
                    t.setInterpolationDelay(0);
                    t.setTransformation(new Transformation(new Vector3f(0, y, tr.getTranslation().z()), tr.getLeftRotation(),
                            tr.getScale(), tr.getRightRotation()));
                }
            }
        }
    }

    /** Bob amplitude at marker scale 2.4 (blocks); scales with the marker. */
    private static final float BOB = 0.1f;

    /** Location the NPC stands at, if resolved. */
    public Location home(String id) {
        NpcHandle h = handles.get(id);
        return h == null || h.home == null ? null : h.home.clone();
    }

    public Entity entity(String id) {
        NpcHandle h = handles.get(id);
        return h != null && h.spawned() ? h.entity : null;
    }
}
