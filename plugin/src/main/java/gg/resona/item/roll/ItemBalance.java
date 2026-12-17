package gg.resona.item.roll;

import gg.resona.core.balance.Balance;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.stat.Stat;

/**
 * Item-specific balance on top of {@link Balance}. Mirrors the "Rolling" section of docs/modules/item.md.
 * Pure functions only.
 */
public final class ItemBalance {
    private ItemBalance() {
    }

    public static final int MAX_ENHANCE = 15;
    public static final int MAX_SOCKETS = 3;
    /** Per-instance base roll applied to weapon damage and armor (uniform). */
    public static final double BASE_ROLL_MIN = 0.96;
    public static final double BASE_ROLL_MAX = 1.04;
    /** Item find above this value no longer improves rarity odds (+250%). */
    public static final double ITEM_FIND_CAP = 2.5;
    /** Mythic items only drop from item level 60 upward. */
    public static final int MYTHIC_MIN_ITEM_LEVEL = 60;

    /** Relative tier weights by distance from the highest tier available at the item level. */
    private static final double[] TIER_WEIGHTS_FROM_TOP = {50, 30, 15, 4, 1};

    /** Base rarity weights (per mille): common .. mythic. */
    private static final double[] RARITY_WEIGHTS = {600, 280, 90, 25, 4.5, 0.5};

    /** Average weapon damage of an instance. */
    public static double weaponAverage(int itemLevel, Rarity rarity, double baseRoll) {
        return Balance.weaponDamage(itemLevel) * rarity.statMultiplier() * baseRoll;
    }

    public static double weaponMin(int itemLevel, Rarity rarity, double baseRoll) {
        return round1(weaponAverage(itemLevel, rarity, baseRoll) * (1 - Balance.WEAPON_SPREAD));
    }

    public static double weaponMax(int itemLevel, Rarity rarity, double baseRoll) {
        return round1(weaponAverage(itemLevel, rarity, baseRoll) * (1 + Balance.WEAPON_SPREAD));
    }

    public static double armor(int itemLevel, EquipSlot slot, Rarity rarity, double baseRoll) {
        if (slot == null || !slot.isArmor()) return 0;
        return round1(Balance.armorValue(itemLevel, slot.armorFactor()) * rarity.statMultiplier() * baseRoll);
    }

    /** Base value after enhancement. */
    public static double enhanced(double base, int enhance) {
        return base * Balance.enhanceMultiplier(Math.clamp(enhance, 0, MAX_ENHANCE));
    }

    /** Affix value multiplier for ascended item levels (101..150). */
    public static double ascendedScale(int itemLevel) {
        return itemLevel > 100 ? 1 + 0.008 * (itemLevel - 100) : 1;
    }

    /** Weight of a tier that is {@code distanceFromTop} below the highest available tier. */
    public static double tierWeight(int distanceFromTop, Rarity rarity) {
        if (distanceFromTop < 0 || distanceFromTop >= TIER_WEIGHTS_FROM_TOP.length) return 0;
        double w = TIER_WEIGHTS_FROM_TOP[distanceFromTop];
        if (distanceFromTop == 0) w *= 1 + 0.1 * rarity.ordinal();
        return w;
    }

    /**
     * Rarity weights for a drop. {@code bias} raises every rarity above common by (1 + bias)^ordinal;
     * item find multiplies rare and above by (1 + min(itemFind, cap)).
     */
    public static double[] rarityWeights(double bias, double itemFind, int itemLevel) {
        double b = Math.max(0, bias);
        double find = 1 + Math.clamp(itemFind, 0, ITEM_FIND_CAP);
        double[] w = new double[RARITY_WEIGHTS.length];
        for (int i = 0; i < w.length; i++) {
            w[i] = RARITY_WEIGHTS[i] * Math.pow(1 + b, i);
            if (i >= Rarity.RARE.ordinal()) w[i] *= find;
        }
        if (itemLevel < MYTHIC_MIN_ITEM_LEVEL) w[Rarity.MYTHIC.ordinal()] = 0;
        return w;
    }

    /** Socket count distribution: chance of one more socket per step, by rarity. */
    public static int rollSockets(Rarity rarity, int maxSockets, java.util.random.RandomGenerator rng) {
        int guaranteed = switch (rarity) {
            case LEGENDARY -> 1;
            case MYTHIC -> 2;
            default -> 0;
        };
        double chance = switch (rarity) {
            case COMMON -> 0.0;
            case UNCOMMON -> 0.10;
            case RARE -> 0.25;
            case EPIC -> 0.40;
            case LEGENDARY -> 0.45;
            case MYTHIC -> 0.50;
        };
        int n = guaranteed;
        while (n < maxSockets && rng.nextDouble() < chance) n++;
        return Math.min(n, maxSockets);
    }

    /** Unit sell price of an instance. */
    public static long sellValue(ItemDef def, int itemLevel, Rarity rarity) {
        if (def.sellValue() <= 0) return 0;
        if (!def.isGear()) return def.sellValue();
        return Math.round(def.sellValue() * (1 + 0.06 * itemLevel) * (1 + 0.5 * rarity.ordinal()));
    }

    /** Rounds an affix value to the precision shown in tooltips. */
    public static double roundStat(Stat stat, double value) {
        return switch (stat.format()) {
            case FLAT -> Math.round(value);
            case DECIMAL -> Math.round(value * 10) / 10.0;
            case PERCENT -> Math.round(value * 1000) / 1000.0;
        };
    }

    public static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
