package gg.resona.dungeon.data;

import gg.resona.data.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Weekly rift leaderboards. Seasons are never deleted: last weeks stay readable as archives.
 * <ul>
 *   <li>{@code resona_rift_best}: one row per character and class per season, its best timed clear. Class boards.</li>
 *   <li>{@code resona_rift_runs}: every timed clear. Party boards rank runs by party size, each group (same characters)
 *       once at its best run.</li>
 *   <li>{@code resona_rift_seasons}: start, end and modifiers of every season seen.</li>
 * </ul>
 * Ranking: higher tier first, then faster time, then earlier clear.
 */
public final class LeaderboardRepo {

    public static final List<String> MIGRATIONS = List.of(
            """
            CREATE TABLE IF NOT EXISTS resona_rift_best (
              season INT NOT NULL,
              class_id VARCHAR(32) NOT NULL,
              character_id BIGINT NOT NULL,
              account VARCHAR(36) NOT NULL,
              name VARCHAR(32) NOT NULL,
              tier INT NOT NULL,
              time_ms BIGINT NOT NULL,
              party INT NOT NULL,
              theme VARCHAR(64) NOT NULL,
              run_id VARCHAR(36) NOT NULL,
              cleared_at BIGINT NOT NULL,
              PRIMARY KEY (season, class_id, character_id)
            );
            CREATE INDEX idx_rift_best_board ON resona_rift_best(season, class_id, tier, time_ms);
            CREATE TABLE IF NOT EXISTS resona_rift_runs (
              id {AUTO_ID},
              season INT NOT NULL,
              run_id VARCHAR(36) NOT NULL,
              tier INT NOT NULL,
              time_ms BIGINT NOT NULL,
              party INT NOT NULL,
              theme VARCHAR(64) NOT NULL,
              modifiers VARCHAR(255) NOT NULL,
              members VARCHAR(512) NOT NULL,
              classes VARCHAR(255) NOT NULL,
              cleared_at BIGINT NOT NULL
            );
            CREATE INDEX idx_rift_runs_board ON resona_rift_runs(season, party, tier, time_ms);
            CREATE TABLE IF NOT EXISTS resona_rift_seasons (
              season INT NOT NULL PRIMARY KEY,
              starts_at BIGINT NOT NULL,
              ends_at BIGINT NOT NULL,
              modifiers VARCHAR(255) NOT NULL
            );
            """,
            // 2: party identity (sorted character ids) so a party board lists each group once, at its best run
            """
            ALTER TABLE resona_rift_runs ADD COLUMN member_ids VARCHAR(255) NOT NULL DEFAULT '';
            """
    );

    /** A leaderboard line. For party boards {@code name} lists every member and {@code classes} their classes. */
    public record Row(int rank, String name, String classes, int tier, long timeMillis, int party, String theme,
                      long characterId, long clearedAt) {
    }

    public record Member(long characterId, String account, String name, String classId) {
    }

    public record SeasonRow(int season, long startsAt, long endsAt, String modifiers) {
    }

    /** A member's class-board rank after a clear; {@code improved} when this clear became their season best. */
    public record Rank(int rank, boolean improved) {
    }

    /** Party rank of a clear; 0 when the same group already has an equal or better run this season. */
    public record PartyRank(int rank) {
    }

    /** Identity of a group: sorted character ids, or sorted names for rows written before ids were stored. */
    public static String groupKey(String memberIds, String names) {
        String src = memberIds != null && !memberIds.isBlank() ? memberIds : "n:" + (names == null ? "" : names);
        boolean byName = src.startsWith("n:");
        String body = byName ? src.substring(2) : src;
        String[] parts = body.split(byName ? ",\\s*" : ",");
        java.util.Arrays.sort(parts);
        return (byName ? "n:" : "") + String.join(",", parts);
    }

    public static String memberIds(List<Member> members) {
        List<Long> ids = new ArrayList<>();
        for (Member m : members) ids.add(m.characterId());
        java.util.Collections.sort(ids);
        StringBuilder b = new StringBuilder();
        for (long id : ids) {
            if (!b.isEmpty()) b.append(',');
            b.append(id);
        }
        return b.toString();
    }

    private record Cached(long at, List<Row> rows) {
    }

    private final Database db;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private volatile long cacheMillis = 20_000;

    public LeaderboardRepo(Database db) {
        this.db = db;
    }

    public void cacheSeconds(int s) {
        cacheMillis = s * 1000L;
    }

    public void invalidate() {
        cache.clear();
    }

    /** Records a timed clear for every eligible member. Completes with each member's class-board rank. */
    public CompletableFuture<Map<Long, Rank>> record(int season, String runId, int tier, long timeMillis, String theme,
                                                     String modifiers, List<Member> members, long now) {
        String ids = memberIds(members);
        return db.transaction(c -> {
            Map<Long, Rank> ranks = new java.util.HashMap<>();
            Map<Long, Boolean> improved = new java.util.HashMap<>();
            StringBuilder names = new StringBuilder(), classes = new StringBuilder();
            for (Member m : members) {
                if (!names.isEmpty()) {
                    names.append(", ");
                    classes.append(',');
                }
                names.append(m.name());
                classes.append(m.classId());
                improved.put(m.characterId(), upsertBest(c, season, m, tier, timeMillis, members.size(), theme, runId, now));
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_rift_runs(season, run_id, tier, time_ms, party, theme, "
                    + "modifiers, members, classes, cleared_at, member_ids) VALUES (?,?,?,?,?,?,?,?,?,?,?)")) {
                ps.setInt(1, season);
                ps.setString(2, runId);
                ps.setInt(3, tier);
                ps.setLong(4, timeMillis);
                ps.setInt(5, members.size());
                ps.setString(6, theme);
                ps.setString(7, cut(modifiers, 255));
                ps.setString(8, cut(names.toString(), 512));
                ps.setString(9, cut(classes.toString(), 255));
                ps.setLong(10, now);
                ps.setString(11, cut(ids, 255));
                ps.executeUpdate();
            }
            for (Member m : members) {
                ranks.put(m.characterId(), new Rank(classRank(c, season, m.classId(), m.characterId()),
                        improved.getOrDefault(m.characterId(), false)));
            }
            return ranks;
        }).whenComplete((r, t) -> invalidate());
    }

    /** Returns true when the clear became the character's best for the season (new row or better run). */
    private static boolean upsertBest(Connection c, int season, Member m, int tier, long time, int party, String theme,
                                      String runId, long now) throws SQLException {
        int oldTier = -1;
        long oldTime = 0;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT tier, time_ms FROM resona_rift_best WHERE season = ? AND class_id = ? AND character_id = ?")) {
            ps.setInt(1, season);
            ps.setString(2, m.classId());
            ps.setLong(3, m.characterId());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    oldTier = rs.getInt(1);
                    oldTime = rs.getLong(2);
                }
            }
        }
        if (oldTier < 0) {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_rift_best(season, class_id, character_id, account, name, "
                    + "tier, time_ms, party, theme, run_id, cleared_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)")) {
                ps.setInt(1, season);
                ps.setString(2, m.classId());
                ps.setLong(3, m.characterId());
                ps.setString(4, m.account());
                ps.setString(5, cut(m.name(), 32));
                ps.setInt(6, tier);
                ps.setLong(7, time);
                ps.setInt(8, party);
                ps.setString(9, theme);
                ps.setString(10, runId);
                ps.setLong(11, now);
                ps.executeUpdate();
            }
            return true;
        } else if (tier > oldTier || tier == oldTier && time < oldTime) {
            try (PreparedStatement ps = c.prepareStatement("UPDATE resona_rift_best SET name = ?, tier = ?, time_ms = ?, party = ?, "
                    + "theme = ?, run_id = ?, cleared_at = ? WHERE season = ? AND class_id = ? AND character_id = ?")) {
                ps.setString(1, cut(m.name(), 32));
                ps.setInt(2, tier);
                ps.setLong(3, time);
                ps.setInt(4, party);
                ps.setString(5, theme);
                ps.setString(6, runId);
                ps.setLong(7, now);
                ps.setInt(8, season);
                ps.setString(9, m.classId());
                ps.setLong(10, m.characterId());
                ps.executeUpdate();
            }
            return true;
        }
        return false;
    }

    private static int classRank(Connection c, int season, String classId, long characterId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM resona_rift_best b, resona_rift_best me "
                + "WHERE me.season = ? AND me.class_id = ? AND me.character_id = ? AND b.season = me.season AND b.class_id = me.class_id "
                + "AND (b.tier > me.tier OR (b.tier = me.tier AND b.time_ms < me.time_ms))")) {
            ps.setInt(1, season);
            ps.setString(2, classId);
            ps.setLong(3, characterId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) + 1 : 0;
            }
        }
    }

    /**
     * Rank of a recorded run on its party board (1-based), counting every other group once at its best. 0 when the
     * same group already holds an equal or better run this season (nothing new to announce).
     */
    public CompletableFuture<PartyRank> partyRank(int season, String runId, int party, int tier, long timeMillis,
                                                  List<Member> members) {
        String own = groupKey(memberIds(members), null);
        return db.async(c -> {
            java.util.Set<String> ahead = new java.util.HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT member_ids, members FROM resona_rift_runs WHERE season = ? "
                    + "AND party = ? AND (tier > ? OR (tier = ? AND time_ms <= ?)) AND run_id <> ?")) {
                ps.setInt(1, season);
                ps.setInt(2, party);
                ps.setInt(3, tier);
                ps.setInt(4, tier);
                ps.setLong(5, timeMillis);
                ps.setString(6, runId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) ahead.add(groupKey(rs.getString(1), rs.getString(2)));
                }
            }
            return ahead.contains(own) ? new PartyRank(0) : new PartyRank(ahead.size() + 1);
        });
    }

    /** Class board: best clear per character of a class. */
    public CompletableFuture<List<Row>> classBoard(int season, String classId, int limit) {
        String key = "c:" + season + ":" + classId + ":" + limit;
        Cached hit = cache.get(key);
        if (hit != null && System.currentTimeMillis() - hit.at() < cacheMillis) return CompletableFuture.completedFuture(hit.rows());
        return db.async(c -> {
            List<Row> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT name, class_id, tier, time_ms, party, theme, character_id, cleared_at "
                    + "FROM resona_rift_best WHERE season = ? AND class_id = ? ORDER BY tier DESC, time_ms ASC, cleared_at ASC LIMIT ?")) {
                ps.setInt(1, season);
                ps.setString(2, classId);
                ps.setInt(3, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new Row(out.size() + 1, rs.getString(1), rs.getString(2), rs.getInt(3), rs.getLong(4), rs.getInt(5),
                                rs.getString(6), rs.getLong(7), rs.getLong(8)));
                    }
                }
            }
            cache.put(key, new Cached(System.currentTimeMillis(), List.copyOf(out)));
            return List.copyOf(out);
        });
    }

    /** Party board: fastest runs of a party size. */
    public CompletableFuture<List<Row>> partyBoard(int season, int party, int limit) {
        String key = "p:" + season + ":" + party + ":" + limit;
        Cached hit = cache.get(key);
        if (hit != null && System.currentTimeMillis() - hit.at() < cacheMillis) return CompletableFuture.completedFuture(hit.rows());
        return db.async(c -> {
            List<Row> out = new ArrayList<>();
            // each group once, at its best run: read ahead in rank order and skip groups already listed
            java.util.Set<String> seen = new java.util.HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT members, classes, tier, time_ms, party, theme, cleared_at, member_ids "
                    + "FROM resona_rift_runs WHERE season = ? AND party = ? ORDER BY tier DESC, time_ms ASC, cleared_at ASC LIMIT ?")) {
                ps.setInt(1, season);
                ps.setInt(2, party);
                ps.setInt(3, Math.min(2000, limit * 40));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next() && out.size() < limit) {
                        if (!seen.add(groupKey(rs.getString(8), rs.getString(1)))) continue;
                        out.add(new Row(out.size() + 1, rs.getString(1), rs.getString(2), rs.getInt(3), rs.getLong(4), rs.getInt(5),
                                rs.getString(6), 0, rs.getLong(7)));
                    }
                }
            }
            cache.put(key, new Cached(System.currentTimeMillis(), List.copyOf(out)));
            return List.copyOf(out);
        });
    }

    /** Stores a season row once (start, end and its modifiers) so archives can show what the week was. */
    public CompletableFuture<Void> ensureSeason(int season, long startsAt, long endsAt, String modifiers) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM resona_rift_seasons WHERE season = ?")) {
                ps.setInt(1, season);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return null;
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO resona_rift_seasons(season, starts_at, ends_at, modifiers) VALUES (?,?,?,?)")) {
                ps.setInt(1, season);
                ps.setLong(2, startsAt);
                ps.setLong(3, endsAt);
                ps.setString(4, cut(modifiers, 255));
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Seasons with stored data, newest first. */
    public CompletableFuture<List<SeasonRow>> seasons(int limit) {
        return db.async(c -> {
            List<SeasonRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT season, starts_at, ends_at, modifiers FROM resona_rift_seasons ORDER BY season DESC LIMIT ?")) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) out.add(new SeasonRow(rs.getInt(1), rs.getLong(2), rs.getLong(3), rs.getString(4)));
                }
            }
            return out;
        });
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
