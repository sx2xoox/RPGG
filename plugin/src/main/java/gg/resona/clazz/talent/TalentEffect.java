package gg.resona.clazz.talent;

import gg.resona.stat.Stat;

import java.util.Set;

/**
 * One mechanic of a talent node, specialization passive or skill synergy. Values are per rank: a node at
 * rank r contributes {@code perRank × r}. Format: {@code docs/modules/clazz.md} § Talents.
 */
public sealed interface TalentEffect {

    /** Character stat bonus (fractions for percent stats, e.g. 0.02 = +2%). */
    record StatBonus(Stat stat, double perRank) implements TalentEffect {
    }

    /** Multiplies the coefficients (damage, heal, shield) of matching skills by {@code 1 + Σ}. */
    record SkillPower(HitFilter filter, double perRank) implements TalentEffect {
    }

    /** Shortens the base cooldown of matching skills by a fraction (summed, capped). */
    record SkillCooldown(HitFilter filter, double perRank) implements TalentEffect {
    }

    /** Lowers the mana cost of matching skills by a fraction (summed, capped). */
    record SkillCost(HitFilter filter, double perRank) implements TalentEffect {
    }

    /** Matching hits that meet the condition deal {@code 1 + Σ} times damage. */
    record Damage(HitFilter filter, Condition when, double perRank) implements TalentEffect {
    }

    /** Matching critical hits that meet the condition add this much to the critical damage multiplier. */
    record CritDamage(HitFilter filter, Condition when, double perRank) implements TalentEffect {
    }

    /** Damage the character takes while the condition holds is reduced by this fraction (summed, capped). */
    record DamageTaken(Condition when, double perRank) implements TalentEffect {
    }

    /**
     * Reacts to the character's own hits.
     *
     * @param chance        fixed proc chance (0..1), used when {@code chancePerRank} is 0
     * @param chancePerRank proc chance per rank
     * @param cooldown      internal cooldown in seconds (0 = none)
     */
    record Trigger(On on, HitFilter filter, Condition when, double chance, double chancePerRank, double cooldown,
                   Outcome outcome) implements TalentEffect {

        public double chanceAt(int rank) {
            return Math.clamp(chancePerRank > 0 ? chancePerRank * rank : chance, 0, 1);
        }
    }

    /** The attribute's own effect ({@code Attribute.Effect}) is stronger by {@code perRank × r}. */
    record AttributePower(double perRank) implements TalentEffect {
    }

    /** A hit on a target full of the attribute's status sets off a burst of {@code perRank × r} weapon damage around it. */
    record AttributeBurst(double perRank) implements TalentEffect {
    }

    /** What fires a trigger. */
    enum On { HIT, CRIT, KILL }

    /** What a trigger does. */
    sealed interface Outcome {
    }

    /** Restores {@code perRank × r} mana. */
    record Mana(double perRank) implements Outcome {
    }

    /** Heals {@code perRank × r} of the character's maximum health. */
    record Heal(double perRank) implements Outcome {
    }

    /** Removes {@code perRank × r} seconds from the remaining cooldown of the listed skills. */
    record Refund(Set<String> skills, double perRank) implements Outcome {
    }

    /** Applies a status effect to the target (or the character with {@code self}). Duration in seconds (0 = default). */
    record Apply(String effect, double seconds, int stacks, boolean self) implements Outcome {
    }

    /** Removes a status effect from the target (e.g. shattering a freeze). */
    record Consume(String effect) implements Outcome {
    }
}
