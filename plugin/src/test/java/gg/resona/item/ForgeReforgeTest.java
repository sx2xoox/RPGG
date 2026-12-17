package gg.resona.item;

import gg.resona.item.forge.ForgeConfig;
import gg.resona.item.forge.ReforgeRules;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.AffixTier;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemGenerator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reforge candidates against the bundled affix pool and the item-side validation of applying them. */
class ForgeReforgeTest {

    private final BundledContent c = BundledContent.get();
    private final ItemGenerator gen = new ItemGenerator(c.affixes);
    private final List<ItemDef> bases = c.items.values().stream().filter(ItemDef::randomDrop).toList();

    private MutableRpgItem edit(ItemDef def, ItemData data) {
        return new MutableRpgItem(def, data, gen, c.affixes::get, c.items::get);
    }

    @Test
    void candidatesRespectKindPoolLevelAndExclusivity() {
        SplittableRandom rng = new SplittableRandom(31);
        int checked = 0;
        for (int n = 0; n < 3000; n++) {
            ItemDef def = bases.get(rng.nextInt(bases.size()));
            int ilvl = def.itemLevelMin() + rng.nextInt(def.itemLevelMax() - def.itemLevelMin() + 1);
            ItemData d = gen.generate(def, ilvl, Rarity.LEGENDARY, 0, 0, rng, 0);
            for (int i = 0; i < d.affixes.size(); i++) {
                AffixDef current = c.affixes.get(d.affixes.get(i).id);
                AffixRoll cand = ReforgeRules.candidate(def, d, gen, c.affixes::get, i, rng);
                if (cand == null) continue;
                checked++;
                AffixDef next = c.affixes.get(cand.affixId());
                assertEquals(current.kind(), next.kind(), "same kind");
                assertNotEquals(current.group(), next.group(), "a different affix");
                assertFalse(gen.groupsExcept(d, i).contains(next.group()), "exclusivity with the rest of the item");
                assertTrue(next.weightFor(def) > 0, next.id() + " cannot roll on " + def.id());
                AffixTier tier = next.tier(cand.tier());
                assertNotNull(tier);
                assertTrue(tier.minItemLevel() <= ilvl, "tier available at the item level");
                ItemData copy = d.copy();
                assertTrue(edit(def, copy).replaceAffix(i, cand), "a candidate always applies: " + cand);
                assertEquals(cand.affixId(), copy.affixes.get(i).id);
            }
        }
        assertTrue(checked > 3000, "enough candidates checked: " + checked);
    }

    @Test
    void replaceRejectsDuplicateGroupsForeignKindsAndOutOfRangeValues() {
        SplittableRandom rng = new SplittableRandom(41);
        ItemDef def = bases.stream().filter(b -> b.itemLevelMax() >= 60).findFirst().orElseThrow();
        ItemData d = gen.generate(def, Math.max(60, def.itemLevelMin()), Rarity.LEGENDARY, 0, 0, rng, 0);
        assertTrue(d.affixes.size() >= 2);
        MutableRpgItem m = edit(def, d);
        String before = d.toJson();

        AffixRoll other = d.affixes.get(1).toRoll();
        AffixDef otherDef = c.affixes.get(other.affixId());
        AffixDef first = c.affixes.get(d.affixes.get(0).id);
        if (otherDef.kind() == first.kind()) {
            assertFalse(m.replaceAffix(0, other), "the group already sits on the item");
        }
        AffixRoll ok = ReforgeRules.candidate(def, d, gen, c.affixes::get, 0, rng);
        assertNotNull(ok);
        assertFalse(m.replaceAffix(0, new AffixRoll(ok.affixId(), ok.tier(), ok.value() * 50 + 1000)), "value outside the tier");
        assertFalse(m.replaceAffix(0, new AffixRoll(ok.affixId(), 99, ok.value())), "unknown tier");
        assertFalse(m.replaceAffix(0, new AffixRoll("no_such_affix", 1, 1)));
        assertFalse(m.replaceAffix(9, ok), "not an affix slot");
        assertEquals(before, d.toJson(), "rejected replacements change nothing");
    }

    @Test
    void firstReforgeFixesTheSlot() {
        SplittableRandom rng = new SplittableRandom(43);
        ItemDef def = bases.getFirst();
        ItemData d = gen.generate(def, def.itemLevelMin(), Rarity.EPIC, 0, 0, rng, 0);
        assertEquals(3, d.affixes.size());
        MutableRpgItem m = edit(def, d);
        assertTrue(ReforgeRules.canReforge(d, 2, c.affixes::get));
        assertTrue(m.markReforged(1));
        assertEquals(1, d.reforgeIndex);
        assertEquals(1, d.reforges);
        assertFalse(ReforgeRules.canReforge(d, 2, c.affixes::get), "only the fixed slot");
        assertFalse(m.markReforged(2));
        assertNull(ReforgeRules.candidate(def, d, gen, c.affixes::get, 0, rng));
        assertTrue(m.markReforged(1));
        assertEquals(2, d.reforges);
        AffixRoll cand = ReforgeRules.candidate(def, d, gen, c.affixes::get, 1, rng);
        if (cand != null) assertFalse(m.replaceAffix(0, cand), "a non-fixed slot cannot be replaced");

        ItemData back = ItemData.fromJson(d.toJson());
        assertEquals(1, back.reforgeIndex);
        assertEquals(2, back.reforges);
    }

    @Test
    void reforgeGoldEscalatesUpToTheCap() {
        ForgeConfig.Reforge r = ForgeConfig.defaults().reforge();
        long base = ReforgeRules.gold(r, 60, Rarity.RARE, 0);
        assertEquals(Math.round(80 * (1 + 0.12 * 60) * (1 + 0.25 * 2)), base);
        long prev = base;
        Set<Long> seen = new HashSet<>();
        for (int n = 1; n <= 40; n++) {
            long g = ReforgeRules.gold(r, 60, Rarity.RARE, n);
            assertTrue(g >= prev);
            prev = g;
            seen.add(g);
        }
        assertEquals(Math.round(base * 3.0), prev, 1.0, "capped at 3×");
        assertTrue(seen.size() > 10);
    }
}
