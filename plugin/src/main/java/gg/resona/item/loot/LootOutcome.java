package gg.resona.item.loot;

import gg.resona.core.economy.Currency;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.Rarity;

/** Abstract roll result, materialized into {@link LootDrop}s by the item service. */
public sealed interface LootOutcome {

    record ItemOutcome(String itemId, int amount, int itemLevel, Rarity rarity) implements LootOutcome {
    }

    /** @param classFilter class the base must be usable by, or null for any */
    record GearOutcome(int itemLevel, double rarityBias, Rarity minRarity, String classFilter, ItemCategory category,
                       EquipSlot slot) implements LootOutcome {
    }

    record CurrencyOutcome(Currency currency, long amount) implements LootOutcome {
    }
}
