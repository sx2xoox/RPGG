package gg.resona.pack.http;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Caps simultaneous pack transfers: at most {@code total} overall and at most {@code perKey} per client address.
 *
 * <p>A request over the cap waits (up to a deadline) instead of being refused at once: the Minecraft client does
 * not retry a failed download, so an immediate 503 during a join wave would count as a failed download and, with
 * strict enforcement, disconnect the player. Waiting on a virtual thread is cheap. The per-address cap stops one
 * address (a slow-reading client, a misbehaving script) from holding every slot while still letting a PC-bang's
 * shared address download several copies at once. Thread-safe.
 */
public final class TransferSlots {

    private final int total;
    private final int perKey;
    private final Map<String, Integer> byKey = new HashMap<>();
    private int inUse;

    public TransferSlots(int total, int perKey) {
        if (total < 1 || perKey < 1) throw new IllegalArgumentException("caps must be >= 1");
        this.total = total;
        this.perKey = Math.min(perKey, total);
    }

    /** Takes a slot for {@code key} without waiting; false when either cap is reached. */
    public synchronized boolean tryAcquire(String key) {
        if (inUse >= total || byKey.getOrDefault(key, 0) >= perKey) return false;
        inUse++;
        byKey.merge(key, 1, Integer::sum);
        return true;
    }

    /** Takes a slot, waiting up to {@code timeout} for one to free up. False on timeout or interrupt. */
    public synchronized boolean acquire(String key, long timeout, TimeUnit unit) {
        long deadline = System.nanoTime() + unit.toNanos(timeout);
        while (!tryAcquire(key)) {
            long left = deadline - System.nanoTime();
            if (left <= 0) return false;
            try {
                TimeUnit.NANOSECONDS.timedWait(this, left);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }

    public synchronized void release(String key) {
        Integer n = byKey.get(key);
        if (n == null) return;
        if (n <= 1) byKey.remove(key);
        else byKey.put(key, n - 1);
        inUse--;
        notifyAll();
    }

    public synchronized int free() {
        return total - inUse;
    }

    /** Addresses with at least one transfer running. */
    public synchronized int activeKeys() {
        return byKey.size();
    }
}
