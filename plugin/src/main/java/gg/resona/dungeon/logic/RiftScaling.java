package gg.resona.dungeon.logic;

import gg.resona.core.balance.Balance;

/** Numbers of a rift tier. Pure. */
public final class RiftScaling {

    private RiftScaling() {
    }

    /** Health multiplier of rift enemies: tier compounding, party size and modifiers. */
    public static double health(int tier, int partySize, double perMember, double modifier) {
        return Balance.riftTierMultiplier(Math.max(1, tier)) * party(partySize, perMember) * modifier;
    }

    /** Guardian health: the regular multiplier plus an extra share per additional member. */
    public static double bossHealth(int tier, int partySize, double perMember, double bossPerMember, double modifier) {
        return health(tier, partySize, perMember, modifier) * party(partySize, bossPerMember);
    }

    public static double damage(int tier, double modifier) {
        return Balance.riftTierMultiplier(Math.max(1, tier)) * modifier;
    }

    private static double party(int size, double perMember) {
        return 1 + Math.max(0, perMember) * Math.max(0, Math.clamp(size, 1, 5) - 1);
    }

    /** Mob level: the highest member level, clamped to the player range. */
    public static int mobLevel(int highestMemberLevel) {
        return Math.clamp(highestMemberLevel, 1, Balance.MAX_LEVEL);
    }

    /**
     * Item level of rift rewards. Below the cap the tier adds up to 5 levels (one per three tiers). At level 100,
     * tiers above {@code ascendThreshold} grant ascended gear: 100 + 2 per tier past the threshold, up to {@code max}.
     */
    public static int rewardItemLevel(int level, int tier, int ascendThreshold, int max) {
        int t = Math.max(1, tier);
        if (level >= Balance.MAX_LEVEL && t > ascendThreshold) return Math.min(max, Balance.MAX_LEVEL + (t - ascendThreshold) * 2);
        return Math.min(Balance.MAX_LEVEL, Math.max(1, level) + Math.min(5, (t - 1) / 3));
    }

    /**
     * Extra item find of rift loot (rarer drops at higher tiers, GDD §11): +3% per tier above the first, at most +75%.
     * Added to the looter's own item find; the item module caps the total.
     */
    public static double itemFindBonus(int tier) {
        return Math.min(0.75, 0.03 * (Math.max(1, tier) - 1));
    }

    /** Time limit: a base plus a share per fighting room. */
    public static int timeLimitSeconds(int base, int perRoom, int fightRooms) {
        return Math.max(60, base + perRoom * Math.max(0, fightRooms));
    }

    /** Rift crystals for a clear: base + per tier, halved (rounded down, at least 1) on overtime. */
    public static long crystals(int tier, long base, double perTier, boolean timed) {
        long v = base + Math.round(perTier * (Math.max(1, tier) - 1));
        return timed ? v : Math.max(1, v / 2);
    }

    public static long shards(int tier, long base, double perTier, boolean timed) {
        long v = base + Math.round(perTier * (Math.max(1, tier) - 1));
        return timed ? v : v / 2;
    }

    /** Remaining fraction of the limit (0 when over). */
    public static double remaining(long elapsedMillis, long limitMillis) {
        if (limitMillis <= 0) return 0;
        return Math.clamp((limitMillis - elapsedMillis) / (double) limitMillis, 0.0, 1.0);
    }
}
