package gg.resona.mob.logic;

import gg.resona.combat.CombatStats;
import gg.resona.combat.Element;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;

import java.util.Map;

/**
 * Builds mob stat sheets from {@code docs/BALANCE.md}: {@link CombatStats#mobSheet} for health, weapon damage, armor
 * and resistances, then the definition's per-element resistance multipliers and runtime multipliers
 * (rift tier scaling, world boss participant scaling, split copies).
 */
public final class MobStats {
    private MobStats() {
    }

    /**
     * @param hpScale  extra health multiplier (spawn options, split copies, world boss scaling)
     * @param dmgScale extra damage multiplier (spawn options)
     */
    public static StatSheet build(int level, MobRank rank, double hpMult, double damageMult, double defenseMult,
                                  Map<Element, Double> resist, double hpScale, double dmgScale) {
        StatSheet s = CombatStats.mobSheet(level, rank, hpMult * hpScale, damageMult * dmgScale, defenseMult);
        for (Map.Entry<Element, Double> e : resist.entrySet()) {
            Stat stat = e.getKey().defenseStat();
            s.set(stat, s.get(stat) * Math.max(0, e.getValue()));
        }
        return s;
    }

    /** Average weapon roll of a sheet (used for display and ability previews). */
    public static double averageDamage(StatSheet s) {
        return (s.get(Stat.WEAPON_DAMAGE_MIN) + s.get(Stat.WEAPON_DAMAGE_MAX)) / 2.0;
    }
}
