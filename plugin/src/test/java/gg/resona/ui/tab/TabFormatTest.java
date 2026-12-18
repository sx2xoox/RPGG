package gg.resona.ui.tab;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabFormatTest {

    @Test
    void orderSortsByLevelThenParagonAndSelectingLast() {
        assertEquals(0, TabFormat.order(false, 50, 3));
        assertTrue(TabFormat.order(true, 1, 0) > 0);
        assertTrue(TabFormat.order(true, 51, 0) > TabFormat.order(true, 50, 9999));
        assertTrue(TabFormat.order(true, 100, 12) > TabFormat.order(true, 100, 11));
        assertEquals(TabFormat.order(true, 100, 9999), TabFormat.order(true, 250, 50_000), "clamped");
    }

    @Test
    void pingPalette() {
        assertEquals("muted", TabFormat.pingPalette(-1));
        assertEquals("success", TabFormat.pingPalette(0));
        assertEquals("success", TabFormat.pingPalette(99));
        assertEquals("warning", TabFormat.pingPalette(100));
        assertEquals("warning", TabFormat.pingPalette(199));
        assertEquals("error", TabFormat.pingPalette(200));
    }
}
