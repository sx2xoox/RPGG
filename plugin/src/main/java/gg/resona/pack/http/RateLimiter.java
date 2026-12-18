package gg.resona.pack.http;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-key token bucket (key = client address). A bucket holds up to {@code capacity} tokens and refills
 * continuously at {@code capacity / windowMillis}. Thread-safe; idle buckets are dropped by {@link #prune}.
 */
public final class RateLimiter {

    private static final class Bucket {
        double tokens;
        long updated;

        Bucket(double tokens, long updated) {
            this.tokens = tokens;
            this.updated = updated;
        }
    }

    private final int capacity;
    private final long windowMillis;
    private final double refillPerMilli;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(int capacity, long windowMillis) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be >= 1");
        if (windowMillis < 1) throw new IllegalArgumentException("window must be >= 1 ms");
        this.capacity = capacity;
        this.windowMillis = windowMillis;
        this.refillPerMilli = (double) capacity / windowMillis;
    }

    /** Takes one token for {@code key}; false when the bucket is empty. */
    public boolean tryAcquire(String key, long nowMillis) {
        Bucket b = buckets.computeIfAbsent(key, k -> new Bucket(capacity, nowMillis));
        // a concurrent prune may drop this (full) bucket; the request then spends a token of a discarded bucket,
        // which is at most one extra request per window and never a lockout
        synchronized (b) {
            refill(b, nowMillis);
            if (b.tokens < 1) return false;
            b.tokens -= 1;
            return true;
        }
    }

    /** Milliseconds until {@code key} has a token again (0 when it has one now). */
    public long retryAfterMillis(String key, long nowMillis) {
        Bucket b = buckets.get(key);
        if (b == null) return 0;
        synchronized (b) {
            double tokens = Math.min(capacity, b.tokens + Math.max(0, nowMillis - b.updated) * refillPerMilli);
            return tokens >= 1 ? 0 : (long) Math.ceil((1 - tokens) / refillPerMilli);
        }
    }

    /** Removes buckets that have refilled completely (they behave exactly like absent ones). */
    public void prune(long nowMillis) {
        buckets.entrySet().removeIf(e -> {
            Bucket b = e.getValue();
            synchronized (b) {
                return nowMillis - b.updated >= windowMillis
                        || b.tokens + (nowMillis - b.updated) * refillPerMilli >= capacity;
            }
        });
    }

    public int trackedKeys() {
        return buckets.size();
    }

    /** Caller holds the bucket's monitor. */
    private void refill(Bucket b, long now) {
        long elapsed = Math.max(0, now - b.updated);
        b.tokens = Math.min(capacity, b.tokens + elapsed * refillPerMilli);
        b.updated = Math.max(b.updated, now);
    }
}
