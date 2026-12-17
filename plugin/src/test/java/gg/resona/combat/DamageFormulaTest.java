package gg.resona.combat;

import gg.resona.combat.engine.DamageFormula;
import gg.resona.core.balance.Balance;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.junit.jupiter.api.Test;

import java.util.function.DoubleSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageFormulaTest {

    /** Returns the given values in order, then repeats the last. */
    private static DoubleSupplier seq(double... values) {
        int[] i = {0};
        return () -> values[Math.min(i[0]++, values.length - 1)];
    }

    private static DamageFormula.Inputs base(DamageType type, Element el, double defense, int atkLvl, int defLvl) {
        // weapon 100..100, no main stat, no amp, no crit, no DR/dodge
        return new DamageFormula.Inputs(type, el, 1.0, Double.NaN, 100, 100, 0, 0, 0, 1.5, true,
                atkLvl, defLvl, defense, 0, false, 1, 1, 0, 0, true);
    }

    @Test
    void plainHitMatchesFormula() {
        // draws: weapon roll (irrelevant, min == max), spread 0.5 -> x1.0; no dodge/crit draw at 0% chance
        var o = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, 0, 10, 10), seq(0.5, 0.5));
        assertEquals(100.0, o.amount(), 1e-9);
        assertFalse(o.crit());
    }

    @Test
    void armorMitigationFollowsBalanceAndCapsAt75() {
        int lvl = 20;
        double armor = 600;
        var o = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, armor, lvl, lvl), seq(0.5, 0.5));
        double expected = 100 * (1 - Balance.armorReduction(armor, lvl));
        assertEquals(expected, o.amount(), 1e-9);

        var capped = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, 1e9, lvl, lvl), seq(0.5, 0.5));
        assertEquals(0.75, capped.mitigation(), 1e-9);
        assertEquals(25.0, capped.amount(), 1e-6);
    }

    @Test
    void magicUsesResistanceNotArmor() {
        var o = DamageFormula.compute(base(DamageType.SKILL, Element.FIRE, 500, 10, 10), seq(0.5, 0.5));
        assertEquals(100 * (1 - Balance.resistReduction(500, 10)), o.amount(), 1e-9);
    }

    @Test
    void penetrationReducesEffectiveArmor() {
        var in = new DamageFormula.Inputs(DamageType.MELEE, Element.PHYSICAL, 1, Double.NaN, 100, 100, 0, 0, 0, 1.5, false,
                10, 10, 1000, 0.5, false, 1, 1, 0, 0, true);
        var o = DamageFormula.compute(in, seq(0.5, 0.5));
        assertEquals(100 * (1 - Balance.armorReduction(500, 10)), o.amount(), 1e-9);
    }

    @Test
    void critMultipliesByCritDamage() {
        var in = new DamageFormula.Inputs(DamageType.MELEE, Element.PHYSICAL, 1, Double.NaN, 100, 100, 0, 0, 0.5, 2.0, true,
                10, 10, 0, 0, false, 1, 1, 0, 0, true);
        // roll, crit (0.1 < 0.5 -> crit), spread 0.5
        var crit = DamageFormula.compute(in, seq(0.0, 0.1, 0.5));
        assertTrue(crit.crit());
        assertEquals(200.0, crit.amount(), 1e-9);
        var noCrit = DamageFormula.compute(in, seq(0.0, 0.9, 0.5));
        assertFalse(noCrit.crit());
        assertEquals(100.0, noCrit.amount(), 1e-9);
    }

    @Test
    void critDisallowedNeverCrits() {
        var in = new DamageFormula.Inputs(DamageType.DOT, Element.FIRE, 1, Double.NaN, 100, 100, 0, 0, 1.0, 3.0, false,
                10, 10, 0, 0, false, 1, 1, 0, 0, true);
        assertFalse(DamageFormula.compute(in, seq(0.0)).crit());
    }

    @Test
    void levelFactorClamped() {
        var high = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, 0, 60, 10), seq(0.5, 0.5));
        assertEquals(130.0, high.amount(), 1e-9); // +50 levels -> capped 1.3
        var low = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, 0, 10, 60), seq(0.5, 0.5));
        assertEquals(50.0, low.amount(), 1e-9); // -50 levels -> floored 0.5
        var mid = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, 0, 15, 10), seq(0.5, 0.5));
        assertEquals(115.0, mid.amount(), 1e-9);
    }

    @Test
    void randomSpreadIsPlusMinusFivePercent() {
        var lo = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, 0, 1, 1), seq(0.0, 0.0));
        var hi = DamageFormula.compute(base(DamageType.MELEE, Element.PHYSICAL, 0, 1, 1), seq(0.0, 1.0));
        assertEquals(95.0, lo.amount(), 1e-9);
        assertEquals(105.0, hi.amount(), 1e-9);
    }

    @Test
    void mainStatAndAmplifierApplyToWeaponRolls() {
        var in = new DamageFormula.Inputs(DamageType.MELEE, Element.PHYSICAL, 1, Double.NaN, 100, 100, 250, 0.5, 0, 1.5, false,
                10, 10, 0, 0, false, 1, 1, 0, 0, true);
        var o = DamageFormula.compute(in, seq(0.0, 0.5));
        assertEquals(100 * Balance.mainStatMultiplier(250) * 1.5, o.amount(), 1e-9);
    }

    @Test
    void flatBaseSkipsMainStatAndAmplifier() {
        var in = new DamageFormula.Inputs(DamageType.DOT, Element.FIRE, 2, 40, 0, 0, 250, 0.5, 0, 1.5, false,
                10, 10, 0, 0, false, 1, 1, 0, 0, true);
        assertEquals(80.0, DamageFormula.compute(in, seq(0.5)).amount(), 1e-9);
    }

    @Test
    void dodgeNegatesButNotForDotOrTrue() {
        var melee = new DamageFormula.Inputs(DamageType.MELEE, Element.PHYSICAL, 1, Double.NaN, 100, 100, 0, 0, 0, 1.5, false,
                10, 10, 0, 0, false, 1, 1, 0, 0.5, true);
        assertTrue(DamageFormula.compute(melee, seq(0.1, 0.5, 0.5)).dodged());
        assertFalse(DamageFormula.compute(melee, seq(0.9, 0.5, 0.5)).dodged());
        var dot = new DamageFormula.Inputs(DamageType.DOT, Element.FIRE, 1, 50, 0, 0, 0, 0, 0, 1.5, false,
                10, 10, 0, 0, false, 1, 1, 0, 0.75, true);
        assertFalse(DamageFormula.compute(dot, seq(0.0)).dodged());
        var tru = new DamageFormula.Inputs(DamageType.TRUE, Element.PHYSICAL, 1, 50, 0, 0, 0, 0, 0, 1.5, false,
                10, 10, 0, 0, false, 1, 1, 0, 0.75, true);
        assertFalse(DamageFormula.compute(tru, seq(0.0)).dodged());
    }

    @Test
    void dodgeChanceCappedAt75Percent() {
        var in = new DamageFormula.Inputs(DamageType.MELEE, Element.PHYSICAL, 1, Double.NaN, 100, 100, 0, 0, 0, 1.5, false,
                10, 10, 0, 0, false, 1, 1, 0, 5.0, true);
        assertFalse(DamageFormula.compute(in, seq(0.8, 0.5, 0.5)).dodged());
    }

    @Test
    void damageReductionAndTakenMultipliers() {
        var in = new DamageFormula.Inputs(DamageType.MELEE, Element.PHYSICAL, 1, Double.NaN, 100, 100, 0, 0, 0, 1.5, false,
                10, 10, 0, 0, false, 0.8, 1.25, 0.2, 0, true);
        assertEquals(100 * 0.8 * 1.25 * 0.8, DamageFormula.compute(in, seq(0.0, 0.5)).amount(), 1e-9);
    }

    @Test
    void trueDamageIgnoresEverything() {
        var in = new DamageFormula.Inputs(DamageType.TRUE, Element.PHYSICAL, 1, 500, 0, 0, 999, 9, 1, 5, true,
                1, 100, 1e9, 0, false, 0.1, 9, 0.9, 0, true);
        var o = DamageFormula.compute(in, seq(0.0));
        assertEquals(500.0, o.amount(), 1e-9);
        assertFalse(o.crit());
    }

    @Test
    void environmentOnlyReducedByDamageReduction() {
        var in = new DamageFormula.Inputs(DamageType.ENVIRONMENT, Element.FIRE, 1, 200, 0, 0, 0, 0, 1, 5, true,
                0, 50, 1e9, 0, false, 1, 1, 0.25, 0.75, true);
        var o = DamageFormula.compute(in, seq(0.0));
        assertEquals(150.0, o.amount(), 1e-9);
        assertFalse(o.dodged());
    }

    @Test
    void amplifierBuckets() {
        StatSheet s = new StatSheet();
        s.set(Stat.DAMAGE_PERCENT, 0.10);
        s.set(Stat.PHYSICAL_DAMAGE_PERCENT, 0.20);
        s.set(Stat.MAGIC_DAMAGE_PERCENT, 0.30);
        s.set(Stat.FIRE_DAMAGE_PERCENT, 0.05);
        s.set(Stat.SKILL_DAMAGE_PERCENT, 0.15);
        s.set(Stat.ELITE_DAMAGE_PERCENT, 0.25);
        assertEquals(0.30, DamageFormula.amplifier(s, Element.PHYSICAL, false, false), 1e-9);
        assertEquals(0.45, DamageFormula.amplifier(s, Element.FIRE, false, false), 1e-9);
        assertEquals(0.40, DamageFormula.amplifier(s, Element.FROST, false, false), 1e-9);
        assertEquals(0.70, DamageFormula.amplifier(s, Element.PHYSICAL, true, true), 1e-9);
    }

    @Test
    void spamClickingNeverBeatsFullCharge() {
        // Full charge every T ticks vs. hitting every m ticks at charge m/T (min interval 1).
        int fullTicks = 13;
        double fullDps = 1.0 / fullTicks;
        for (int m = 1; m < fullTicks; m++) {
            double charge = (double) m / fullTicks;
            if (charge >= 0.95) continue;
            double dps = DamageFormula.attackChargeFactor((float) charge) / m;
            assertTrue(dps < fullDps, "interval " + m + " beats full charge");
        }
        assertEquals(1.0, DamageFormula.attackChargeFactor(1f), 1e-9);
    }

    @Test
    void partialBowDrawNeverBeatsFullDraw() {
        double full = 1.0 / 20;
        for (int t = 3; t < 20; t++) {
            double f = t / 20.0;
            double force = (f * f + 2 * f) / 3;
            double dps = DamageFormula.bowForceFactor((float) force) / t;
            assertTrue(dps <= full + 1e-9, "draw " + t + " beats full draw");
        }
    }

    @Test
    void outputIsFiniteAndBounded() {
        var in = new DamageFormula.Inputs(DamageType.SKILL, Element.VOID, 1e300, Double.NaN, 1e300, 1e300, 1e300, 1e300, 0, 1.5, false,
                1, 1, 0, 0, false, 1, 1, 0, 0, true);
        double v = DamageFormula.compute(in, seq(0.5)).amount();
        assertTrue(Double.isFinite(v) && v <= DamageFormula.MAX_DAMAGE);
    }
}
