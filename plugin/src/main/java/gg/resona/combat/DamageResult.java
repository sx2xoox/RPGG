package gg.resona.combat;

/**
 * Outcome of {@link CombatService#deal(DamageRequest)}.
 *
 * @param amount   health actually removed (after shields, capped by remaining health)
 * @param absorbed amount absorbed by shields
 * @param raw      final computed damage before shields (what the target "took")
 * @param crit     critical hit
 * @param dodged   the target dodged; nothing was applied
 * @param killed   this hit brought the target to 0
 * @param outcome  why nothing (or something) happened
 */
public record DamageResult(DamageRequest request, double amount, double absorbed, double raw, boolean crit,
                           boolean dodged, boolean killed, Outcome outcome) {

    public enum Outcome {
        /** Damage applied (possibly fully absorbed). */
        APPLIED,
        /** Target dodged. */
        DODGED,
        /** PvP not allowed between these players here. */
        PVP_BLOCKED,
        /** Target dead, dying, invalid or protected (respawn protection). */
        INVALID_TARGET,
        /** An {@link gg.resona.combat.event.RpgDamageEvent} listener cancelled it. */
        CANCELLED
    }

    public static DamageResult none(DamageRequest r, Outcome o) {
        return new DamageResult(r, 0, 0, 0, false, o == Outcome.DODGED, false, o);
    }

    public boolean applied() {
        return outcome == Outcome.APPLIED;
    }
}
