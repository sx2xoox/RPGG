package gg.resona.social.guild;

import gg.resona.data.Dialect;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SQL of the guild tables. Every method runs on the database thread inside a transaction opened by the caller.
 * Steps of {@link #STEPS} are append-only.
 *
 * <ul>
 *   <li>{@code resona_social_guilds}: one row per guild; unique folded name and tag keys make two guilds with the same
 *       name impossible even under concurrent creation.</li>
 *   <li>{@code resona_social_guild_members}: primary key = character id, so a character can be in one guild only.</li>
 *   <li>{@code resona_social_guild_ranks}: the permission matrix per guild (master is fixed and not stored).</li>
 *   <li>{@code resona_social_guild_bank}: one stack per (guild, tab, slot); {@code version} guards concurrent moves.</li>
 *   <li>{@code resona_social_guild_withdrawals}: items and gold taken per member per reset day (daily limits).</li>
 *   <li>{@code resona_social_guild_logs}: guild history (joins, ranks, bank, treasury, goals), purged after
 *       {@code guild.log-days}.</li>
 *   <li>{@code resona_social_guild_goals}: weekly goal progress.</li>
 *   <li>{@code resona_social_mutes}: chat mutes by account.</li>
 *   <li>{@code resona_social_friend_ops}: friend removals waiting for an offline player.</li>
 * </ul>
 */
public final class GuildRepository {

    public static final List<String> STEPS = List.of(
            """
            CREATE TABLE IF NOT EXISTS resona_social_guilds (
              id {AUTO_ID},
              name VARCHAR(48) NOT NULL,
              name_key VARCHAR(64) NOT NULL,
              tag VARCHAR(16) NOT NULL,
              tag_key VARCHAR(32) NOT NULL,
              level INT NOT NULL DEFAULT 1,
              xp BIGINT NOT NULL DEFAULT 0,
              motd VARCHAR(512) NOT NULL DEFAULT '',
              treasury BIGINT NOT NULL DEFAULT 0,
              created_at BIGINT NOT NULL
            );
            CREATE UNIQUE INDEX ux_social_guild_name ON resona_social_guilds(name_key);
            CREATE UNIQUE INDEX ux_social_guild_tag ON resona_social_guilds(tag_key);
            CREATE TABLE IF NOT EXISTS resona_social_guild_members (
              char_id BIGINT NOT NULL PRIMARY KEY,
              guild_id BIGINT NOT NULL,
              account VARCHAR(36) NOT NULL,
              name VARCHAR(32) NOT NULL,
              class_id VARCHAR(48),
              level INT NOT NULL DEFAULT 1,
              rank_id VARCHAR(16) NOT NULL,
              joined_at BIGINT NOT NULL,
              contribution BIGINT NOT NULL DEFAULT 0,
              week_contribution BIGINT NOT NULL DEFAULT 0,
              week_index INT NOT NULL DEFAULT 0,
              last_seen BIGINT NOT NULL DEFAULT 0
            );
            CREATE INDEX idx_social_gm_guild ON resona_social_guild_members(guild_id);
            CREATE TABLE IF NOT EXISTS resona_social_guild_ranks (
              guild_id BIGINT NOT NULL,
              rank_id VARCHAR(16) NOT NULL,
              perms BIGINT NOT NULL,
              bank_items_day INT NOT NULL,
              treasury_day BIGINT NOT NULL,
              PRIMARY KEY (guild_id, rank_id)
            );
            CREATE TABLE IF NOT EXISTS resona_social_guild_bank (
              guild_id BIGINT NOT NULL,
              tab INT NOT NULL,
              slot INT NOT NULL,
              item {BLOB} NOT NULL,
              version INT NOT NULL DEFAULT 0,
              updated_at BIGINT NOT NULL,
              PRIMARY KEY (guild_id, tab, slot)
            );
            CREATE TABLE IF NOT EXISTS resona_social_guild_withdrawals (
              guild_id BIGINT NOT NULL,
              char_id BIGINT NOT NULL,
              day INT NOT NULL,
              items INT NOT NULL DEFAULT 0,
              gold BIGINT NOT NULL DEFAULT 0,
              PRIMARY KEY (guild_id, char_id, day)
            );
            CREATE TABLE IF NOT EXISTS resona_social_guild_logs (
              id {AUTO_ID},
              guild_id BIGINT NOT NULL,
              at BIGINT NOT NULL,
              kind VARCHAR(24) NOT NULL,
              actor VARCHAR(32),
              target VARCHAR(64),
              amount BIGINT NOT NULL DEFAULT 0,
              detail VARCHAR(256)
            );
            CREATE INDEX idx_social_glog ON resona_social_guild_logs(guild_id, at);
            CREATE TABLE IF NOT EXISTS resona_social_guild_goals (
              guild_id BIGINT NOT NULL,
              week INT NOT NULL,
              goal_id VARCHAR(64) NOT NULL,
              progress BIGINT NOT NULL DEFAULT 0,
              completed INT NOT NULL DEFAULT 0,
              PRIMARY KEY (guild_id, week, goal_id)
            );
            CREATE TABLE IF NOT EXISTS resona_social_mutes (
              account VARCHAR(36) NOT NULL PRIMARY KEY,
              until_at BIGINT NOT NULL,
              reason VARCHAR(256),
              by_name VARCHAR(32),
              at BIGINT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS resona_social_friend_ops (
              id {AUTO_ID},
              target VARCHAR(36) NOT NULL,
              source VARCHAR(36) NOT NULL,
              kind VARCHAR(16) NOT NULL,
              at BIGINT NOT NULL
            );
            CREATE INDEX idx_social_friend_ops ON resona_social_friend_ops(target)
            """);

    /** A guild with its members, rank matrix overrides and goal rows of {@code week}. */
    public record Loaded(Guild guild, List<GoalRow> goals) {
    }

    public record GoalRow(String goalId, long progress, boolean completed) {
    }

    public record BankRow(int tab, int slot, byte[] item, int version) {
    }

    public record LogRow(long at, String kind, String actor, String target, long amount, String detail) {
    }

    public record Withdrawn(int items, long gold) {
        public static final Withdrawn NONE = new Withdrawn(0, 0);
    }

    public record Removed(long guildId, long charId, String name) {
    }

    private final Dialect dialect;

    public GuildRepository(Dialect dialect) {
        this.dialect = dialect;
    }

    // ------------------------------------------------------------------ load

    public List<Loaded> loadAll(Connection c, Map<GuildRank, RankSettings> defaults, int week) throws SQLException {
        Map<Long, Guild> guilds = new HashMap<>();
        Map<Long, Map<GuildRank, RankSettings>> ranks = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT guild_id, rank_id, perms, bank_items_day, treasury_day FROM resona_social_guild_ranks");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                GuildRank r = GuildRank.parse(rs.getString(2));
                if (r == null || r == GuildRank.MASTER) continue;
                ranks.computeIfAbsent(rs.getLong(1), k -> new EnumMap<>(GuildRank.class))
                        .put(r, new RankSettings(GuildPermission.fromMask(rs.getLong(3)), rs.getInt(4), rs.getLong(5)));
            }
        }
        List<Guild> order = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, name, tag, level, xp, motd, treasury, created_at FROM resona_social_guilds ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long id = rs.getLong(1);
                Map<GuildRank, RankSettings> m = new EnumMap<>(defaults);
                Map<GuildRank, RankSettings> own = ranks.get(id);
                if (own != null) m.putAll(own);
                Guild g = new Guild(id, rs.getString(2), rs.getString(3), rs.getLong(8), rs.getInt(4), rs.getLong(5), rs.getString(6),
                        rs.getLong(7), new RankTable(m));
                guilds.put(id, g);
                order.add(g);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT char_id, guild_id, account, name, class_id, level, rank_id, joined_at, contribution, "
                + "week_contribution, week_index, last_seen FROM resona_social_guild_members ORDER BY joined_at");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Guild g = guilds.get(rs.getLong(2));
                if (g == null) continue;
                GuildRank r = GuildRank.parse(rs.getString(7));
                g.put(new GuildMember(rs.getLong(1), UUID.fromString(rs.getString(3)), rs.getString(4), rs.getString(5), rs.getInt(6),
                        r == null ? GuildRank.RECRUIT : r, rs.getLong(8), rs.getLong(9), rs.getLong(10), rs.getInt(11), rs.getLong(12)));
            }
        }
        Map<Long, List<GoalRow>> goals = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT guild_id, goal_id, progress, completed FROM resona_social_guild_goals WHERE week = ?")) {
            ps.setInt(1, week);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) goals.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>())
                        .add(new GoalRow(rs.getString(2), rs.getLong(3), rs.getInt(4) != 0));
            }
        }
        List<Loaded> out = new ArrayList<>();
        for (Guild g : order) out.add(new Loaded(g, goals.getOrDefault(g.id(), List.of())));
        return out;
    }

    /** Removes members whose character was deleted; returns them. */
    public List<Removed> pruneDeleted(Connection c) throws SQLException {
        List<Removed> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT m.guild_id, m.char_id, m.name FROM resona_social_guild_members m "
                + "LEFT JOIN resona_characters ch ON ch.id = m.char_id WHERE ch.id IS NULL OR ch.deleted <> 0");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(new Removed(rs.getLong(1), rs.getLong(2), rs.getString(3)));
        }
        try (PreparedStatement del = c.prepareStatement("DELETE FROM resona_social_guild_members WHERE char_id = ?")) {
            for (Removed r : out) {
                del.setLong(1, r.charId());
                del.addBatch();
            }
            if (!out.isEmpty()) del.executeBatch();
        }
        return out;
    }

    // ------------------------------------------------------------------ guilds

    /** Inserts a guild and its master; -1 when the name or tag is taken or the character already has a guild. */
    public long create(Connection c, String name, String tag, GuildMember master, Map<GuildRank, RankSettings> ranks, long now) throws SQLException {
        String nameKey = GuildNameRules.key(name);
        String tagKey = GuildNameRules.key(tag);
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM resona_social_guilds WHERE name_key = ? OR tag_key = ?")) {
            ps.setString(1, nameKey);
            ps.setString(2, tagKey);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return -1;
            }
        }
        if (guildOf(c, master.charId()) != 0) return -1;
        long id;
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_guilds (name, name_key, tag, tag_key, level, xp, motd, treasury, created_at) "
                + "VALUES (?, ?, ?, ?, 1, 0, '', 0, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, nameKey);
            ps.setString(3, tag);
            ps.setString(4, tagKey);
            ps.setLong(5, now);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) throw new SQLException("no generated guild id");
                id = rs.getLong(1);
            }
        }
        insertMember(c, id, master);
        for (Map.Entry<GuildRank, RankSettings> e : ranks.entrySet()) saveRank(c, id, e.getKey(), e.getValue());
        return id;
    }

    public void delete(Connection c, long guildId) throws SQLException {
        for (String t : List.of("resona_social_guild_members", "resona_social_guild_ranks", "resona_social_guild_bank",
                "resona_social_guild_withdrawals", "resona_social_guild_logs", "resona_social_guild_goals")) {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + t + " WHERE guild_id = ?")) {
                ps.setLong(1, guildId);
                ps.executeUpdate();
            }
        }
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_social_guilds WHERE id = ?")) {
            ps.setLong(1, guildId);
            ps.executeUpdate();
        }
    }

    public int bankCount(Connection c, long guildId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM resona_social_guild_bank WHERE guild_id = ?")) {
            ps.setLong(1, guildId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public long treasury(Connection c, long guildId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT treasury FROM resona_social_guilds WHERE id = ?")) {
            ps.setLong(1, guildId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : -1;
            }
        }
    }

    public void saveLevel(Connection c, long guildId, int level, long xp) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_social_guilds SET level = ?, xp = ? WHERE id = ?")) {
            ps.setInt(1, level);
            ps.setLong(2, xp);
            ps.setLong(3, guildId);
            ps.executeUpdate();
        }
    }

    public void saveMotd(Connection c, long guildId, String motd) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_social_guilds SET motd = ? WHERE id = ?")) {
            ps.setString(1, motd);
            ps.setLong(2, guildId);
            ps.executeUpdate();
        }
    }

    /** Adds to the treasury unless it would pass {@code max}; returns the new balance or -1. */
    public long treasuryAdd(Connection c, long guildId, long amount, long max) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_social_guilds SET treasury = treasury + ? WHERE id = ? AND treasury <= ?")) {
            ps.setLong(1, amount);
            ps.setLong(2, guildId);
            ps.setLong(3, max - amount);
            if (ps.executeUpdate() != 1) return -1;
        }
        return treasury(c, guildId);
    }

    /** Takes from the treasury when it holds enough; returns the new balance or -1. */
    public long treasuryTake(Connection c, long guildId, long amount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_social_guilds SET treasury = treasury - ? WHERE id = ? AND treasury >= ?")) {
            ps.setLong(1, amount);
            ps.setLong(2, guildId);
            ps.setLong(3, amount);
            if (ps.executeUpdate() != 1) return -1;
        }
        return treasury(c, guildId);
    }

    // ------------------------------------------------------------------ members

    /** Guild id of a character in the database (0 = none). */
    public long guildOf(Connection c, long charId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT guild_id FROM resona_social_guild_members WHERE char_id = ?")) {
            ps.setLong(1, charId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    public void insertMember(Connection c, long guildId, GuildMember m) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_guild_members (char_id, guild_id, account, name, class_id, level, "
                + "rank_id, joined_at, contribution, week_contribution, week_index, last_seen) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, 0, 0, ?)")) {
            ps.setLong(1, m.charId());
            ps.setLong(2, guildId);
            ps.setString(3, m.account().toString());
            ps.setString(4, m.name());
            ps.setString(5, m.classId());
            ps.setInt(6, m.level());
            ps.setString(7, m.rank().id());
            ps.setLong(8, m.joinedAt());
            ps.setLong(9, m.lastSeen());
            ps.executeUpdate();
        }
    }

    public boolean deleteMember(Connection c, long guildId, long charId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_social_guild_members WHERE guild_id = ? AND char_id = ?")) {
            ps.setLong(1, guildId);
            ps.setLong(2, charId);
            return ps.executeUpdate() == 1;
        }
    }

    public void saveRankOf(Connection c, long charId, GuildRank rank) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_social_guild_members SET rank_id = ? WHERE char_id = ?")) {
            ps.setString(1, rank.id());
            ps.setLong(2, charId);
            ps.executeUpdate();
        }
    }

    /** Writes the mutable member columns (name, class, level, contribution, last seen). */
    public void saveMember(Connection c, GuildMember m) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_social_guild_members SET name = ?, class_id = ?, level = ?, contribution = ?, "
                + "week_contribution = ?, week_index = ?, last_seen = ? WHERE char_id = ?")) {
            ps.setString(1, m.name());
            ps.setString(2, m.classId());
            ps.setInt(3, m.level());
            ps.setLong(4, m.contribution());
            ps.setLong(5, m.weekContributionRaw());
            ps.setInt(6, m.weekIndex());
            ps.setLong(7, m.lastSeen());
            ps.setLong(8, m.charId());
            ps.executeUpdate();
        }
    }

    public void saveRank(Connection c, long guildId, GuildRank rank, RankSettings s) throws SQLException {
        if (rank == GuildRank.MASTER) return;
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_guild_ranks (guild_id, rank_id, perms, bank_items_day, treasury_day) "
                + "VALUES (?, ?, ?, ?, ?)" + dialect.upsertSuffix("guild_id, rank_id", "perms", "bank_items_day", "treasury_day"))) {
            ps.setLong(1, guildId);
            ps.setString(2, rank.id());
            ps.setLong(3, s.mask());
            ps.setInt(4, s.bankItemsPerDay());
            ps.setLong(5, s.treasuryPerDay());
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------ daily withdrawals

    public Withdrawn withdrawn(Connection c, long guildId, long charId, int day) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT items, gold FROM resona_social_guild_withdrawals WHERE guild_id = ? AND char_id = ? AND day = ?")) {
            ps.setLong(1, guildId);
            ps.setLong(2, charId);
            ps.setInt(3, day);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Withdrawn(rs.getInt(1), rs.getLong(2)) : Withdrawn.NONE;
            }
        }
    }

    /** Today's withdrawals of every member of every guild (startup cache). */
    public Map<Long, Withdrawn> withdrawnToday(Connection c, int day) throws SQLException {
        Map<Long, Withdrawn> out = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT char_id, items, gold FROM resona_social_guild_withdrawals WHERE day = ?")) {
            ps.setInt(1, day);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.put(rs.getLong(1), new Withdrawn(rs.getInt(2), rs.getLong(3)));
            }
        }
        return out;
    }

    public Withdrawn addWithdrawn(Connection c, long guildId, long charId, int day, int items, long gold) throws SQLException {
        Withdrawn cur = withdrawn(c, guildId, charId, day);
        Withdrawn next = new Withdrawn(cur.items() + items, cur.gold() + gold);
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_guild_withdrawals (guild_id, char_id, day, items, gold) VALUES (?, ?, ?, ?, ?)"
                + dialect.upsertSuffix("guild_id, char_id, day", "items", "gold"))) {
            ps.setLong(1, guildId);
            ps.setLong(2, charId);
            ps.setInt(3, day);
            ps.setInt(4, next.items());
            ps.setLong(5, next.gold());
            ps.executeUpdate();
        }
        return next;
    }

    public void purgeWithdrawals(Connection c, int beforeDay) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_social_guild_withdrawals WHERE day < ?")) {
            ps.setInt(1, beforeDay);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------ bank

    public List<BankRow> bank(Connection c, long guildId) throws SQLException {
        List<BankRow> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT tab, slot, item, version FROM resona_social_guild_bank WHERE guild_id = ?")) {
            ps.setLong(1, guildId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new BankRow(rs.getInt(1), rs.getInt(2), rs.getBytes(3), rs.getInt(4)));
            }
        }
        return out;
    }

    /** Inserts into an empty slot; false when the slot is taken. */
    public boolean bankInsert(Connection c, long guildId, int tab, int slot, byte[] item, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM resona_social_guild_bank WHERE guild_id = ? AND tab = ? AND slot = ?")) {
            ps.setLong(1, guildId);
            ps.setInt(2, tab);
            ps.setInt(3, slot);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return false;
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_guild_bank (guild_id, tab, slot, item, version, updated_at) VALUES (?, ?, ?, ?, 0, ?)")) {
            ps.setLong(1, guildId);
            ps.setInt(2, tab);
            ps.setInt(3, slot);
            ps.setBytes(4, item);
            ps.setLong(5, now);
            return ps.executeUpdate() == 1;
        }
    }

    /** Replaces a stack (merge / partial take) when its version still matches. */
    public boolean bankUpdate(Connection c, long guildId, int tab, int slot, int version, byte[] item, long now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_social_guild_bank SET item = ?, version = version + 1, updated_at = ? "
                + "WHERE guild_id = ? AND tab = ? AND slot = ? AND version = ?")) {
            ps.setBytes(1, item);
            ps.setLong(2, now);
            ps.setLong(3, guildId);
            ps.setInt(4, tab);
            ps.setInt(5, slot);
            ps.setInt(6, version);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean bankDelete(Connection c, long guildId, int tab, int slot, int version) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_social_guild_bank WHERE guild_id = ? AND tab = ? AND slot = ? AND version = ?")) {
            ps.setLong(1, guildId);
            ps.setInt(2, tab);
            ps.setInt(3, slot);
            ps.setInt(4, version);
            return ps.executeUpdate() == 1;
        }
    }

    // ------------------------------------------------------------------ logs

    public void log(Connection c, long guildId, long at, String kind, String actor, String target, long amount, String detail) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_guild_logs (guild_id, at, kind, actor, target, amount, detail) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setLong(1, guildId);
            ps.setLong(2, at);
            ps.setString(3, kind);
            ps.setString(4, actor);
            ps.setString(5, cut(target, 64));
            ps.setLong(6, amount);
            ps.setString(7, cut(detail, 256));
            ps.executeUpdate();
        }
    }

    public List<LogRow> logs(Connection c, long guildId, int limit) throws SQLException {
        List<LogRow> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT at, kind, actor, target, amount, detail FROM resona_social_guild_logs WHERE guild_id = ? "
                + "ORDER BY at DESC, id DESC LIMIT ?")) {
            ps.setLong(1, guildId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new LogRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getLong(5), rs.getString(6)));
            }
        }
        return out;
    }

    public void purgeLogs(Connection c, long before) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_social_guild_logs WHERE at < ?")) {
            ps.setLong(1, before);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------ goals

    public void saveGoal(Connection c, long guildId, int week, String goalId, long progress, boolean completed) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO resona_social_guild_goals (guild_id, week, goal_id, progress, completed) VALUES (?, ?, ?, ?, ?)"
                + dialect.upsertSuffix("guild_id, week, goal_id", "progress", "completed"))) {
            ps.setLong(1, guildId);
            ps.setInt(2, week);
            ps.setString(3, goalId);
            ps.setLong(4, progress);
            ps.setInt(5, completed ? 1 : 0);
            ps.executeUpdate();
        }
    }

    public void purgeGoals(Connection c, int beforeWeek) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM resona_social_guild_goals WHERE week < ?")) {
            ps.setInt(1, beforeWeek);
            ps.executeUpdate();
        }
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
