package gg.resona.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gg.resona.data.Dialect;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OnlineModeMigrationTest {

    @TempDir
    Path dir;

    private Connection open() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("resona.db"));
        try (Statement st = c.createStatement()) {
            for (String step : ProfileRepository.MIGRATIONS) {
                for (String stmt : Dialect.SQLITE.expand(step).split(";\\s*\\n")) {
                    if (!stmt.isBlank()) st.execute(stmt);
                }
            }
            st.execute("CREATE TABLE resona_eco_bank_pages (owner VARCHAR(48) PRIMARY KEY, pages INT NOT NULL)");
        }
        return c;
    }

    private static void exec(Connection c, String sql) throws Exception {
        try (Statement st = c.createStatement()) {
            st.execute(sql);
        }
    }

    private static int count(Connection c, String sql) throws Exception {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static void account(Connection c, UUID id, String name, boolean withCharacter) throws Exception {
        exec(c, "INSERT INTO resona_accounts VALUES ('" + id + "', '" + name + "', 0, 0, 0, 2, '{}')");
        if (withCharacter) {
            exec(c, "INSERT INTO resona_characters (account, slot, class_id, level, xp, paragon, paragon_xp, playtime, "
                    + "created_at, updated_at, version, deleted, data) VALUES ('" + id + "', 0, 'vanguard', 37, 5, 0, 0, 0, 0, 0, 0, 0, '{}')");
        }
    }

    @Test
    void findsOnlyOfflineAccounts() throws Exception {
        try (Connection c = open()) {
            UUID off = OnlineModeMigration.offlineUuid("Kim");
            account(c, off, "Kim", true);
            account(c, UUID.randomUUID(), "Lee", true);
            Map<UUID, String> found = OnlineModeMigration.offlineAccounts(c);
            assertEquals(Map.of(off, "Kim"), found);
        }
    }

    @Test
    void movesAccountCharactersAndSharedBank() throws Exception {
        try (Connection c = open()) {
            UUID off = OnlineModeMigration.offlineUuid("Kim");
            UUID real = UUID.randomUUID();
            account(c, off, "Kim", true);
            exec(c, "INSERT INTO resona_eco_bank_pages VALUES ('a:" + off + "', 3)");
            String r = OnlineModeMigration.move(c, off, real);
            assertTrue(r.startsWith("moved"), r);
            assertEquals(1, count(c, "SELECT COUNT(*) FROM resona_accounts WHERE uuid = '" + real + "'"));
            assertEquals(0, count(c, "SELECT COUNT(*) FROM resona_accounts WHERE uuid = '" + off + "'"));
            assertEquals(1, count(c, "SELECT COUNT(*) FROM resona_characters WHERE account = '" + real + "' AND level = 37"));
            assertEquals(1, count(c, "SELECT COUNT(*) FROM resona_eco_bank_pages WHERE owner = 'a:" + real + "'"));
            assertTrue(OnlineModeMigration.offlineAccounts(c).isEmpty(), "runs once");
        }
    }

    @Test
    void replacesAnEmptyAccountMadeBeforeTheMove() throws Exception {
        try (Connection c = open()) {
            UUID off = OnlineModeMigration.offlineUuid("Kim");
            UUID real = UUID.randomUUID();
            account(c, off, "Kim", true);
            account(c, real, "Kim", false);
            assertTrue(OnlineModeMigration.move(c, off, real).startsWith("moved"));
            assertEquals(1, count(c, "SELECT COUNT(*) FROM resona_characters WHERE account = '" + real + "'"));
        }
    }

    @Test
    void keepsARealAccountThatAlreadyPlayed() throws Exception {
        try (Connection c = open()) {
            UUID off = OnlineModeMigration.offlineUuid("Kim");
            UUID real = UUID.randomUUID();
            account(c, off, "Kim", true);
            account(c, real, "Kim", true);
            assertTrue(OnlineModeMigration.move(c, off, real).startsWith("skipped"));
            assertEquals(1, count(c, "SELECT COUNT(*) FROM resona_characters WHERE account = '" + off + "'"));
            assertEquals(1, count(c, "SELECT COUNT(*) FROM resona_characters WHERE account = '" + real + "'"));
        }
    }

    @Test
    void firstStartHasNoTablesYet() throws Exception {
        try (java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:sqlite::memory:")) {
            org.junit.jupiter.api.Assertions.assertTrue(OnlineModeMigration.offlineAccounts(c).isEmpty());
        }
    }
}
