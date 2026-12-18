package gg.resona.progression;

import gg.resona.progression.codex.CodexMath;
import gg.resona.stat.Stat;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CodexMathTest {

    private static final long[] NORMAL = {1, 50, 500, 5000};

    @Test
    void milestoneTiers() {
        assertEquals(0, CodexMath.tier(0, NORMAL));
        assertEquals(1, CodexMath.tier(1, NORMAL));
        assertEquals(1, CodexMath.tier(49, NORMAL));
        assertEquals(2, CodexMath.tier(50, NORMAL));
        assertEquals(3, CodexMath.tier(4999, NORMAL));
        assertEquals(4, CodexMath.tier(5000, NORMAL));
        assertEquals(4, CodexMath.tier(Long.MAX_VALUE, NORMAL));
    }

    @Test
    void nextThresholdAndProgress() {
        assertEquals(1, CodexMath.next(0, NORMAL));
        assertEquals(50, CodexMath.next(1, NORMAL));
        assertEquals(-1, CodexMath.next(5000, NORMAL));
        assertEquals(0.0, CodexMath.progress(0, NORMAL), 1e-9);
        assertEquals(0.5, CodexMath.progress(275, NORMAL), 1e-9, "(275-50)/(500-50)");
        assertEquals(1.0, CodexMath.progress(6000, NORMAL), 1e-9);
    }

    @Test
    void thresholdValidation() {
        assertTrue(CodexMath.validThresholds(NORMAL));
        assertFalse(CodexMath.validThresholds(new long[]{}));
        assertFalse(CodexMath.validThresholds(new long[]{0, 5}));
        assertFalse(CodexMath.validThresholds(new long[]{5, 5}));
        assertFalse(CodexMath.validThresholds(new long[]{10, 3}));
    }

    @Test
    void percentFloors() {
        assertEquals(0, CodexMath.percent(0, 0));
        assertEquals(33, CodexMath.percent(1, 3));
        assertEquals(100, CodexMath.percent(3, 3));
        assertEquals(100, CodexMath.percent(5, 3), "never above 100");
    }

    @Test
    void bonusesArePerTierAndCapped() {
        Map<String, CodexMath.BonusRule> rules = Map.of(
                "beast", new CodexMath.BonusRule(Stat.PHYSICAL_DAMAGE_PERCENT, 0.0005, 0.02),
                "undead", new CodexMath.BonusRule(Stat.PHYSICAL_DAMAGE_PERCENT, 0.0005, 0.02),
                "construct", new CodexMath.BonusRule(Stat.ARMOR, 2, 100));
        Map<Stat, Double> b = CodexMath.bonuses(Map.of("beast", 10, "undead", 100, "construct", 7, "unknown", 50), rules);
        assertEquals(0.005 + 0.02, b.get(Stat.PHYSICAL_DAMAGE_PERCENT), 1e-9, "undead capped at 2%");
        assertEquals(14, b.get(Stat.ARMOR), 1e-9);
        assertEquals(2, b.size());
    }
}
