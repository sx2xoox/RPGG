package gg.resona.item;

import gg.resona.item.forge.ForgeCatalog;
import gg.resona.item.forge.ForgeConfig;
import gg.resona.item.forge.GemFamily;
import gg.resona.item.forge.GemRules;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.stat.Stat;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bundled forge content: 6 gem families × 10 ranks, scrolls, drill, reforge stones, salvage table. */
class ForgeContentTest {

    private final BundledContent c = BundledContent.get();
    private final ForgeCatalog cat = ForgeCatalog.build(c.items, c.gems, c.salvage);

    @Test
    void sixtyGemsInSixFamiliesOfTen() {
        List<ItemDef> gems = c.items.values().stream().filter(d -> d.category() == ItemCategory.GEM).toList();
        assertEquals(60, gems.size());
        assertEquals(6, c.gems.size());
        for (GemFamily f : c.gems.values()) {
            assertEquals(10, f.maxRank(), f.id());
            for (int r = 1; r <= 10; r++) {
                ItemDef d = c.items.get(f.item(r));
                assertNotNull(d, f.id() + " rank " + r);
                assertEquals("gem_" + f.id() + "_" + r, d.id());
                assertEquals(64, d.stackSize());
                assertEquals(f, cat.familyOf(d.id()));
                assertEquals(r, cat.rankOf(d.id()));
            }
        }
    }

    @Test
    void gemStatsMatchTheirFamilyAndGrowWithRank() {
        Map<String, List<Stat>> expected = Map.of(
                "ruby", List.of(Stat.STRENGTH, Stat.FIRE_DAMAGE_PERCENT),
                "sapphire", List.of(Stat.INTELLIGENCE, Stat.FROST_DAMAGE_PERCENT),
                "topaz", List.of(Stat.DEXTERITY, Stat.LIGHTNING_DAMAGE_PERCENT),
                "emerald", List.of(Stat.VITALITY, Stat.MAX_HEALTH),
                "amethyst", List.of(Stat.SPIRIT, Stat.VOID_RESISTANCE),
                "diamond", List.of(Stat.HOLY_DAMAGE_PERCENT, Stat.HOLY_RESISTANCE, Stat.FIRE_RESISTANCE,
                        Stat.FROST_RESISTANCE, Stat.LIGHTNING_RESISTANCE, Stat.VOID_RESISTANCE));
        for (GemFamily f : c.gems.values()) {
            List<Stat> stats = expected.get(f.id());
            assertNotNull(stats, "unexpected family " + f.id());
            Map<Stat, Double> prev = null;
            for (int r = 1; r <= 10; r++) {
                Map<Stat, Double> s = c.items.get(f.item(r)).socketStats();
                assertTrue(s.keySet().containsAll(stats), f.item(r) + " " + s.keySet());
                if (prev != null) {
                    for (Stat st : stats) assertTrue(s.get(st) > prev.get(st), f.item(r) + " " + st + " must grow");
                }
                prev = s;
            }
        }
    }

    @Test
    void forgeRolesResolve() {
        assertEquals("scroll_protection", cat.protection());
        assertEquals("scroll_blessing", cat.blessing());
        assertEquals("resonant_drill", cat.drill());
        for (int ilvl = 1; ilvl <= ItemDef.MAX_ITEM_LEVEL; ilvl++) assertNotNull(cat.reforgeStoneFor(ilvl), "ilvl " + ilvl);
        assertEquals("reforge_stone_1", cat.reforgeStoneFor(50));
        assertEquals("reforge_stone_2", cat.reforgeStoneFor(51));
        assertEquals("reforge_stone_3", cat.reforgeStoneFor(150));
        for (Rarity r : Rarity.VALUES) assertNotNull(cat.salvageRule(r), r.id());
        for (int i = 1; i < Rarity.VALUES.length; i++) {
            assertTrue(cat.salvageRule(Rarity.VALUES[i]).shards() > cat.salvageRule(Rarity.VALUES[i - 1]).shards());
        }
    }

    @Test
    void socketCapsFollowRarityAndDefinition() {
        ForgeConfig.Gems g = ForgeConfig.defaults().gems();
        ItemDef three = c.items.values().stream().filter(d -> d.isGear() && d.maxSockets() >= 3).findFirst().orElseThrow();
        assertEquals(1, GemRules.socketCap(g, three, Rarity.COMMON, 0));
        assertEquals(2, GemRules.socketCap(g, three, Rarity.RARE, 0));
        assertEquals(3, GemRules.socketCap(g, three, Rarity.LEGENDARY, 0));
        assertTrue(GemRules.canOpenSocket(g, three, Rarity.EPIC, 1));
        assertTrue(!GemRules.canOpenSocket(g, three, Rarity.EPIC, 2));
        assertEquals(2, GemRules.socketCap(g, three, Rarity.COMMON, 2), "existing sockets are never taken away");
        c.items.values().stream().filter(d -> d.isGear() && d.maxSockets() == 0).findFirst()
                .ifPresent(none -> assertEquals(0, GemRules.socketCap(g, none, Rarity.MYTHIC, 0)));
    }
}
