package gg.resona.profession.craft;

import gg.resona.item.model.ArmorType;
import gg.resona.item.model.WeaponType;
import gg.resona.profession.model.GearKind;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps a class-resolved gear output to the item definition id for a class: weapons
 * {@code <weapon_type>_<band>} (primary = first family of the class in {@link WeaponType} order),
 * armor {@code <armor_type>_<slot>_<band>}, accessories {@code ring_<band>} / {@code amulet_<band>}.
 */
public final class GearResolver {

    private GearResolver() {
    }

    /** Definition id, or null when the class has no such family. */
    public static String defId(String classId, GearKind kind, String band) {
        if (classId == null || kind == null || band == null) return null;
        return switch (kind) {
            case WEAPON_PRIMARY, WEAPON_SECONDARY -> {
                List<WeaponType> w = weapons(classId);
                int i = kind == GearKind.WEAPON_PRIMARY ? 0 : 1;
                yield w.size() > i ? w.get(i).id() + "_" + band : null;
            }
            case HELMET, CHEST, LEGS, BOOTS -> {
                ArmorType a = armor(classId);
                yield a == null ? null : a.id() + "_" + kind.id() + "_" + band;
            }
            case RING -> "ring_" + band;
            case AMULET -> "amulet_" + band;
        };
    }

    public static List<WeaponType> weapons(String classId) {
        List<WeaponType> out = new ArrayList<>();
        for (WeaponType t : WeaponType.values()) if (t.classId().equals(classId)) out.add(t);
        return out;
    }

    public static ArmorType armor(String classId) {
        for (ArmorType a : ArmorType.values()) if (a.classes().contains(classId)) return a;
        return null;
    }

    /** Every class id that owns a weapon family. */
    public static List<String> classIds() {
        List<String> out = new ArrayList<>();
        for (WeaponType t : WeaponType.values()) if (!out.contains(t.classId())) out.add(t.classId());
        return out;
    }
}
