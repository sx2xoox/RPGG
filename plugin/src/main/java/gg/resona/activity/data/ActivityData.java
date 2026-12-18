package gg.resona.activity.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Character data {@code activity.progress} (docs/modules/diversity_activities.md §10). Gson POJO, main thread. */
public final class ActivityData {

    public Board daily = new Board();
    public Board weekly = new Board();

    public Map<String, RaceRecord> races = new HashMap<>();
    public String raceDay = "";
    public int raceRewardsToday;

    public Tourney tourney = new Tourney();
    public Arena arena = new Arena();

    /** Exploration milestones paid to this character (xp, gold, seals). */
    public Set<String> milestones = new HashSet<>();

    /** Activity experience granted per source (audit and the journal). */
    public Map<String, Long> xp = new HashMap<>();

    public static final class Board {
        public String period = "";
        public List<Slot> slots = new ArrayList<>();
        public int rerolls;
    }

    public static final class Slot {
        public String id;
        public int progress;
        public boolean masterwork;
        public boolean paid;

        public Slot() {
        }

        public Slot(String id) {
            this.id = id;
        }
    }

    public static final class RaceRecord {
        /** Best clean time (ms, 0 = none) and best open-class time (skills used). */
        public long best;
        public long bestOpen;
        /** Best medal reached: 0 gold, 1 silver, 2 bronze, 3 none. */
        public int medal = 3;
        public int runs;
        public String day = "";
        public int today;
    }

    public static final class Tourney {
        public int entered;
        public int podiums;
        public int wins;
        public Set<String> firstWins = new HashSet<>();
    }

    public static final class Arena {
        public String season = "";
        public Map<String, Integer> rating = new HashMap<>();
        public Map<String, Integer> wins = new HashMap<>();
        public Map<String, Integer> losses = new HashMap<>();
        /** Highest rank badge reached this season (0–3). */
        public int bestRank;
        public String day = "";
        public int today;
        /** Opponent key → match end times (ms) of the last 24 hours. */
        public Map<String, List<Long>> recent = new HashMap<>();
        /** Where to send the character back if the server stopped mid-match (null = not in a match). */
        public Back back;
    }

    public static final class Back {
        public String world;
        public double x, y, z;
        public float yaw, pitch;
    }
}
