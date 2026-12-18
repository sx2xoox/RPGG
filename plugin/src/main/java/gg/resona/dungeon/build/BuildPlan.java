package gg.resona.dungeon.build;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The blocks of one rift, collected from the builder. Later writes replace earlier ones; "air" removes a block. After
 * {@link #seal()} the plan is a compact, chunk-sorted array ready for budgeted placement.
 */
public final class BuildPlan implements BlockSink {

    private static final int BITS_XZ = 24;
    private static final long MASK_XZ = (1L << BITS_XZ) - 1;
    private static final int BITS_Y = 12;
    private static final long MASK_Y = (1L << BITS_Y) - 1;

    private final Map<Long, Integer> index = new HashMap<>();
    private final List<String> palette = new ArrayList<>();
    private final Map<String, Integer> paletteIndex = new HashMap<>();
    private long[] keys = new long[4096];
    private int[] ids = new int[4096];
    private int size;
    private boolean sealed;

    public static long pack(int x, int y, int z) {
        return ((x & MASK_XZ) << (BITS_XZ + BITS_Y)) | ((z & MASK_XZ) << BITS_Y) | (y & MASK_Y);
    }

    public static int x(long key) {
        return (int) (key << (64 - 2 * BITS_XZ - BITS_Y) >> (64 - BITS_XZ));
    }

    public static int z(long key) {
        return (int) ((key << (64 - BITS_XZ - BITS_Y)) >> (64 - BITS_XZ));
    }

    public static int y(long key) {
        return (int) ((key << (64 - BITS_Y)) >> (64 - BITS_Y));
    }

    @Override
    public void set(int x, int y, int z, String block) {
        if (sealed) throw new IllegalStateException("plan sealed");
        long key = pack(x, y, z);
        Integer at = index.get(key);
        if ("air".equals(block) || "minecraft:air".equals(block)) {
            if (at != null) ids[at] = -1;
            return;
        }
        int id = paletteIndex.computeIfAbsent(block, b -> {
            palette.add(b);
            return palette.size() - 1;
        });
        if (at != null) {
            ids[at] = id;
            return;
        }
        if (size == keys.length) {
            keys = Arrays.copyOf(keys, size * 2);
            ids = Arrays.copyOf(ids, size * 2);
        }
        keys[size] = key;
        ids[size] = id;
        index.put(key, size);
        size++;
    }

    /** Block at a position, or null. Only before {@link #seal()} (the lookup index is dropped to save memory). */
    public String get(int x, int y, int z) {
        if (sealed) throw new IllegalStateException("plan sealed");
        Integer at = index.get(pack(x, y, z));
        if (at == null || ids[at] < 0) return null;
        return palette.get(ids[at]);
    }

    /** Drops removed entries and sorts by chunk (x, z) then height. No writes afterwards. */
    public BuildPlan seal() {
        if (sealed) return this;
        Integer[] order = new Integer[size];
        int n = 0;
        for (int i = 0; i < size; i++) if (ids[i] >= 0) order[n++] = i;
        Integer[] live = Arrays.copyOf(order, n);
        Arrays.sort(live, (a, b) -> {
            long ka = keys[a], kb = keys[b];
            int c = Integer.compare(x(ka) >> 4, x(kb) >> 4);
            if (c == 0) c = Integer.compare(z(ka) >> 4, z(kb) >> 4);
            if (c == 0) c = Integer.compare(y(ka), y(kb));
            return c;
        });
        long[] k = new long[n];
        int[] d = new int[n];
        for (int i = 0; i < n; i++) {
            k[i] = keys[live[i]];
            d[i] = ids[live[i]];
        }
        keys = k;
        ids = d;
        size = n;
        index.clear();
        sealed = true;
        return this;
    }

    public int size() {
        return size;
    }

    public long key(int i) {
        return keys[i];
    }

    public int paletteId(int i) {
        return ids[i];
    }

    public List<String> palette() {
        return List.copyOf(palette);
    }

    /** Packed positions of every block (for clearing). Requires {@link #seal()}. */
    public long[] positions() {
        if (!sealed) throw new IllegalStateException("plan not sealed");
        return Arrays.copyOf(keys, size);
    }
}
