package gg.resona.duel;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DuelRulesTest {
    private final UUID p = UUID.randomUUID(), m = UUID.randomUUID(), a = UUID.randomUUID(), b = UUID.randomUUID();

    @Test
    void onlyTheTwoTouchEachOther() {
        assertTrue(DuelRules.allowed(p, m, p, m));
        assertTrue(DuelRules.allowed(p, m, m, p));
        assertTrue(DuelRules.allowed(p, m, null, p));                 // a fall
        assertTrue(DuelRules.allowed(p, m, p, p));                    // own thorns
        assertFalse(DuelRules.allowed(p, m, a, m));
        assertFalse(DuelRules.allowed(p, m, a, p));
        assertFalse(DuelRules.allowed(p, m, m, a));                   // a sweep never reaches who watches
        assertFalse(DuelRules.allowed(p, m, p, a));
        assertTrue(DuelRules.allowed(p, m, a, b));                    // whatever others do elsewhere
    }

    @Test
    void theRingEndsPastTheRopes() {
        assertFalse(DuelRules.outside(DuelRules.ROPE, 0, 0));
        assertFalse(DuelRules.outside(0, 5, 0));
        assertTrue(DuelRules.outside(9, 0, 9));
        assertTrue(DuelRules.outside(0, -8, 0));
        // sixteen ropes of 4.4 blocks close the circle
        assertEquals(4.375, 2 * DuelRules.ROPE * Math.sin(Math.PI / 16), 0.02);
    }

    @Test
    void theFireWaitsForAllSix() {
        Map<String, Integer> won = new java.util.HashMap<>();
        assertEquals(6, DuelRules.left(k -> won.getOrDefault(k, 0)).size());
        for (String id : DuelRules.SIX) won.put("duel." + id, 1);
        won.put("duel.ottma", 0);
        assertEquals(List.of("ottma"), DuelRules.left(k -> won.getOrDefault(k, 0)));
    }

    @Test
    void everyoneHasTheirWords() {
        var y = YamlConfiguration.loadConfiguration(new File("src/main/resources/modules/duel.yml"));
        var npcs = YamlConfiguration.loadConfiguration(new File("src/main/resources/content/npcs/duelists.yml"));
        var items = YamlConfiguration.loadConfiguration(new File("src/main/resources/content/items/duelists.yml"));
        for (String id : DuelRules.SIX) {
            for (String k : List.of("beaten", "won", "fire")) assertFalse(y.getString("lines." + id + "." + k, "").isBlank(), id + "." + k);
            assertEquals(id, npcs.getString(id + ".body"));
            assertEquals(id, npcs.getString(id + "_fire.body"));
            assertTrue(items.contains("look_" + id));
        }
    }
}
