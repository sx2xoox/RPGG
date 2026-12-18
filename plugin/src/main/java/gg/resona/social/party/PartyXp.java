package gg.resona.social.party;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Party kill XP split. Pure; unit-tested.
 *
 * <p>Every party member who earned kill credit (enough damage) brings one full share into a pool. The pool is raised by
 * {@code bonusPerMember} for each recipient after the first and divided equally among the recipients: the credited
 * members plus members within the share radius who did not fight. A member more than {@code maxLevelGap} levels below
 * the highest recipient only gets a share if they were credited themselves (no power-levelling of alts).
 *
 * <pre>factor = (1 + bonus · (n − 1)) · c / n</pre>
 * with n recipients and c credited members. Everyone credited (c = n): each gets {@code 1 + bonus · (n − 1)} — a full
 * party of five that all fought gets 140 % each. One fighter with four onlookers: 28 % each (140 % in total).
 * Loot rolls stay personal and only credited members roll.
 */
public final class PartyXp {

    private PartyXp() {
    }

    /** A candidate: a credited member, or a member in range of a credited one. */
    public record Candidate<K>(K id, int level, boolean credited) {
    }

    public record Share(double xpFactor, boolean loot) {
    }

    public static <K> Map<K, Share> split(List<Candidate<K>> candidates, double bonusPerMember, int maxLevelGap) {
        Map<K, Share> out = new LinkedHashMap<>();
        if (candidates.isEmpty()) return out;
        int top = 0;
        for (Candidate<K> c : candidates) top = Math.max(top, c.level());
        List<Candidate<K>> eligible = new ArrayList<>();
        int credited = 0;
        for (Candidate<K> c : candidates) {
            if (c.credited()) {
                eligible.add(c);
                credited++;
            } else if (maxLevelGap < 0 || top - c.level() <= maxLevelGap) {
                eligible.add(c);
            }
        }
        if (credited == 0) return out;
        int n = eligible.size();
        double factor = factor(n, credited, bonusPerMember);
        for (Candidate<K> c : eligible) out.put(c.id(), new Share(factor, c.credited()));
        return out;
    }

    /** {@code (1 + bonus · (n − 1)) · credited / n}. */
    public static double factor(int recipients, int credited, double bonusPerMember) {
        if (recipients <= 0 || credited <= 0) return 0;
        int c = Math.min(credited, recipients);
        return (1 + Math.max(0, bonusPerMember) * (recipients - 1)) * c / recipients;
    }
}
