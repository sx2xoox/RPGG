package gg.resona.social.guild;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A guild as held in memory (loaded at enable, written through on every change). Main thread. The mutators are for
 * {@link gg.resona.social.GuildService} only, which persists every change; other code treats a guild as read-only.
 */
public final class Guild {

    /** Weekly goal state of the current reset week. */
    public static final class Goal {
        private final GuildGoalDef def;
        private long progress;
        private boolean completed;

        public Goal(GuildGoalDef def, long progress, boolean completed) {
            this.def = def;
            this.progress = progress;
            this.completed = completed;
        }

        public GuildGoalDef def() {
            return def;
        }

        public long progress() {
            return progress;
        }

        public boolean completed() {
            return completed;
        }

        public void progress(long p) {
            this.progress = p;
        }

        public void complete() {
            this.completed = true;
        }
    }

    private final long id;
    private final String name;
    private final String tag;
    private final long createdAt;
    private int level;
    private long xp;
    private String motd;
    private long treasury;
    private final RankTable ranks;
    private final Map<Long, GuildMember> members = new LinkedHashMap<>();
    private int goalWeek = Integer.MIN_VALUE;
    private final List<Goal> goals = new ArrayList<>();
    private long pendingXp;

    public Guild(long id, String name, String tag, long createdAt, int level, long xp, String motd, long treasury, RankTable ranks) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.createdAt = createdAt;
        this.level = level;
        this.xp = xp;
        this.motd = motd == null ? "" : motd;
        this.treasury = treasury;
        this.ranks = ranks;
    }

    public long id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String tag() {
        return tag;
    }

    public long createdAt() {
        return createdAt;
    }

    public int level() {
        return level;
    }

    public long xp() {
        return xp;
    }

    public String motd() {
        return motd;
    }

    public long treasury() {
        return treasury;
    }

    public RankTable ranks() {
        return ranks;
    }

    public Collection<GuildMember> members() {
        return List.copyOf(members.values());
    }

    public int size() {
        return members.size();
    }

    public Optional<GuildMember> member(long charId) {
        return Optional.ofNullable(members.get(charId));
    }

    public Optional<GuildMember> memberByName(String n) {
        for (GuildMember m : members.values()) if (m.name().equalsIgnoreCase(n)) return Optional.of(m);
        return Optional.empty();
    }

    public GuildMember master() {
        for (GuildMember m : members.values()) if (m.rank() == GuildRank.MASTER) return m;
        return null;
    }

    /** Members sorted by rank (high first), then name. */
    public List<GuildMember> roster() {
        List<GuildMember> out = new ArrayList<>(members.values());
        out.sort(Comparator.comparing((GuildMember m) -> m.rank()).reversed().thenComparing(GuildMember::name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    public boolean has(GuildMember m, GuildPermission p) {
        return ranks.has(m.rank(), p);
    }

    public int goalWeek() {
        return goalWeek;
    }

    public List<Goal> goals() {
        return List.copyOf(goals);
    }

    // ------------------------------------------------------------------ mutators (GuildService only)

    public void level(int l, long x) {
        this.level = l;
        this.xp = x;
    }

    public void motd(String m) {
        this.motd = m;
    }

    public void treasury(long t) {
        this.treasury = t;
    }

    public void put(GuildMember m) {
        members.put(m.charId(), m);
    }

    public GuildMember remove(long charId) {
        return members.remove(charId);
    }

    public void goals(int week, List<Goal> g) {
        this.goalWeek = week;
        goals.clear();
        goals.addAll(g);
    }

    public void addPendingXp(long x) {
        pendingXp += x;
    }

    public long drainPendingXp() {
        long p = pendingXp;
        pendingXp = 0;
        return p;
    }
}
