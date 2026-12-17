package gg.resona.item.forge.menu;

import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Forge commit buttons and inventory picks accept deliberate mouse clicks only. */
class ForgeMenuClickTest {

    @Test
    void onlyPlainMouseClicksAreAccepted() {
        for (ClickType c : new ClickType[]{ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT, ClickType.SHIFT_RIGHT}) {
            assertTrue(ForgeMenu.plainClick(c), c.name());
        }
        for (ClickType c : new ClickType[]{ClickType.NUMBER_KEY, ClickType.DROP, ClickType.CONTROL_DROP, ClickType.SWAP_OFFHAND,
                ClickType.DOUBLE_CLICK, ClickType.MIDDLE, ClickType.CREATIVE, ClickType.WINDOW_BORDER_LEFT}) {
            assertFalse(ForgeMenu.plainClick(c), c.name());
        }
    }
}
