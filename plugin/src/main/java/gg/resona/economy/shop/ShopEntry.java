package gg.resona.economy.shop;

import gg.resona.item.model.Rarity;

/**
 * One product. A stackable entry sells {@code amount} of {@code itemId} per purchase; a gear entry generates a new
 * instance of {@code itemId} at {@code gearLevel} ({@link #PLAYER_LEVEL} = buyer's level clamped to the definition's
 * item-level range) and {@code rarity} on every purchase.
 *
 * @param price         price per purchase unit
 * @param pricePerLevel extra price per item level (gear only)
 * @param limit         per-character purchase limit (null = unlimited)
 */
public record ShopEntry(String id, String itemId, boolean gear, int amount, int gearLevel, Rarity rarity, Price price,
                        Price pricePerLevel, StockLimit limit, Requirement requirement) {

    public static final int PLAYER_LEVEL = -1;

    /** Price of one purchase unit for an item level (gear) — stackables ignore {@code itemLevel}. */
    public Price unitPrice(int itemLevel) {
        if (!gear || pricePerLevel.isFree()) return price;
        return price.plus(pricePerLevel.times(Math.max(1, itemLevel)));
    }

    /** Key of the purchase counter ({@code <shop>/<entry>}). */
    public String counterKey(String shopId) {
        return shopId + "/" + id;
    }
}
