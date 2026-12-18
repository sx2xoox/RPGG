package gg.resona.pack;

import gg.resona.pack.http.TransferSlots;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferSlotsTest {

    @Test
    void capsPerAddressAndOverall() {
        TransferSlots s = new TransferSlots(3, 2);
        assertTrue(s.tryAcquire("a"));
        assertTrue(s.tryAcquire("a"));
        assertFalse(s.tryAcquire("a"), "per-address cap");
        assertTrue(s.tryAcquire("b"));
        assertFalse(s.tryAcquire("c"), "overall cap");
        assertEquals(0, s.free());
        s.release("a");
        assertTrue(s.tryAcquire("c"));
        assertEquals(3, s.activeKeys());
    }

    @Test
    void releaseOfUnknownKeyChangesNothing() {
        TransferSlots s = new TransferSlots(2, 2);
        s.release("ghost");
        assertEquals(2, s.free());
        assertTrue(s.tryAcquire("a"));
        s.release("a");
        s.release("a");
        assertEquals(2, s.free());
        assertEquals(0, s.activeKeys());
    }

    @Test
    void waitingRequestGetsTheFreedSlot() throws Exception {
        TransferSlots s = new TransferSlots(1, 1);
        assertTrue(s.tryAcquire("a"));
        CompletableFuture<Boolean> queued = CompletableFuture.supplyAsync(() -> s.acquire("b", 5, TimeUnit.SECONDS));
        Thread.sleep(100);
        assertFalse(queued.isDone(), "waits while full");
        s.release("a");
        assertTrue(queued.get(5, TimeUnit.SECONDS));
        assertEquals(0, s.free());
    }

    @Test
    void waitingTimesOut() {
        TransferSlots s = new TransferSlots(1, 1);
        assertTrue(s.tryAcquire("a"));
        long t0 = System.nanoTime();
        assertFalse(s.acquire("a", 150, TimeUnit.MILLISECONDS));
        assertTrue(System.nanoTime() - t0 >= TimeUnit.MILLISECONDS.toNanos(140));
    }
}
