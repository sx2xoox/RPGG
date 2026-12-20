package gg.resona.combat;

import gg.resona.combat.engine.DamageLogStats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The {@code /rpgcombat log} distribution: components of one cast stay in separate groups. */
class DamageLogStatsTest {

    @Test
    void groupsBySkillAndCoefficientWithDistribution() {
        DamageLogStats stats = new DamageLogStats();
        // first_crack line (3.0) twice, echo (1.8) once, a basic attack once.
        stats.record("first_crack", 3.0, 100, false);
        stats.record("first_crack", 3.0, 300, true);
        stats.record("first_crack", 1.8, 90, false);
        stats.record(null, 0.55, 40, false);

        assertEquals(4, stats.total());
        List<DamageLogStats.Stats> groups = stats.snapshot();
        assertEquals(3, groups.size());
        DamageLogStats.Stats line = groups.getFirst(); // most hits first
        assertEquals("first_crack x3.00", line.key());
        assertEquals(2, line.count());
        assertEquals(100, line.min(), 1e-9);
        assertEquals(300, line.max(), 1e-9);
        assertEquals(200, line.mean(), 1e-9);
        assertEquals(100, line.stdDev(), 1e-9); // population sd of {100, 300}
        assertEquals(0.5, line.critRate(), 1e-9);
        assertTrue(stats.summaryLines().getFirst().startsWith("first_crack x3.00 n=2"));
    }

    @Test
    void ignoresNonFiniteAndNegativeAmounts() {
        DamageLogStats stats = new DamageLogStats();
        stats.record("x", 1, Double.NaN, false);
        stats.record("x", 1, -5, false);
        assertTrue(stats.isEmpty());
        assertTrue(stats.summaryLines().isEmpty());
    }
}
