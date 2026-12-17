package gg.resona.profession.gather;

import gg.resona.profession.model.NodeDef;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Promoted and sparkling nodes of loaded chunks, filled by {@link ChunkScanner}. Main thread only. Plain nodes
 * (logs, real flowers) are not stored: the click check recomputes them on demand with the same selector.
 */
public final class NodeIndex {

    public record ChunkKey(UUID world, int x, int z) {
        public static ChunkKey of(UUID world, int blockX, int blockZ) {
            return new ChunkKey(world, blockX >> 4, blockZ >> 4);
        }
    }

    /** Nodes of one chunk by packed local position. */
    public static final class ChunkNodes {
        private final Map<Integer, NodeDef> nodes;
        private final int generation;

        ChunkNodes(Map<Integer, NodeDef> nodes, int generation) {
            this.nodes = Map.copyOf(nodes);
            this.generation = generation;
        }

        public NodeDef at(int x, int y, int z) {
            return nodes.get(pack(x, y, z));
        }

        public Map<Integer, NodeDef> all() {
            return nodes;
        }

        public int size() {
            return nodes.size();
        }

        public int generation() {
            return generation;
        }
    }

    private final Map<ChunkKey, ChunkNodes> chunks = new HashMap<>();

    /** Local key of a block in its chunk: y in [-2048, 2047]. */
    public static int pack(int x, int y, int z) {
        return ((y + 2048) << 8) | ((x & 15) << 4) | (z & 15);
    }

    public static int unpackY(int key) {
        return (key >>> 8) - 2048;
    }

    public static int unpackLocalX(int key) {
        return (key >> 4) & 15;
    }

    public static int unpackLocalZ(int key) {
        return key & 15;
    }

    public ChunkNodes get(ChunkKey key) {
        return chunks.get(key);
    }

    public boolean ready(ChunkKey key) {
        return chunks.containsKey(key);
    }

    public void put(ChunkKey key, Map<Integer, NodeDef> nodes, int generation) {
        chunks.put(key, new ChunkNodes(nodes, generation));
    }

    public void remove(ChunkKey key) {
        chunks.remove(key);
    }

    public void clear() {
        chunks.clear();
    }

    public Collection<ChunkKey> keys() {
        return chunks.keySet();
    }

    public int chunkCount() {
        return chunks.size();
    }

    public long nodeCount() {
        long n = 0;
        for (ChunkNodes c : chunks.values()) n += c.size();
        return n;
    }
}
