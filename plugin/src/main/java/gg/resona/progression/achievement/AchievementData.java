package gg.resona.progression.achievement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** {@code progression.achievements} account data: counters shared by every character of the account. */
public final class AchievementData {
    /** COUNT / MAX progress by achievement id. */
    public Map<String, Long> counters = new HashMap<>();
    /** DISTINCT progress by achievement id. */
    public Map<String, Set<String>> distinct = new HashMap<>();
    /** Tiers unlocked by achievement id. */
    public Map<String, Integer> tiers = new HashMap<>();
    /** Time of the latest tier unlock by achievement id. */
    public Map<String, Long> unlockedAt = new HashMap<>();
    /** Latest unlocks, newest first ({@code id#tier}). */
    public List<String> recent = new ArrayList<>();
    /** Achievement point milestones whose character-slot reward was paid. */
    public Set<Integer> slotRewards = new HashSet<>();
    public int version = 1;
}
