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

    /** Support score of one heal (health restored) or shield (damage absorbed): point for point like damage. */
    public static double healScore(double amount) {
        return Math.max(0, amount);
    }

    /**
     * Score for taking a hit from an event monster (tanks, taunts): half the damage taken, shield included. Half so
     * that standing in the middle and soaking is worth less than ending the fight, but a tank who holds the pack still
     * lands far above the bar.
     */
    public static double tankScore(double taken) {
        return Math.max(0, taken) * 0.5;
    }

    /** Score of one beneficial effect put on a fighting ally (at most once per ally every {@link #BUFF_GAP_MS}). */
    public static double buffScore(double avgMobHealth) {
        return Math.max(1, avgMobHealth * 0.05);
    }

    public static final long BUFF_GAP_MS = 8000;

    /** Strongest health multiplier a crowd can push onto capped waves. */
    public static final double MAX_HP_SCALE = 3.0;

    /** How many monsters of a wave actually spawn and how much tougher they are. */
    public record Wave(int count, double hpScale) {
    }

    /**
     * A wave that wants {@code desired} monsters when only {@code freeSlots} more fit under the event's cap: the cap
     * holds and the monsters that do spawn carry the missing health (up to {@link #MAX_HP_SCALE}), so a crowd of
     * thirty still meets a real fight instead of a few seconds of last hits.
     */
    public static Wave wave(int desired, int freeSlots) {
        if (desired <= 0 || freeSlots <= 0) return new Wave(0, 1);
        int n = Math.min(desired, freeSlots);
        double scale = n >= desired ? 1 : Math.min(MAX_HP_SCALE, desired / (double) n);
        return new Wave(n, scale);
    }
}
