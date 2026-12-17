package gg.resona.item.roll;

import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Builds the rolled {@link ItemData} of a gear instance. Pure; unit-tested. */
public final class ItemGenerator {

    private final Map<String, AffixDef> affixes;

    public ItemGenerator(Map<String, AffixDef> affixes) {
        this.affixes = affixes;
    }

    public Collection<AffixDef> pool() {
        return affixes.values();
    }

    /**
     * @param requested explicit rarity, or null to roll; a fixed definition rarity always wins
     * @param bias      rarity bias for rolled rarity
     * @param itemFind  item find fraction for rolled rarity
     */
    public ItemData generate(ItemDef def, int itemLevel, Rarity requested, double bias, double itemFind,
                             RandomGenerator rng, long now) {
        if (!def.isGear()) throw new IllegalArgumentException(def.id() + " is not gear");
        int ilvl = def.clampItemLevel(itemLevel);
        Rarity rarity = resolveRarity(def, ilvl, requested, bias, itemFind, rng);

        ItemData d = new ItemData();
        d.def = def.id();
        d.ilvl = ilvl;
        d.rarity = rarity.id();
        d.created = now;
        double roll = ItemBalance.BASE_ROLL_MIN + rng.nextDouble() * (ItemBalance.BASE_ROLL_MAX - ItemBalance.BASE_ROLL_MIN);
        if (def.weaponType() != null) {
            double familyRoll = roll * def.weaponType().damageFactor();
            d.dmgMin = ItemBalance.weaponMin(ilvl, rarity, familyRoll);
            d.dmgMax = ItemBalance.weaponMax(ilvl, rarity, familyRoll);
        }
        if (def.slot() != null && def.slot().isArmor()) {
            d.armor = ItemBalance.armor(ilvl, def.slot(), rarity, roll);
        }

        Set<String> groups = new HashSet<>();
        for (String id : def.implicits()) {
            AffixDef a = affixes.get(id);
            if (a == null) continue;
            d.implicits.add(ItemData.Affix.of(AffixRoller.rollTop(a, ilvl, rng)));
            groups.add(a.group());
        }
        for (String id : def.uniqueAffixes()) {
            AffixDef a = affixes.get(id);
            if (a == null) continue;
            d.uniques.add(ItemData.Affix.of(AffixRoller.rollTop(a, ilvl, rng)));
            groups.add(a.group());
        }
        if (rarity.rollsUniqueBonus()) {
            AffixDef u = AffixRoller.pickOfKind(def, ilvl, affixes.values(), AffixKind.UNIQUE, groups, rng);
            if (u != null) {
                d.uniques.add(ItemData.Affix.of(AffixRoller.rollTiered(u, ilvl, rarity, rng)));
                groups.add(u.group());
            }
        }
        List<AffixRoll> random = AffixRoller.rollRandom(def, ilvl, rarity, affixes.values(), rarity.affixCount(), groups, rng);
        for (AffixRoll r : random) d.affixes.add(ItemData.Affix.of(r));

        int maxSockets = Math.min(ItemBalance.MAX_SOCKETS, def.maxSockets());
        d.sockets = ItemBalance.rollSockets(rarity, maxSockets, rng);
        return d;
    }

    public static Rarity resolveRarity(ItemDef def, int ilvl, Rarity requested, double bias, double itemFind,
                                       RandomGenerator rng) {
        if (def.rarity() != null) return def.rarity();
        Rarity min = def.minRarity() == null ? Rarity.COMMON : def.minRarity();
        if (requested != null) return requested.atLeast(min) ? requested : min;
        return RarityRoller.roll(bias, itemFind, min, null, ilvl, rng);
    }

    /** Exclusivity groups used by every affix on the item except the random affix at {@code exceptIndex}. */
    public Set<String> groupsExcept(ItemData d, int exceptIndex) {
        Set<String> groups = new HashSet<>();
        for (ItemData.Affix a : d.implicits) addGroup(groups, a.id);
        for (ItemData.Affix a : d.uniques) addGroup(groups, a.id);
        for (int i = 0; i < d.affixes.size(); i++) {
            if (i != exceptIndex) addGroup(groups, d.affixes.get(i).id);
        }
        return groups;
    }

    private void addGroup(Set<String> groups, String affixId) {
        AffixDef a = affixes.get(affixId);
        if (a != null) groups.add(a.group());
    }
}
