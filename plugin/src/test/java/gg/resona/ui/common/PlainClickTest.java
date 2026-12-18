package gg.resona.ui.common;

import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlainClickTest {

    @Test
    void onlyMouseClicksChangeValues() {
        Set<ClickType> accepted = EnumSet.noneOf(ClickType.class);
        for (ClickType c : ClickType.values()) if (UiKit.plainClick(c)) accepted.add(c);
        // number keys, Q, F, middle click and the trailing DOUBLE_CLICK of a double click never allocate or toggle
        assertEquals(EnumSet.of(ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT, ClickType.SHIFT_RIGHT), accepted);
    }
}
