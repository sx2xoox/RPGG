package gg.resona.clazz.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CooldownMathTest {

    @Test
    void cooldownReductionAppliesUpToTheCap() {
        assertEquals(10_000, Cooldowns.effectiveMillis(10, 0, 0.4));
        assertEquals(8_000, Cooldowns.effectiveMillis(10, 0.2, 0.4));
        assertEquals(6_000, Cooldowns.effectiveMillis(10, 0.4, 0.4));
        // gear stacking past the cap never goes below (1 - cap)
        assertEquals(6_000, Cooldowns.effectiveMillis(10, 0.95, 0.4));
    }

    @Test
    void brokenInputsAreHarmless() {
        assertEquals(10_000, Cooldowns.effectiveMillis(10, -0.5, 0.4));
        assertEquals(10_000, Cooldowns.effectiveMillis(10, Double.NaN, 0.4));
        assertEquals(10_000, Cooldowns.effectiveMillis(10, Double.POSITIVE_INFINITY, 0.4));
        assertEquals(10_000, Cooldowns.effectiveMillis(10, 0.3, -1));
        assertEquals(0, Cooldowns.effectiveMillis(0, 0.2, 0.4));
        assertEquals(0, Cooldowns.effectiveMillis(Double.NaN, 0.2, 0.4));
    }

    @Test
    void remainingAndFraction() {
        assertEquals(0, Cooldowns.remaining(1_000, 2_000));
        assertEquals(500, Cooldowns.remaining(2_500, 2_000));
        assertEquals(0.5, Cooldowns.fraction(500, 1_000), 1e-9);
        assertEquals(1.0, Cooldowns.fraction(2_000, 1_000), 1e-9);
        assertEquals(0.0, Cooldowns.fraction(500, 0), 1e-9);
        assertEquals(0.0, Cooldowns.fraction(0, 1_000), 1e-9);
    }

    @Test
    void sweepStepsCoverEightSegments() {
        assertEquals(0, Cooldowns.sweepStep(0));
        assertEquals(1, Cooldowns.sweepStep(0.01));
        assertEquals(4, Cooldowns.sweepStep(0.5));
        assertEquals(8, Cooldowns.sweepStep(0.99));
        assertEquals(8, Cooldowns.sweepStep(1));
    }

    @Test
    void boltIntervalFollowsAttackSpeedWithAFloor() {
        assertEquals(800, Cooldowns.attackIntervalMillis(0.8, 0, 0.3));
        assertEquals(400, Cooldowns.attackIntervalMillis(0.8, 1.0, 0.3));
        // attack speed is clamped to +100%, and the floor wins for very fast weapons
        assertEquals(400, Cooldowns.attackIntervalMillis(0.8, 5.0, 0.3));
        assertEquals(300, Cooldowns.attackIntervalMillis(0.5, 1.0, 0.3));
        // slows lengthen the interval, down to -50%
        assertEquals(1_600, Cooldowns.attackIntervalMillis(0.8, -0.9, 0.3));
        assertEquals(800, Cooldowns.attackIntervalMillis(0.8, Double.NaN, 0.3));
    }
}
