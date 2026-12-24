package gg.resona.combat.engine;

import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.core.balance.Balance;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;

import java.util.function.DoubleSupplier;

/**
 * Pure implementation of the damage formula in {@code docs/BALANCE.md}:
 * <pre>
 * final = base × mainStat × amplify × crit × (1 − mitigation) × levelFactor × random(0.95..1.05)
 *         × dealtMultiplier × takenMultiplier × (1 − damageReduction)
 * </pre>
 * Every random decision draws from the supplied {@link DoubleSupplier} in a fixed order
 * (dodge, weapon roll, crit, spread) so tests are deterministic.
 */
public final class DamageFormula {

    public static final double MAX_DAMAGE = 1e15;
    public static final double DODGE_CAP = 0.75;
    public static final double MOB_DR_CAP = 0.9;

    private DamageFormula() {
    }

    /**
     * @param flatBase        NaN to roll weapon damage between weaponMin/weaponMax
     * @param mainStat        attacker main stat value (0 for mobs/no attacker)
     * @param amplifier       summed additive damage% buckets (0.25 = +25%)
     * @param attackerLevel   0 when there is no attacker
     * @param defense         armor (physical) or element resistance of the defender
     * @param penetration     attacker armor penetration fraction (0..1)
     * @param dealtMultiplier attacker-side multiplicative modifiers (empower, weaken)
     * @param takenMultiplier defender-side multiplicative modifiers (shock, weakness)
     */
    public record Inputs(DamageType type, Element element, double coefficient, double flatBase,
                         double weaponMin, double weaponMax, double mainStat, double amplifier,
                         double critChance, double critDamage, boolean canCrit,
                         int attackerLevel, int defenderLevel, double defense, double penetration,
                         boolean ignoreDefense, double dealtMultiplier, double takenMultiplier,
                         double damageReduction, double dodgeChance, boolean dodgeable) {
    }

    public record Outcome(double amount, boolean crit, boolean dodged, double mitigation) {
        static final Outcome DODGE = new Outcome(0, false, true, 0);
    }

    public static Outcome compute(Inputs in, DoubleSupplier rng) {
        if (in.dodgeable() && in.type().dodgeable()) {
            double dodge = Math.clamp(in.dodgeChance(), 0, DODGE_CAP);
            if (dodge > 0 && rng.getAsDouble() < dodge) return Outcome.DODGE;
        }
        boolean weaponRoll = Double.isNaN(in.flatBase());
        double base;
        if (weaponRoll) {
            double lo = Math.max(0, in.weaponMin());
            double hi = Math.max(lo, in.weaponMax());
            base = (lo + (hi - lo) * rng.getAsDouble()) * in.coefficient();
        } else {
            base = Math.max(0, in.flatBase()) * in.coefficient();
        }
        double dr = Math.clamp(in.damageReduction(), 0, MOB_DR_CAP);

        if (in.type() == DamageType.TRUE) return new Outcome(clamp(base), false, false, 0);
        if (in.type() == DamageType.ENVIRONMENT) {
            return new Outcome(clamp(base * (1 - dr) * Math.max(0, in.takenMultiplier())), false, false, 0);
        }

        double stat = weaponRoll ? Balance.mainStatMultiplier(Math.max(0, in.mainStat())) : 1;
        double amp = weaponRoll ? Math.max(0.1, 1 + in.amplifier()) : 1;
        boolean crit = false;
        double critMult = 1;
        if (in.canCrit()) {
            double chance = Math.clamp(in.critChance(), 0, 1);
            if (chance > 0 && rng.getAsDouble() < chance) {
                crit = true;
                critMult = Math.max(1, in.critDamage());
            }
        }
        double mitigation = 0;
        if (!in.ignoreDefense()) {
            int lvl = in.attackerLevel() > 0 ? in.attackerLevel() : Math.max(1, in.defenderLevel());
            double effective = Math.max(0, in.defense()) * (1 - Math.clamp(in.penetration(), 0, 1));
            mitigation = in.element() == Element.PHYSICAL
                    ? Balance.armorReduction(effective, lvl)
                    : Balance.resistReduction(effective, lvl);
        }
        double levelFactor = in.attackerLevel() > 0
                ? Balance.levelDiffDamageFactor(in.attackerLevel(), in.defenderLevel()) : 1;
        double spread = 0.95 + 0.1 * rng.getAsDouble();
        double amount = base * stat * amp * critMult * (1 - mitigation) * levelFactor * spread
                * Math.max(0, in.dealtMultiplier()) * Math.max(0, in.takenMultiplier()) * (1 - dr);
        return new Outcome(clamp(amount), crit, false, mitigation);
    }

    /**
     * Additive damage% buckets of an attacker: DAMAGE_PERCENT + WEAPON% + the element's own bonus
     * ({@link #elementBonus}) + SKILL% (skill damage) + ELITE% (target rank above normal).
     */
    public static double amplifier(StatSheet atk, Element element, boolean skill, boolean eliteTarget) {
        double sum = atk.get(Stat.DAMAGE_PERCENT);
        sum += atk.get(Stat.WEAPON_DAMAGE_PERCENT) + elementBonus(atk, element);
        if (skill) sum += atk.get(Stat.SKILL_DAMAGE_PERCENT);
        if (eliteTarget) sum += atk.get(Stat.ELITE_DAMAGE_PERCENT);
        return sum;
    }

    /**
     * What gear adds to one element: its damage% for the five elements. Physical has no such stat; armor
     * penetration does the job, on top of what it does to the target's armor.
     */
    public static double elementBonus(StatSheet atk, Element element) {
        return element.isMagic() ? atk.get(element.damageStat())
                : Math.max(0, atk.get(Stat.ARMOR_PENETRATION)) * PHYSICAL_PENETRATION_BONUS;
    }

    /** Physical damage gained per point of armor penetration. */
    public static final double PHYSICAL_PENETRATION_BONUS = 1.5;

    /**
     * Melee damage factor from the vanilla attack charge (0..1). Quadratic so that partially charged
     * hits always lose damage per second compared to fully charged ones; ≥95% counts as full to absorb
     * latency jitter.
     */
    public static double attackChargeFactor(float charge) {
        double c = Math.clamp(charge, 0f, 1f);
        if (c >= 0.95) return 1.0;
        return Math.max(0.05, c * c);
    }

    /** Bow draw factor from the vanilla bow force (0..1). Same reasoning as {@link #attackChargeFactor}. */
    public static double bowForceFactor(float force) {
        double f = Math.clamp(force, 0f, 1f);
        if (f >= 0.95) return 1.0;
        return Math.max(0.1, f * f);
    }

    /**
     * Distance/cover falloff of an entity explosion: the vanilla damage of this hit relative to the
     * vanilla point-blank maximum {@code 14 × radius + 1}. Clamped to [0.05, 1] (hard difficulty can
     * exceed the maximum).
     */
    public static double explosionFalloff(double vanillaDamage, double radius) {
        if (!(radius > 0) || !Double.isFinite(vanillaDamage)) return 1.0;
        double max = 14.0 * radius + 1.0;
        return Math.clamp(vanillaDamage / max, 0.05, 1.0);
    }

    private static double clamp(double v) {
        if (!Double.isFinite(v) || v < 0) return 0;
        return Math.min(v, MAX_DAMAGE);
    }
}
