package gg.resona.item.model;

import java.util.Locale;

/** Weapon families; each belongs to exactly one class (GDD 3). */
public enum WeaponType {
    GREATSWORD("vanguard"),
    BOW("seeker"),
    STAFF("arcanist"),
    BELLHAMMER("cantor");

    private final String classId;
    private final String id = name().toLowerCase(Locale.ROOT);

    WeaponType(String classId) {
        this.classId = classId;
    }

    public String classId() {
        return classId;
    }

    public String id() {
        return id;
    }

    public String langKey() {
        return "item.weapon_type." + id;
    }
}
