package gg.resona.zone.logic;

import gg.resona.core.balance.Balance;

/**
 * Exploration XP. Content gives the reward for a player at the zone's minimum level; it scales with the player's
 * own level requirement ({@code xpToNext(player) / xpToNext(zoneMin)}, capped at 1) so running into a high zone at
 * level 1 does not hand out many levels, while an over-leveled player gets at most the listed amount.
 */
public final class DiscoveryReward {

    private DiscoveryReward() {
    }

    public static long xp(long base, int zoneMinLevel, int playerLevel) {
        if (base <= 0) return 0;
        if (zoneMinLevel <= 1) return base;
        int p = Math.clamp(playerLevel, 1, Balance.MAX_LEVEL - 1);
        int z = Math.clamp(zoneMinLevel, 1, Balance.MAX_LEVEL - 1);
        double f = Math.min(1.0, (double) Balance.xpToNext(p) / Balance.xpToNext(z));
        return Math.max(1, Math.round(base * f));
    }
}
