package gg.resona.economy.shop;

import java.util.List;
import java.util.Optional;

/**
 * A vendor ({@code content/shops/*.yml}). {@code buys}: whether the vendor buys items from players (and offers
 * buyback); {@code sellRate} multiplies the item sell value.
 */
public record ShopDef(String id, String name, String greeting, boolean buys, double sellRate, List<ShopCategory> categories) {

    /** Most tabs the shop frame has seats for (46, 47, 51). */
    public static final int MAX_CATEGORIES = 3;

    /** Index of a category id, or -1. */
    public int categoryIndex(String categoryId) {
        for (int i = 0; i < categories.size(); i++) if (categories.get(i).id().equals(categoryId)) return i;
        return -1;
    }

    public Optional<ShopEntry> entry(String entryId) {
        for (ShopCategory c : categories) for (ShopEntry e : c.entries()) if (e.id().equals(entryId)) return Optional.of(e);
        return Optional.empty();
    }
}
