package gg.resona.adventure.logic;

import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;

/** Event reward formulas (docs/modules/diversity_world.md §2.4). Pure. */
public final class RewardMath {

    private RewardMath() {
    }

    /** Contribution factor: half a reward near zero share (60% at the 10% floor), full from half the top score. */
    public static double factor(double share) {
        if (!(share > 0)) return 0;
        return 0.5 + 0.5 * Math.min(1, share / 0.5);
    }

    /**
     * @param kills      reward size in normal mobs of the event level
     * @param firstToday first success of this event type today (doubles the XP)
     * @param success    failed events pay {@code failShare} of the XP
     */
    public static long xp(int eventLevel, int playerLevel, double kills, double factor, boolean firstToday,
                          boolean success, double failShare) {
        double base = Balance.mobXp(Math.max(1, eventLevel), MobRank.NORMAL) * Math.max(0, kills) * factor
                * Balance.levelDiffXpFactor(eventLevel, playerLevel);
        if (!success) base *= failShare;
        else if (firstToday) base *= 2;
        return Math.max(0, Math.round(base));
    }

    public static long gold(int min, int max, double factor, double roll01) {
        if (max <= 0) return 0;
        int lo = Math.max(0, Math.min(min, max));
        double v = lo + (max - lo) * Math.clamp(roll01, 0, 1);
        return Math.round(v * factor);
    }

    /** Score worth of one harvested shard: a share of an average event mob's health. */
    public static double harvestScore(double avgMobHealth) {
        return Math.max(1, avgMobHealth * 0.6);
    }

    /** Score per second spent near the escorted cart. */
    public static double escortScore(double avgMobHealth) {
        return Math.max(0.1, avgMobHealth * 0.02);
    }
}
