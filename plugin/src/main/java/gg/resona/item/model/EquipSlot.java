package gg.resona.item.model;

import java.util.Locale;

/**
 * Equipment slot of a gear item. Armor slot factors follow docs/BALANCE.md
 * (helmet .18, chest .32, legs .26, boots .14; weapons and accessories 0).
 */
public enum EquipSlot {
    MAIN_HAND(0, 3),
    HELMET(0.18, 2),
    CHEST(0.32, 3),
    LEGS(0.26, 2),
    BOOTS(0.14, 1),
    RING(0, 1),
    AMULET(0, 1),
    RELIC(0, 0);

    private final double armorFactor;
    private final int defaultMaxSockets;
    private final String id = name().toLowerCase(Locale.ROOT);

    EquipSlot(double armorFactor, int defaultMaxSockets) {
        this.armorFactor = armorFactor;
        this.defaultMaxSockets = defaultMaxSockets;
    }

    public double armorFactor() {
        return armorFactor;
    }

    public int defaultMaxSockets() {
        return defaultMaxSockets;
    }

    public boolean isArmor() {
        return armorFactor > 0;
    }

    public boolean isAccessory() {
        return this == RING || this == AMULET || this == RELIC;
    }

    public String id() {
        return id;
    }

    public String langKey() {
        return "item.slot." + id;
    }
}
