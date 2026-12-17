package gg.resona.economy.market;

import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.Rarity;

import java.util.Set;
import java.util.UUID;

/**
 * An active market listing as held in memory. {@code item} is the serialized stack; the category, slot, classes and
 * name come from the item definition when the listing is indexed and drive the filters.
 */
public record Listing(long id, UUID seller, long sellerChar, String sellerName, byte[] item, String defId, Rarity rarity,
                      int itemLevel, int requiredLevel, int amount, long price, long fee, long createdAt, long expiresAt,
                      ItemCategory category, EquipSlot slot, Set<String> classes, String name) {

    public long unitPrice() {
        return MarketMath.unitPrice(price, amount);
    }

    public boolean gear() {
        return category != null && category.isGear();
    }

    /** Price history key: per definition, per rarity for gear. */
    public String historyKey() {
        return PriceHistory.key(defId, gear() && rarity != null ? rarity.id() : null);
    }
}
