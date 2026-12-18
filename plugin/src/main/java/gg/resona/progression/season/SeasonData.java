package gg.resona.progression.season;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Per-character season journey progress plus the archive of finished seasons. */
public final class SeasonData {
    /** Season the fields below belong to (null = none yet). */
    public String season;
    public long points;
    /** Highest tier whose rewards were paid. */
    public int rewarded;
    /** Week index the weekly fields belong to. */
    public int week = -1;
    public Map<String, Long> weekly = new HashMap<>();
    public Set<String> weeklyDone = new HashSet<>();
    public Map<String, Long> seasonal = new HashMap<>();
    public Set<String> seasonalDone = new HashSet<>();
    /** Keys seen per distinct objective ("w:<id>" weekly, "s:<id>" seasonal). */
    public Map<String, Set<String>> keys = new HashMap<>();
    public List<Archived> archive = new ArrayList<>();
    public int version = 1;

    /** A finished season. */
    public static final class Archived {
        public String season;
        public long points;
        public int tier;
        public long endedAt;

        public Archived() {
        }

        public Archived(String season, long points, int tier, long endedAt) {
            this.season = season;
            this.points = points;
            this.tier = tier;
            this.endedAt = endedAt;
        }
    }
}
