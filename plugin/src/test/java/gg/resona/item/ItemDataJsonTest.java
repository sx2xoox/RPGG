package gg.resona.item;

import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemGenerator;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemDataJsonTest {

    private final BundledContent c = BundledContent.get();
    private final ItemGenerator gen = new ItemGenerator(c.affixes);

    @Test
    void generatedItemsRoundTrip() {
        SplittableRandom rng = new SplittableRandom(7);
        for (ItemDef def : c.items.values()) {
            if (!def.isGear()) continue;
            for (Rarity r : Rarity.VALUES) {
                ItemData d = gen.generate(def, def.itemLevelMin() + 3, r, 0, 0, rng, 1_700_000_000_000L);
                d.enhance = 7;
                d.sockets = Math.max(1, d.sockets);
                d.gems.add("gem_x");
                d.bound = "00000000-0000-0000-0000-000000000001";
                d.quality = 3;
                d.crafter = "장인";
                String json = d.toJson();
                ItemData back = ItemData.fromJson(json);
                assertNotNull(back, json);
                assertEquals(json, back.toJson(), def.id());
                assertEquals(d.affixes.size(), back.affixes.size());
                assertEquals(d.rarityEnum(), back.rarityEnum());
            }
        }
    }

    @Test
    void malformedOrForeignJsonIsTolerated() {
        assertNull(ItemData.fromJson("{not json"));
        assertNull(ItemData.fromJson(""));
        ItemData d = ItemData.fromJson("{\"def\":\"x\",\"ilvl\":12,\"rarity\":\"bogus\",\"extra\":1}");
        assertNotNull(d);
        assertEquals(12, d.ilvl);
        assertEquals(Rarity.COMMON, d.rarityEnum());
        assertTrue(d.affixes.isEmpty() && d.implicits.isEmpty() && d.uniques.isEmpty() && d.gems.isEmpty());
        ItemData over = ItemData.fromJson("{\"def\":\"x\",\"sockets\":1,\"gems\":[\"a\",\"b\"]}");
        assertEquals(1, over.gems.size(), "gems beyond the socket count are dropped");
    }

    @Test
    void copyIsDeep() {
        ItemData d = gen.generate(c.items.get("greatsword_tundra"), 45, Rarity.EPIC, 0, 0, new SplittableRandom(3), 0);
        ItemData copy = d.copy();
        copy.affixes.getFirst().value = -1;
        copy.gems.add("y");
        assertTrue(d.affixes.getFirst().value != -1);
        assertTrue(d.gems.isEmpty());
    }
}
