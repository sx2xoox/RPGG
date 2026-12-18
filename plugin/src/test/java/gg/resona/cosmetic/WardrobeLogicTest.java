package gg.resona.cosmetic;

import gg.resona.cosmetic.data.WardrobeData;
import gg.resona.cosmetic.wardrobe.Appearance;
import gg.resona.cosmetic.wardrobe.AppearanceCatalog;
import gg.resona.cosmetic.wardrobe.Kinds;
import gg.resona.cosmetic.wardrobe.WardrobeLogic;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemDef;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Transmog resolution on the bundled item catalog with a pack that has no class variants or head models. */
class WardrobeLogicTest {

    private static final Map<String, ItemDef> ITEMS = BundledCosmeticContent.get().items;
    private static final AppearanceCatalog CATALOG = AppearanceCatalog.build(ITEMS.values());
    private static final WardrobeLogic.Pack PACK = new WardrobeLogic.Pack() {
        @Override
        public String classModel(String model, String classId) {
            return model;
        }

        @Override
        public String classAsset(String asset, String classId) {
            return asset;
        }

        @Override
        public boolean isHeadModel(String model) {
            return false;
        }
    };
    private static final Map<String, Integer> DYES = Map.of("indigo", 0x415a92);

    /** Two different appearances of one armor kind with a chest slot. */
    private static List<Appearance> twoChests() {
        for (String kind : List.of("chest:heavy", "chest:medium", "chest:light", "chest:cloth")) {
            List<Appearance> l = CATALOG.kind(kind);
            if (l.size() >= 2) return l.subList(0, 2);
        }
        throw new AssertionError("no armor kind with two chest looks");
    }

    @Test
    void appliesAnOwnedLookOfTheSameKind() {
        List<Appearance> two = twoChests();
        ItemDef worn = ITEMS.get(two.get(0).items().getFirst());
        Appearance look = two.get(1);
        WardrobeData w = new WardrobeData();
        w.looks.put(look.kind(), look.id());
        WardrobeLogic.Resolved r = WardrobeLogic.resolve(worn, "vanguard", w, CATALOG, a -> true, DYES::get, PACK);
        assertNotNull(r);
        assertEquals(look.model(), r.model());
        assertEquals(look.asset(), r.asset());
        assertFalse(r.hideAsset());
        assertEquals(look, r.appearance());
        assertNull(r.color());
    }

    @Test
    void ignoresLooksNotOwnedOrOfTheItemItself() {
        List<Appearance> two = twoChests();
        ItemDef worn = ITEMS.get(two.get(0).items().getFirst());
        WardrobeData w = new WardrobeData();
        w.looks.put(two.get(1).kind(), two.get(1).id());
        assertNull(WardrobeLogic.resolve(worn, "vanguard", w, CATALOG, a -> false, DYES::get, PACK), "not owned");
        w.looks.put(two.get(0).kind(), two.get(0).id());
        assertNull(WardrobeLogic.resolve(worn, "vanguard", w, CATALOG, a -> true, DYES::get, PACK), "own look is a no-op");
    }

    @Test
    void neverCrossesKinds() {
        Appearance chest = twoChests().get(1);
        ItemDef weapon = ITEMS.values().stream().filter(d -> d.slot() == EquipSlot.MAIN_HAND && Kinds.of(d) != null).findFirst().orElseThrow();
        WardrobeData w = new WardrobeData();
        w.looks.put(Kinds.of(weapon), chest.id());
        assertNull(WardrobeLogic.resolve(weapon, "vanguard", w, CATALOG, a -> true, DYES::get, PACK));
        assertFalse(WardrobeLogic.validChoice(Kinds.of(weapon), chest.id(), CATALOG));
        assertTrue(WardrobeLogic.validChoice(chest.kind(), chest.id(), CATALOG));
    }

    @Test
    void dyesArmorButNotWeaponsAndHidesOnlyHelmets() {
        Appearance chest = twoChests().get(0);
        ItemDef worn = ITEMS.get(chest.items().getFirst());
        WardrobeData w = new WardrobeData();
        w.dyes.put("chest", "indigo");
        WardrobeLogic.Resolved r = WardrobeLogic.resolve(worn, "vanguard", w, CATALOG, a -> true, DYES::get, PACK);
        assertNotNull(r);
        assertEquals(0x415a92, r.color());
        assertEquals("indigo", r.dye());
        assertNull(r.model());

        w.dyes.put("chest", "unknown_dye");
        assertNull(WardrobeLogic.resolve(worn, "vanguard", w, CATALOG, a -> true, DYES::get, PACK), "unknown dye is dropped");

        w.looks.put(chest.kind(), WardrobeData.HIDDEN);
        assertNull(WardrobeLogic.resolve(worn, "vanguard", w, CATALOG, a -> true, DYES::get, PACK), "hidden is helmet only");
        assertFalse(WardrobeLogic.validChoice(chest.kind(), WardrobeData.HIDDEN, CATALOG));

        ItemDef helmet = ITEMS.values().stream().filter(d -> d.slot() == EquipSlot.HELMET && Kinds.of(d) != null).findFirst().orElseThrow();
        WardrobeData h = new WardrobeData();
        h.looks.put(Kinds.of(helmet), WardrobeData.HIDDEN);
        h.dyes.put("helmet", "indigo");
        WardrobeLogic.Resolved hr = WardrobeLogic.resolve(helmet, "vanguard", h, CATALOG, a -> true, DYES::get, PACK);
        assertNotNull(hr);
        assertTrue(hr.hidden());
        assertTrue(hr.hideAsset());
        assertEquals(WardrobeLogic.HIDDEN_HELMET_MODEL, hr.model());
        assertNull(hr.color(), "a hidden helmet is not dyed");
    }

    @Test
    void armorKindsFollowTheClassArmorType() {
        assertNotNull(Kinds.armorOf("vanguard"));
        assertNull(Kinds.armorOf("nobody"));
        assertFalse(Kinds.weaponsOf("vanguard").isEmpty());
    }
}
