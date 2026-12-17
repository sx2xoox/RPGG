package gg.resona.economy.market;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Recent unit prices of completed sales per item key ({@code <def>} or {@code <def>@<rarity>} for gear), at most
 * {@code size} per key; the median of them is the price hint shown in the market. Main thread only.
 */
public final class PriceHistory {

    private final Map<String, Deque<Long>> prices = new HashMap<>();
    private int size;

    public PriceHistory(int size) {
        this.size = Math.max(1, size);
    }

    public void resize(int size) {
        this.size = Math.max(1, size);
        for (Deque<Long> d : prices.values()) while (d.size() > this.size) d.removeFirst();
    }

    public static String key(String defId, String rarity) {
        return rarity == null || rarity.isEmpty() ? defId : defId + "@" + rarity;
    }

    /** Records a sale (oldest first when replaying history). */
    public void add(String key, long unitPrice) {
        if (unitPrice <= 0) return;
        Deque<Long> d = prices.computeIfAbsent(key, k -> new ArrayDeque<>());
        d.addLast(unitPrice);
        while (d.size() > size) d.removeFirst();
    }

    public int count(String key) {
        Deque<Long> d = prices.get(key);
        return d == null ? 0 : d.size();
    }

    /** Median of the recorded prices (for an even count the mean of the two middle values, rounded down), or -1 with no sales. */
    public long median(String key) {
        Deque<Long> d = prices.get(key);
        if (d == null || d.isEmpty()) return -1;
        return median(d.stream().mapToLong(Long::longValue).toArray());
    }

    static long median(long[] values) {
        if (values.length == 0) return -1;
        long[] v = values.clone();
        Arrays.sort(v);
        int n = v.length;
        if ((n & 1) == 1) return v[n / 2];
        long a = v[n / 2 - 1];
        long b = v[n / 2];
        return a + (b - a) / 2;
    }

    public void clear() {
        prices.clear();
    }
}
