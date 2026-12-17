package gg.resona.item.loot;

import java.util.List;

/** Loot table ({@code content/loot_tables/*.yml}). */
public record LootTable(String id, List<LootPool> pools) {
}
