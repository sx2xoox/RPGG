package gg.resona.mob.logic;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.mob.model.AffixMechanic;
import gg.resona.mob.model.MobAffixDef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Elite/champion affix selection (pure): weighted, rank-filtered, no duplicate mechanics, mutual excludes. */
public final class AffixRoller {
    private AffixRoller() {
    }

    /** Default affix count by rank: elite 1–2, champion 3, others 0. */
    public static int defaultCount(MobRank rank, RandomGenerator rng) {
        return switch (rank) {
            case ELITE -> rng.nextDouble() < 0.4 ? 2 : 1;
            case CHAMPION -> 3;
            default -> 0;
        };
    }

    public static List<MobAffixDef> roll(Collection<MobAffixDef> pool, MobRank rank, int count, RandomGenerator rng) {
        List<MobAffixDef> out = new ArrayList<>();
        if (count <= 0) return out;
        List<MobAffixDef> candidates = new ArrayList<>();
        for (MobAffixDef a : pool) if (a.ranks().contains(rank) && a.weight() > 0) candidates.add(a);
        Set<AffixMechanic> used = EnumSet.noneOf(AffixMechanic.class);
        while (out.size() < count) {
            double total = 0;
            List<MobAffixDef> open = new ArrayList<>();
            for (MobAffixDef a : candidates) {
                if (used.contains(a.mechanic()) || conflicts(a, out)) continue;
                open.add(a);
                total += a.weight();
            }
            if (open.isEmpty() || total <= 0) break;
            double r = rng.nextDouble() * total;
            MobAffixDef pick = open.getLast();
            for (MobAffixDef a : open) {
                r -= a.weight();
                if (r < 0) {
                    pick = a;
                    break;
                }
            }
            out.add(pick);
            used.add(pick.mechanic());
        }
        return out;
    }

    private static boolean conflicts(MobAffixDef a, List<MobAffixDef> chosen) {
        for (MobAffixDef c : chosen) {
            if (c.excludes().contains(a.id()) || a.excludes().contains(c.id())) return true;
        }
        return false;
    }
}
