package gg.resona.cosmetic;

import gg.resona.cosmetic.companion.PetMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PetMathTest {

    @Test
    void anchorSitsBesideAndBehindTheOwner() {
        // Facing +Z (yaw 0): right hand is -X, behind is -Z.
        assertArrayEquals(new double[]{-1, -0.5}, PetMath.anchor(0, 0, 0f, 1, -0.5), 1e-9);
        // Facing -X (yaw 90): right hand is -Z, behind is +X.
        assertArrayEquals(new double[]{0.5, -1}, PetMath.anchor(0, 0, 90f, 1, -0.5), 1e-9);
        double[] left = PetMath.anchor(10, 20, 0f, -1, 0);
        assertEquals(11, left[0], 1e-9);
        assertEquals(20, left[1], 1e-9);
    }

    @Test
    void stepMovesAtLeastTheBaseSpeedAndCatchesUpWhenFar() {
        double[] near = PetMath.step(0, 0, 1, 0, 0.45);
        assertEquals(0.45, near[0], 1e-9);
        assertEquals(0.45, near[2], 1e-9);
        double[] far = PetMath.step(0, 0, 10, 0, 0.45);
        assertEquals(3.5, far[0], 1e-9, "35 % of the gap when that is more than the base speed");
        double[] arrive = PetMath.step(0, 0, 0.3, 0, 0.45);
        assertEquals(0.3, arrive[0], 1e-9, "never overshoots");
        assertArrayEquals(new double[]{5, 5, 0}, PetMath.step(5, 5, 5.05, 5, 0.45), 1e-9);
    }

    @Test
    void yawMatchesMinecraftConvention() {
        assertEquals(0f, PetMath.yaw(0, 1), 1e-4);
        assertEquals(90f, PetMath.yaw(-1, 0), 1e-4);
        assertEquals(-90f, PetMath.yaw(1, 0), 1e-4);
    }

    @Test
    void stillPetSendsNoTeleport() {
        // a hovering pet beside a still owner: same spot, same height, same facing -> no packet (bob is a transform)
        assertFalse(PetMath.needsTeleport(0, 0, 0));
        assertFalse(PetMath.needsTeleport(0.01, 0.005, 1.5f));
        assertFalse(PetMath.needsTeleport(0, 0, 359f), "wrapped yaw (179 vs -181) is the same facing");
        assertTrue(PetMath.needsTeleport(0.3, 0, 0));
        assertTrue(PetMath.needsTeleport(0, 0.5, 0), "owner climbed a step");
        assertTrue(PetMath.needsTeleport(0, 0, 45f));
        assertTrue(PetMath.BOB_AMPLITUDE > 0 && PetMath.BOB_AMPLITUDE <= 0.2);
        assertTrue(PetMath.BOB_HALF_TICKS >= 10 && PetMath.BOB_HALF_TICKS <= 59, "interpolation duration limit");
    }

    @Test
    void hopStaysInRange() {
        for (long t = 0; t < 400; t++) {
            double h = PetMath.hop(t, 8, 0.3);
            assertTrue(h >= -1e-9 && h <= 0.3 + 1e-9);
        }
        assertEquals(0, PetMath.hop(0, 8, 0.3), 1e-9);
        assertEquals(0.3, PetMath.hop(4, 8, 0.3), 1e-9);
    }
}
