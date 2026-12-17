package gg.resona.item.model;

import gg.resona.stat.Stat;

import java.util.List;
import java.util.Map;

/**
 * Content definition of an affix ({@code content/affixes/*.yml}).
 *
 * <p>{@code weights} keys may be a weapon type, armor type, slot or category id, or {@code any}.
 * The most specific key present wins (weapon/armor type, then slot, then category, then any);
 * a weight of 0 excludes the affix for that item. Affixes sharing a {@code group} never appear
 * together on one item (default group = stat id).
 */
public record AffixDef(String id, AffixKind kind, Stat stat, String name, Map<String, Double> weights,
                       List<AffixTier> tiers, String group) {

    public double weightFor(ItemDef item) {
        if (item.weaponType() != null) {
            Double w = weights.get(item.weaponType().id());
            if (w != null) return w;
        }
        if (item.armorType() != null) {
            Double w = weights.get(item.armorType().id());
            if (w != null) return w;
        }
        if (item.slot() != null) {
            Double w = weights.get(item.slot().id());
            if (w != null) return w;
        }
        Double w = weights.get(item.category().id());
        if (w != null) return w;
        return weights.getOrDefault("any", 0.0);
    }

    /** Highest tier available at the item level, or null if none is. Tiers are sorted ascending. */
    public AffixTier highestTier(int itemLevel) {
        AffixTier best = null;
        for (AffixTier t : tiers) {
            if (t.minItemLevel() <= itemLevel) best = t;
        }
        return best;
    }

    public AffixTier tier(int tier) {
        for (AffixTier t : tiers) {
            if (t.tier() == tier) return t;
        }
        return null;
    }

    public boolean availableAt(int itemLevel) {
        return !tiers.isEmpty() && tiers.getFirst().minItemLevel() <= itemLevel;
    }
}
