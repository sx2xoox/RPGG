package gg.resona.item.roll;

import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Chooses a random-drop gear base for an item level. Bases whose item level range contains the level are
 * preferred; above every range the highest band is used, below every range the lowest. Weighted by
 * {@code drop_weight}. Pure; unit-tested.
 */
public final class GearPicker {
    private GearPicker() {
    }

    public record Filter(String classId, ItemCategory category, EquipSlot slot) {
        public static final Filter ANY = new Filter(null, null, null);

        boolean test(ItemDef d) {
            if (category != null && d.category() != category) return false;
            if (slot != null && d.slot() != slot) return false;
            return classId == null || d.allowsClass(classId);
        }
    }

    public static ItemDef pick(Collection<ItemDef> bases, int itemLevel, Filter filter, RandomGenerator rng) {
        List<ItemDef> matching = new ArrayList<>();
        for (ItemDef d : bases) {
            if (d.isGear() && d.randomDrop() && filter.test(d)) matching.add(d);
        }
        if (matching.isEmpty()) return null;
        List<ItemDef> inRange = new ArrayList<>();
        for (ItemDef d : matching) {
            if (d.itemLevelMin() <= itemLevel && itemLevel <= d.itemLevelMax()) inRange.add(d);
        }
        if (inRange.isEmpty()) {
            int bestBelow = Integer.MIN_VALUE;
            for (ItemDef d : matching) {
                if (d.itemLevelMax() < itemLevel) bestBelow = Math.max(bestBelow, d.itemLevelMax());
            }
            if (bestBelow != Integer.MIN_VALUE) {
                for (ItemDef d : matching) if (d.itemLevelMax() == bestBelow) inRange.add(d);
            } else {
                int lowest = Integer.MAX_VALUE;
                for (ItemDef d : matching) lowest = Math.min(lowest, d.itemLevelMin());
                for (ItemDef d : matching) if (d.itemLevelMin() == lowest) inRange.add(d);
            }
        }
        double total = 0;
        for (ItemDef d : inRange) total += Math.max(0, d.dropWeight());
        if (total <= 0) return inRange.get(rng.nextInt(inRange.size()));
        double r = rng.nextDouble() * total;
        for (ItemDef d : inRange) {
            r -= Math.max(0, d.dropWeight());
            if (r < 0) return d;
        }
        return inRange.getLast();
    }
}
