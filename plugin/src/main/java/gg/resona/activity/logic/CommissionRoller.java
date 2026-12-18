package gg.resona.activity.logic;

import gg.resona.activity.model.CommissionDef;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToIntFunction;

/**
 * Picks a character's commissions for a day or week (docs/modules/diversity_activities.md §3). The seed is the
 * character id, the period key and the reroll count, so logging out and back in shows the same board. Only
 * commissions offered at the character's level of the commission's profession are candidates; with none, the
 * lowest-level ones (anyone can start). Pure.
 */
public final class CommissionRoller {

    private CommissionRoller() {
    }

    public static long seed(long characterId, String period, int salt) {
        long h = characterId * 0x9E3779B97F4A7C15L;
        h ^= period.hashCode() * 0xC2B2AE3D27D4EB4FL;
        h ^= salt * 0x165667B19E3779F9L;
        return h;
    }

    /**
     * @param level profession id → the character's level in it
     * @param avoid ids not to pick (e.g. the one being replaced, or ones already on the board)
     */
    public static List<String> roll(List<CommissionDef> all, CommissionDef.Cadence cadence, int n,
                                    ToIntFunction<String> level, long seed, java.util.Set<String> avoid) {
        List<CommissionDef> pool = new ArrayList<>();
        for (CommissionDef d : all) {
            if (d.cadence() != cadence || avoid.contains(d.id())) continue;
            if (d.offeredAt(Math.max(1, level.applyAsInt(d.profession())))) pool.add(d);
        }
        if (pool.isEmpty()) {
            int low = Integer.MAX_VALUE;
            for (CommissionDef d : all) if (d.cadence() == cadence && !avoid.contains(d.id())) low = Math.min(low, d.levelMin());
            for (CommissionDef d : all) if (d.cadence() == cadence && !avoid.contains(d.id()) && d.levelMin() == low) pool.add(d);
        }
        pool.sort(Comparator.comparing(CommissionDef::id));
        SplittableRandom rng = new SplittableRandom(seed);
        List<String> out = new ArrayList<>();
        java.util.Set<String> professions = new java.util.HashSet<>();
        while (out.size() < n && !pool.isEmpty()) {
            // prefer a different profession for each card while possible: a varied board
            List<CommissionDef> fresh = pool.stream().filter(d -> !professions.contains(d.profession())).toList();
            List<CommissionDef> from = fresh.isEmpty() ? pool : fresh;
            int total = 0;
            for (CommissionDef d : from) total += Math.max(1, d.weight());
            int r = rng.nextInt(total);
            CommissionDef pick = from.getLast();
            for (CommissionDef d : from) {
                r -= Math.max(1, d.weight());
                if (r < 0) {
                    pick = d;
                    break;
                }
            }
            out.add(pick.id());
            professions.add(pick.profession());
            pool.remove(pick);
        }
        return out;
    }

    /** Reward multiplier: +50% when at least one counted craft was a masterwork. */
    public static double masterworkBonus(boolean masterwork) {
        return masterwork ? 1.5 : 1.0;
    }
}
