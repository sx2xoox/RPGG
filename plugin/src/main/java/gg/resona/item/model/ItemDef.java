package gg.resona.item.model;

import gg.resona.stat.Stat;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Content definition of an item ({@code content/items/*.yml}). Immutable.
 *
 * @param classes        classes allowed to use the item; empty = every class
 * @param requiredLevel  fixed required level, or {@link #AUTO_LEVEL} to use the rolled item level (capped at 100)
 * @param rarity         fixed rarity, or null when rolled
 * @param minRarity      lower bound when rolled
 * @param equipmentAsset equipment asset id ({@code resona:<asset>}) rendered on the player for armor
 * @param socketStats    stats granted when this item (a gem) is socketed into gear
 */
public record ItemDef(
        String id,
        String name,
        List<String> description,
        List<String> flavor,
        ItemCategory category,
        EquipSlot slot,
        WeaponType weaponType,
        ArmorType armorType,
        Set<String> classes,
        int requiredLevel,
        int itemLevelMin,
        int itemLevelMax,
        Rarity rarity,
        Rarity minRarity,
        String material,
        String model,
        int stackSize,
        long sellValue,
        String setId,
        List<String> implicits,
        List<String> uniqueAffixes,
        BindRule bind,
        Set<String> tags,
        boolean randomDrop,
        double dropWeight,
        String equipmentAsset,
        int maxSockets,
        ConsumeSpec consume,
        Map<Stat, Double> socketStats,
        boolean glint
) {
    public static final int AUTO_LEVEL = 0;
    public static final int MAX_ITEM_LEVEL = 150;

    /** Gear carries rolled data and a unique instance id. */
    public boolean isGear() {
        return category.isGear();
    }

    public boolean isConsumable() {
        return consume != null;
    }

    /**
     * Required character level for an instance with the given item level. Item levels 1–2 require level 1:
     * the starting kit is item level 2, and a fresh level-1 character must be able to use it (weapon family
     * detection, and with it Resonance Stance, goes through the usability check).
     */
    public int requiredLevel(int itemLevel) {
        if (requiredLevel != AUTO_LEVEL) return requiredLevel;
        return Math.clamp(itemLevel - 1, 1, 100);
    }

    /** Required level for stackables and generic display (uses the minimum item level). */
    public int baseRequiredLevel() {
        return requiredLevel(itemLevelMin);
    }

    public int clampItemLevel(int level) {
        return Math.clamp(level, itemLevelMin, itemLevelMax);
    }

    public boolean allowsClass(String classId) {
        if (classes.isEmpty()) return true;
        return classId != null && classes.contains(classId);
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }
}
