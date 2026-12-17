package gg.resona.quest.logic;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Kill credit shared with party members nearby. Kills are collected for one tick; each member who got no credit
 * of their own for that mob receives the largest count a party member got. Members who were credited directly
 * (the mob module credits everyone who did enough damage) are left alone, so nobody counts one kill twice.
 */
public final class PartyShare {

    /** Direct kill credit of one player for one mob id during the tick. */
    public record Credit(UUID player, String mob, int amount) {
    }

    private PartyShare() {
    }

    /**
     * @param direct  credits fired this tick
     * @param members party members of a player who are near enough to share (without the player)
     * @return player → mob id → shared count
     */
    public static Map<UUID, Map<String, Integer>> shares(List<Credit> direct, Function<UUID, Collection<UUID>> members) {
        Map<String, Map<UUID, Integer>> byMob = new LinkedHashMap<>();
        for (Credit c : direct) {
            if (c.amount() <= 0) continue;
            byMob.computeIfAbsent(c.mob(), k -> new LinkedHashMap<>()).merge(c.player(), c.amount(), Integer::sum);
        }
        Map<UUID, Map<String, Integer>> out = new LinkedHashMap<>();
        Map<UUID, Collection<UUID>> cache = new HashMap<>();
        for (Map.Entry<String, Map<UUID, Integer>> e : byMob.entrySet()) {
            Set<UUID> credited = new HashSet<>(e.getValue().keySet());
            for (Map.Entry<UUID, Integer> src : e.getValue().entrySet()) {
                Collection<UUID> party = cache.computeIfAbsent(src.getKey(), members);
                if (party == null) continue;
                for (UUID m : party) {
                    if (m.equals(src.getKey()) || credited.contains(m)) continue;
                    out.computeIfAbsent(m, k -> new LinkedHashMap<>()).merge(e.getKey(), src.getValue(), Math::max);
                }
            }
        }
        return out;
    }
}
