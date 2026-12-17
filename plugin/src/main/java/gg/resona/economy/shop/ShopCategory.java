package gg.resona.economy.shop;

import java.util.List;

/** A tab of a shop: name (MiniMessage), icon item model and its products in display order. */
public record ShopCategory(String id, String name, String icon, List<ShopEntry> entries) {
}
