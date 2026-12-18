package gg.resona.pack;

import gg.resona.pack.http.RateLimiter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTest {

    @Test
    void burstUpToCapacityThenRefillsOverTheWindow() {
        RateLimiter rl = new RateLimiter(3, 60_000);
        for (int i = 0; i < 3; i++) assertTrue(rl.tryAcquire("1.2.3.4", 0));
        assertFalse(rl.tryAcquire("1.2.3.4", 0));
        assertEquals(20_000, rl.retryAfterMillis("1.2.3.4", 0));
        assertFalse(rl.tryAcquire("1.2.3.4", 19_999));
        assertTrue(rl.tryAcquire("1.2.3.4", 20_000));
        assertFalse(rl.tryAcquire("1.2.3.4", 20_001));
    }

    @Test
    void clientsAreIndependent() {
        RateLimiter rl = new RateLimiter(1, 1000);
        assertTrue(rl.tryAcquire("a", 0));
        assertFalse(rl.tryAcquire("a", 0));
        assertTrue(rl.tryAcquire("b", 0));
    }

    @Test
    void clockGoingBackwardsDoesNotMintTokens() {
        RateLimiter rl = new RateLimiter(1, 1000);
        assertTrue(rl.tryAcquire("a", 5000));
        assertFalse(rl.tryAcquire("a", 0));
        assertFalse(rl.tryAcquire("a", 5500));
        assertTrue(rl.tryAcquire("a", 6000));
    }

    @Test
    void pruneDropsOnlyRefilledBuckets() {
        RateLimiter rl = new RateLimiter(2, 1000);
        rl.tryAcquire("busy", 0);
        rl.tryAcquire("busy", 0);
        rl.tryAcquire("idle", 0);
        rl.prune(400);
        assertEquals(2, rl.trackedKeys());
        rl.prune(1000);
        assertEquals(0, rl.trackedKeys());
        // a pruned key starts again with a full bucket
        assertTrue(rl.tryAcquire("busy", 1000));
        assertTrue(rl.tryAcquire("busy", 1000));
        assertFalse(rl.tryAcquire("busy", 1000));
    }
}
