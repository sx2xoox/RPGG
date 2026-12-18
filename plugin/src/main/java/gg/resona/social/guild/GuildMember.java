package gg.resona.social.guild;

import java.util.UUID;

/** A guild member (one character). Mutable runtime copy of a {@code resona_social_guild_members} row; main
 * thread. Mutators are for {@link gg.resona.social.GuildService} only. */
public final class GuildMember {

    private final long charId;
    private final UUID account;
    private String name;
    private String classId;
    private int level;
    private GuildRank rank;
    private final long joinedAt;
    private long contribution;
    private long weekContribution;
    private int weekIndex;
    private long lastSeen;
    /** Contribution not yet written to the database. */
    private long pendingContribution;

    public GuildMember(long charId, UUID account, String name, String classId, int level, GuildRank rank, long joinedAt,
                       long contribution, long weekContribution, int weekIndex, long lastSeen) {
        this.charId = charId;
        this.account = account;
        this.name = name;
        this.classId = classId;
        this.level = level;
        this.rank = rank;
        this.joinedAt = joinedAt;
        this.contribution = contribution;
        this.weekContribution = weekContribution;
        this.weekIndex = weekIndex;
        this.lastSeen = lastSeen;
    }

    public long charId() {
        return charId;
    }

    public UUID account() {
        return account;
    }

    public String name() {
        return name;
    }

    public String classId() {
        return classId;
    }

    public int level() {
        return level;
    }

    public GuildRank rank() {
        return rank;
    }

    public long joinedAt() {
        return joinedAt;
    }

    public long contribution() {
        return contribution;
    }

    /** Contribution this reset week ({@code week} = the current week index). */
    public long weekContribution(int week) {
        return weekIndex == week ? weekContribution : 0;
    }

    public int weekIndex() {
        return weekIndex;
    }

    public long lastSeen() {
        return lastSeen;
    }

    public void rank(GuildRank r) {
        this.rank = r;
    }

    public void seen(String name, String classId, int level, long now) {
        this.name = name;
        this.classId = classId;
        this.level = level;
        this.lastSeen = now;
    }

    public void contribute(long amount, int week) {
        if (amount <= 0) return;
        if (weekIndex != week) {
            weekIndex = week;
            weekContribution = 0;
        }
        contribution += amount;
        weekContribution += amount;
        pendingContribution += amount;
    }

    public long drainPending() {
        long p = pendingContribution;
        pendingContribution = 0;
        return p;
    }

    public void restorePending(long amount) {
        pendingContribution += amount;
    }

    public long weekContributionRaw() {
        return weekContribution;
    }
}
