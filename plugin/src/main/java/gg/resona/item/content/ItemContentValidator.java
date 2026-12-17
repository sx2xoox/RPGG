package gg.resona.item.content;

import gg.resona.core.content.ContentIssues;
import gg.resona.item.loot.LootEntry;
import gg.resona.item.loot.LootPool;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Cross-reference validation between items, affixes, sets and loot tables. Pure; unit-tested. */
public final class ItemContentValidator {
    private ItemContentValidator() {
    }

    public static void validate(Map<String, ItemDef> items, Map<String, AffixDef> affixes, Map<String, ItemSetDef> sets,
                                Map<String, LootTable> tables, ContentIssues issues) {
        for (ItemDef d : items.values()) {
            String where = "items:" + d.id();
            for (String a : d.implicits()) checkAffix(affixes, a, AffixKind.IMPLICIT, where + ".implicits", issues);
            for (String a : d.uniqueAffixes()) checkAffix(affixes, a, AffixKind.UNIQUE, where + ".unique_affixes", issues);
            if (d.setId() != null) {
                ItemSetDef set = sets.get(d.setId());
                if (set == null) issues.error(where + ".set", "unknown item set '" + d.setId() + "'");
                else if (!set.pieces().contains(d.id())) issues.error(where + ".set", "set '" + d.setId() + "' does not list this item");
            }
        }
        for (AffixDef a : affixes.values()) {
            if (a.kind() == AffixKind.UNIQUE && a.weights().isEmpty()) continue;
            if (a.kind().isRandom() || a.kind() == AffixKind.UNIQUE) {
                boolean usable = false;
                for (ItemDef d : items.values()) {
                    if (d.isGear() && a.weightFor(d) > 0) {
                        usable = true;
                        break;
                    }
                }
                if (!usable && !a.weights().isEmpty()) issues.warn("affixes:" + a.id(), "no item can roll this affix");
            }
        }
        for (ItemSetDef set : sets.values()) {
            String where = "item_sets:" + set.id();
            Set<String> seen = new HashSet<>();
            for (String p : set.pieces()) {
                if (!seen.add(p)) issues.error(where + ".pieces", "duplicate piece '" + p + "'");
                ItemDef d = items.get(p);
                if (d == null) issues.error(where + ".pieces", "unknown item '" + p + "'");
                else if (!set.id().equals(d.setId())) issues.error(where + ".pieces", "item '" + p + "' does not declare set: " + set.id());
            }
        }
        for (LootTable t : tables.values()) {
            String where = "loot_tables:" + t.id();
            for (LootPool p : t.pools()) {
                for (LootEntry e : p.entries()) {
                    switch (e) {
                        case LootEntry.ItemEntry it -> {
                            ItemDef d = items.get(it.itemId());
                            if (d == null) issues.error(where, "unknown item '" + it.itemId() + "'");
                            else if (it.amountMax() > d.stackSize() && !d.isGear()) {
                                issues.warn(where, "amount of '" + it.itemId() + "' exceeds its stack size");
                            } else if (d.isGear() && it.amountMax() > 1) {
                                issues.error(where, "gear '" + it.itemId() + "' can only drop one at a time");
                            }
                        }
                        case LootEntry.TableEntry te -> {
                            if (!tables.containsKey(te.tableId())) issues.error(where, "unknown loot table '" + te.tableId() + "'");
                        }
                        default -> {
                        }
                    }
                }
            }
        }
        Map<String, Integer> state = new HashMap<>();
        for (String id : tables.keySet()) detectCycle(id, tables, state, issues);
    }

    private static void checkAffix(Map<String, AffixDef> affixes, String id, AffixKind expected, String where, ContentIssues issues) {
        AffixDef a = affixes.get(id);
        if (a == null) issues.error(where, "unknown affix '" + id + "'");
        else if (a.kind() != expected) issues.error(where, "affix '" + id + "' is " + a.kind() + ", expected " + expected);
    }

    /** 0/absent = unvisited, 1 = on stack, 2 = done. */
    private static void detectCycle(String id, Map<String, LootTable> tables, Map<String, Integer> state, ContentIssues issues) {
        Integer st = state.get(id);
        if (st != null) {
            if (st == 1) issues.error("loot_tables:" + id, "nested table cycle");
            return;
        }
        state.put(id, 1);
        LootTable t = tables.get(id);
        if (t != null) {
            for (LootPool p : t.pools()) {
                for (LootEntry e : p.entries()) {
                    if (e instanceof LootEntry.TableEntry te && tables.containsKey(te.tableId())) {
                        detectCycle(te.tableId(), tables, state, issues);
                    }
                }
            }
        }
        state.put(id, 2);
    }
}
