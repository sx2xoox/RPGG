package gg.resona.item;

import gg.resona.core.balance.Balance;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.GearPicker;
import gg.resona.item.roll.ItemBalance;
import gg.resona.item.roll.ItemGenerator;
import gg.resona.item.render.TextWrap;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemBalanceTest {

    private final BundledContent c = BundledContent.get();

    @Test
    void rarityMultipliersFollowBalance() {
        for (Rarity r : Rarity.VALUES) assertEquals(Balance.rarityMultiplier(r.ordinal()), r.statMultiplier(), 1e-9, r.name());
        int[] counts = {0, 1, 2, 3, 4, 4};
        for (Rarity r : Rarity.VALUES) assertEquals(counts[r.ordinal()], r.affixCount());
    }

    @Test
    void weaponDamageMatchesBalanceFormula() {
        for (int ilvl : new int[]{1, 12, 40, 70, 100, 150}) {
            for (Rarity r : Rarity.VALUES) {
                double avg = Balance.weaponDamage(ilvl) * Balance.rarityMultiplier(r.ordinal());
                assertEquals(avg * (1 - Balance.WEAPON_SPREAD), ItemBalance.weaponMin(ilvl, r, 1.0), 0.06);
                assertEquals(avg * (1 + Balance.WEAPON_SPREAD), ItemBalance.weaponMax(ilvl, r, 1.0), 0.06);
            }
        }
        ItemGenerator gen = new ItemGenerator(c.affixes);
        SplittableRandom rng = new SplittableRandom(3);
        ItemDef def = c.items.get("staff_mire");
        for (int i = 0; i < 500; i++) {
            ItemData d = gen.generate(def, 60, Rarity.RARE, 0, 0, rng, 0);
            double avg = Balance.weaponDamage(60) * Balance.rarityMultiplier(Rarity.RARE.ordinal());
            double mid = (d.dmgMin + d.dmgMax) / 2;
            assertTrue(mid >= avg * ItemBalance.BASE_ROLL_MIN - 0.1 && mid <= avg * ItemBalance.BASE_ROLL_MAX + 0.1, "mid " + mid);
            assertTrue(d.dmgMax > d.dmgMin);
        }
    }

    @Test
    void armorMatchesBalanceFormula() {
        for (EquipSlot s : List.of(EquipSlot.HELMET, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.BOOTS)) {
            for (int ilvl : new int[]{1, 25, 55, 100}) {
                double expected = Balance.armorValue(ilvl, s.armorFactor()) * Balance.rarityMultiplier(Rarity.EPIC.ordinal());
                assertEquals(expected, ItemBalance.armor(ilvl, s, Rarity.EPIC, 1.0), 0.06, s + " " + ilvl);
            }
        }
        assertEquals(0, ItemBalance.armor(50, EquipSlot.RING, Rarity.EPIC, 1.0));
        double sum = 0;
        for (EquipSlot s : List.of(EquipSlot.HELMET, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.BOOTS)) sum += s.armorFactor();
        assertEquals(0.90, sum, 1e-9);
    }

    @Test
    void enhancementAndSellValue() {
        assertEquals(100 * Balance.enhanceMultiplier(5), ItemBalance.enhanced(100, 5), 1e-9);
        assertEquals(ItemBalance.enhanced(100, ItemBalance.MAX_ENHANCE), ItemBalance.enhanced(100, 99), 1e-9);
        ItemDef sword = c.items.get("greatsword_fields");
        assertTrue(ItemBalance.sellValue(sword, 10, Rarity.LEGENDARY) > ItemBalance.sellValue(sword, 10, Rarity.COMMON));
        ItemDef mat = c.items.get("wind_feather");
        assertEquals(mat.sellValue(), ItemBalance.sellValue(mat, 50, Rarity.COMMON));
    }

    @Test
    void gearPickerRespectsLevelAndClass() {
        List<ItemDef> bases = c.items.values().stream().filter(ItemDef::randomDrop).toList();
        SplittableRandom rng = new SplittableRandom(17);
        for (int i = 0; i < 3000; i++) {
            int ilvl = 1 + rng.nextInt(150);
            ItemDef d = GearPicker.pick(bases, ilvl, new GearPicker.Filter("arcanist", null, null), rng);
            assertNotNull(d, "no base at " + ilvl);
            assertTrue(d.itemLevelMin() <= ilvl && d.itemLevelMax() >= ilvl, d.id() + " at " + ilvl);
            assertTrue(d.allowsClass("arcanist"), d.id());
        }
        assertNotNull(GearPicker.pick(bases, 100, new GearPicker.Filter(null, null, EquipSlot.BOOTS), rng));
    }

    @Test
    void tooltipWrapStaysWithinWidth() {
        String flavor = "침묵의 날 아침, 종이 깨지기 직전에 경종을 친 종지기의 검. 칼등으로 종을 쳤다고 한다. 칼등이 아직 우그러져 있다.";
        List<String> lines = TextWrap.wrap(flavor, 168);
        assertTrue(lines.size() >= 2);
        for (String l : lines) assertTrue(TextWrap.width(l) <= 168, l);
        assertEquals(flavor.replace(" ", ""), String.join("", lines).replace(" ", ""));
    }
}
