package gg.resona.item.loot;

import gg.resona.core.economy.Currency;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.Rarity;

/** One weighted option in a {@link LootPool}. */
public sealed interface LootEntry {

    double weight();

    LootCondition condition();

    /** A specific item. Gear definitions are generated at the context level (clamped to their range). */
    record ItemEntry(String itemId, int amountMin, int amountMax, Rarity rarity, double weight, LootCondition condition)
            implements LootEntry {
    }

    /**
     * Random gear base appropriate for the item level.
     *
     * @param classBias chance that the base is restricted to the looter's class (smart loot)
     */
    record GearEntry(int levelOffset, double rarityBias, Rarity minRarity, double classBias, ItemCategory category,
                     EquipSlot slot, double weight, LootCondition condition) implements LootEntry {
    }

    /** Currency amount = uniform(min, max) * (1 + levelScale * level). */
    record CurrencyEntry(Currency currency, long min, long max, double levelScale, double weight, LootCondition condition)
            implements LootEntry {
    }

    /** Rolls another table. */
    record TableEntry(String tableId, double weight, LootCondition condition) implements LootEntry {
    }

    /** Explicit empty result. */
    record NothingEntry(double weight, LootCondition condition) implements LootEntry {
    }
}
