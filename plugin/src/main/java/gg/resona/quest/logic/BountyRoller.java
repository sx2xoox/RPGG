package gg.resona.quest.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Rolls board offers: weighted, without repeats, offers of one roll from different groups when the pool allows.
 * Deterministic for a seed, so a board looks the same however often it is rebuilt.
 */
public final class BountyRoller {

    public record Candidate(String id, int weight, String group) {
    }

    private BountyRoller() {
    }

    /** Seed of one character's board for one period, kind and reroll count. */
    public static long seed(long characterId, long period, int kind, int rerolls) {
        long h = 0x9E3779B97F4A7C15L;
        h = mix(h ^ characterId);
        h = mix(h ^ period);
        h = mix(h ^ kind);
        return mix(h ^ rerolls);
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * @param pool    eligible candidates (weight ≤ 0 never picked)
     * @param count   offers wanted
     * @param keep    offers that stay (accepted ones on a reroll), placed first
     * @param exclude ids that must not be picked (the offers being replaced)
     */
    public static List<String> roll(List<Candidate> pool, int count, long seed, List<String> keep, Set<String> exclude) {
        List<Candidate> sorted = new ArrayList<>(pool);
        sorted.sort(Comparator.comparing(Candidate::id));
        List<String> out = new ArrayList<>();
        Set<String> groups = new HashSet<>();
        for (String k : keep) {
            if (out.size() >= count || out.contains(k)) continue;
            out.add(k);
            for (Candidate c : sorted) if (c.id().equals(k)) groups.add(c.group());
        }
        SplittableRandom rng = new SplittableRandom(seed);
        while (out.size() < count) {
            List<Candidate> eligible = eligible(sorted, out, exclude, groups, true);
            if (eligible.isEmpty()) eligible = eligible(sorted, out, exclude, groups, false);
            if (eligible.isEmpty()) break;
            Candidate pick = pick(eligible, rng);
            out.add(pick.id());
            groups.add(pick.group());
        }
        return out;
    }

    private static List<Candidate> eligible(List<Candidate> pool, List<String> chosen, Set<String> exclude, Set<String> groups,
                                            boolean distinctGroups) {
        List<Candidate> out = new ArrayList<>();
        for (Candidate c : pool) {
            if (c.weight() <= 0 || chosen.contains(c.id()) || exclude.contains(c.id())) continue;
            if (distinctGroups && groups.contains(c.group())) continue;
            out.add(c);
        }
        return out;
    }

    private static Candidate pick(List<Candidate> list, SplittableRandom rng) {
        long total = 0;
        for (Candidate c : list) total += c.weight();
        long r = rng.nextLong(total);
        for (Candidate c : list) {
            r -= c.weight();
            if (r < 0) return c;
        }
        return list.getLast();
    }
}
