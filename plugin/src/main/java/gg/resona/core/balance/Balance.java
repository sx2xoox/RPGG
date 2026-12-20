package gg.resona.core.balance;

/**
 * Every balance formula in one place. Mirrors {@code docs/BALANCE.md}; keep both in sync.
 * Pure functions only so they can be unit-tested and simulated.
 */
public final class Balance {
    private Balance() {
    }

    public static final int MAX_LEVEL = 100;
    public static final int STAT_POINTS_PER_LEVEL = 3;
    public static final int SKILL_POINTS_PER_LEVEL = 1;

    // ---------------------------------------------------------------- experience

    /** XP required to go from {@code level} to {@code level + 1}. */
    public static long xpToNext(int level) {
        if (level >= MAX_LEVEL) return paragonXpToNext(0);
        return (long) Math.floor(80 * Math.pow(level, 1.9) + 150 * level);
    }

    public static long paragonXpToNext(int paragon) {
        return (long) Math.floor(2_500_000 * Math.pow(1.012, paragon));
    }

    public static double rankXpMultiplier(MobRank rank) {
        return switch (rank) {
            case NORMAL -> 1;
            case ELITE -> 3;
            case CHAMPION -> 6;
            case BOSS -> 25;
            case WORLD_BOSS -> 60;
        };
    }

    public static long mobXp(int mobLevel, MobRank rank) {
        return (long) Math.floor((14 + 5 * Math.pow(mobLevel, 1.3)) * rankXpMultiplier(rank));
    }

    /** XP multiplier from level difference (mob - player). */
    public static double levelDiffXpFactor(int mobLevel, int playerLevel) {
        int d = mobLevel - playerLevel;
        if (d >= 0) return 1 + 0.05 * Math.min(d, 5);
        return Math.max(0, 1 + 0.1 * d);
    }

    // ---------------------------------------------------------------- player derived

    public static double baseMaxHealth(int level, double vitality, double flat, double percent) {
        return (200 + 18 * level + 12 * vitality + flat) * (1 + percent);
    }

    public static double baseMaxMana(int level, double intelligence, double spirit, double flat) {
        return 100 + 2 * level + 2 * intelligence + spirit + flat;
    }

    public static double manaRegen(double spirit, double flat) {
        return 2 + 0.05 * spirit + flat;
    }

    /** Crit chance cap (BALANCE.md). Per-hit bonuses (whip tip) may not push past it either. */
    public static final double CRIT_CHANCE_CAP = 0.75;

    public static double critChance(double dexterity, double flat) {
        return Math.min(CRIT_CHANCE_CAP, 0.05 + 0.0005 * dexterity + flat);
    }

    /**
     * Crit chance of one hit: the sheet value plus a per-hit bonus, the bonus capped at
     * {@link #CRIT_CHANCE_CAP} (a sheet already above the cap, e.g. from an admin stat, is kept).
     */
    public static double critChanceWithBonus(double sheet, double bonus) {
        if (!(bonus > 0)) return sheet;
        return Math.max(sheet, Math.min(CRIT_CHANCE_CAP, sheet + bonus));
    }

    public static double critDamage(double flat) {
        return 1.5 + flat;
    }

    public static double cooldownReduction(double spirit, double flat) {
        return Math.min(0.40, 0.0003 * spirit + flat);
    }

    /** Damage reduction fraction from armor against an attacker of the given level. */
    public static double armorReduction(double armor, int attackerLevel) {
        if (armor <= 0) return 0;
        return Math.min(0.75, armor / (armor + 50.0 * attackerLevel + 400.0));
    }

    /**
     * Elemental resistance reduction. Unlike armor, resistance has no base value from gear (suffixes
     * only, and affix tiers stop growing at item level 80), so the denominator grows more slowly past
     * level 25: {@code 30·min(L,25) + 10·max(0,L−25) + 200}. Identical to the old {@code 30·L + 200}
     * at level 25 and below. See docs/BALANCE.md (global curve pass).
     */
    public static double resistReduction(double resist, int attackerLevel) {
        if (resist <= 0) return 0;
        double denom = 30.0 * Math.min(attackerLevel, CURVE_BREAK_LEVEL)
                + 10.0 * Math.max(0, attackerLevel - CURVE_BREAK_LEVEL) + 200.0;
        return Math.min(0.75, resist / (resist + denom));
    }

    public static double mainStatMultiplier(double mainStat) {
        return 1 + mainStat * 0.004;
    }

    public static double levelDiffDamageFactor(int attackerLevel, int defenderLevel) {
        return Math.clamp(1 + 0.03 * (attackerLevel - defenderLevel), 0.5, 1.3);
    }

    // ---------------------------------------------------------------- items

    public static double rarityMultiplier(int rarityOrdinal) {
        return switch (rarityOrdinal) {
            case 0 -> 1.0;
            case 1 -> 1.08;
            case 2 -> 1.18;
            case 3 -> 1.30;
            case 4 -> 1.45;
            default -> 1.60;
        };
    }

    /** Average weapon damage at an item level before rarity. */
    public static double weaponDamage(int itemLevel) {
        return (8 + 3.0 * itemLevel) * Math.pow(1.022, itemLevel);
    }

    public static final double WEAPON_SPREAD = 0.12;

    /** Armor for one piece. slotFactor: helmet .18, chest .32, legs .26, boots .14. */
    public static double armorValue(int itemLevel, double slotFactor) {
        return (6 + 2.4 * itemLevel) * Math.pow(1.02, itemLevel) * slotFactor * 4;
    }

    public static double enhanceMultiplier(int enhance) {
        return 1 + 0.045 * enhance + 0.004 * enhance * enhance;
    }

    /** Success chance of going from {@code current} to {@code current+1}. */
    public static double enhanceSuccess(int current) {
        int target = current + 1;
        if (target <= 6) return 1.0;
        return switch (target) {
            case 7 -> 0.9;
            case 8 -> 0.8;
            case 9 -> 0.7;
            case 10 -> 0.6;
            case 11 -> 0.5;
            case 12 -> 0.4;
            case 13 -> 0.3;
            case 14 -> 0.2;
            case 15 -> 0.1;
            default -> 0.0;
        };
    }

    // ---------------------------------------------------------------- mobs

    public static double rankHealthMultiplier(MobRank rank) {
        return switch (rank) {
            case NORMAL -> 1;
            case ELITE -> 3.5;
            case CHAMPION -> 8;
            case BOSS -> 60;
            case WORLD_BOSS -> 600;
        };
    }

    public static double rankDamageMultiplier(MobRank rank) {
        return switch (rank) {
            case NORMAL -> 1;
            case ELITE -> 1.4;
            case CHAMPION -> 1.8;
            case BOSS -> 2.2;
            case WORLD_BOSS -> 3;
        };
    }

    /**
     * Level where mob growth (and the resistance denominator) bends. Up to here the original
     * exponentials apply unchanged, so the tuned early game (levels 1–25) is untouched; past it the
     * rates drop because player health and weapon damage grow mostly linearly/stepwise (affix tiers
     * cap at item level 80) and the old rates outran them: at level 100 a rare-geared character
     * needed 11–13 basic attacks per normal monster and survived 3–5 physical / 1–2 elemental hits,
     * against the docs/BALANCE.md targets of 3–6 and 12–25. Verified by {@code GlobalCurveBalanceTest}.
     */
    public static final int CURVE_BREAK_LEVEL = 25;

    public static double mobHealth(int level, MobRank rank, double hpMult) {
        double growth = Math.pow(1.045, Math.min(level, CURVE_BREAK_LEVEL))
                * Math.pow(1.035, Math.max(0, level - CURVE_BREAK_LEVEL));
        return hpMult * (40 + 22.0 * level) * growth * rankHealthMultiplier(rank);
    }

    public static double mobDamage(int level, MobRank rank, double dmgMult) {
        double growth = Math.pow(1.035, Math.min(level, CURVE_BREAK_LEVEL))
                * Math.pow(1.012, Math.max(0, level - CURVE_BREAK_LEVEL));
        return dmgMult * (6 + 2.2 * level) * growth * rankDamageMultiplier(rank);
    }

    public static double mobArmor(int level, double defMult) {
        return 8.0 * level * defMult;
    }

    public static double riftTierMultiplier(int tier) {
        return Math.pow(1.08, Math.max(0, tier - 1));
    }

    public enum MobRank { NORMAL, ELITE, CHAMPION, BOSS, WORLD_BOSS }
}
