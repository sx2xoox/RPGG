package gg.resona.combat.engine;

import gg.resona.core.balance.Balance;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * How much life steal may give back in a second. Damage grows with monster health, many times faster than a character's own, so a
 * share of the damage alone fills the bar with every hit at high level. The stat therefore bounds itself: 5% life steal gives back
 * at most 5% of max health a second, up to {@link Balance#LIFE_STEAL_PER_SECOND}. Unused budget keeps for one second and no longer.
 */
final class LifeStealBudget {

    private record Left(double amount, long at) {
    }

    private final Map<Object, Left> left = new WeakHashMap<>();

    /** The part of {@code wanted} the budget still allows; it is spent. */
    double take(Object who, double wanted, double perSecond, long nowMs) {
        if (wanted <= 0 || perSecond <= 0) return 0;
        Left before = left.get(who);
        double have = before == null ? perSecond : Math.min(perSecond, before.amount() + perSecond * Math.max(0, nowMs - before.at()) / 1000.0);
        double got = Math.min(wanted, have);
        left.put(who, new Left(have - got, nowMs));
        return got;
    }

    static double perSecond(double lifeSteal, double maxHealth) {
        return Math.min(lifeSteal, Balance.LIFE_STEAL_PER_SECOND) * maxHealth;
    }
}
