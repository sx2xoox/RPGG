package gg.resona.mob.boss;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegionBossesTest {

    @Test
    void theFullLootIsOnceADay() {
        RegionBosses.Claims c = new RegionBosses.Claims();
        assertTrue(RegionBosses.claim(c, "nailback", "2026-12-25"));
        assertFalse(RegionBosses.claim(c, "nailback", "2026-12-25"));
        assertTrue(RegionBosses.claim(c, "plowbadger", "2026-12-25"), "each boss counts on its own");
        assertTrue(RegionBosses.claim(c, "nailback", "2026-12-26"));
        assertEquals(3, c.kills.get("nailback"));
    }

    @Test
    void theFalseBridgeWakesUnderSomeoneOnIt() {
        assertTrue(RegionBosses.onto(0, 3, 0, 0, 0, 1));
        assertTrue(RegionBosses.onto(0, RegionBosses.SPAN + 1, 0, 0, 0, 1), "at its far end");
        assertFalse(RegionBosses.onto(4, 3, 0, 0, 0, 1), "beside it");
        assertFalse(RegionBosses.onto(0, -2, 0, 0, 0, 1), "still on the shelf");
    }
}
