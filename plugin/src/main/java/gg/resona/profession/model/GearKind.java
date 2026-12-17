package gg.resona.profession.model;

import java.util.Locale;

/** Class-resolved gear output: the crafter's weapon families, armor type or accessory slot. */
public enum GearKind {
    WEAPON_PRIMARY, WEAPON_SECONDARY, HELMET, CHEST, LEGS, BOOTS, RING, AMULET;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean armor() {
        return this == HELMET || this == CHEST || this == LEGS || this == BOOTS;
    }

    public boolean weapon() {
        return this == WEAPON_PRIMARY || this == WEAPON_SECONDARY;
    }
}
