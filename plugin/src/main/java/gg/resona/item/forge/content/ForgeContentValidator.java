package gg.resona.item.forge.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.item.forge.ForgeCatalog;
import gg.resona.item.forge.GemFamily;
import gg.resona.item.forge.SalvageRule;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Cross-reference checks between gems, salvage rules and the item definitions the forge uses. */
public final class ForgeContentValidator {
    private ForgeContentValidator() {
    }

    public static void validate(Map<String, ItemDef> items, Map<String, GemFamily> gems, Map<String, SalvageRule> salvage,
                                int maxCombineRanks, ContentIssues issues) {
        validateGems(items, gems, maxCombineRanks, issues);
        validateSalvage(items, salvage, issues);
        validateRoles(items, issues);
    }

    private static void validateGems(Map<String, ItemDef> items, Map<String, GemFamily> gems, int maxCombineRanks,
                                     ContentIssues issues) {
        Map<String, String> owner = new HashMap<>();
        for (GemFamily f : gems.values()) {
            String where = "gems:" + f.id();
            if (f.maxRank() > maxCombineRanks + 1) {
                issues.error(where, "family has " + f.maxRank() + " ranks but forge.gems.combine-gold covers only " + maxCombineRanks);
            }
            for (int i = 0; i < f.ranks().size(); i++) {
                String id = f.ranks().get(i);
                ItemDef d = items.get(id);
                if (d == null) {
                    issues.error(where, "rank " + (i + 1) + " item '" + id + "' does not exist");
                    continue;
                }
                if (d.category() != ItemCategory.GEM) issues.error(where, "rank item '" + id + "' is not category gem");
                if (d.socketStats().isEmpty()) issues.error(where, "rank item '" + id + "' has no socket_stats");
                String prev = owner.putIfAbsent(id, f.id());
                if (prev != null) issues.error(where, "gem '" + id + "' already belongs to family '" + prev + "'");
            }
        }
        for (ItemDef d : items.values()) {
            if (d.category() == ItemCategory.GEM && !owner.containsKey(d.id())) {
                issues.warn("items:" + d.id(), "gem belongs to no gem family (it can be socketed but not combined)");
            }
        }
    }

    private static void validateSalvage(Map<String, ItemDef> items, Map<String, SalvageRule> salvage, ContentIssues issues) {
        Map<Rarity, String> seen = new EnumMap<>(Rarity.class);
        for (SalvageRule r : salvage.values()) {
            String prev = seen.putIfAbsent(r.rarity(), r.id());
            if (prev != null) issues.error("salvage:" + r.id(), "rarity " + r.rarity().id() + " already covered by '" + prev + "'");
            for (SalvageRule.Extra e : r.extras()) {
                ItemDef d = items.get(e.item());
                if (d == null) issues.error("salvage:" + r.id(), "extra item '" + e.item() + "' does not exist");
                else if (d.isGear()) issues.error("salvage:" + r.id(), "extra item '" + e.item() + "' is gear (only stackables)");
                else if (e.max() > d.stackSize()) issues.error("salvage:" + r.id(), "extra amount of '" + e.item() + "' exceeds its stack size");
            }
        }
        for (Rarity r : Rarity.VALUES) {
            if (!seen.containsKey(r)) issues.error("salvage", "no salvage rule for rarity " + r.id());
        }
    }

    private static void validateRoles(Map<String, ItemDef> items, ContentIssues issues) {
        role(items, ForgeCatalog.TAG_PROTECTION, ItemCategory.SCROLL, issues);
        role(items, ForgeCatalog.TAG_BLESSING, ItemCategory.SCROLL, issues);
        role(items, ForgeCatalog.TAG_DRILL, null, issues);
        List<ItemDef> stones = new ArrayList<>();
        for (ItemDef d : items.values()) {
            if (!d.hasTag(ForgeCatalog.TAG_REFORGE)) continue;
            if (d.isGear()) issues.error("items:" + d.id(), "gear cannot be a reforge stone");
            else stones.add(d);
        }
        if (stones.isEmpty()) {
            issues.error("items", "no reforge stone (tag " + ForgeCatalog.TAG_REFORGE + "): reforging is unavailable");
            return;
        }
        stones.sort(Comparator.comparingInt(ItemDef::itemLevelMin));
        int next = 1;
        for (ItemDef d : stones) {
            if (d.itemLevelMin() > next) issues.error("items:" + d.id(), "reforge stone bands leave item levels " + next + ".." + (d.itemLevelMin() - 1) + " uncovered");
            if (d.itemLevelMin() < next) issues.error("items:" + d.id(), "reforge stone band overlaps the previous stone");
            next = Math.max(next, d.itemLevelMax() + 1);
        }
        if (next <= ItemDef.MAX_ITEM_LEVEL) issues.error("items", "reforge stone bands leave item levels " + next + ".." + ItemDef.MAX_ITEM_LEVEL + " uncovered");
    }

    private static void role(Map<String, ItemDef> items, String tag, ItemCategory category, ContentIssues issues) {
        List<ItemDef> found = items.values().stream().filter(d -> d.hasTag(tag)).sorted(Comparator.comparing(ItemDef::id)).toList();
        if (found.isEmpty()) {
            issues.error("items", "no item tagged " + tag + ": the matching forge feature is unavailable");
            return;
        }
        if (found.size() > 1) issues.warn("items:" + found.get(1).id(), "several items tagged " + tag + "; the forge uses '" + found.getFirst().id() + "'");
        for (ItemDef d : found) {
            if (d.isGear()) issues.error("items:" + d.id(), "gear cannot carry the forge tag " + tag);
            else if (category != null && d.category() != category) issues.error("items:" + d.id(), tag + " must be category " + category.id());
        }
    }
}
