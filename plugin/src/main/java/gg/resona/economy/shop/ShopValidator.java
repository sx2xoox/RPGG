package gg.resona.economy.shop;

import gg.resona.core.content.ContentIssues;
import gg.resona.core.economy.Currency;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;

import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Cross-references shop entries with item definitions and class ids after all content is loaded. */
public final class ShopValidator {

    private ShopValidator() {
    }

    public static void validate(Map<String, ShopDef> shops, ItemService items, Set<String> classIds, ContentIssues issues) {
        double maxRate = 0;
        for (ShopDef shop : shops.values()) if (shop.buys()) maxRate = Math.max(maxRate, shop.sellRate());
        for (ShopDef shop : shops.values()) {
            for (ShopCategory c : shop.categories()) {
                for (ShopEntry e : c.entries()) {
                    String where = "shops:" + shop.id() + "." + c.id() + "." + e.id();
                    ItemDef def = items.def(e.itemId()).orElse(null);
                    if (def == null) {
                        issues.error(where, "unknown item '" + e.itemId() + "'");
                        continue;
                    }
                    if (e.gear() && !def.isGear()) issues.error(where, "'gear' entry needs a gear item, '" + def.id() + "' is " + def.category().id());
                    if (!e.gear() && def.isGear()) issues.error(where, "gear item '" + def.id() + "' needs a 'gear: {level, rarity}' block");
                    if (!e.gear() && e.amount() > def.stackSize()) {
                        issues.error(where, "amount " + e.amount() + " exceeds the stack size " + def.stackSize());
                    }
                    if (e.gear() && e.gearLevel() != ShopEntry.PLAYER_LEVEL
                            && (e.gearLevel() < def.itemLevelMin() || e.gearLevel() > def.itemLevelMax())) {
                        issues.warn(where, "level " + e.gearLevel() + " is outside " + def.id() + " range "
                                + def.itemLevelMin() + ".." + def.itemLevelMax() + " (clamped)");
                    }
                    if (e.gear() && def.rarity() != null && def.rarity() != e.rarity()) {
                        issues.warn(where, def.id() + " has fixed rarity " + def.rarity().id() + "; entry rarity ignored");
                    }
                    if (def.category() == gg.resona.item.model.ItemCategory.QUEST) issues.error(where, "quest items cannot be sold by vendors");
                    if (maxRate > 0) arbitrage(shop, e, def, items, maxRate, where, issues);
                    for (String cl : e.requirement().classes()) {
                        if (!classIds.isEmpty() && !classIds.contains(cl)) issues.error(where, "unknown class '" + cl + "'");
                    }
                }
            }
        }
    }

    /**
     * A gold-only product must cost more than any vendor pays for it, or buying and selling it back prints gold. Gear
     * is checked at both ends of the item-level range it can be generated at.
     */
    private static void arbitrage(ShopDef shop, ShopEntry e, ItemDef def, ItemService items, double maxRate, String where,
                                  ContentIssues issues) {
        if (e.price().amounts().keySet().stream().anyMatch(c -> c != Currency.GOLD)) return;
        int[] levels = !e.gear() ? new int[]{1}
                : e.gearLevel() == ShopEntry.PLAYER_LEVEL ? new int[]{def.itemLevelMin(), def.itemLevelMax()}
                : new int[]{def.clampItemLevel(e.gearLevel())};
        for (int ilvl : levels) {
            long sell;
            if (e.gear()) {
                ItemStack sample = items.generate(def.id(), ilvl, e.rarity(), new Random(0));
                sell = items.sellValue(sample);
            } else {
                sell = def.sellValue() * (long) e.amount();
            }
            long paid = (long) Math.floor(sell * maxRate);
            long cost = e.unitPrice(ilvl).get(Currency.GOLD);
            if (sell > 0 && cost <= paid) {
                issues.error(where, "costs " + cost + " gold at item level " + ilvl + " but a vendor pays " + paid
                        + " for it (sell_rate " + maxRate + "): buying and selling back would make gold");
            }
        }
    }
}
