package gg.resona.profession.gather;

import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-character node depletion, in memory. Every player has their own copy of each node (no contention, no
 * node stealing, nothing written into the world), so depletion is shown only to the gatherer with fake block
 * changes. It survives relogs and character switches but not a restart (nodes simply come back). Main thread.
 */
public final class Depletion {

    /** A block of a world; {@code pos} packs x, y and z (see {@link #of}). */
    public record Key(UUID world, long pos) {

        public static Key of(UUID world, int x, int y, int z) {
            return new Key(world, ((long) x & 0x3FFFFFFL) | (((long) z & 0x3FFFFFFL) << 26) | (((long) y & 0xFFFL) << 52));
        }

        public int x() {
            return (int) (pos << 38 >> 38);
        }

        public int z() {
            return (int) (pos << 12 >> 38);
        }

        public int y() {
            return (int) (pos >> 52);
        }
    }

    /** @param look what the gatherer sees until {@code until} */
    public record Entry(String node, long until, BlockData look) {
    }

    private final Map<Long, Map<Key, Entry>> byCharacter = new HashMap<>();

    public Entry get(long character, Key key, long now) {
        Map<Key, Entry> m = byCharacter.get(character);
        if (m == null) return null;
        Entry e = m.get(key);
        if (e == null) return null;
        if (e.until <= now) {
            m.remove(key);
            return null;
        }
        return e;
    }

    public void deplete(long character, Key key, Entry entry) {
        byCharacter.computeIfAbsent(character, k -> new HashMap<>()).put(key, entry);
    }

    /** Live entries of a character (read-only view, may contain just-expired entries). */
    public Map<Key, Entry> of(long character) {
        Map<Key, Entry> m = byCharacter.get(character);
        return m == null ? Map.of() : java.util.Collections.unmodifiableMap(m);
    }

    /** Removes and returns the expired entries of a character. */
    public List<Key> expire(long character, long now) {
        Map<Key, Entry> m = byCharacter.get(character);
        if (m == null || m.isEmpty()) return List.of();
        List<Key> out = new ArrayList<>();
        Iterator<Map.Entry<Key, Entry>> it = m.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Key, Entry> e = it.next();
            if (e.getValue().until <= now) {
                out.add(e.getKey());
                it.remove();
            }
        }
        if (m.isEmpty()) byCharacter.remove(character);
        return out;
    }

    /** Drops expired entries of every character (offline ones included). */
    public void prune(long now) {
        byCharacter.values().forEach(m -> m.values().removeIf(e -> e.until <= now));
        byCharacter.values().removeIf(Map::isEmpty);
    }

    public void clear(long character) {
        byCharacter.remove(character);
    }

    public void clearAll() {
        byCharacter.clear();
    }

    public int size() {
        int n = 0;
        for (Map<Key, Entry> m : byCharacter.values()) n += m.size();
        return n;
    }
}
