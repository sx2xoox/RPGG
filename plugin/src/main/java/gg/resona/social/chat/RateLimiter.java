package gg.resona.social.chat;

/**
 * Token bucket: {@code burst} messages at once, one token back every {@code refillMs}. Not thread-safe on its own;
 * {@link ChatGuard} synchronizes. Pure (time passed in); unit-tested.
 */
public final class RateLimiter {

    private final int burst;
    private final long refillMs;
    private double tokens;
    private long last;
    private boolean started;

    public RateLimiter(int burst, long refillMs) {
        this.burst = Math.max(1, burst);
        this.refillMs = Math.max(1, refillMs);
        this.tokens = this.burst;
    }

    /** Takes a token if available. */
    public boolean tryAcquire(long now) {
        refill(now);
        if (tokens >= 1) {
            tokens -= 1;
            return true;
        }
        return false;
    }

    /** Milliseconds until the next token (0 if one is available). */
    public long waitMs(long now) {
        refill(now);
        if (tokens >= 1) return 0;
        return (long) Math.ceil((1 - tokens) * refillMs);
    }

    private void refill(long now) {
        if (!started) {
            started = true;
            last = now;
            return;
        }
        if (now <= last) return;
        tokens = Math.min(burst, tokens + (now - last) / (double) refillMs);
        last = now;
    }
}
