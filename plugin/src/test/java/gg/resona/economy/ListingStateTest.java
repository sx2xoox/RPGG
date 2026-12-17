package gg.resona.economy;

import gg.resona.economy.market.ListingState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListingStateTest {

    @Test
    void activeGoesToEveryTerminalState() {
        assertEquals(ListingState.SOLD, ListingState.ACTIVE.to(ListingState.SOLD));
        assertEquals(ListingState.CANCELLED, ListingState.ACTIVE.to(ListingState.CANCELLED));
        assertEquals(ListingState.EXPIRED, ListingState.ACTIVE.to(ListingState.EXPIRED));
        assertFalse(ListingState.ACTIVE.terminal());
    }

    @Test
    void terminalStatesNeverChange() {
        for (ListingState from : new ListingState[]{ListingState.SOLD, ListingState.CANCELLED, ListingState.EXPIRED}) {
            assertTrue(from.terminal());
            for (ListingState to : ListingState.values()) {
                assertFalse(from.canBecome(to), from + " -> " + to);
                assertThrows(IllegalStateException.class, () -> from.to(to));
            }
        }
    }

    @Test
    void activeCannotStayActive() {
        assertFalse(ListingState.ACTIVE.canBecome(ListingState.ACTIVE));
        assertFalse(ListingState.ACTIVE.canBecome(null));
    }

    @Test
    void parse() {
        assertEquals(ListingState.SOLD, ListingState.parse("SOLD"));
        assertNull(ListingState.parse("sold?"));
        assertNull(ListingState.parse(null));
    }
}
