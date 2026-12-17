package gg.resona.economy;

import gg.resona.core.economy.Currency;
import gg.resona.economy.shop.Price;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceTest {

    @Test
    void zeroAmountsAreDropped() {
        Price p = new Price(Map.of(Currency.GOLD, 0L, Currency.SHARD, 3L));
        assertEquals(1, p.amounts().size());
        assertEquals(0, p.get(Currency.GOLD));
        assertEquals(3, p.get(Currency.SHARD));
        assertTrue(new Price(Map.of(Currency.GOLD, 0L)).isFree());
        assertTrue(Price.FREE.isFree());
    }

    @Test
    void multiplyAndAdd() {
        Price base = new Price(Map.of(Currency.GOLD, 60L));
        Price perLevel = Price.of(Currency.GOLD, 8);
        Price unit = base.plus(perLevel.times(10));
        assertEquals(140, unit.get(Currency.GOLD));
        Price mixed = new Price(Map.of(Currency.BOUNTY_TOKEN, 12L, Currency.GOLD, 1500L)).times(2);
        assertEquals(24, mixed.get(Currency.BOUNTY_TOKEN));
        assertEquals(3000, mixed.get(Currency.GOLD));
        assertFalse(mixed.isFree());
    }

    @Test
    void overflowThrows() {
        Price p = Price.of(Currency.GOLD, Long.MAX_VALUE / 2 + 1);
        assertThrows(ArithmeticException.class, () -> p.times(2));
        assertThrows(ArithmeticException.class, () -> p.plus(p));
    }
}
