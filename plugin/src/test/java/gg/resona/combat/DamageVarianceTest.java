package gg.resona.combat;

import gg.resona.combat.engine.DamageFormula;
import gg.resona.combat.engine.DamageLogStats;
import gg.resona.core.balance.Balance;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Controlled single-cast damage distribution (feedback open_lasher_dancer_critic2 #6): the same
 * {@code first_crack} on identical Lv.60 dummies was seen at 4,768 / 796 / 866, a 5–6× spread that
 * weaken (+15%) and the bind bonus (+10%) cannot explain. This test holds every input fixed and
 * samples {@link DamageFormula} directly, so the only randomness is the engine's own: weapon roll
 * (±12%), spread (±5%) and crit. It then shows where a 5–6× reading actually comes from: one cast
 * is three damage components (line 3.0, end circle 2.6, delayed echo 1.8 at rank 1 — see
 * {@code content/skills/lasher_advanced.yml}), and which of them land depends on dummy position.
 * A single component cannot vary 6×; a full-overlap cast total against a lone echo can.
 *
 * <p>Fixed inputs, Lv.60 lasher vs Lv.60 dummy: rare iLvl 60 weapon, main stat 590 (GlobalCurveBalanceTest model), amplifier
 * +30%, crit 19.5% ×1.7, lightning resistance 240 (dummy sheet: half of mob armor 8·60),
 * penetration 5%. Absolute values move with gear; the ratios are the point.
 */
class DamageVarianceTest {

    private static final int SAMPLES = 20_000;
    private static final long SEED = 20261219L;

    private static DamageFormula.Inputs component(double coefficient, boolean canCrit,
                                                  double dealt, double taken) {
        double weapon = ItemBalance.weaponAverage(60, Rarity.RARE, 1.0);
        return new DamageFormula.Inputs(DamageType.SKILL, Element.LIGHTNING, coefficient, Double.NaN,
                weapon * (1 - Balance.WEAPON_SPREAD), weapon * (1 + Balance.WEAPON_SPREAD),
                590, 0.30, 0.195, 1.7, canCrit, 60, 60, 240, 0.05, false, dealt, taken, 0, 0, false);
    }

    /** Samples one fixed component into a fresh distribution (same aggregator as /rpgcombat log). */
    private static DamageLogStats.Stats sample(String label, DamageFormula.Inputs in) {
        SplittableRandom rng = new SplittableRandom(SEED);
        DamageLogStats stats = new DamageLogStats();
        for (int i = 0; i < SAMPLES; i++) {
            DamageFormula.Outcome o = DamageFormula.compute(in, rng::nextDouble);
            stats.record(label, in.coefficient(), o.amount(), o.crit());
        }
        DamageLogStats.Stats s = stats.snapshot().getFirst();
        System.out.println("[variance] " + stats.summaryLines().getFirst());
        return s;
    }

    /** Samples a whole cast: the given components land on the same dummy, summed per cast. */
    private static DamageLogStats.Stats sampleCast(String label, DamageFormula.Inputs... components) {
        SplittableRandom rng = new SplittableRandom(SEED);
        DamageLogStats stats = new DamageLogStats();
        for (int i = 0; i < SAMPLES; i++) {
            double total = 0;
            boolean anyCrit = false;
            for (DamageFormula.Inputs in : components) {
                DamageFormula.Outcome o = DamageFormula.compute(in, rng::nextDouble);
                total += o.amount();
                anyCrit |= o.crit();
            }
            stats.record(label, 0, total, anyCrit);
        }
        DamageLogStats.Stats s = stats.snapshot().getFirst();
        System.out.println("[variance] " + stats.summaryLines().getFirst());
        return s;
    }

    @Test
    void singleComponentSpreadIsBoundedByWeaponRollSpreadAndCrit() {
        // Line component alone, crits on: theoretical max/min = (1.12·1.05·1.7)/(0.88·0.95) ≈ 2.39.
        DamageLogStats.Stats s = sample("first_crack_line", component(3.0, true, 1, 1));
        assertTrue(s.max() / s.min() <= 2.4, "single component max/min " + (s.max() / s.min()));
        assertTrue(s.cv() < 0.30, "single component cv " + s.cv());
        assertTrue(s.critRate() > 0.17 && s.critRate() < 0.22, "crit rate " + s.critRate());
    }

    @Test
    void withoutCritsTheSpreadIsOnlyWeaponRollAndSpread() {
        // Theoretical max/min = (1.12·1.05)/(0.88·0.95) ≈ 1.41, cv ≈ 0.075.
        DamageLogStats.Stats s = sample("first_crack_line_nocrit", component(3.0, false, 1, 1));
        assertTrue(s.max() / s.min() <= 1.42, "no-crit max/min " + (s.max() / s.min()));
        assertTrue(s.cv() < 0.09, "no-crit cv " + s.cv());
    }

    @Test
    void componentOverlapExplainsTheObservedSpread() {
        // Lone delayed echo (dummy only caught by the returning sound): coefficient 1.8.
        DamageLogStats.Stats echo = sample("first_crack_echo", component(1.8, true, 1, 1));
        // Near dummy: line + echo (the cast's own bind enables the echo; binder +10% on the echo).
        DamageLogStats.Stats near = sampleCast("first_crack_near",
                component(3.0, true, 1, 1), component(1.8, true, 1.10, 1));
        // Far dummy in the end circle, weaken pre-applied (+15% taken): all three components.
        DamageLogStats.Stats far = sampleCast("first_crack_far_weaken",
                component(3.0, true, 1, 1.15), component(2.6, true, 1, 1.15),
                component(1.8, true, 1.10, 1.15));

        double nearRatio = near.mean() / echo.mean();
        double farRatio = far.mean() / echo.mean();
        System.out.printf("[variance] mean ratios vs lone echo: near=%.2f far+weaken=%.2f%n", nearRatio, farRatio);
        // Coefficient sums alone: near (3.0+1.98)/1.8 ≈ 2.77, far (3.0+2.6+1.98)·1.15/1.8 ≈ 4.84.
        assertTrue(nearRatio > 2.6 && nearRatio < 2.95, "near/echo mean ratio " + nearRatio);
        assertTrue(farRatio > 4.6 && farRatio < 5.1, "far/echo mean ratio " + farRatio);
        // With crit luck on top, individual casts cross the observed ~6× (4,768 vs 796).
        assertTrue(far.max() / echo.min() > 6.0,
                "far max / echo min " + (far.max() / echo.min()) + " should cover the observed 6x");
        // But each fixed setup stays tight: no hidden multiplier is needed or present.
        assertTrue(far.cv() < 0.30 && echo.cv() < 0.30, "fixed-setup cv far=" + far.cv() + " echo=" + echo.cv());
    }
}
