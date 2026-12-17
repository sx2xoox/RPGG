package gg.resona.item.loot;

import java.util.List;

/**
 * A pool rolls {@code rolls} times (uniform in [min, max]) if its chance passes and its condition holds.
 * Each roll picks one entry by weight among the entries whose condition holds.
 */
public record LootPool(int rollsMin, int rollsMax, double chance, LootCondition condition, List<LootEntry> entries) {
}
