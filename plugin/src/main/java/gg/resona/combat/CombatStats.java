package gg.resona.combat;

import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;

/** Helpers for building non-player stat sheets from {@code docs/BALANCE.md} mob formulas. */
public final class CombatStats {
    private CombatStats() {
    }

    /** Spread of mob weapon rolls around the formula average. */
    public static final double MOB_DAMAGE_SPREAD = 0.10;

    /**
     * Standard mob sheet: MAX_HEALTH, WEAPON_DAMAGE_MIN/MAX, ARMOR and every element resistance as high as
     * it takes to stop the same share as the armor, so no element is better than another by itself. Multipliers are the per-definition {@code hp/damage/defense} factors.
     */
    public static StatSheet mobSheet(int level, MobRank rank, double hpMult, double dmgMult, double defMult) {
        int lvl = Math.max(1, level);
        StatSheet s = new StatSheet();
        double dmg = Balance.mobDamage(lvl, rank, dmgMult);
        s.set(Stat.MAX_HEALTH, Balance.mobHealth(lvl, rank, hpMult));
        s.set(Stat.WEAPON_DAMAGE_MIN, dmg * (1 - MOB_DAMAGE_SPREAD));
        s.set(Stat.WEAPON_DAMAGE_MAX, dmg * (1 + MOB_DAMAGE_SPREAD));
        double armor = Balance.mobArmor(lvl, defMult);
        s.set(Stat.ARMOR, armor);
        for (Element e : Element.values()) {
            if (e.isMagic()) s.set(e.defenseStat(), Balance.resistMatching(armor, lvl));
        }
        s.set(Stat.CRIT_DAMAGE, 1.5);
        return s;
    }
}
