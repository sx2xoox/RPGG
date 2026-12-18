package gg.resona.data;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import gg.resona.ResonaPlugin;
import org.bukkit.configuration.ConfigurationSection;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;

/**
 * Database access. All queries run off the main thread through {@link #async(SqlFunction)}.
 * Results must be applied back on the main thread (use {@code plugin.sync(...)}).
 *
 * <p>SQLite uses a single connection and a single writer thread (serialised, WAL mode).
 * MySQL/MariaDB uses a HikariCP pool and a bounded thread pool.
 *
 * <p>Schema: each module calls {@link #migrate(String, List)} with an ordered list of DDL steps.
 * Applied step count is stored in {@code resona_schema(module, version)}; steps are never edited
 * once released, only appended.
 */
public final class Database {

    private final ResonaPlugin plugin;
    private Dialect dialect;
    private HikariDataSource pool;
    private Connection sqlite;
    private ExecutorService executor;
    private final AtomicInteger pending = new AtomicInteger();

    public Database(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    public Dialect dialect() {
        return dialect;
    }

    public void start(ConfigurationSection cfg) throws SQLException {
        String type = cfg == null ? "sqlite" : cfg.getString("type", "sqlite");
        AtomicInteger n = new AtomicInteger();
        if ("mysql".equalsIgnoreCase(type) || "mariadb".equalsIgnoreCase(type)) {
            dialect = Dialect.MYSQL;
            HikariConfig hc = new HikariConfig();
            hc.setDriverClassName("gg.resona.lib.mariadb.Driver");
            hc.setJdbcUrl("jdbc:mariadb://" + cfg.getString("host", "localhost") + ":" + cfg.getInt("port", 3306)
                    + "/" + cfg.getString("database", "resona") + "?useUnicode=true&characterEncoding=utf8");
            hc.setUsername(cfg.getString("username", "resona"));
            hc.setPassword(cfg.getString("password", ""));
            int size = cfg.getInt("pool-size", 8);
            hc.setMaximumPoolSize(size);
            hc.setPoolName("resona-db");
            hc.setConnectionTimeout(10_000);
            pool = new HikariDataSource(hc);
            executor = Executors.newFixedThreadPool(size, r -> {
                Thread t = new Thread(r, "resona-db-" + n.incrementAndGet());
                t.setDaemon(true);
                return t;
            });
        } else {
            dialect = Dialect.SQLITE;
            File f = new File(plugin.getDataFolder(), cfg == null ? "resona.db" : cfg.getString("file", "resona.db"));
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException e) {
                throw new SQLException("SQLite driver missing", e);
            }
            sqlite = DriverManager.getConnection("jdbc:sqlite:" + f.getAbsolutePath());
            try (Statement st = sqlite.createStatement()) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
                st.execute("PRAGMA foreign_keys=ON");
                st.execute("PRAGMA busy_timeout=5000");
            }
            executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "resona-db");
                t.setDaemon(true);
                return t;
            });
        }
        runSync(c -> {
            try (Statement st = c.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS resona_schema (module VARCHAR(64) PRIMARY KEY, version INT NOT NULL)");
            }
            return null;
        });
    }

    /** Applies pending DDL steps for a module synchronously (call during enable). */
    public void migrate(String module, List<String> steps) throws SQLException {
        runSync(c -> {
            int current = 0;
            try (PreparedStatement ps = c.prepareStatement("SELECT version FROM resona_schema WHERE module = ?")) {
                ps.setString(1, module);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) current = rs.getInt(1);
                }
            }
            for (int i = current; i < steps.size(); i++) {
                boolean auto = c.getAutoCommit();
                c.setAutoCommit(false);
                try (Statement st = c.createStatement()) {
                    for (String stmt : dialect.expand(steps.get(i)).split(";\\s*\\n")) {
                        if (!stmt.isBlank()) st.execute(stmt);
                    }
                    try (PreparedStatement up = c.prepareStatement(current == 0 && i == 0
                            ? "INSERT INTO resona_schema(module, version) VALUES (?, ?)"
                            : "UPDATE resona_schema SET version = ? WHERE module = ?")) {
                        if (current == 0 && i == 0) {
                            up.setString(1, module);
                            up.setInt(2, i + 1);
                        } else {
                            up.setInt(1, i + 1);
                            up.setString(2, module);
                        }
                        up.executeUpdate();
                    }
                    c.commit();
                } catch (SQLException e) {
                    c.rollback();
                    throw new SQLException("Migration " + module + "#" + (i + 1) + " failed: " + e.getMessage(), e);
                } finally {
                    c.setAutoCommit(auto);
                }
            }
            return null;
        });
    }

    /** Runs on the DB executor. Never call {@code join()} on the result from the main thread. */
    public <T> CompletableFuture<T> async(SqlFunction<T> fn) {
        CompletableFuture<T> f = new CompletableFuture<>();
        pending.incrementAndGet();
        try {
            executor.execute(() -> {
                try {
                    f.complete(withConnection(fn));
                } catch (Throwable t) {
                    plugin.getLogger().log(Level.SEVERE, "Database task failed", t);
                    f.completeExceptionally(t);
                } finally {
                    pending.decrementAndGet();
                }
            });
        } catch (RuntimeException e) {
            pending.decrementAndGet();
            throw e;
        }
        return f;
    }

    /** Queued or running {@link #async}/{@link #transaction} tasks (status display; approximate). */
    public int pendingTasks() {
        return pending.get();
    }

    /** Runs in a transaction on the DB executor; rolled back on any exception. */
    public <T> CompletableFuture<T> transaction(SqlFunction<T> fn) {
        return async(c -> {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                T t = fn.apply(c);
                c.commit();
                return t;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        });
    }

    /**
     * Blocking variant for startup, shutdown and async pre-login only. On SQLite it is routed
     * through the single DB thread to preserve ordering with queued writes.
     */
    public <T> T runSync(SqlFunction<T> fn) throws SQLException {
        if (dialect == Dialect.SQLITE && !Thread.currentThread().getName().equals("resona-db")) {
            try {
                return CompletableFuture.supplyAsync(() -> {
                    try {
                        return withConnection(fn);
                    } catch (SQLException e) {
                        throw new java.util.concurrent.CompletionException(e);
                    }
                }, executor).get(30, TimeUnit.SECONDS);
            } catch (Exception e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                if (cause instanceof java.util.concurrent.CompletionException ce && ce.getCause() != null) cause = ce.getCause();
                if (cause instanceof SQLException se) throw se;
                throw new SQLException(cause);
            }
        }
        return withConnection(fn);
    }

    private <T> T withConnection(SqlFunction<T> fn) throws SQLException {
        if (dialect == Dialect.SQLITE) {
            synchronized (sqlite) {
                return fn.apply(sqlite);
            }
        }
        try (Connection c = pool.getConnection()) {
            return fn.apply(c);
        }
    }

    /** Waits for queued writes and closes connections. Called last on disable. */
    public void shutdown() {
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                    plugin.getLogger().severe("Database executor did not finish within 30s; forcing shutdown");
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        try {
            if (sqlite != null) sqlite.close();
        } catch (SQLException ignored) {
        }
        if (pool != null) pool.close();
    }
}
