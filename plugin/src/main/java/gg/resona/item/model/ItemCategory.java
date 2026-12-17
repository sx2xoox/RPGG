package gg.resona.item.model;

import java.util.Locale;

/** Broad item kind. Gear categories carry a unique instance id and rolled data; all others are plain stackables. */
public enum ItemCategory {
    WEAPON, ARMOR, ACCESSORY, RELIC, MATERIAL, CONSUMABLE, QUEST, GEM, SCROLL, TOKEN;

    private final String id = name().toLowerCase(Locale.ROOT);

    public String id() {
        return id;
    }

    public boolean isGear() {
        return this == WEAPON || this == ARMOR || this == ACCESSORY || this == RELIC;
    }

    public String langKey() {
        return "item.category." + id;
    }
}
