package gg.resona.item;

import gg.resona.core.content.ContentIssues;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.ArmorType;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.model.WeaponType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemContentTest {

    static final int[] BANDS = {1, 12, 25, 40, 55, 70, 85, 100};
    static final String[] ZONES = {"fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry"};

    private final BundledContent c = BundledContent.get();

    @Test
    void bundledContentLoadsWithoutIssues() {
        List<ContentIssues.Issue> all = c.issues.all();
        assertTrue(all.isEmpty(), () -> all.stream().map(Object::toString).collect(Collectors.joining("\n")));
    }

    @Test
    void weaponsCoverEveryClassAndBand() {
        for (WeaponType wt : WeaponType.values()) {
            for (int band : BANDS) {
                long n = c.items.values().stream().filter(d -> d.randomDrop() && d.weaponType() == wt
                        && d.itemLevelMin() <= band && d.itemLevelMax() >= band).count();
                assertEquals(1, n, wt + " at " + band);
            }
        }
        for (ItemDef d : c.items.values()) {
            if (d.weaponType() == WeaponType.BOW) assertEquals("minecraft:bow", d.material(), d.id());
        }
    }

    @Test
    void armorCoversEveryTypeSlotAndBand() {
        for (ArmorType at : ArmorType.values()) {
            for (EquipSlot slot : List.of(EquipSlot.HELMET, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.BOOTS)) {
                for (int band : BANDS) {
                    long n = c.items.values().stream().filter(d -> d.randomDrop() && d.armorType() == at && d.slot() == slot
                            && d.itemLevelMin() <= band && d.itemLevelMax() >= band).count();
                    assertEquals(1, n, at + " " + slot + " at " + band);
                }
            }
        }
        for (ItemDef d : c.items.values()) {
            if (d.category() == ItemCategory.ARMOR) assertNotNull(d.equipmentAsset(), d.id());
        }
    }

    @Test
    void accessoriesRelicsAndPotionsPerBand() {
        for (int band : BANDS) {
            for (EquipSlot slot : List.of(EquipSlot.RING, EquipSlot.AMULET, EquipSlot.RELIC)) {
                assertTrue(c.items.values().stream().anyMatch(d -> d.randomDrop() && d.slot() == slot
                        && d.itemLevelMin() <= band && d.itemLevelMax() >= band), slot + " at " + band);
            }
            long hp = c.items.values().stream().filter(d -> d.isConsumable() && d.consume().restoresHealth()
                    && d.baseRequiredLevel() == band).count();
            long mp = c.items.values().stream().filter(d -> d.isConsumable() && d.consume().restoresMana()
                    && d.baseRequiredLevel() == band).count();
            assertEquals(1, hp, "health potion " + band);
            assertEquals(1, mp, "mana potion " + band);
        }
    }

    @Test
    void legendariesSetsAndMaterials() {
        long named = c.items.values().stream().filter(d -> d.rarity() == Rarity.LEGENDARY && d.setId() == null
                && d.weaponType() != null && !d.uniqueAffixes().isEmpty()).count();
        assertEquals(28, named);   // 18 primary-family + 10 alt-family legendaries (legendary_weapons_alt.yml)
        c.items.values().stream().filter(d -> d.hasTag("named")).forEach(d -> assertFalse(d.flavor().isEmpty(), d.id()));
        assertEquals(10, c.sets.size());   // 6 class armor sets + 4 accessory sets (content/item_sets/builds.yml)
        c.sets.values().forEach(s -> {
            assertTrue(s.bonuses().containsKey(2) && s.bonuses().containsKey(4), s.id());
            s.pieces().forEach(p -> assertEquals(s.id(), c.items.get(p).setId(), p));
        });
        for (String z : ZONES) {
            long mats = c.items.values().stream().filter(d -> d.category() == ItemCategory.MATERIAL && d.hasTag(z)).count();
            assertTrue(mats >= 2 && mats <= 3, z + " materials " + mats);
        }
    }

    @Test
    void affixPoolIsLargeAndTiered() {
        List<AffixDef> random = c.affixes.values().stream().filter(a -> a.kind().isRandom()).toList();
        assertTrue(random.size() >= 40, "random affixes " + random.size());
        for (AffixDef a : random) {
            assertEquals(5, a.tiers().size(), a.id());
            for (int i = 1; i < 5; i++) {
                assertTrue(a.tiers().get(i).max() >= a.tiers().get(i - 1).max(), a.id() + " tier order");
                assertTrue(a.tiers().get(i).minItemLevel() >= a.tiers().get(i - 1).minItemLevel(), a.id());
            }
        }
        assertTrue(c.affixes.values().stream().anyMatch(a -> a.kind() == AffixKind.UNIQUE && !a.weights().isEmpty()),
                "mythic unique pool");
    }

    @Test
    void zoneLootTablesExist() {
        for (String z : ZONES) {
            for (String k : List.of("normal", "elite", "boss")) {
                assertTrue(c.tables.containsKey("zone_" + z + "_" + k), z + " " + k);
            }
        }
        for (String id : List.of("rift_normal", "rift_elite", "rift_guardian", "world_boss", "shared_potions")) {
            assertTrue(c.tables.containsKey(id), id);
        }
    }
}
