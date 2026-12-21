package gg.resona.profile;

import gg.resona.data.Database;
import gg.resona.data.Dialect;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** SQL for accounts and characters. All methods run on the DB thread (take a Connection). */
public final class ProfileRepository {

    public static final List<String> MIGRATIONS = List.of(
            """
            CREATE TABLE IF NOT EXISTS resona_accounts (
              uuid VARCHAR(36) PRIMARY KEY,
              name VARCHAR(16) NOT NULL,
              created_at BIGINT NOT NULL,
              last_login BIGINT NOT NULL,
              active_slot INT NOT NULL,
              unlocked_slots INT NOT NULL,
              data {LONGTEXT} NOT NULL
            );
            CREATE TABLE IF NOT EXISTS resona_characters (
              id {AUTO_ID},
              account VARCHAR(36) NOT NULL,
              slot INT NOT NULL,
              class_id VARCHAR(32) NOT NULL,
              level INT NOT NULL,
              xp BIGINT NOT NULL,
              paragon INT NOT NULL,
              paragon_xp BIGINT NOT NULL,
              playtime BIGINT NOT NULL,
              created_at BIGINT NOT NULL,
              updated_at BIGINT NOT NULL,
              version BIGINT NOT NULL,
              deleted INT NOT NULL DEFAULT 0,
              data {LONGTEXT} NOT NULL
            );
            CREATE INDEX idx_resona_char_account ON resona_characters(account, slot);
            CREATE INDEX idx_resona_char_level ON resona_characters(level, paragon)
            """
    );

    private final java.util.function.Supplier<Dialect> dialect;

    public ProfileRepository(Database db) {
        this.dialect = db::dialect;
    }

    /** Test seam: a repository over a bare JDBC connection with a fixed dialect. */
    ProfileRepository(Dialect dialect) {
        this.dialect = () -> dialect;
    }

    public Account loadOrCreateAccount(Connection c, UUID uuid, String name, int defaultSlots) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT name, created_at, last_login, active_slot, unlocked_slots, data FROM resona_accounts WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Account(uuid, name, rs.getLong(2), System.currentTimeMillis(), rs.getInt(4), rs.getInt(5),
                            DataContainer.decode(rs.getString(6)));
                }
            }
        }
        long now = System.currentTimeMillis();
        Account a = new Account(uuid, name, now, now, -1, defaultSlots, DataContainer.decode(null));
        saveAccount(c, a, a.data().encode());
        return a;
    }

    public void saveAccount(Connection c, Account a, String json) throws SQLException {
        Dialect d = dialect.get();
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO resona_accounts (uuid, name, created_at, last_login, active_slot, unlocked_slots, data) VALUES (?, ?, ?, ?, ?, ?, ?)"
                        + d.upsertSuffix("uuid", "name", "last_login", "active_slot", "unlocked_slots", "data"))) {
            ps.setString(1, a.uuid().toString());
            ps.setString(2, a.name());
            ps.setLong(3, a.createdAt());
            ps.setLong(4, a.lastLogin());
            ps.setInt(5, a.activeSlot());
            ps.setInt(6, a.unlockedSlots());
            ps.setString(7, json);
            ps.executeUpdate();
        }
    }

    public List<CharacterSummary> listCharacters(Connection c, UUID account) throws SQLException {
        List<CharacterSummary> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, slot, class_id, level, paragon, playtime, updated_at FROM resona_characters WHERE account = ? AND deleted = 0 ORDER BY slot")) {
            ps.setString(1, account.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new CharacterSummary(rs.getLong(1), rs.getInt(2), rs.getString(3), rs.getInt(4), rs.getInt(5),
                            rs.getLong(6), rs.getLong(7)));
                }
            }
        }
        return out;
    }

    public CharacterRecord loadCharacter(Connection c, UUID account, int slot) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id, class_id, level, xp, paragon, paragon_xp, playtime, created_at, version, data FROM resona_characters "
                        + "WHERE account = ? AND slot = ? AND deleted = 0")) {
            ps.setString(1, account.toString());
            ps.setInt(2, slot);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                CharacterRecord rec = new CharacterRecord(rs.getLong(1), account, slot, rs.getString(2), rs.getInt(3), rs.getLong(4),
                        rs.getInt(5), rs.getLong(6), rs.getLong(7), rs.getLong(8), rs.getLong(9),
                        DataContainer.decode(rs.getString(10)));
                XpCurveMigration.apply(rec);
                return rec;
            }
        }
    }

    public CharacterRecord createCharacter(Connection c, UUID account, int slot, String classId) throws SQLException {
        long now = System.currentTimeMillis();
        DataContainer fresh = DataContainer.decode(null);
        fresh.get(XpCurveMigration.KEY).curve = XpCurveMigration.CURRENT;
        String data = fresh.encode();
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO resona_characters (account, slot, class_id, level, xp, paragon, paragon_xp, playtime, created_at, updated_at, version, deleted, data) "
                        + "VALUES (?, ?, ?, 1, 0, 0, 0, 0, ?, ?, 0, 0, ?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, account.toString());
            ps.setInt(2, slot);
            ps.setString(3, classId);
            ps.setLong(4, now);
            ps.setLong(5, now);
            ps.setString(6, data);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No generated key for new character");
                return new CharacterRecord(keys.getLong(1), account, slot, classId, 1, 0, 0, 0, 0, now, 0,
                        DataContainer.decode(data));
            }
        }
    }

    /** Snapshot of a character captured on the main thread for an async write. */
    public record CharacterSnapshot(long id, String classId, int level, long xp, int paragon, long paragonXp, long playtime,
                                    long expectedVersion, String data) {
    }

    /** Optimistic write. Returns false if another writer changed the row since load. */
    public boolean saveCharacter(Connection c, CharacterSnapshot s) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE resona_characters SET class_id = ?, level = ?, xp = ?, paragon = ?, paragon_xp = ?, playtime = ?, "
                        + "updated_at = ?, version = version + 1, data = ? WHERE id = ? AND version = ?")) {
            ps.setString(1, s.classId());
            ps.setInt(2, s.level());
            ps.setLong(3, s.xp());
            ps.setInt(4, s.paragon());
            ps.setLong(5, s.paragonXp());
            ps.setLong(6, s.playtime());
            ps.setLong(7, System.currentTimeMillis());
            ps.setString(8, s.data());
            ps.setLong(9, s.id());
            ps.setLong(10, s.expectedVersion());
            return ps.executeUpdate() == 1;
        }
    }

    public void softDeleteCharacter(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE resona_characters SET deleted = 1, slot = -1 - slot WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }
}
