package gg.resona.item.model;

import java.util.Locale;

/**
 * Weapon families; each belongs to exactly one class, and every class has two families to choose from
 * (GDD 0.2): a primary family and an alternative that trades raw weapon damage for a different implicit
 * identity (defense, attack speed, skill power, healing).
 *
 * @param damageFactor multiplier on the rolled base weapon damage ({@code Balance.weaponDamage})
 */
public enum WeaponType {
    GREATSWORD("vanguard", 1.0),
    SWORD_SHIELD("vanguard", 0.85),
    BOW("seeker", 1.0),
    DAGGERS("seeker", 0.9),
    STAFF("arcanist", 1.0),
    TOME("arcanist", 0.9),
    BELLHAMMER("cantor", 1.0),
    BELLSTAFF("cantor", 0.85),
    WHIP("lasher", 1.0),
    CHAIN_SICKLE("lasher", 0.9),
    WAR_FAN("dancer", 1.0),
    TWIN_FANS("dancer", 0.9);

    private final String classId;
    private final double damageFactor;
    private final String id = name().toLowerCase(Locale.ROOT);

    WeaponType(String classId, double damageFactor) {
        this.classId = classId;
        this.damageFactor = damageFactor;
    }

    /** The type with that id (any case), or null. */
    public static WeaponType byId(String id) {
        for (WeaponType t : values()) if (t.id.equalsIgnoreCase(id == null ? "" : id.trim())) return t;
        return null;
    }

    public String classId() {
        return classId;
    }

    /** Base weapon damage multiplier of the family (1 for primary families). */
    public double damageFactor() {
        return damageFactor;
    }

    public String id() {
        return id;
    }

    public String langKey() {
        return "item.weapon_type." + id;
    }
}
