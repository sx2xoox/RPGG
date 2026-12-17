package gg.resona.economy.shop;

import gg.resona.core.content.ContentIssues;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;

import java.util.Map;
import java.util.Set;

/** Cross-references shop entries with item definitions and class ids after all content is loaded. */
public final class ShopValidator {

    private ShopValidator() {
    }

    public static void validate(Map<String, ShopDef> shops, ItemService items, Set<String> classIds, ContentIssues issues) {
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
                    for (String cl : e.requirement().classes()) {
                        if (!classIds.isEmpty() && !classIds.contains(cl)) issues.error(where, "unknown class '" + cl + "'");
                    }
                }
            }
        }
    }
}
