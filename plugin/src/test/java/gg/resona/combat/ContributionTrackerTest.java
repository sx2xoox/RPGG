package gg.resona.combat;

import gg.resona.combat.engine.ContributionTracker;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContributionTrackerTest {

    private final UUID mob = UUID.randomUUID();
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final UUID c = UUID.randomUUID();

    @Test
    void accumulatesAndComputesShares() {
        ContributionTracker t = new ContributionTracker();
        t.record(mob, a, 600, 0);
        t.record(mob, b, 350, 1);
        t.record(mob, c, 50, 2);
        t.record(mob, a, 0, 3);       // ignored
        t.record(mob, a, Double.NaN, 3);
        Contributions snap = t.snapshot(mob);
        assertEquals(1000, snap.total(), 1e-9);
        assertEquals(0.6, snap.share(a), 1e-9);
        assertEquals(a, snap.top());
        assertEquals(List.of(a, b), snap.eligible(0.10));
        assertEquals(0, snap.share(UUID.randomUUID()));
    }

    @Test
    void snapshotIsImmutableCopy() {
        ContributionTracker t = new ContributionTracker();
        t.record(mob, a, 10, 0);
        Contributions snap = t.snapshot(mob);
        t.record(mob, a, 10, 1);
        assertEquals(10, snap.total(), 1e-9);
        assertEquals(20, t.snapshot(mob).total(), 1e-9);
    }

    @Test
    void removeAndEmpty() {
        ContributionTracker t = new ContributionTracker();
        assertTrue(t.snapshot(mob).isEmpty());
        assertNull(t.snapshot(mob).top());
        t.record(mob, a, 10, 0);
        assertEquals(10, t.remove(mob).total(), 1e-9);
        assertEquals(0, t.size());
        assertTrue(t.remove(mob).isEmpty());
    }

    @Test
    void sweepDropsIdleAndDeadVictims() {
        ContributionTracker t = new ContributionTracker();
        UUID dead = UUID.randomUUID();
        UUID idle = UUID.randomUUID();
        t.record(mob, a, 10, 10_000);
        t.record(dead, a, 10, 10_000);
        t.record(idle, a, 10, 0);
        int removed = t.sweep(10_500, 5_000, u -> !u.equals(dead));
        assertEquals(2, removed);
        assertEquals(1, t.size());
        assertEquals(10, t.snapshot(mob).total(), 1e-9);
    }
}
