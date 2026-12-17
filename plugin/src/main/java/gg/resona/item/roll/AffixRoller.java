package gg.resona.item.roll;

import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.AffixTier;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Affix rolling. Pure; unit-tested.
 * <ul>
 *   <li>Candidates: affixes of the requested kinds with a positive weight for the item and at least one
 *       tier available at the item level.</li>
 *   <li>No two affixes of the same exclusivity group (implicit/unique groups count as taken).</li>
 *   <li>At most ceil(count/2) prefixes and ceil(count/2) suffixes.</li>
 *   <li>Tier weighted by distance from the highest available tier ({@link ItemBalance#tierWeight}), value
 *       uniform within the tier, scaled for ascended levels, rounded to display precision.</li>
 * </ul>
 */
public final class AffixRoller {
    private AffixRoller() {
    }

    /** Rolls {@code count} random prefix/suffix affixes. May return fewer when the pool is exhausted. */
    public static List<AffixRoll> rollRandom(ItemDef item, int itemLevel, Rarity rarity, Collection<AffixDef> pool,
                                             int count, Set<String> takenGroups, RandomGenerator rng) {
        List<AffixRoll> out = new ArrayList<>();
        if (count <= 0) return out;
        Set<String> groups = new HashSet<>(takenGroups);
        int maxPerKind = (count + 1) / 2;
        int prefixes = 0, suffixes = 0;
        for (int i = 0; i < count; i++) {
            List<AffixDef> cands = new ArrayList<>();
            List<Double> weights = new ArrayList<>();
            double total = 0;
            for (AffixDef a : pool) {
                if (!a.kind().isRandom()) continue;
                if (a.kind() == AffixKind.PREFIX && prefixes >= maxPerKind) continue;
                if (a.kind() == AffixKind.SUFFIX && suffixes >= maxPerKind) continue;
                if (groups.contains(a.group()) || !a.availableAt(itemLevel)) continue;
                double w = a.weightFor(item);
                if (w <= 0) continue;
                cands.add(a);
                weights.add(w);
                total += w;
            }
            if (cands.isEmpty()) break;
            AffixDef pick = pick(cands, weights, total, rng);
            out.add(rollTiered(pick, itemLevel, rarity, rng));
            groups.add(pick.group());
            if (pick.kind() == AffixKind.PREFIX) prefixes++;
            else suffixes++;
        }
        return out;
    }

    /** Picks one affix of {@code kind} for the item (weighted), excluding taken groups; null if none. */
    public static AffixDef pickOfKind(ItemDef item, int itemLevel, Collection<AffixDef> pool, AffixKind kind,
                                      Set<String> takenGroups, RandomGenerator rng) {
        List<AffixDef> cands = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double total = 0;
        for (AffixDef a : pool) {
            if (a.kind() != kind || takenGroups.contains(a.group()) || !a.availableAt(itemLevel)) continue;
            double w = a.weightFor(item);
            if (w <= 0) continue;
            cands.add(a);
            weights.add(w);
            total += w;
        }
        return cands.isEmpty() ? null : pick(cands, weights, total, rng);
    }

    /** Rolls a tier (weighted toward the highest available) and a value within it. */
    public static AffixRoll rollTiered(AffixDef affix, int itemLevel, Rarity rarity, RandomGenerator rng) {
        AffixTier top = affix.highestTier(itemLevel);
        if (top == null) top = affix.tiers().getFirst();
        List<AffixTier> eligible = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double total = 0;
        for (AffixTier t : affix.tiers()) {
            if (t.minItemLevel() > itemLevel) continue;
            double w = ItemBalance.tierWeight(top.tier() - t.tier(), rarity);
            if (w <= 0) continue;
            eligible.add(t);
            weights.add(w);
            total += w;
        }
        AffixTier tier = eligible.isEmpty() ? top : pick(eligible, weights, total, rng);
        return new AffixRoll(affix.id(), tier.tier(), rollValue(affix, tier, itemLevel, rng));
    }

    /** Rolls the highest available tier (implicits and unique affixes). */
    public static AffixRoll rollTop(AffixDef affix, int itemLevel, RandomGenerator rng) {
        AffixTier top = affix.highestTier(itemLevel);
        if (top == null) top = affix.tiers().getFirst();
        return new AffixRoll(affix.id(), top.tier(), rollValue(affix, top, itemLevel, rng));
    }

    public static double rollValue(AffixDef affix, AffixTier tier, int itemLevel, RandomGenerator rng) {
        double lo = Math.min(tier.min(), tier.max()), hi = Math.max(tier.min(), tier.max());
        double v = hi > lo ? lo + rng.nextDouble() * (hi - lo) : lo;
        return ItemBalance.roundStat(affix.stat(), v * ItemBalance.ascendedScale(itemLevel));
    }

    /**
     * Replaces the random affix at {@code index} with a different one of the same kind (reforging). The
     * groups of every other affix on the item stay excluded. Returns null when no alternative exists.
     */
    public static AffixRoll reroll(ItemDef item, int itemLevel, Rarity rarity, Collection<AffixDef> pool,
                                   AffixDef current, Set<String> otherGroups, RandomGenerator rng) {
        Set<String> taken = new HashSet<>(otherGroups);
        taken.add(current.group());
        AffixDef pick = pickOfKind(item, itemLevel, pool, current.kind(), taken, rng);
        return pick == null ? null : rollTiered(pick, itemLevel, rarity, rng);
    }

    private static <T> T pick(List<T> items, List<Double> weights, double total, RandomGenerator rng) {
        double r = rng.nextDouble() * total;
        for (int i = 0; i < items.size(); i++) {
            r -= weights.get(i);
            if (r < 0) return items.get(i);
        }
        return items.getLast();
    }
}
