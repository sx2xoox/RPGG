package gg.resona.adventure.data;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Character data {@code adventure.progress} (docs/modules/diversity_world.md §8). Gson POJO: add fields only. */
public final class AdventureData {

    public static final class PuzzleRecord {
        /** First solve (epoch ms), 0 = never. */
        public long firstAt;
        /** Day number of the last daily reward. */
        public long dailyDay = -1;
        public int solves;
        /** Solved at least once without a mistake. */
        public boolean clean;
    }

    public Map<String, PuzzleRecord> puzzles = new HashMap<>();
    /** Event type id → day of the last first-success bonus. */
    public Map<String, Long> bonusDay = new HashMap<>();
    /** Event type id → events with credit / successes. */
    public Map<String, Integer> joined = new HashMap<>();
    public Map<String, Integer> won = new HashMap<>();
    /** Event instance ids already rewarded (last 32, guards against double payouts). */
    public Set<String> paid = new java.util.LinkedHashSet<>();
    public int treasures;
    /** Map ids dug at least once. */
    public Set<String> treasureMaps = new HashSet<>();
    public int chains;
    /** Merchant ids met (clicked). */
    public Set<String> merchants = new HashSet<>();
    /** Merchant ids bought from at least once (the secret achievement counts these). */
    public Set<String> traded = new HashSet<>();
    /** Rare monster mob ids slain. */
    public Set<String> rares = new HashSet<>();
}
