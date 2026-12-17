package gg.resona.item.forge;

import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.AffixRoller;
import gg.resona.item.roll.ItemGenerator;

import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * Reforging (재련). Pure; unit-tested.
 * <ul>
 *   <li>Only random affixes (prefix/suffix) can be reforged. The first reforge fixes that affix as the item's
 *       reforge slot (GDD "고정 슬롯 지정"); afterwards only that slot can be reforged, every other affix stays locked.</li>
 *   <li>A reforge rolls a candidate: a different affix of the same kind from the item-level pool, whose
 *       exclusivity group no other affix (implicit, unique or random) on the item uses, with a fresh tier and value.
 *       The player then keeps the old affix or takes the candidate.</li>
 *   <li>Cost: reforge stones of the item's level band plus gold escalating with the number of reforges done.</li>
 * </ul>
 */
public final class ReforgeRules {
    private ReforgeRules() {
    }

    /** Whether the affix at {@code index} may be reforged. */
    public static boolean canReforge(ItemData data, int index, Function<String, AffixDef> affixes) {
        if (data == null || index < 0 || index >= data.affixes.size()) return false;
        if (data.reforgeIndex >= 0 && data.reforgeIndex != index) return false;
        AffixDef a = affixes.apply(data.affixes.get(index).id);
        return a != null && a.kind().isRandom();
    }

    /** Candidate roll for the affix at {@code index}, or null when it cannot be reforged or no alternative exists. */
    public static AffixRoll candidate(ItemDef def, ItemData data, ItemGenerator generator, Function<String, AffixDef> affixes,
                                      int index, RandomGenerator rng) {
        if (!canReforge(data, index, affixes)) return null;
        AffixDef current = affixes.apply(data.affixes.get(index).id);
        return AffixRoller.reroll(def, data.ilvl, data.rarityEnum(), generator.pool(), current,
                generator.groupsExcept(data, index), rng);
    }

    public static long gold(ForgeConfig.Reforge c, int itemLevel, Rarity rarity, int reforgesDone) {
        double escalation = Math.min(c.escalationCap(), 1 + c.escalation() * Math.max(0, reforgesDone));
        double v = c.goldBase() * (1 + c.goldPerIlvl() * itemLevel) * (1 + c.rarityStep() * rarity.ordinal()) * escalation;
        return Math.max(0, Math.round(v));
    }
}
