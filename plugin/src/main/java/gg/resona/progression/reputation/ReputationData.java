package gg.resona.progression.reputation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Per-character reputation. {@code best} is the highest rank ever reached (titles and rank rewards key off it, so a
 * later drop does not take them back). {@code claimed} holds {@code <faction>#<rank>} rewards already taken.
 * Kill reputation is capped per faction and day ({@code killDay} = epoch day in the season time zone).
 */
public final class ReputationData {
    public Map<String, Integer> values = new HashMap<>();
    public Map<String, Integer> best = new HashMap<>();
    public Set<String> claimed = new HashSet<>();
    public long killDay;
    public Map<String, Integer> killToday = new HashMap<>();
    public int version = 1;
}
