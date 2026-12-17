package gg.resona.item;

import gg.resona.core.balance.Balance;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.model.WeaponType;
import gg.resona.item.roll.ItemBalance;
import gg.resona.item.roll.ItemGenerator;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GDD 0.2: every class picks between two weapon families with distinct trade-offs. */
class WeaponFamilyTest {

    private final BundledContent c = BundledContent.get();

    @Test
    void everyClassHasTwoFamiliesWithOnePrimary() {
        Map<String, Integer> perClass = new HashMap<>();
        Map<String, Integer> primary = new HashMap<>();
        for (WeaponType w : WeaponType.values()) {
            perClass.merge(w.classId(), 1, Integer::sum);
            if (w.damageFactor() == 1.0) primary.merge(w.classId(), 1, Integer::sum);
            assertTrue(w.damageFactor() > 0.7 && w.damageFactor() <= 1.0, w.name());
        }
        for (String cls : new String[]{"vanguard", "seeker", "arcanist", "cantor", "lasher", "dancer"}) {
            assertEquals(2, perClass.get(cls), cls);
            assertEquals(1, primary.get(cls), cls);
        }
    }

    @Test
    void alternativeFamilyDamageIsScaledAndCompensatedByImplicit() {
        ItemGenerator gen = new ItemGenerator(c.affixes);
        SplittableRandom rng = new SplittableRandom(11);
        for (WeaponType w : WeaponType.values()) {
            ItemDef def = c.items.get(w.id() + "_tundra");
            assertEquals(w, def.weaponType(), def.id());
            assertFalse(def.implicits().isEmpty(), def.id());
            double avg = Balance.weaponDamage(50) * Rarity.EPIC.statMultiplier() * w.damageFactor();
            for (int i = 0; i < 200; i++) {
                ItemData d = gen.generate(def, 50, Rarity.EPIC, 0, 0, rng, 0);
                double mid = (d.dmgMin + d.dmgMax) / 2;
                assertTrue(mid >= avg * ItemBalance.BASE_ROLL_MIN - 0.2 && mid <= avg * ItemBalance.BASE_ROLL_MAX + 0.2,
                        w + " mid " + mid + " expected ~" + avg);
                assertEquals(def.implicits().size(), d.implicits.size());
            }
        }
    }

    @Test
    void everyFamilyCanRollRandomAffixes() {
        for (WeaponType w : WeaponType.values()) {
            ItemDef def = c.items.get(w.id() + "_fields");
            long prefixes = c.affixes.values().stream().filter(a -> a.kind().isRandom() && a.weightFor(def) > 0
                    && a.kind() == gg.resona.item.model.AffixKind.PREFIX).count();
            long suffixes = c.affixes.values().stream().filter(a -> a.kind().isRandom() && a.weightFor(def) > 0
                    && a.kind() == gg.resona.item.model.AffixKind.SUFFIX).count();
            assertTrue(prefixes >= 8, w + " prefixes " + prefixes);
            assertTrue(suffixes >= 4, w + " suffixes " + suffixes);
            // The implicit occupies its stat group, so the same stat never appears twice on the weapon.
            AffixDef implicit = c.affixes.get(def.implicits().getFirst());
            ItemData d = new ItemGenerator(c.affixes).generate(def, 11, Rarity.EPIC, 0, 0, new SplittableRandom(5), 0);
            for (ItemData.Affix a : d.affixes) assertFalse(c.affixes.get(a.id).group().equals(implicit.group()), def.id());
        }
    }

    @Test
    void bowAmmoExistsAndIsAnArrowCarrier() {
        ItemDef quiver = c.items.values().stream().filter(d -> d.category() == ItemCategory.AMMO && d.hasTag("bow_ammo"))
                .findFirst().orElseThrow();
        assertEquals("minecraft:arrow", quiver.material());
        assertFalse(quiver.isGear());
        assertEquals(0, quiver.sellValue());
    }
}
