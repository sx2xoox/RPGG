package gg.resona.mob.logic;

import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.AbilityType;

/** Ability usability checks (pure). */
public final class AbilityConditions {
    private AbilityConditions() {
    }

    /**
     * State of the caster at evaluation time.
     *
     * @param hpFraction      health / max health
     * @param targetDistance  distance to the target, NaN without a target
     * @param playersNear     valid players within the ability radius (or 8)
     * @param summonsAlive    alive summons of this ability
     * @param alliesWounded   nearby allied mobs below 70% health (heal abilities)
     * @param usedOnce        a {@code once} ability already fired this life
     * @param roll            uniform [0,1) for the chance check
     */
    public record Snapshot(double hpFraction, double targetDistance, int playersNear, int summonsAlive,
                           int alliesWounded, boolean usedOnce, double roll) {
    }

    public static boolean usable(AbilityDef a, Snapshot s) {
        if (a.once() && s.usedOnce()) return false;
        if (s.hpFraction() > a.hpBelow() + 1e-9) return false;
        if (s.hpFraction() < a.hpAbove() - 1e-9) return false;
        boolean targeted = a.type().needsTarget() || a.minRange() > 0 || a.maxRange() < Double.MAX_VALUE / 2;
        if (targeted) {
            if (Double.isNaN(s.targetDistance())) return false;
            if (s.targetDistance() < a.minRange() || s.targetDistance() > a.maxRange()) return false;
        }
        if (s.playersNear() < a.minPlayers()) return false;
        switch (a.type()) {
            case SUMMON, SHIELD_PHASE -> {
                if (s.summonsAlive() >= Math.max(1, a.maxSummons())) return false;
            }
            case HEAL_ALLIES -> {
                if (s.hpFraction() >= 0.7 && s.alliesWounded() == 0) return false;
            }
            default -> {
            }
        }
        if (a.type() == AbilityType.ENRAGE && s.usedOnce()) return false;
        return s.roll() < a.chance();
    }
}
