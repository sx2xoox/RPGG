package gg.resona.clazz.talent;

/**
 * Situational requirement of a talent effect, checked per hit. Zero / null fields are unset; every set
 * field must hold.
 *
 * @param targetStatus       the target has this status effect
 * @param targetStacks       ... with at least this many stacks (with {@code targetStatus})
 * @param targetMissing      the target does not have this status effect
 * @param targetHealthBelow  target health fraction is below this (0..1)
 * @param targetHealthAbove  target health fraction is above this (0..1)
 * @param targetElite        the target is an elite or stronger
 * @param markedBy           the attacker hit the target with this skill within {@code markSeconds}
 * @param minDistance        attacker–target distance at least this (blocks)
 * @param maxDistance        attacker–target distance at most this (blocks)
 * @param selfStatus         the attacker (or, for damage taken, the victim player) has this status effect
 * @param selfHealthBelow    own health fraction below this
 * @param selfHealthAbove    own health fraction above this
 * @param bladesWithin       with twin daggers in hand, a target this close satisfies {@code minDistance} instead
 */
public record Condition(String targetStatus, int targetStacks, String targetMissing, double targetHealthBelow,
                        double targetHealthAbove, boolean targetElite, String markedBy, double markSeconds,
                        double minDistance, double maxDistance, String selfStatus, double selfHealthBelow,
                        double selfHealthAbove, double bladesWithin) {

    public Condition(String targetStatus, int targetStacks, String targetMissing, double targetHealthBelow,
                     double targetHealthAbove, boolean targetElite, String markedBy, double markSeconds,
                     double minDistance, double maxDistance, String selfStatus, double selfHealthBelow, double selfHealthAbove) {
        this(targetStatus, targetStacks, targetMissing, targetHealthBelow, targetHealthAbove, targetElite, markedBy, markSeconds,
                minDistance, maxDistance, selfStatus, selfHealthBelow, selfHealthAbove, 0);
    }

    public static final Condition ALWAYS = new Condition(null, 0, null, 0, 0, false, null, 0, 0, 0, null, 0, 0);

    public boolean always() {
        return equals(ALWAYS);
    }

    /** What a condition can ask about a hit. Implemented by the live combat hook and the balance simulator. */
    public interface View {
        int targetStacks(String status);

        double targetHealthFraction();

        boolean targetElite();

        boolean marked(String skill, double seconds);

        double distance();

        /** The attacker fights with twin daggers. */
        default boolean blades() {
            return false;
        }

        boolean selfHas(String status);

        double selfHealthFraction();
    }

    public boolean test(View v) {
        if (targetStatus != null && v.targetStacks(targetStatus) < Math.max(1, targetStacks)) return false;
        if (targetMissing != null && v.targetStacks(targetMissing) > 0) return false;
        if (targetHealthBelow > 0 && !(v.targetHealthFraction() < targetHealthBelow)) return false;
        if (targetHealthAbove > 0 && !(v.targetHealthFraction() > targetHealthAbove)) return false;
        if (targetElite && !v.targetElite()) return false;
        if (markedBy != null && !v.marked(markedBy, markSeconds)) return false;
        if (minDistance > 0 && !(v.distance() >= minDistance)
                && !(bladesWithin > 0 && v.blades() && v.distance() <= bladesWithin)) return false;
        if (maxDistance > 0 && !(v.distance() <= maxDistance)) return false;
        if (selfStatus != null && !v.selfHas(selfStatus)) return false;
        if (selfHealthBelow > 0 && !(v.selfHealthFraction() < selfHealthBelow)) return false;
        if (selfHealthAbove > 0 && !(v.selfHealthFraction() > selfHealthAbove)) return false;
        return true;
    }
}
