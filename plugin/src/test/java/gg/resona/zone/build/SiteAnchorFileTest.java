package gg.resona.zone.build;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Anchors such as "door.store" or "merchant.0" come back from the anchor file after a restart. */
class SiteAnchorFileTest {
    @Test
    void dottedNamesSurviveARestart() throws Exception {
        YamlConfiguration out = new YamlConfiguration();
        for (String n : new String[]{"smith", "door", "door.store", "merchant.0"}) {
            out.set("sites.town." + n + ".x", 1.5);
            out.set("sites.town." + n + ".y", 70.0);
            out.set("sites.town." + n + ".z", -3.5);
            out.set("sites.town." + n + ".w", 90.0);
            out.set("sites.town." + n + ".p", 0.0);
        }
        YamlConfiguration in = new YamlConfiguration();
        in.loadFromString(out.saveToString());
        Map<String, double[]> m = StructureService.readAnchors(in.getConfigurationSection("sites.town"));
        assertEquals(java.util.Set.of("smith", "door", "door.store", "merchant.0"), m.keySet());
        assertArrayEquals(new double[]{1.5, 70, -3.5, 90, 0}, m.get("door.store"));
    }
}
