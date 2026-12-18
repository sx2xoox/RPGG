package gg.resona.ui.character;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AllocationTest {

    @Test
    void clickModes() {
        assertEquals(Allocation.Mode.ONE, Allocation.mode(false, false));
        assertEquals(Allocation.Mode.FIVE, Allocation.mode(false, true));
        assertEquals(Allocation.Mode.ALL, Allocation.mode(true, false));
        assertEquals(Allocation.Mode.ALL, Allocation.mode(true, true));
    }

    @Test
    void amountsNeverExceedUnspent() {
        assertEquals(1, Allocation.amount(Allocation.Mode.ONE, 9));
        assertEquals(5, Allocation.amount(Allocation.Mode.FIVE, 9));
        assertEquals(3, Allocation.amount(Allocation.Mode.FIVE, 3));
        assertEquals(9, Allocation.amount(Allocation.Mode.ALL, 9));
        for (Allocation.Mode m : Allocation.Mode.values()) {
            assertEquals(0, Allocation.amount(m, 0));
            assertEquals(0, Allocation.amount(m, -2));
        }
    }
}
