package gg.resona.cosmetic;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticConfigTest {

    private static final Logger LOG = Logger.getLogger("test");

    @Test
    void bundledFileMatchesTheDefaults() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(Path.of("src/main/resources/modules/cosmetic.yml"), StandardCharsets.UTF_8));
        assertEquals(CosmeticConfig.defaults(), CosmeticConfig.load(y, LOG));
    }

    @Test
    void mountsStayOutOfTownsAndDungeonsByDefault() {
        CosmeticConfig c = CosmeticConfig.defaults();
        assertTrue(c.mountAllowed(null), "outside every zone");
        assertTrue(c.mountAllowed("field"));
        assertTrue(c.mountAllowed("uncharted"));
        assertFalse(c.mountAllowed("safe_town"));
        assertFalse(c.mountAllowed("dungeon"), "dungeon instances are not a zone type a config can allow");
        assertEquals(Kind.APPEARANCE, c.npcServices().get("emi"));
        assertEquals("stable", c.npcShops().get("kasim"));
    }

    @Test
    void badValuesFallBackToDefaults() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                pets: {follow-ticks: 99, view-range: 9}
                mounts: {speed: 2.0, jump: 5, allowed-zone-types: [field, moon], allow-in-towns: true}
                npc-services: {emi: dance, kasim: pets}
                npc-shops: {kasim: "Bad Shop"}
                """);
        CosmeticConfig c = CosmeticConfig.load(y, LOG);
        assertEquals(2, c.followTicks());
        assertEquals(0.6f, c.viewRange(), 1e-6);
        assertEquals(0.26, c.mountSpeed(), 1e-9);
        assertEquals(0.55, c.mountJump(), 1e-9);
        assertEquals(Set.of("field"), c.mountZones());
        assertTrue(c.mountAllowed("safe_town"));
        assertFalse(c.npcServices().containsKey("emi"));
        assertEquals(Kind.PET, c.npcServices().get("kasim"));
        assertTrue(c.npcShops().isEmpty());
    }
}
