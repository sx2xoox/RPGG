package gg.resona.combat;

import gg.resona.combat.engine.DamageFormula;
import gg.resona.combat.engine.HurtCooldown;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HurtCooldownTest {

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();

    @Test
    void lavaEveryTickOnlyHitsOncePerWindow() {
        HurtCooldown<UUID> cd = new HurtCooldown<>();
        double applied = 0;
        for (int tick = 0; tick < 20; tick++) applied += cd.admit(A, 4, tick, 10);
        // Vanilla: one hit at tick 0, one at tick 10.
        assertEquals(8, applied, 1e-9);
    }

    @Test
    void strongerHitInsideWindowAppliesOnlyTheDifference() {
        HurtCooldown<UUID> cd = new HurtCooldown<>();
        assertEquals(1, cd.admit(A, 1, 0, 10), 1e-9);
        assertEquals(0, cd.admit(A, 1, 3, 10), 1e-9);
        assertEquals(3, cd.admit(A, 4, 5, 10), 1e-9);
        assertEquals(0, cd.admit(A, 4, 9, 10), 1e-9);
        // The window is anchored to the first full hit, not extended by the partial one.
        assertEquals(4, cd.admit(A, 4, 10, 10), 1e-9);
    }

    @Test
    void victimsAreIndependent() {
        HurtCooldown<UUID> cd = new HurtCooldown<>();
        assertEquals(2, cd.admit(A, 2, 0, 10), 1e-9);
        assertEquals(2, cd.admit(B, 2, 0, 10), 1e-9);
    }

    @Test
    void invalidDamageIsIgnored() {
        HurtCooldown<UUID> cd = new HurtCooldown<>();
        assertEquals(0, cd.admit(A, 0, 0, 10), 1e-9);
        assertEquals(0, cd.admit(A, Double.NaN, 0, 10), 1e-9);
        assertEquals(0, cd.size());
    }

    @Test
    void intervalGateBlocksContactSpam() {
        HurtCooldown<String> cd = new HurtCooldown<>();
        int hits = 0;
        for (int tick = 0; tick < 40; tick++) if (cd.ready("slime->player", tick, 10)) hits++;
        assertEquals(4, hits);
        assertTrue(cd.ready("other", 39, 10));
    }

    @Test
    void sweepDropsOldEntries() {
        HurtCooldown<UUID> cd = new HurtCooldown<>();
        cd.admit(A, 1, 0, 10);
        cd.admit(B, 1, 100, 10);
        assertEquals(1, cd.sweep(120, 40));
        assertEquals(1, cd.size());
        assertFalse(cd.ready(B, 105, 10));
    }

    @Test
    void explosionFalloffFollowsVanillaRatio() {
        // Creeper radius 3: point blank 43 vanilla damage.
        assertEquals(1.0, DamageFormula.explosionFalloff(43, 3), 1e-9);
        assertEquals(0.5, DamageFormula.explosionFalloff(21.5, 3), 1e-9);
        assertEquals(1.0, DamageFormula.explosionFalloff(64, 3), 1e-9); // hard difficulty
        assertEquals(0.05, DamageFormula.explosionFalloff(0.5, 3), 1e-9);
        assertEquals(1.0, DamageFormula.explosionFalloff(10, 0), 1e-9);
    }
}
