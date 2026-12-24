package gg.resona.clazz.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FootingTest {

    /** Yaw 0 looks to +z. */
    @Test
    void onlyTheBackCountsAsBehind() {
        assertTrue(Footing.behind(0, -2, 0));
        assertTrue(Footing.behind(1.4, -1.4, 0));
        assertFalse(Footing.behind(0, 2, 0));
        assertFalse(Footing.behind(2, 0, 0), "the side is not the back");
        assertFalse(Footing.behind(0, 0, 0), "inside the target");
    }

    @Test
    void theBackTurnsWithTheTarget() {
        assertTrue(Footing.behind(2, 0, 90), "yaw 90 looks to -x");
        assertFalse(Footing.behind(-2, 0, 90));
        assertTrue(Footing.behind(0, 2, 180));
    }
}
