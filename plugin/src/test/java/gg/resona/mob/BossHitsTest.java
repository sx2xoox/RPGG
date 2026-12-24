package gg.resona.mob;

import gg.resona.combat.Element;
import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.mob.logic.AbilityShapes;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.AbilityType;
import gg.resona.mob.model.BossPhase;
import gg.resona.mob.model.MobDef;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every boss can be beaten alone (docs/concepts/BOSS_FIGHTS.md): one hit of its hardest attack, taken by the most
 * fragile class in ordinary gear of the boss's own level, never takes more than a set share of the health bar. The
 * first bosses of the story are gentler than the last ones.
 *
 * <p>Model as in {@code GlobalCurveBalanceTest}: rare on-level gear, robe class (vitality +0.3 per level), of the
 * eight gear suffixes four are health and four resistance.
 */
class BossHitsTest {

    private static final int[] GATES = {1, 12, 30, 55, 80};
    private static final double[] HEALTH = {48, 128, 280, 480, 700}, RESIST = {36, 96, 210, 360, 525};
    private static final int[] IMPLICIT = {1, 25, 50, 75, 100};
    private static final double[] AMULET = {28, 139, 333, 555, 832.5};

    private static double affix(double[] tiers, int level) {
        double[] weights = {60, 30, 15, 4, 1};
        int top = 0;
        for (int i = 0; i < GATES.length; i++) if (GATES[i] <= level) top = i;
        double sum = 0, den = 0;
        for (int i = 0; i <= top; i++) {
            sum += weights[top - i] * tiers[i];
            den += weights[top - i];
        }
        return sum / den;
    }

    private static double health(int level) {
        int top = 0;
        for (int i = 0; i < IMPLICIT.length; i++) if (IMPLICIT[i] <= level) top = i;
        return Balance.baseMaxHealth(level, 5 + 1.3 * level, AMULET[top] + 4 * affix(HEALTH, level), 0);
    }

    /** Share of the health bar one hit of coefficient 1 takes. */
    private static double share(MobDef mob, int level, Element element) {
        double armor = 0;
        for (double slot : new double[]{0.18, 0.32, 0.26, 0.14}) armor += Balance.armorValue(level, slot) * Balance.rarityMultiplier(2);
        double kept = 1 - (element == Element.PHYSICAL ? Balance.armorReduction(armor + 0.5 * (5 + 1.3 * level), level)
                : Balance.resistReduction(4 * affix(RESIST, level), level));
        return Balance.mobDamage(level, mob.rank(), mob.damageMult()) * kept / health(level);
    }

    /** Hardest single hit a boss of this level may land. */
    private static double limit(int level) {
        return level <= 25 ? 0.25 : level <= 45 ? 1 / 3.0 : 0.5;
    }

    /** Standing through a whole channelled beam hurts, but does not kill from full health. */
    @Test
    void stayingInABeamIsNotDeath() {
        List<String> over = new ArrayList<>();
        for (MobDef mob : BundledMobContent.get().mobs.values()) {
            if (mob.boss() == null) continue;
            int level = mob.level().min();
            for (BossPhase p : mob.boss().phases()) {
                for (AbilityDef a : p.abilities()) {
                    if (a.type() != AbilityType.BEAM || a.duration() <= 0 || a.sweep() != 0) continue;
                    double s = a.coefficient() * (1 + AbilityShapes.BEAM_STAY * ((double) a.duration() / a.interval()))
                            * share(mob, level, a.element());
                    if (s > 0.95) over.add(String.format("%s.%s %.0f%%", mob.id(), a.id(), s * 100));
                }
            }
        }
        assertTrue(over.isEmpty(), String.join("\n", over));
    }

    @Test
    void noBossTakesMoreThanItsShareInOneHit() {
        List<String> over = new ArrayList<>();
        for (MobDef mob : BundledMobContent.get().mobs.values()) {
            if (mob.boss() == null || mob.rank().ordinal() < MobRank.BOSS.ordinal()) continue;
            int level = mob.level().min();
            List<AbilityDef> all = new ArrayList<>(mob.abilities());
            for (BossPhase p : mob.boss().phases()) all.addAll(p.abilities());
            for (AbilityDef a : all) {
                double s = a.coefficient() * share(mob, level, a.element());
                double most = a.type() == AbilityType.GROUND_ZONE ? 0.125 : limit(level); // a zone hits every half second
                if (s > most) over.add(String.format("%s.%s %.0f%% (at most %.0f%%)", mob.id(), a.id(), s * 100, most * 100));
            }
        }
        assertTrue(over.isEmpty(), String.join("\n", over));
    }
}
