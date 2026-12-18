package gg.resona.dungeon.logic;

/**
 * Keystone (열쇠돌) progression. A character's keystone is the highest tier they may open; it starts at 1.
 * <ul>
 *   <li>The opener picks any tier from 1 to their keystone.</li>
 *   <li>A clear within the time limit raises every eligible member to {@code max(own, min(cap, tier + upgrade))};
 *       the upgrade is +3 / +2 / +1 for at least 40% / 20% / any time left.</li>
 *   <li>An overtime clear still completes but lowers the opener's keystone by one when the run was at (or above)
 *       their keystone. Members other than the opener keep theirs, so carrying a friend never costs them.</li>
 * </ul>
 */
public final class KeystoneRules {

    public static final int MIN = 1;

    private KeystoneRules() {
    }

    public static boolean selectable(int tier, int keystone, int cap) {
        return tier >= MIN && tier <= Math.min(Math.max(MIN, keystone), cap);
    }

    /** Upgrade steps for a timed clear by the fraction of the limit still left (0..1). */
    public static int upgrade(double remainingFraction) {
        if (remainingFraction >= 0.4) return 3;
        if (remainingFraction >= 0.2) return 2;
        return 1;
    }

    public static int afterTimed(int keystone, int tier, int upgrade, int cap) {
        return Math.max(Math.max(MIN, keystone), Math.min(cap, tier + Math.max(1, upgrade)));
    }

    public static int afterOvertime(int keystone, int tier, boolean opener) {
        int k = Math.max(MIN, keystone);
        if (!opener || tier < k) return k;
        return Math.max(MIN, k - 1);
    }
}
