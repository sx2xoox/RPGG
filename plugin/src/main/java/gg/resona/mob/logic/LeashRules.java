package gg.resona.mob.logic;

/**
 * When a mob gives up the fight and returns home (pure). The old rules evaded the instant a fighting mob crossed
 * its leash, the instant it lost its target while damaged, and after 8 s without dealing damage whenever a single
 * path check failed — so normal kiting fights, caravan ambushes spawned past their fixed home anchor, and mobs
 * momentarily stuck on terrain all turned invulnerable and walked away mid-fight. These rules instead keep a mob
 * fighting while combat is actually being exchanged, give target loss a grace period, demand sustained evidence
 * for the anti-cheese reset, and let event mobs opt out of leashing entirely ({@code leash <= 0}).
 */
public final class LeashRules {
    private LeashRules() {
    }

    /** Damage dealt or taken within this window counts as an active fight (10 s). */
    public static final long COMBAT_MEMORY_TICKS = 200;
    /** After losing its target a mob waits this long (vulnerable, re-aggroable) before returning (5 s). */
    public static final long TARGET_LOST_GRACE_TICKS = 100;
    /** A boss outside its arena gets this long to be pulled back in before it resets (5 s). */
    public static final long BOSS_ARENA_GRACE_TICKS = 100;
    /** Even past the hard leash, the breach must persist this long (knockback alone never resets a fight). */
    public static final long HARD_BREACH_GRACE_TICKS = 40;
    /** Hard leash = soft leash + this: an actively fought mob is only reset when dragged truly far away. */
    public static final double HARD_LEASH_EXTRA = 48;
    /** Anti-cheese: no damage dealt for this long before an unreachable target can reset the mob (15 s). */
    public static final long UNREACHABLE_NO_DEALT_TICKS = 300;
    /** Anti-cheese: path checks must keep failing across this span (8 s), not just once. */
    public static final long UNREACHABLE_FAIL_SPAN_TICKS = 160;
    /** Anti-cheese: the target must have stayed roughly put (a pillar camper), not be kiting. */
    public static final double UNREACHABLE_TARGET_MOVED_MAX = 4;
    /** Anti-cheese: the mob must not be closing the distance meanwhile. */
    public static final double UNREACHABLE_CLOSED_MIN = 3;

    public enum Verdict {FIGHT, EVADE}

    /** Whether damage was dealt or taken recently enough that the fight is still live. */
    public static boolean combatActive(long sinceHurt, long sinceDealt) {
        return sinceHurt < COMBAT_MEMORY_TICKS || sinceDealt < COMBAT_MEMORY_TICKS;
    }

    public static double hardLeash(double leash) {
        return leash + HARD_LEASH_EXTRA;
    }

    /**
     * Leash verdict for a mob that currently has a target.
     *
     * @param distHome    horizontal distance from the home anchor
     * @param leash       soft leash (bosses: arena radius + 4); {@code <= 0} means leashless (moving events)
     * @param boss        bosses keep their arena leash even mid-fight, but with a grace period to return
     * @param sinceCombat ticks since damage was last dealt or taken
     * @param breachTicks ticks the mob has continuously spent beyond {@code leash}
     */
    public static Verdict leashVerdict(double distHome, double leash, boolean boss, long sinceCombat, long breachTicks) {
        if (leash <= 0 || distHome <= leash) return Verdict.FIGHT;
        if (boss) return breachTicks >= BOSS_ARENA_GRACE_TICKS ? Verdict.EVADE : Verdict.FIGHT;
        if (sinceCombat < COMBAT_MEMORY_TICKS) {
            // A live fight is never interrupted by the soft leash: kiting backwards across it is normal play.
            boolean hard = distHome > hardLeash(leash) && breachTicks >= HARD_BREACH_GRACE_TICKS;
            return hard ? Verdict.EVADE : Verdict.FIGHT;
        }
        // Chasing without exchanging damage for a while, already past the leash: give up and go home.
        return Verdict.EVADE;
    }

    /**
     * Whether losing the target should now turn into a return home. Until the grace expires the mob stays put,
     * vulnerable and ready to re-aggro; a hit during the grace restarts the wait.
     *
     * @param sinceLost  ticks since the target was lost
     * @param sinceHurt  ticks since the mob last took damage
     * @param distHome   horizontal distance from the home anchor
     * @param damaged    health below full
     * @param hasSummons live summons to clean up via a reset
     * @param leashless  event mobs never return; they simply disengage where they stand
     */
    public static boolean targetLostEvade(long sinceLost, long sinceHurt, double distHome, boolean damaged,
                                          boolean hasSummons, boolean leashless) {
        if (leashless) return false;
        if (sinceLost < TARGET_LOST_GRACE_TICKS || sinceHurt < TARGET_LOST_GRACE_TICKS) return false;
        return distHome > 3 || damaged || hasSummons;
    }

    /** Whether the target-loss grace has fully expired (the mob may now disengage or return). */
    public static boolean targetLostGraceExpired(long sinceLost, long sinceHurt) {
        return sinceLost >= TARGET_LOST_GRACE_TICKS && sinceHurt >= TARGET_LOST_GRACE_TICKS;
    }

    /**
     * Anti-pillar/cheese reset: only when the mob has dealt no damage for a long while, pathfinding has failed
     * continuously across a long span, the target stayed put and the mob is not getting any closer. A kiting
     * player, a mob working its way around terrain, or a single bad path check never triggers this.
     */
    public static boolean unreachableEvade(long sinceDealt, long failSpanTicks, double targetMoved,
                                           double closedDistance, boolean leashless) {
        if (leashless) return false;
        return sinceDealt >= UNREACHABLE_NO_DEALT_TICKS
                && failSpanTicks >= UNREACHABLE_FAIL_SPAN_TICKS
                && targetMoved < UNREACHABLE_TARGET_MOVED_MAX
                && closedDistance < UNREACHABLE_CLOSED_MIN;
    }

    /** Only a resetting boss is invulnerable; a normal mob walking home can be hit (and turns back to fight). */
    public static boolean evadeInvulnerable(boolean boss) {
        return evadeInvulnerable(boss, false);
    }

    /**
     * Leashless event mobs (caravan ambushes) are never evade-invulnerable, even if the mob def is a boss:
     * they never return home, so a stray evading flag must not make them unhittable mid-escort.
     */
    public static boolean evadeInvulnerable(boolean boss, boolean leashless) {
        return boss && !leashless;
    }

    /** Hitting (or taunting) a returning normal mob cancels the return and re-anchors it where it stands. */
    public static boolean hitCancelsEvade(boolean boss) {
        return hitCancelsEvade(boss, false);
    }

    /** A leashless mob that somehow entered evade is always pulled back by a hit, boss def or not. */
    public static boolean hitCancelsEvade(boolean boss, boolean leashless) {
        return leashless || !boss;
    }
}
