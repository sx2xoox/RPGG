package gg.resona.adventure.logic;

/** Variant spawn limits (docs/modules/diversity_world.md §5). Pure. */
public final class VariantRules {

    private VariantRules() {
    }

    /**
     * @param aliveInGroup  variants of the same spawn group alive now
     * @param lastInGroup   last variant spawn of the group (ms, 0 = never)
     * @param cooldownMillis group cooldown
     */
    public static boolean allowed(int aliveInGroup, long lastInGroup, long cooldownMillis, long now) {
        if (aliveInGroup > 0) return false;
        return lastInGroup <= 0 || now - lastInGroup >= cooldownMillis;
    }

    /** True with probability {@code chance * multiplier}, capped at 1. */
    public static boolean roll(double chance, double multiplier, double roll01) {
        return roll01 < Math.min(1, Math.max(0, chance * multiplier));
    }
}
