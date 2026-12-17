package gg.resona.item.forge;

import gg.resona.item.model.Rarity;

import java.util.List;

/**
 * Salvage yield of one rarity ({@code content/salvage/*.yml}).
 *
 * @param shards    base shards per item; total {@code floor(shards × (1 + ilvlScale·ilvl))} plus the enhancement refund
 * @param extras    independent chance rolls for materials, each limited to an item-level range
 */
public record SalvageRule(String id, Rarity rarity, double shards, double ilvlScale, List<Extra> extras) {

    /** One material roll: {@code chance} per salvaged item for {@code [min, max]} of {@code item}. */
    public record Extra(String item, double chance, int min, int max, int minItemLevel, int maxItemLevel) {
        public boolean appliesTo(int itemLevel) {
            return itemLevel >= minItemLevel && itemLevel <= maxItemLevel;
        }
    }
}
