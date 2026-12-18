package gg.resona.activity.data;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Account data {@code activity.account}: fish records and exploration bonuses. Gson POJO, main thread. */
public final class ActivityAccount {

    public Map<String, FishRecord> fish = new HashMap<>();
    /** Exploration milestones whose titles and account bonus were granted. */
    public Set<String> milestones = new HashSet<>();

    public static final class FishRecord {
        public double best;
        public int caught;
        public int big;
        public int trophies;
        public int records;
        public long at;
    }
}
