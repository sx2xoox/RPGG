package gg.resona.item.loot;

import gg.resona.core.economy.Currency;
import org.bukkit.inventory.ItemStack;

/** Materialized loot: an item stack or a currency amount. */
public sealed interface LootDrop {

    record ItemDrop(ItemStack stack) implements LootDrop {
    }

    record CurrencyDrop(Currency currency, long amount) implements LootDrop {
    }
}
