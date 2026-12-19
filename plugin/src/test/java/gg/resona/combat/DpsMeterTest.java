package gg.resona.combat;

import gg.resona.combat.dummy.DpsMeter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DpsMeterTest {

    private final UUID p = UUID.randomUUID();

    @Test
    void earlyDpsUsesElapsedTime() {
        DpsMeter m = new DpsMeter(10_000, 3_000);
        m.record(p, 100, 0);
        m.record(p, 100, 2_000);
        assertEquals(100, m.dps(p, 2_000), 1e-9); // 200 over 2 s
    }

    @Test
    void slidingWindowDropsOldHits() {
        DpsMeter m = new DpsMeter(10_000, 3_000);
        for (int s = 0; s <= 20; s++) m.record(p, 50, s * 1000L);
        // last 10 s window contains hits at 10..20 s inclusive of boundary => 11 hits? window keeps hits with now-at <= 10s
        assertEquals(11 * 50 / 10.0, m.dps(p, 20_000), 1e-9);
    }

    @Test
    void sessionEndsAfterIdleWithSummary() {
        DpsMeter m = new DpsMeter(10_000, 3_000);
        m.record(p, 100, 0);
        m.record(p, 300, 1_000);
        assertTrue(m.pollFinished(2_000).isEmpty());
        List<DpsMeter.Summary> done = m.pollFinished(4_500);
        assertEquals(1, done.size());
        DpsMeter.Summary s = done.getFirst();
        assertEquals(400, s.total(), 1e-9);
        assertEquals(2, s.hits());
        assertEquals(300, s.maxHit(), 1e-9);
        assertEquals(400, s.windowDps(), 1e-9); // 400 over the 1 s minimum span
        assertTrue(m.isEmpty());
    }

    @Test
    void liveReadAfterStallKeepsSummary() {
        // a server stall longer than the window: the plate reads first, then the same tick polls the summary
        DpsMeter m = new DpsMeter(10_000, 3_000);
        m.record(p, 282, 0);
        m.record(p, 110, 600);
        assertEquals(0, m.dps(p, 11_000), 1e-9);
        DpsMeter.Summary s = m.pollFinished(11_000).getFirst();
        assertEquals(392, s.total(), 1e-9);
        assertEquals(392, s.windowDps(), 1e-9);
    }

    @Test
    void newSessionAfterIdle() {
        DpsMeter m = new DpsMeter(10_000, 3_000);
        m.record(p, 100, 0);
        m.record(p, 100, 10_000);
        assertEquals(100, m.current(p, 10_000).total(), 1e-9);
    }
}
