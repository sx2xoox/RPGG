package gg.resona.social.party;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Sidebar party line health cells: empty only at 0, full only at 100, monotone in between. */
class PartyHudBarTest {

    @Test
    void cells() {
        assertEquals(0, PartyHud.barCells(0));
        assertEquals(1, PartyHud.barCells(1));
        assertEquals(3, PartyHud.barCells(50));
        assertEquals(PartyHud.BAR_CELLS - 1, PartyHud.barCells(99));
        assertEquals(PartyHud.BAR_CELLS, PartyHud.barCells(100));
        int prev = 0;
        for (int pct = 0; pct <= 100; pct++) {
            int cells = PartyHud.barCells(pct);
            org.junit.jupiter.api.Assertions.assertTrue(cells >= prev && cells <= PartyHud.BAR_CELLS);
            prev = cells;
        }
    }
}
