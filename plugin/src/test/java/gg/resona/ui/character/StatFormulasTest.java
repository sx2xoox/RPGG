package gg.resona.ui.character;

import gg.resona.core.balance.Balance;
import gg.resona.stat.Stat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatFormulasTest {

    @Test
    void armorAndResistMatchBalance() {
        for (int level : new int[]{1, 10, 50, 100}) {
            for (double armor : new double[]{0, 50, 400, 2500, 50_000}) {
                assertEquals(Balance.armorReduction(armor, level), StatFormulas.armorReduction(armor, level), 1e-12);
                assertEquals(Balance.resistReduction(armor, level), StatFormulas.resistReduction(armor, level), 1e-12);
            }
        }
        // level 0 or below is treated as level 1 (never divides by a smaller constant than the engine)
        assertEquals(Balance.armorReduction(300, 1), StatFormulas.armorReduction(300, 0), 1e-12);
    }

    @Test
    void armorForCapReachesTheCapExactly() {
        for (int level : new int[]{1, 30, 100}) {
            double a = StatFormulas.armorForCap(level);
            assertEquals(StatFormulas.MITIGATION_CAP, Balance.armorReduction(a, level), 1e-9);
            assertTrue(Balance.armorReduction(a * 0.9, level) < StatFormulas.MITIGATION_CAP);
        }
        assertEquals(0.75 * 900 / 0.25, StatFormulas.armorForCap(10), 1e-9);
    }

    @Test
    void harderEnemyReducesArmorValue() {
        double same = StatFormulas.armorReduction(1000, 40);
        double hard = StatFormulas.armorReduction(1000, 40 + StatFormulas.HARDER_ENEMY_GAP);
        assertTrue(hard < same);
    }

    @Test
    void effectiveHealthDividesByWhatGetsThrough() {
        int level = 20;
        double armor = 1400; // 1400 / (1400 + 1400) = 50%
        assertEquals(0.5, StatFormulas.armorReduction(armor, level), 1e-12);
        assertEquals(4000, StatFormulas.effectiveHealth(1000, armor, 0.5, level), 1e-9);
        // damage reduction above its cap counts as the cap
        assertEquals(StatFormulas.effectiveHealth(1000, armor, 0.6, level), StatFormulas.effectiveHealth(1000, armor, 0.9, level), 1e-9);
        assertEquals(1000, StatFormulas.effectiveHealth(1000, 0, 0, level), 1e-9);
    }

    @Test
    void critExpectationAndDamageFactor() {
        assertEquals(1.0, StatFormulas.critExpectation(0, 1.5), 1e-12);
        assertEquals(1.25, StatFormulas.critExpectation(0.5, 1.5), 1e-12);
        assertEquals(1.0, StatFormulas.critExpectation(0.5, 0.8), 1e-12, "crit damage below 100% never lowers damage");
        double f = StatFormulas.expectedDamageFactor(250, 0.2, 0.5, 1.5);
        assertEquals(Balance.mainStatMultiplier(250) * 1.2 * 1.25, f, 1e-12);
        assertEquals(0.1 * Balance.mainStatMultiplier(0), StatFormulas.expectedDamageFactor(0, -5, 0, 1.5), 1e-12);
        assertEquals(150, StatFormulas.expectedHit(100, 200, 1.0), 1e-12);
        assertEquals(100, StatFormulas.expectedHit(100, 50, 1.0), 1e-12, "max below min counts as min");
        assertEquals(Balance.mainStatMultiplier(100) - 1, StatFormulas.mainStatBonus(100), 1e-12);
    }

    @Test
    void healthPartsRecombineToTheEngineValue() {
        int level = 30;
        double vit = 80, flat = 350, pct = 0.15;
        double max = Balance.baseMaxHealth(level, vit, flat, pct);
        double[] parts = StatFormulas.healthParts(max, level, vit, pct);
        assertEquals(200 + 18 * level, parts[0], 1e-9);
        assertEquals(12 * vit, parts[1], 1e-9);
        assertEquals(flat, parts[2], 1e-6);
        assertEquals(pct, parts[3], 1e-12);
        assertEquals(0, StatFormulas.healthParts(Balance.baseMaxHealth(level, vit, 0, 0), level, vit, 0)[2]);
    }

    @Test
    void primaryEffectsMatchBalance() {
        assertEquals(Balance.critChance(400, 0) - Balance.critChance(0, 0), StatFormulas.dexCrit(400), 1e-12);
        assertEquals(Balance.cooldownReduction(500, 0), StatFormulas.spiCooldown(500), 1e-12);
        assertEquals(Balance.baseMaxMana(1, 10, 0, 0) - Balance.baseMaxMana(1, 0, 0, 0), StatFormulas.intMana(10), 1e-12);
        assertEquals(Balance.baseMaxMana(1, 0, 10, 0) - Balance.baseMaxMana(1, 0, 0, 0), StatFormulas.spiMana(10), 1e-12);
        assertEquals(Balance.manaRegen(20, 0) - Balance.manaRegen(0, 0), StatFormulas.spiManaRegen(20), 1e-12);
        assertEquals(Balance.baseMaxHealth(1, 10, 0, 0) - Balance.baseMaxHealth(1, 0, 0, 0), StatFormulas.vitHealth(10), 1e-12);
        assertEquals(6, StatFormulas.basePrimary(1));
        assertEquals(105, StatFormulas.basePrimary(100));
    }

    @Test
    void capsAndCapDetection() {
        assertEquals(Balance.CRIT_CHANCE_CAP, StatFormulas.cap(Stat.CRIT_CHANCE));
        assertEquals(Balance.cooldownReduction(1e9, 0), StatFormulas.cap(Stat.COOLDOWN_REDUCTION), 1e-12);
        assertTrue(Double.isNaN(StatFormulas.cap(Stat.ARMOR)));
        assertTrue(StatFormulas.atCap(0.75, 0.75));
        assertTrue(StatFormulas.atCap(0.80, 0.75));
        assertFalse(StatFormulas.atCap(0.7499, 0.75));
        assertEquals(2.0, StatFormulas.combatRegen(10), 1e-12);
    }
}
