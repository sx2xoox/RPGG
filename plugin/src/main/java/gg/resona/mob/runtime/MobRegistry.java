package gg.resona.mob.runtime;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Index of live custom mobs: by entity UUID, by spawn group and by chunk (per world) for proximity queries without
 * entity scans. Chunk buckets are refreshed by {@link #reindex(ActiveMob)} on the AI cadence, so they can lag a mob's
 * real position by up to one second.
 */
public final class MobRegistry {

    private final Map<UUID, ActiveMob> byId = new LinkedHashMap<>();
    private final Map<String, Integer> groupAlive = new HashMap<>();
    private final Map<UUID, Map<Long, List<ActiveMob>>> chunks = new HashMap<>();
    private final Location scratch = new Location(null, 0, 0, 0);

    public static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    public void add(ActiveMob m) {
        byId.put(m.uuid, m);
        if (m.group != null && !m.companion) groupAlive.merge(m.group, 1, Integer::sum);
        reindex(m);
    }

    /** Removes and returns the mob (null if unknown). */
    public ActiveMob remove(UUID id) {
        ActiveMob m = byId.remove(id);
        if (m == null) return null;
        if (m.group != null && !m.companion) groupAlive.computeIfPresent(m.group, (k, v) -> v <= 1 ? null : v - 1);
        unbucket(m);
        return m;
    }

    public ActiveMob get(UUID id) {
        return id == null ? null : byId.get(id);
    }

    public ActiveMob get(Entity e) {
        return e == null ? null : byId.get(e.getUniqueId());
    }

    public Collection<ActiveMob> all() {
        return Collections.unmodifiableCollection(byId.values());
    }

    /** Copy for iteration while the registry may change. */
    public List<ActiveMob> snapshot() {
        return new ArrayList<>(byId.values());
    }

    public int size() {
        return byId.size();
    }

    public int groupAlive(String group) {
        return groupAlive.getOrDefault(group, 0);
    }

    public Map<String, Integer> groupCounts() {
        return Collections.unmodifiableMap(groupAlive);
    }

    /** Updates the chunk bucket of a mob from its current position. */
    public void reindex(ActiveMob m) {
        if (!m.entity.isValid()) return;
        m.entity.getLocation(scratch);
        UUID world = m.entity.getWorld().getUID();
        long key = chunkKey(scratch.getBlockX() >> 4, scratch.getBlockZ() >> 4);
        if (key == m.chunkKey && world.equals(m.worldId) && m.chunkKey != Long.MIN_VALUE) return;
        unbucket(m);
        m.worldId = world;
        m.chunkKey = key;
        chunks.computeIfAbsent(world, w -> new HashMap<>()).computeIfAbsent(key, k -> new ArrayList<>(4)).add(m);
    }

    private void unbucket(ActiveMob m) {
        if (m.chunkKey == Long.MIN_VALUE || m.worldId == null) return;
        Map<Long, List<ActiveMob>> w = chunks.get(m.worldId);
        if (w != null) {
            List<ActiveMob> l = w.get(m.chunkKey);
            if (l != null) {
                l.remove(m);
                if (l.isEmpty()) w.remove(m.chunkKey);
            }
        }
        m.chunkKey = Long.MIN_VALUE;
    }

    public int chunkCount(UUID world, int cx, int cz) {
        Map<Long, List<ActiveMob>> w = chunks.get(world);
        if (w == null) return 0;
        List<ActiveMob> l = w.get(chunkKey(cx, cz));
        return l == null ? 0 : l.size();
    }

    /** Visits mobs in the chunks overlapping a square of {@code radius} around (x, z). Callers filter by real distance. */
    public void forEachNear(UUID world, double x, double z, double radius, Consumer<ActiveMob> visitor) {
        Map<Long, List<ActiveMob>> w = chunks.get(world);
        if (w == null || w.isEmpty()) return;
        int minCx = (int) Math.floor((x - radius) / 16), maxCx = (int) Math.floor((x + radius) / 16);
        int minCz = (int) Math.floor((z - radius) / 16), maxCz = (int) Math.floor((z + radius) / 16);
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                List<ActiveMob> l = w.get(chunkKey(cx, cz));
                if (l == null) continue;
                for (int i = 0; i < l.size(); i++) visitor.accept(l.get(i));
            }
        }
    }

    /** Mobs within a true 3D radius. */
    public List<ActiveMob> near(Location at, double radius) {
        List<ActiveMob> out = new ArrayList<>();
        double r2 = radius * radius;
        Location tmp = new Location(null, 0, 0, 0);
        forEachNear(at.getWorld().getUID(), at.getX(), at.getZ(), radius, m -> {
            if (!m.entity.isValid()) return;
            m.entity.getLocation(tmp);
            if (tmp.distanceSquared(at) <= r2) out.add(m);
        });
        return out;
    }

    public void clear() {
        byId.clear();
        groupAlive.clear();
        chunks.clear();
    }
}
