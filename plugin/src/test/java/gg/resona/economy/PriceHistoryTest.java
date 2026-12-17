package gg.resona.economy;

import gg.resona.economy.market.PriceHistory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriceHistoryTest {

    @Test
    void medianOfOddAndEvenCounts() {
        PriceHistory h = new PriceHistory(20);
        assertEquals(-1, h.median("x"));
        h.add("x", 100);
        assertEquals(100, h.median("x"));
        h.add("x", 300);
        assertEquals(200, h.median("x"));
        h.add("x", 50);
        assertEquals(100, h.median("x"));
        h.add("x", 101);
        assertEquals(100, h.median("x"), "mean of 100 and 101 rounded down");
        assertEquals(4, h.count("x"));
    }

    @Test
    void outliersDoNotMoveTheMedian() {
        PriceHistory h = new PriceHistory(20);
        for (int i = 0; i < 9; i++) h.add("gem", 1000);
        h.add("gem", 99_000_000);
        assertEquals(1000, h.median("gem"));
    }

    @Test
    void keepsOnlyTheLastN() {
        PriceHistory h = new PriceHistory(3);
        h.add("a", 10);
        h.add("a", 10);
        h.add("a", 10);
        h.add("a", 90);
        h.add("a", 90);
        assertEquals(3, h.count("a"));
        assertEquals(90, h.median("a"));
        h.resize(1);
        assertEquals(1, h.count("a"));
    }

    @Test
    void keysSeparateRarities() {
        assertEquals("ring_fields@rare", PriceHistory.key("ring_fields", "rare"));
        assertEquals("gem_ruby_1", PriceHistory.key("gem_ruby_1", null));
        PriceHistory h = new PriceHistory(5);
        h.add(PriceHistory.key("ring_fields", "rare"), 500);
        h.add(PriceHistory.key("ring_fields", "common"), 20);
        assertEquals(500, h.median("ring_fields@rare"));
        assertEquals(20, h.median("ring_fields@common"));
        h.add("z", 0);
        assertEquals(0, h.count("z"), "non-positive prices are ignored");
    }
}
