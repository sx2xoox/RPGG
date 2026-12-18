package gg.resona.ui.settings;

import gg.resona.ui.data.UiSettings;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiSettingsTest {

    @Test
    void volumeCyclesInStepsAndWraps() {
        assertEquals(0, UiSettings.nextVolume(100));
        assertEquals(25, UiSettings.nextVolume(0));
        assertEquals(50, UiSettings.nextVolume(30), "off-step values snap down first");
        assertEquals(100, UiSettings.previousVolume(0));
        assertEquals(75, UiSettings.previousVolume(100));
        assertEquals(25, UiSettings.previousVolume(30), "off-step values snap up first");
        assertEquals(0, UiSettings.nextVolume(400));
        int v = 100;
        for (int i = 0; i < 5; i++) v = UiSettings.nextVolume(v);
        assertEquals(100, v, "five steps make a full cycle");
    }

    @Test
    void volumeFactorClamps() {
        UiSettings s = new UiSettings();
        assertEquals(1.0, s.volumeFactor());
        s.uiVolume = 250;
        assertEquals(1.0, s.volumeFactor());
        s.uiVolume = -3;
        assertEquals(0.0, s.volumeFactor());
        s.uiVolume = 50;
        assertEquals(0.5, s.volumeFactor());
    }

    @Test
    void settingsLayoutMatchesTheBackgroundSeats() {
        // menu.bg.settings: icon wells at rows 0-3 columns 1 and 5, toggle seats two to the right; 36..44 nav bar
        Set<Integer> used = new HashSet<>();
        for (int i = 0; i < SettingsMenu.PER_PAGE; i++) {
            int icon = SettingsMenu.iconSlot(i);
            int col = icon % 9;
            assertTrue(col == 1 || col == 5, "column " + col);
            assertTrue(icon / 9 < 4, "row " + icon / 9);
            assertEquals(icon + 2, SettingsMenu.valueSlot(i));
            assertTrue(used.add(icon) && used.add(SettingsMenu.valueSlot(i)));
        }
        assertEquals(1, SettingsMenu.iconSlot(0));
        assertEquals(28, SettingsMenu.iconSlot(3));
        assertEquals(5, SettingsMenu.iconSlot(4));
    }

    @Test
    void dialogueSettingsCycleBothWays() {
        var speeds = gg.resona.hud.dialogue.DialogueSettings.Speed.values();
        assertEquals(gg.resona.hud.dialogue.DialogueSettings.Speed.FAST,
                SettingsCatalog.cycle(speeds, gg.resona.hud.dialogue.DialogueSettings.Speed.NORMAL, false));
        assertEquals(gg.resona.hud.dialogue.DialogueSettings.Speed.SLOW,
                SettingsCatalog.cycle(speeds, gg.resona.hud.dialogue.DialogueSettings.Speed.INSTANT, false), "wraps");
        assertEquals(gg.resona.hud.dialogue.DialogueSettings.Speed.INSTANT,
                SettingsCatalog.cycle(speeds, gg.resona.hud.dialogue.DialogueSettings.Speed.SLOW, true), "right click goes back");
    }
}
