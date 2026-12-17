package gg.resona.economy;

import gg.resona.economy.market.MarketMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MarketMathTest {

    @Test
    void listingFeeIsOnePercentAtLeastOne() {
        assertEquals(1, MarketMath.listingFee(1, 0.01));
        assertEquals(1, MarketMath.listingFee(99, 0.01));
        assertEquals(1, MarketMath.listingFee(199, 0.01));
        assertEquals(2, MarketMath.listingFee(200, 0.01));
        assertEquals(1_000_000_000, MarketMath.listingFee(100_000_000_000L, 0.01));
        assertEquals(0, MarketMath.listingFee(500, 0));
        assertEquals(0, MarketMath.listingFee(0, 0.01));
    }

    @Test
    void payoutIsNinetyThreePercentRoundedDown() {
        assertEquals(93, MarketMath.payout(100, 0.07));
        assertEquals(0, MarketMath.payout(1, 0.07));
        assertEquals(13, MarketMath.payout(15, 0.07));
        assertEquals(93_000_000_000L, MarketMath.payout(100_000_000_000L, 0.07));
        assertEquals(7, MarketMath.tax(100, 0.07));
        assertEquals(1, MarketMath.tax(1, 0.07));
        assertEquals(100, MarketMath.payout(100, 0));
        assertEquals(0, MarketMath.payout(100, 1.5), "tax is capped at 100%");
    }

    @Test
    void payoutPlusTaxIsPrice() {
        for (long p = 1; p < 5000; p += 37) assertEquals(p, MarketMath.payout(p, 0.07) + MarketMath.tax(p, 0.07));
    }

    @Test
    void unitPriceAndValidation() {
        assertEquals(500, MarketMath.unitPrice(500, 1));
        assertEquals(31, MarketMath.unitPrice(500, 16));
        assertEquals(1, MarketMath.unitPrice(5, 16));
        assertNull(MarketMath.checkPrice(1, 1, 100));
        assertEquals("low", MarketMath.checkPrice(0, 1, 100));
        assertEquals("low", MarketMath.checkPrice(0, 0, 100), "minimum is never below 1");
        assertEquals("high", MarketMath.checkPrice(101, 1, 100));
    }
}
