package gg.resona.item.equip;

import java.util.LinkedHashMap;
import java.util.Map;

/** {@code item.equipment} character data: accessory slots by {@link AccessorySlot#key()}. */
public final class EquipmentData {
    public Map<String, Stored> slots = new LinkedHashMap<>();

    public static final class Stored {
        /** Base64 of {@code ItemStack.serializeAsBytes()}. */
        public String item;
        /** Instance id, duplicated here so the anti-dupe scan does not need to deserialize. */
        public String uid;
        public String def;
    }
}
