package gg.resona.economy;

import gg.resona.economy.common.EconomyText;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class EconomyTextTest {

    @Test
    void parsesPlainAndGroupedNumbers() {
        assertEquals(1200L, EconomyText.parseAmount("1200"));
        assertEquals(1200L, EconomyText.parseAmount(" 1,200 "));
        assertEquals(15_000L, EconomyText.parseAmount("15k"));
        assertEquals(30_000L, EconomyText.parseAmount("3만"));
        assertEquals(200_000_000L, EconomyText.parseAmount("2억"));
        assertEquals(0L, EconomyText.parseAmount("0"));
    }

    @Test
    void rejectsGarbageAndOverflow() {
        assertNull(EconomyText.parseAmount(""));
        assertNull(EconomyText.parseAmount("-5"));
        assertNull(EconomyText.parseAmount("1.5"));
        assertNull(EconomyText.parseAmount("abc"));
        assertNull(EconomyText.parseAmount("k"));
        assertNull(EconomyText.parseAmount("1234567890123456"));
        assertNull(EconomyText.parseAmount("999999999999999억"));
        assertNull(EconomyText.parseCount("3000000000"));
        assertEquals(12, EconomyText.parseCount("12"));
    }
}
