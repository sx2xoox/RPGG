package gg.resona.item.roll;

import gg.resona.item.model.Rarity;

import java.util.random.RandomGenerator;

/** Rolls drop rarity from {@link ItemBalance#rarityWeights}. Pure. */
public final class RarityRoller {
    private RarityRoller() {
    }

    public static Rarity roll(double bias, double itemFind, Rarity min, Rarity max, int itemLevel, RandomGenerator rng) {
        double[] w = ItemBalance.rarityWeights(bias, itemFind, itemLevel);
        int lo = min == null ? 0 : min.ordinal();
        int hi = max == null ? Rarity.VALUES.length - 1 : max.ordinal();
        double total = 0;
        for (int i = lo; i <= hi; i++) total += w[i];
        if (total <= 0) return Rarity.VALUES[Math.min(lo, hi)];
        double r = rng.nextDouble() * total;
        for (int i = lo; i <= hi; i++) {
            r -= w[i];
            if (r < 0) return Rarity.VALUES[i];
        }
        for (int i = hi; i >= lo; i--) {
            if (w[i] > 0) return Rarity.VALUES[i];
        }
        return Rarity.VALUES[lo];
    }
}
