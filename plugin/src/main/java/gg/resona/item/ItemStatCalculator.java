package gg.resona.item;

import gg.resona.item.model.AffixDef;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;
import gg.resona.item.roll.ItemBalance;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;

import java.util.Map;
import java.util.function.Function;

/** Converts equipped item data into stat contributions. Pure; unit-tested. */
public final class ItemStatCalculator {
    private ItemStatCalculator() {
    }

    public static void addItem(ItemDef def, ItemData data, Function<String, AffixDef> affixes,
                               Function<String, ItemDef> items, StatAccumulator acc) {
        if (def.weaponType() != null) {
            acc.add(Stat.WEAPON_DAMAGE_MIN, ItemBalance.enhanced(data.dmgMin, data.enhance));
            acc.add(Stat.WEAPON_DAMAGE_MAX, ItemBalance.enhanced(data.dmgMax, data.enhance));
        }
        if (data.armor > 0) acc.add(Stat.ARMOR, ItemBalance.enhanced(data.armor, data.enhance));
        addAffixes(data.implicits, affixes, acc);
        addAffixes(data.affixes, affixes, acc);
        addAffixes(data.uniques, affixes, acc);
        for (String gem : data.gems) {
            ItemDef g = items.apply(gem);
            if (g == null) continue;
            for (Map.Entry<Stat, Double> e : g.socketStats().entrySet()) acc.add(e.getKey(), e.getValue());
        }
    }

    private static void addAffixes(java.util.List<ItemData.Affix> list, Function<String, AffixDef> affixes, StatAccumulator acc) {
        for (ItemData.Affix a : list) {
            AffixDef def = affixes.apply(a.id);
            if (def != null) acc.add(def.stat(), a.value);
        }
    }

    /** Adds every set bonus whose piece threshold is reached. */
    public static void addSetBonuses(Map<String, Integer> pieceCounts, Function<String, ItemSetDef> sets, StatAccumulator acc) {
        for (Map.Entry<String, Integer> e : pieceCounts.entrySet()) {
            ItemSetDef set = sets.apply(e.getKey());
            if (set == null) continue;
            for (Map.Entry<Integer, Map<Stat, Double>> b : set.bonuses().headMap(e.getValue(), true).entrySet()) {
                for (Map.Entry<Stat, Double> s : b.getValue().entrySet()) acc.add(s.getKey(), s.getValue());
            }
        }
    }
}
