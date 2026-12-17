package gg.resona.item.equip;

import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EquipmentMenuClickTest {

    @Test
    void onlyPlainMouseClicksAct() {
        EnumSet<ClickType> allowed = EnumSet.of(ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT, ClickType.SHIFT_RIGHT);
        for (ClickType t : ClickType.values()) {
            assertEquals(allowed.contains(t), EquipmentMenu.plainClick(t), t.name());
        }
    }
}
