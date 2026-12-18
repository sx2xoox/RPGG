package gg.resona.social;

import gg.resona.social.common.InviteBook;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InviteBookTest {

    @Test
    void requestsExpireAndRefresh() {
        InviteBook<String, Long> b = new InviteBook<>();
        assertTrue(b.put("a", "b", 7L, 0, 1000));
        assertFalse(b.put("a", "b", 7L, 500, 1000), "a live request is only refreshed");
        assertNotNull(b.peek("a", "b", 1400), "refresh moved the expiry to 1500");
        assertNull(b.peek("a", "b", 1500));
        assertTrue(b.put("a", "b", 7L, 1600, 1000), "an expired pair counts as new");
    }

    @Test
    void takeRemovesAndIgnoresExpired() {
        InviteBook<String, Long> b = new InviteBook<>();
        b.put("a", "b", 1L, 0, 100);
        assertNull(b.take("a", "b", 100));
        assertNull(b.take("a", "b", 0), "already removed by the expired take");
        b.put("a", "b", 1L, 0, 100);
        assertEquals(1L, b.take("a", "b", 50).payload());
        assertNull(b.peek("a", "b", 50));
    }

    @Test
    void lookupsByTargetAndCleanup() {
        InviteBook<String, Long> b = new InviteBook<>();
        b.put("a", "c", 1L, 0, 100);
        b.put("b", "c", 2L, 0, 200);
        b.put("c", "d", 1L, 0, 300);
        assertEquals(2, b.to("c", 10).size());
        assertNull(b.only("c", 10), "two requests: ambiguous");
        assertEquals("b", b.only("c", 150).from(), "the first expired");
        b.forgetPayload(1L);
        assertEquals(1, b.size());
        b.forget("b");
        assertEquals(0, b.size());
        b.put("x", "y", 3L, 0, 10);
        assertEquals(1, b.purge(10).size());
        assertEquals(0, b.size());
    }

    @Test
    void goldInputParsing() {
        assertEquals(0, TradeService.parseGold(""));
        assertEquals(0, TradeService.parseGold("  "));
        assertEquals(12500, TradeService.parseGold("12,500"));
        assertEquals(1000000, TradeService.parseGold("1_000_000"));
        assertEquals(-1, TradeService.parseGold("-5"));
        assertEquals(-1, TradeService.parseGold("1.5"));
        assertEquals(-1, TradeService.parseGold("12abc"));
        assertEquals(-1, TradeService.parseGold("99999999999999"), "more than 13 digits");
        assertEquals(-1, TradeService.parseGold(null));
    }
}
