package gg.resona.item.equip;

import gg.resona.item.model.EquipSlot;

/** Character-data equipment slots (not vanilla slots). */
public enum AccessorySlot {
    RING_1("ring_1", EquipSlot.RING),
    RING_2("ring_2", EquipSlot.RING),
    AMULET("amulet", EquipSlot.AMULET),
    RELIC("relic", EquipSlot.RELIC);

    private final String key;
    private final EquipSlot slot;

    AccessorySlot(String key, EquipSlot slot) {
        this.key = key;
        this.slot = slot;
    }

    public String key() {
        return key;
    }

    public EquipSlot slot() {
        return slot;
    }

    public static final AccessorySlot[] VALUES = values();
}
