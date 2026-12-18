package gg.resona.clazz.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShowSpinTest {

    @Test
    void smallTurnsAreOneStep() {
        assertEquals(1, SkillRuntime.spinSegments(0));
        assertEquals(1, SkillRuntime.spinSegments(45));
        assertEquals(1, SkillRuntime.spinSegments(90));
        assertEquals(1, SkillRuntime.spinSegments(-90));
    }

    @Test
    void largeTurnsAreSplitBelowHalfATurn() {
        // the client interpolates rotations along the shortest path: 720 and 1080 in one step would not turn at all
        for (float spin : new float[]{160, 180, 360, 720, 1080, -720}) {
            int n = SkillRuntime.spinSegments(spin);
            assertTrue(Math.abs(spin) / n <= 90, spin + " in " + n);
            assertTrue(Math.abs(spin) / n < 180, spin + " in " + n);
        }
        assertEquals(8, SkillRuntime.spinSegments(720));
        assertEquals(12, SkillRuntime.spinSegments(1080));
    }
}
