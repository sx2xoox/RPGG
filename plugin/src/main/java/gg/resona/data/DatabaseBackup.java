package gg.resona.data;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Snapshots of the SQLite database file. A snapshot is taken with {@code VACUUM INTO} over its own connection, so it
 * holds every committed transaction, never a half-written one, and does not hold up the writer thread. The copy is
 * written under a temporary name, checked with {@code PRAGMA quick_check} and only then given its final name; old
 * snapshots are pruned after a good new one exists, never before.
 *
 * <p>File names: {@code resona-<yyyyMMdd-HHmmss>-<kind>.db}. Anything else in the folder is left alone.
 */
public final class DatabaseBackup {

    /** Why a snapshot was taken; decides how long it is kept. */
    public enum Kind {
        /** Server start and the timer: the newest {@code keepRecent} plus the newest of each of {@code keepDays} days. */
        AUTO,
        /** First start with a different plugin jar, before anything touches the data: the newest {@code keepUpdates}. */
        UPDATE,
        /** {@code /rpgadmin backup}: never deleted. */
        MANUAL;

        String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record Entry(Path file, LocalDateTime at, Kind kind, long size) {
    }

    public record Retention(int keepRecent, int keepDays, int keepUpdates) {
        public Retention {
            keepRecent = Math.max(1, keepRecent);
            keepDays = Math.max(0, keepDays);
            keepUpdates = Math.max(1, keepUpdates);
        }
    }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final Pattern NAME = Pattern.compile("resona-(\\d{8}-\\d{6})-(auto|update|manual)\\.db");
    private static final String JAR_MARKER = "last-plugin.sha256";

    private final Path db;
    private final Path dir;
    private final Retention retention;

    public DatabaseBackup(File db, File dir, Retention retention) {
        this.db = db.toPath();
        this.dir = dir.toPath();
        this.retention = retention;
    }

    public Path dir() {
        return dir;
    }

    /** Takes, checks and files one snapshot, then prunes. Blocking; call off the main thread except at startup. */
    public synchronized Entry create(Kind kind, LocalDateTime now) throws SQLException, IOException {
        Files.createDirectories(dir);
        long need = Files.size(db);
        long free = Files.getFileStore(dir).getUsableSpace();
        if (free < need * 2) {
            throw new IOException("not enough disk space: " + (free >> 20) + " MB free, database is " + (need >> 20) + " MB");
        }
        LocalDateTime at = now.withNano(0);
        while (Files.exists(target(at, kind))) at = at.plusSeconds(1);
        Path out = target(at, kind);
        Path tmp = dir.resolve(out.getFileName() + ".tmp");
        Files.deleteIfExists(tmp); // VACUUM INTO refuses an existing file; only our own unfinished copy has this name
        try {
            try (Connection c = open(db);
                 PreparedStatement ps = c.prepareStatement("VACUUM INTO ?")) {
                ps.setString(1, tmp.toAbsolutePath().toString());
                ps.execute();
            }
            check(tmp);
            Files.move(tmp, out, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp);
        }
        for (Path old : expired(list(), retention)) Files.deleteIfExists(old);
        return new Entry(out, at, kind, Files.size(out));
    }

    private Path target(LocalDateTime at, Kind kind) {
        return dir.resolve("resona-" + STAMP.format(at) + "-" + kind.id() + ".db");
    }

    /** All snapshots, newest first. */
    public List<Entry> list() throws IOException {
        List<Entry> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                Matcher m = NAME.matcher(p.getFileName().toString());
                if (!m.matches()) continue;
                try {
                    out.add(new Entry(p, LocalDateTime.parse(m.group(1), STAMP),
                            Kind.valueOf(m.group(2).toUpperCase(java.util.Locale.ROOT)), Files.size(p)));
                } catch (DateTimeParseException notOurs) {
                    // not a name this class wrote
                }
            }
        }
        out.sort(Comparator.comparing(Entry::at).reversed());
        return out;
    }

    /** Snapshots the retention rule drops. {@code entries} must be newest first. */
    static List<Path> expired(List<Entry> entries, Retention r) {
        List<Path> drop = new ArrayList<>();
        int autos = 0, updates = 0;
        Set<java.time.LocalDate> days = new HashSet<>();
        for (Entry e : entries) {
            switch (e.kind()) {
                case MANUAL -> {
                }
                case UPDATE -> {
                    if (++updates > r.keepUpdates()) drop.add(e.file());
                }
                case AUTO -> {
                    boolean recent = ++autos <= r.keepRecent();
                    boolean daily = !days.contains(e.at().toLocalDate()) && days.size() < r.keepDays();
                    if (daily) days.add(e.at().toLocalDate());
                    if (!recent && !daily) drop.add(e.file());
                }
            }
        }
        return drop;
    }

    /** True when {@code jar} differs from the one that last ran here (or none is recorded yet). */
    public boolean jarChanged(File jar) throws IOException {
        Path marker = dir.resolve(JAR_MARKER);
        return !Files.exists(marker) || !Files.readString(marker).strip().equals(sha256(jar.toPath()));
    }

    /** Records {@code jar} as seen; call only after its snapshot succeeded, so a failed one is tried again. */
    public void rememberJar(File jar) throws IOException {
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(JAR_MARKER), sha256(jar.toPath()), StandardCharsets.UTF_8);
    }

    private static String sha256(Path p) throws IOException {
        try (InputStream in = Files.newInputStream(p)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) d.update(buf, 0, n);
            return HexFormat.of().formatHex(d.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private static void check(Path file) throws SQLException {
        try (Connection c = open(file); Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA quick_check(1)")) {
            String result = rs.next() ? rs.getString(1) : "no result";
            if (!"ok".equalsIgnoreCase(result)) throw new SQLException("snapshot failed its integrity check: " + result);
        }
    }

    private static Connection open(Path file) throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new SQLException("SQLite driver missing", e);
        }
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA busy_timeout=5000");
        } catch (SQLException e) {
            c.close();
            throw e;
        }
        return c;
    }
}
