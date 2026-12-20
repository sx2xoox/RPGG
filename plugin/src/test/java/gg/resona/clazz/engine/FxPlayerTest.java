package gg.resona.clazz.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Particles crossing right in front of a viewer's eyes are not sent to that viewer (sonic_cage ring). */
class FxPlayerTest {

    @Test
    void motesInsideEyeClearanceAreDropped() {
        assertTrue(FxPlayer.tooCloseToEyes(0, 0, 0));
        assertTrue(FxPlayer.tooCloseToEyes(0.3, -0.2, 0.4));
        assertTrue(FxPlayer.tooCloseToEyes(0, -1.0, 0)); // ring at waist height under the eyes
    }

    @Test
    void motesBeyondEyeClearanceAreSent() {
        assertFalse(FxPlayer.tooCloseToEyes(1.2, 0, 0));
        assertFalse(FxPlayer.tooCloseToEyes(0, 0, -3));
        assertFalse(FxPlayer.tooCloseToEyes(2, -1.6, 2));
    }
}
