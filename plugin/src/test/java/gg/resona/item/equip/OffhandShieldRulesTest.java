package gg.resona.item.equip;

import gg.resona.pack.check.PackManifest;
import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OffhandShieldRulesTest {

    private static final Set<String> PACK = Set.of("weapon/sword_shield_fields", "weapon/sword_shield_fields_offhand",
            "weapon/greatsword_fields");

    @Test
    void swordAndShieldShowsItsShieldInAnEmptyOffhand() {
        assertEquals("weapon/sword_shield_fields_offhand",
                OffhandShieldRules.displayModel("weapon/sword_shield_fields", true, PACK::contains));
    }

    @Test
    void realOffhandItemWins() {
        assertNull(OffhandShieldRules.displayModel("weapon/sword_shield_fields", false, PACK::contains));
    }

    @Test
    void otherWeaponsAndMissingModelsShowNothing() {
        assertNull(OffhandShieldRules.displayModel("weapon/greatsword_fields", true, PACK::contains));
        assertNull(OffhandShieldRules.displayModel(null, true, PACK::contains));
        assertNull(OffhandShieldRules.displayModel("", true, PACK::contains));
        // the display model itself never chains another display
        assertNull(OffhandShieldRules.displayModel("weapon/sword_shield_fields_offhand", true, m -> true));
    }

    @Test
    void wielderSeesItOutsideCreativeOnly() {
        assertTrue(OffhandShieldRules.showToSelf(GameMode.SURVIVAL, false));
        assertTrue(OffhandShieldRules.showToSelf(GameMode.ADVENTURE, false));
        assertFalse(OffhandShieldRules.showToSelf(GameMode.CREATIVE, false));
        assertFalse(OffhandShieldRules.showToSelf(GameMode.SPECTATOR, false));
        assertFalse(OffhandShieldRules.showToSelf(GameMode.SURVIVAL, true));
    }

    /** Every sword-and-shield item model in the embedded pack has its off-hand shield (tools/pack/art/hero_weapons.py). */
    @Test
    void everySwordAndShieldHasAnOffhandModel() throws Exception {
        PackManifest m = PackManifest.read(Files.readAllBytes(Path.of("src/main/resources/pack/resona-pack.zip")));
        Set<String> missing = new TreeSet<>();
        int n = 0;
        for (String id : m.itemModels()) {
            String v = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
            if (!v.startsWith("weapon/sword_shield_") || v.endsWith(OffhandShieldRules.SUFFIX)) continue;
            n++;
            if (OffhandShieldRules.displayModel(v, true, x -> m.itemModels().contains(x) || m.itemModels().contains("resona:" + x)) == null) missing.add(v);
        }
        assertTrue(n >= 8, "expected the eight sword_shield models, found " + n);
        assertEquals(Set.of(), missing);
    }
}
