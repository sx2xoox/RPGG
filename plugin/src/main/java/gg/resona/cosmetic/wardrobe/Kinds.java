package gg.resona.cosmetic.wardrobe;

import gg.resona.item.model.ArmorType;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.WeaponType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Appearance kinds: {@code weapon:<weapon type>} and {@code <slot>:<armor type>}. A look only applies to an item
 * of the same kind, so weapon silhouettes and armor weight stay readable (PvP: you can read the other's gear).
 */
public final class Kinds {

    public static final List<EquipSlot> ARMOR_SLOTS = List.of(EquipSlot.HELMET, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.BOOTS);

    private Kinds() {
    }

    /** Kind of an item definition, or null when it has no wardrobe look (accessories, relics, models missing). */
    public static @Nullable String of(ItemDef d) {
        if (d == null || d.model() == null || d.category() == null) return null;
        if (d.slot() == EquipSlot.MAIN_HAND && d.weaponType() != null) return weapon(d.weaponType());
        if (d.slot() != null && d.slot().isArmor() && d.armorType() != null && d.equipmentAsset() != null) return armor(d.slot(), d.armorType());
        return null;
    }

    public static String weapon(WeaponType t) {
        return "weapon:" + t.name().toLowerCase(Locale.ROOT);
    }

    public static String armor(EquipSlot slot, ArmorType t) {
        return slot.name().toLowerCase(Locale.ROOT) + ":" + t.name().toLowerCase(Locale.ROOT);
    }

    /** Armor type a class wears, or null for an unknown class. */
    public static @Nullable ArmorType armorOf(String classId) {
        if (classId == null) return null;
        for (ArmorType t : ArmorType.values()) if (t.classes().contains(classId)) return t;
        return null;
    }

    /** Weapon types of a class in declaration order (primary first). */
    public static List<WeaponType> weaponsOf(String classId) {
        List<WeaponType> out = new ArrayList<>();
        if (classId == null) return out;
        for (WeaponType t : WeaponType.values()) if (t.classId().equals(classId)) out.add(t);
        return out;
    }

    /** Lower-case slot name used as the dye key. */
    public static String slotKey(EquipSlot slot) {
        return slot.name().toLowerCase(Locale.ROOT);
    }
}
