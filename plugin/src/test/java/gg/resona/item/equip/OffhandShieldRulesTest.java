package gg.resona.item.equip;

import gg.resona.pack.check.PackManifest;
import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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

    @Test
    void everyFanAndDaggerPairHasAnOffhandModel() throws Exception {
        PackManifest m = PackManifest.read(Files.readAllBytes(Path.of("src/main/resources/pack/resona-pack.zip")));
        Set<String> missing = new TreeSet<>();
        for (String v : List.of("twin_fans_fields", "twin_fans_rustwood", "twin_fans_dunes", "twin_fans_tundra", "twin_fans_mire", "twin_fans_deep",
                "twin_fans_belfry", "twin_fans_resonant", "snowfall_duet", "rat_fire_fans",
                "daggers_fields", "daggers_rustwood", "daggers_dunes", "daggers_tundra", "daggers_mire", "daggers_deep", "daggers_belfry",
                "daggers_resonant", "fishmonger_knives", "crow_beaks")) {
            if (OffhandShieldRules.displayModel("weapon/" + v, true, x -> m.itemModels().contains(x) || m.itemModels().contains("resona:" + x)) == null) missing.add(v);
            assertNotEquals(OffhandShieldRules.Kind.SHIELD, OffhandShieldRules.kind("weapon/" + v + OffhandShieldRules.SUFFIX), v);
        }
        assertEquals(Set.of(), missing);
        assertEquals(OffhandShieldRules.Kind.SHIELD, OffhandShieldRules.kind("weapon/sword_shield_deep_offhand"));
    }
}
