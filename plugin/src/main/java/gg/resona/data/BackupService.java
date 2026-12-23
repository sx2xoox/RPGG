package gg.resona.data;

import gg.resona.ResonaPlugin;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * When to take {@link DatabaseBackup} snapshots: at startup before the database is opened (kind UPDATE the first time
 * a new jar runs, else AUTO), then every {@code backup.interval-minutes}, and on request. SQLite only; a MySQL server
 * has its own tools (mysqldump), which the startup log says.
 */
public final class BackupService {

    /** A restart loop must not push good snapshots out: no start snapshot when one this recent exists. */
    private static final Duration START_GAP = Duration.ofMinutes(10);

    private final ResonaPlugin plugin;
    private final DatabaseBackup backup;   // null: MySQL
    private final boolean automatic;
    private final int intervalMinutes;
    private volatile CompletableFuture<?> running;
    private BukkitTask timer;

    public BackupService(ResonaPlugin plugin) {
        this.plugin = plugin;
        ConfigurationSection cfg = plugin.getConfig();
        String type = cfg.getString("database.type", "sqlite");
        boolean mysql = "mysql".equalsIgnoreCase(type) || "mariadb".equalsIgnoreCase(type);
        automatic = cfg.getBoolean("backup.enabled", true);
        intervalMinutes = Math.max(5, cfg.getInt("backup.interval-minutes", 60));
        backup = mysql ? null : new DatabaseBackup(
                new File(plugin.getDataFolder(), cfg.getString("database.file", "resona.db")),
                new File(plugin.getDataFolder(), "backups"),
                new DatabaseBackup.Retention(cfg.getInt("backup.keep-recent", 24), cfg.getInt("backup.keep-days", 14),
                        cfg.getInt("backup.keep-updates", 5)));
    }

    public boolean supported() {
        return backup != null;
    }

    /** Before {@link Database#start}: nothing of this run has touched the data yet. {@code jar} = the plugin file. */
    public void beforeOpen(File db, File jar) {
        if (backup == null) {
            plugin.getLogger().info("[backup] MySQL is not backed up by the plugin; schedule mysqldump on the database host");
            return;
        }
        if (!automatic) {
            plugin.getLogger().warning("[backup] automatic database backups are off (config.yml backup.enabled)");
            return;
        }
        if (!db.isFile()) return;
        try {
            boolean update = backup.jarChanged(jar);
            if (!update) {
                List<DatabaseBackup.Entry> have = backup.list();
                if (!have.isEmpty() && have.getFirst().at().isAfter(LocalDateTime.now().minus(START_GAP))) return;
            }
            log(backup.create(update ? DatabaseBackup.Kind.UPDATE : DatabaseBackup.Kind.AUTO, LocalDateTime.now()));
            if (update) backup.rememberJar(jar);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "[backup] startup backup FAILED; the server starts without a fresh backup", e);
        }
    }

    public void startTimer() {
        if (backup == null || !automatic) return;
        long ticks = intervalMinutes * 60L * 20;
        timer = Bukkit.getScheduler().runTaskTimer(plugin, () -> create(DatabaseBackup.Kind.AUTO).exceptionally(err -> null), ticks, ticks);
    }

    /** Off the main thread. One at a time: a call while one runs fails instead of queueing. */
    public synchronized CompletableFuture<DatabaseBackup.Entry> create(DatabaseBackup.Kind kind) {
        if (backup == null) return CompletableFuture.failedFuture(new IllegalStateException("MySQL"));
        if (running != null && !running.isDone()) return CompletableFuture.failedFuture(new IllegalStateException("already running"));
        CompletableFuture<DatabaseBackup.Entry> f = CompletableFuture.supplyAsync(() -> {
            try {
                DatabaseBackup.Entry e = backup.create(kind, LocalDateTime.now());
                log(e);
                return e;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "[backup] database backup FAILED; older backups are kept", e);
                throw new java.util.concurrent.CompletionException(e);
            }
        });
        running = f;
        return f;
    }

    public CompletableFuture<List<DatabaseBackup.Entry>> list() {
        if (backup == null) return CompletableFuture.completedFuture(List.of());
        return CompletableFuture.supplyAsync(() -> {
            try {
                return backup.list();
            } catch (java.io.IOException e) {
                throw new java.util.concurrent.CompletionException(e);
            }
        });
    }

    /** Stops the timer and lets a running snapshot finish. */
    public void shutdown() {
        if (timer != null) timer.cancel();
        CompletableFuture<?> r = running;
        if (r == null) return;
        try {
            r.get(30, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception alreadyLogged) {
            if (alreadyLogged instanceof InterruptedException) Thread.currentThread().interrupt();
        }
    }

    private void log(DatabaseBackup.Entry e) {
        plugin.getLogger().info("[backup] saved " + e.file().getFileName() + " (" + Math.max(1, e.size() / 1024) + " KB)");
    }
}
