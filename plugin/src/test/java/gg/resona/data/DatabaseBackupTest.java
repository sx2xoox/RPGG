package gg.resona.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gg.resona.data.DatabaseBackup.Entry;
import gg.resona.data.DatabaseBackup.Kind;
import gg.resona.data.DatabaseBackup.Retention;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseBackupTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 21, 0);

    @TempDir
    Path dir;

    private Connection connect(Path f) throws Exception {
        return DriverManager.getConnection("jdbc:sqlite:" + f);
    }

    private DatabaseBackup backup(Retention r) {
        return new DatabaseBackup(dir.resolve("resona.db").toFile(), dir.resolve("backups").toFile(), r);
    }

    private static int rows(Connection c) throws Exception {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM t")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    @Test
    void snapshotHoldsCommittedWalDataOnlyWhileTheServerKeepsWriting() throws Exception {
        try (Connection live = connect(dir.resolve("resona.db")); Statement st = live.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("CREATE TABLE t (x INT)");
            st.execute("INSERT INTO t VALUES (1)");
            live.setAutoCommit(false);
            st.execute("INSERT INTO t VALUES (2)"); // half of a transaction, as in the middle of a trade
            Entry e = backup(new Retention(5, 5, 5)).create(Kind.AUTO, NOW);
            live.commit();
            assertEquals(2, rows(live));
            try (Connection copy = connect(e.file())) {
                assertEquals(1, rows(copy));
            }
        }
    }

    @Test
    void damagedDatabaseNeverReplacesOrPrunesGoodBackups() throws Exception {
        try (Connection c = connect(dir.resolve("resona.db")); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE t (x INT)");
        }
        DatabaseBackup b = backup(new Retention(1, 0, 1));
        Entry good = b.create(Kind.AUTO, NOW);
        Files.write(dir.resolve("resona.db"), new byte[8192]);
        Files.writeString(dir.resolve("resona.db"), "not a database, not a database, not a database");
        assertThrows(Exception.class, () -> b.create(Kind.AUTO, NOW.plusHours(1)));
        assertEquals(List.of(good), b.list());
        try (var files = Files.list(dir.resolve("backups"))) {
            assertEquals(1, files.count(), "no half-made copy left behind");
        }
    }

    @Test
    void keepsRecentDailyUpdateAndEveryManualBackup() {
        List<Entry> all = new ArrayList<>();
        for (int h = 0; h < 24 * 10; h++) all.add(entry(NOW.minusHours(h), Kind.AUTO));
        for (int d = 0; d < 4; d++) all.add(entry(NOW.minusDays(d).plusMinutes(1), Kind.UPDATE));
        for (int d = 0; d < 30; d++) all.add(entry(NOW.minusDays(d).plusMinutes(2), Kind.MANUAL));
        all.sort(java.util.Comparator.comparing(Entry::at).reversed());
        List<Path> drop = DatabaseBackup.expired(all, new Retention(6, 3, 2));
        List<Entry> kept = all.stream().filter(e -> !drop.contains(e.file())).toList();
        assertEquals(30, kept.stream().filter(e -> e.kind() == Kind.MANUAL).count());
        assertEquals(2, kept.stream().filter(e -> e.kind() == Kind.UPDATE).count());
        // 21:00 back to 16:00 today, then the newest of each of the two days before
        assertEquals(8, kept.stream().filter(e -> e.kind() == Kind.AUTO).count());
        assertTrue(kept.stream().anyMatch(e -> e.at().equals(NOW.minusDays(2).withHour(23))));
    }

    private static Entry entry(LocalDateTime at, Kind k) {
        return new Entry(Path.of(at + "-" + k), at, k, 1);
    }

    @Test
    void noticesANewPluginJarOnce() throws Exception {
        File jar = dir.resolve("Resona.jar").toFile();
        Files.writeString(jar.toPath(), "a");
        DatabaseBackup b = backup(new Retention(1, 1, 1));
        assertTrue(b.jarChanged(jar));
        b.rememberJar(jar);
        assertFalse(b.jarChanged(jar));
        Files.writeString(jar.toPath(), "b");
        assertTrue(b.jarChanged(jar));
    }
}
