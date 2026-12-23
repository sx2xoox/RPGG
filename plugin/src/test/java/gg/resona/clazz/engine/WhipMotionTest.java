package gg.resona.clazz.engine;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WhipMotionTest {

    /** Drawn lines and the held whip belong together: no whip skill may play while the whip stays coiled. */
    @Test
    void everyWhipSkillMovesTheHeldWhip() throws Exception {
        for (String file : List.of("lasher", "lasher_advanced")) {
            YamlConfiguration y;
            try (var in = new InputStreamReader(WhipMotion.class.getResourceAsStream("/content/skills/" + file + ".yml"), StandardCharsets.UTF_8)) {
                y = YamlConfiguration.loadConfiguration(in);
            }
            for (String id : y.getKeys(false)) {
                if (!y.isList(id + ".actions")) continue;
                assertTrue(armed(y.getList(id + ".actions")) || armed(y.getList(id + ".on_cast")), id);
            }
        }
    }

    @Test
    void theTipArrivesWithTheDrawnCrack() {
        assertEquals(2, WhipMotion.reach(WhipMotion.POSES));
        assertEquals(4, WhipMotion.reach(WhipMotion.POSES * 2));
        assertEquals(3, WhipMotion.reach(10));
    }

    private static boolean armed(Object o) {
        if (o instanceof Map<?, ?> m) return Boolean.TRUE.equals(m.get("arm")) || m.values().stream().anyMatch(WhipMotionTest::armed);
        return o instanceof List<?> l && l.stream().anyMatch(WhipMotionTest::armed);
    }
}
