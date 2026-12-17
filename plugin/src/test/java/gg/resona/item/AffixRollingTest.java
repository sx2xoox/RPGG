package gg.resona.item;

import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.AffixTier;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;
import gg.resona.item.roll.ItemGenerator;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AffixRollingTest {

    private final BundledContent c = BundledContent.get();
    private final ItemGenerator gen = new ItemGenerator(c.affixes);
    private final List<ItemDef> bases = c.items.values().stream().filter(ItemDef::randomDrop).toList();

    @Test
    void affixCountsMatchRarity() {
        SplittableRandom rng = new SplittableRandom(11);
        for (ItemDef def : bases) {
            for (Rarity r : Rarity.VALUES) {
                int ilvl = Math.max(def.itemLevelMin(), 60);
                ilvl = Math.min(ilvl, def.itemLevelMax());
                ItemData d = gen.generate(def, ilvl, r, 0, 0, rng, 0);
                assertEquals(r.affixCount(), d.affixes.size(), def.id() + " " + r);
                assertEquals(def.implicits().size(), d.implicits.size(), def.id());
                int expectedUniques = r.rollsUniqueBonus() && ilvl >= 60 ? 1 : 0;  // mythic pool starts at ilvl 60
                assertEquals(expectedUniques + def.uniqueAffixes().size(), d.uniques.size(), def.id() + " " + r);
            }
        }
    }

    @Test
    void rolledAffixesRespectGroupsKindsWeightsAndTiers() {
        SplittableRandom rng = new SplittableRandom(23);
        for (int n = 0; n < 6000; n++) {
            ItemDef def = bases.get(rng.nextInt(bases.size()));
            int ilvl = def.itemLevelMin() + rng.nextInt(def.itemLevelMax() - def.itemLevelMin() + 1);
            Rarity r = Rarity.VALUES[rng.nextInt(Rarity.VALUES.length)];
            ItemData d = gen.generate(def, ilvl, r, 0, 0, rng, 0);
            Set<String> groups = new HashSet<>();
            int prefixes = 0, suffixes = 0;
            for (ItemData.Affix a : d.implicits) assertTrue(groups.add(c.affixes.get(a.id).group()));
            for (ItemData.Affix a : d.uniques) assertTrue(groups.add(c.affixes.get(a.id).group()), "unique group " + a.id);
            for (ItemData.Affix a : d.affixes) {
                AffixDef def2 = c.affixes.get(a.id);
                assertTrue(groups.add(def2.group()), "duplicate group " + def2.group() + " on " + def.id());
                assertTrue(def2.weightFor(def) > 0, a.id + " cannot roll on " + def.id());
                assertTrue(def2.kind().isRandom());
                if (def2.kind() == AffixKind.PREFIX) prefixes++;
                else suffixes++;
                AffixTier top = def2.highestTier(ilvl);
                assertTrue(a.tier >= 1 && a.tier <= top.tier(), a.id + " tier " + a.tier + " above " + top.tier() + " at " + ilvl);
                AffixTier t = def2.tier(a.tier);
                double scale = ItemBalance.ascendedScale(ilvl);
                double eps = 1.0;  // rounding of flat stats
                assertTrue(a.value >= t.min() * scale - eps && a.value <= t.max() * scale + eps,
                        a.id + " value " + a.value + " outside T" + a.tier);
            }
            int cap = (r.affixCount() + 1) / 2;
            assertTrue(prefixes <= cap && suffixes <= cap, def.id() + " " + prefixes + "/" + suffixes);
        }
    }

    @Test
    void higherRarityFavoursTopTiers() {
        ItemDef def = c.items.get("greatsword_resonant");
        SplittableRandom rng = new SplittableRandom(5);
        double rareTop = topShare(def, Rarity.RARE, rng), mythicTop = topShare(def, Rarity.MYTHIC, rng);
        assertTrue(rareTop > 0.40 && rareTop < 0.65, "rare top share " + rareTop);
        assertTrue(mythicTop > rareTop, mythicTop + " <= " + rareTop);
    }

    private double topShare(ItemDef def, Rarity r, SplittableRandom rng) {
        int top = 0, total = 0;
        for (int i = 0; i < 4000; i++) {
            for (ItemData.Affix a : gen.generate(def, 100, r, 0, 0, rng, 0).affixes) {
                total++;
                if (a.tier == 5) top++;
            }
        }
        return (double) top / total;
    }

    @Test
    void lowLevelItemsOnlyRollLowTiers() {
        ItemDef def = c.items.get("heavy_chest_fields");
        SplittableRandom rng = new SplittableRandom(9);
        for (int i = 0; i < 2000; i++) {
            for (ItemData.Affix a : gen.generate(def, 5, Rarity.LEGENDARY, 0, 0, rng, 0).affixes) {
                assertEquals(1, a.tier, a.id);
            }
        }
    }

    @Test
    void weaponsNeverRollArmorOnlyAffixes() {
        ItemDef bow = c.items.get("bow_deep");
        SplittableRandom rng = new SplittableRandom(1);
        for (int i = 0; i < 3000; i++) {
            for (ItemData.Affix a : gen.generate(bow, 75, Rarity.LEGENDARY, 0, 0, rng, 0).affixes) {
                String stat = c.affixes.get(a.id).stat().id();
                assertTrue(!stat.equals("strength") && !stat.equals("intelligence") && !stat.equals("armor")
                        && !stat.endsWith("_resistance") && !stat.equals("move_speed_percent"), stat + " on bow");
            }
        }
    }
}
