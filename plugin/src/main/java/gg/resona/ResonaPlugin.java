package gg.resona;

import gg.resona.core.ResourceTicker;
import gg.resona.core.content.ContentManager;
import gg.resona.core.module.RpgModule;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.service.Services;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.data.Database;
import gg.resona.profile.AttributeService;
import gg.resona.profile.LevelService;
import gg.resona.profile.ProfileService;
import gg.resona.profile.SessionRegistry;
import gg.resona.stat.StatService;
import gg.resona.ui.menu.MenuService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Plugin entry point. Boot order:
 * config → messages/glyphs → database → core services → modules (in {@link Modules#create()} order)
 * → content load + validation → commands.
 */
public final class ResonaPlugin extends JavaPlugin {

    private static ResonaPlugin instance;

    private final Services services = new Services();
    private final CommandRegistry commands = new CommandRegistry();
    private final List<RpgModule> modules = new ArrayList<>();
    private final List<RpgModule> enabled = new ArrayList<>();
    private Database database;
    private gg.resona.data.BackupService backups;
    private ContentManager content;
    private SessionRegistry sessions;
    private StatService stats;
    private ProfileService profiles;
    private LevelService levels;

    public static ResonaPlugin get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        long start = System.nanoTime();
        saveDefaultConfig();
        Messages.load(this);
        Glyphs.load(getResource("glyphs.json"), getLogger());
        // RPG continent world (modules/zone.yml terrain): created before modules so mainWorld() points at it
        gg.resona.zone.terrain.WorldBootstrap.ensure(this);

        backups = new gg.resona.data.BackupService(this);
        backups.beforeOpen(new java.io.File(getDataFolder(), getConfig().getString("database.file", "resona.db")), getFile());
        try {
            database = new Database(this);
            database.start(getConfig().getConfigurationSection("database"));
            gg.resona.profile.OnlineModeMigration.run(database, getLogger());
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Database unavailable; disabling Resona", e);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        content = new ContentManager(this);
        content.copyDefaults();
        sessions = new SessionRegistry();
        stats = new StatService(this, sessions);
        levels = new LevelService(this, stats);
        AttributeService attributes = new AttributeService(stats);
        stats.register(attributes);
        profiles = new ProfileService(this, database, sessions, stats);
        MenuService menus = new MenuService(this);

        services.register(ResonaPlugin.class, this);
        services.register(Database.class, database);
        services.register(ContentManager.class, content);
        services.register(SessionRegistry.class, sessions);
        services.register(StatService.class, stats);
        services.register(LevelService.class, levels);
        services.register(AttributeService.class, attributes);
        services.register(ProfileService.class, profiles);
        services.register(MenuService.class, menus);
        services.register(CommandRegistry.class, commands);
        services.register(gg.resona.core.economy.WalletService.class, new gg.resona.core.economy.WalletService(getLogger()));

        try {
            profiles.start();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Profile storage migration failed; disabling Resona", e);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        Bukkit.getPluginManager().registerEvents(profiles, this);
        Bukkit.getPluginManager().registerEvents(menus, this);
        // undoes a HUD dialogue movement lock left by a crash, even with the HUD module off
        Bukkit.getPluginManager().registerEvents(gg.resona.hud.dialogue.MovementLock.joinCleanup(), this);

        modules.addAll(Modules.create());
        for (RpgModule m : modules) {
            if (!getConfig().getBoolean("modules." + m.id(), true)) {
                getLogger().info("Module disabled by config: " + m.id());
                continue;
            }
            try {
                m.enable(this);
                enabled.add(m);
            } catch (Exception e) {
                getLogger().log(Level.SEVERE, "Module '" + m.id() + "' failed to enable", e);
            }
        }

        long errors = content.loadAll();
        reportContent(errors);
        commands.install(this);
        Bukkit.getScheduler().runTaskTimer(this,
                gg.resona.core.perf.TaskTimings.wrap("core", "resource_ticker", 5_000, new ResourceTicker(this, sessions)), 1L, 1L);

        backups.startTimer();

        getLogger().info(String.format("Resona enabled: %d modules in %d ms", enabled.size(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)));
    }

    @Override
    public void onDisable() {
        if (profiles != null) profiles.shutdown();
        for (int i = enabled.size() - 1; i >= 0; i--) {
            RpgModule m = enabled.get(i);
            try {
                m.disable(this);
            } catch (Exception e) {
                getLogger().log(Level.SEVERE, "Module '" + m.id() + "' failed to disable cleanly", e);
            }
        }
        enabled.clear();
        if (backups != null) backups.shutdown();
        if (database != null) database.shutdown();
        services.clear();
        instance = null;
    }

    /** Reloads config, messages, glyphs and all content. Runtime state is kept. */
    public long reloadAll() {
        reloadConfig();
        Messages.load(this);
        Glyphs.load(getResource("glyphs.json"), getLogger());
        content.copyDefaults();
        for (RpgModule m : enabled) {
            try {
                m.reload(this);
            } catch (Exception e) {
                getLogger().log(Level.SEVERE, "Module '" + m.id() + "' failed to reload", e);
            }
        }
        long errors = content.loadAll();
        reportContent(errors);
        stats.markAllDirty();
        return errors;
    }

    private void reportContent(long errors) {
        getLogger().info("Content loaded: " + content.counts());
        for (var issue : content.issues().all()) {
            if (issue.severity() == gg.resona.core.content.ContentIssues.Severity.ERROR) getLogger().severe(issue.toString());
            else getLogger().warning(issue.toString());
        }
        if (errors > 0) getLogger().severe(errors + " content error(s). Run /rpgadmin validate in game for details.");
    }

    // ------------------------------------------------------------------ accessors

    public Services services() {
        return services;
    }

    public CommandRegistry commands() {
        return commands;
    }

    public gg.resona.data.BackupService backups() {
        return backups;
    }

    public Database database() {
        return database;
    }

    public ContentManager content() {
        return content;
    }

    public SessionRegistry sessions() {
        return sessions;
    }

    public StatService stats() {
        return stats;
    }

    public ProfileService profiles() {
        return profiles;
    }

    public LevelService levels() {
        return levels;
    }

    public List<RpgModule> enabledModules() {
        return List.copyOf(enabled);
    }

    /** Ids of every module in enable order, including ones disabled by config or failed to enable. */
    public List<String> moduleIds() {
        return modules.stream().map(RpgModule::id).toList();
    }

    /**
     * Per-module configuration {@code plugins/Resona/modules/<id>.yml}, created from the bundled
     * {@code modules/<id>.yml} on first use. Missing keys fall back to bundled defaults.
     */
    public org.bukkit.configuration.file.YamlConfiguration moduleConfig(String id) {
        String res = "modules/" + id + ".yml";
        File f = new File(getDataFolder(), res);
        if (!f.exists() && getResource(res) != null) saveResource(res, false);
        else refreshModuleFile(res, f);
        org.bukkit.configuration.file.YamlConfiguration y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f);
        try (var in = getResource(res)) {
            if (in != null) {
                y.setDefaults(org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)));
            }
        } catch (java.io.IOException ignored) {
        }
        return y;
    }

    /**
     * Replaces a module file the owner never edited with this jar's copy, so changed defaults reach servers that
     * already ran an older jar. "Never edited" means its hash is one this plugin wrote (recorded in
     * {@code modules/.bundled.properties}) or one of the bundled versions shipped before that record existed
     * ({@code modules/.history}). Edited files are kept and reported.
     */
    private void refreshModuleFile(String res, File f) {
        try (var in = getResource(res)) {
            if (in == null) return;
            byte[] bundled = in.readAllBytes();
            byte[] disk = java.nio.file.Files.readAllBytes(f.toPath());
            String bundledHash = sha1Hex(bundled), diskHash = sha1Hex(disk);
            File manifestFile = new File(getDataFolder(), "modules/.bundled.properties");
            java.util.Properties manifest = new java.util.Properties();
            if (manifestFile.exists()) {
                try (var r = java.nio.file.Files.newBufferedReader(manifestFile.toPath())) {
                    manifest.load(r);
                }
            }
            if (diskHash.equals(bundledHash)) {
                if (!bundledHash.equals(manifest.getProperty(res))) {
                    manifest.setProperty(res, bundledHash);
                    saveManifest(manifestFile, manifest);
                }
                return;
            }
            boolean untouched = diskHash.equals(manifest.getProperty(res)) || moduleHistory().contains(diskHash);
            if (!untouched) {
                getLogger().warning(res + " was edited on this server and is kept; compare it with the defaults of "
                        + "this version (delete it to take the new defaults).");
                return;
            }
            java.nio.file.Files.write(f.toPath(), bundled);
            manifest.setProperty(res, bundledHash);
            saveManifest(manifestFile, manifest);
            getLogger().info(res + " updated to this version's defaults.");
        } catch (java.io.IOException e) {
            getLogger().warning("Could not refresh " + res + ": " + e.getMessage());
        }
    }

    private java.util.Set<String> moduleHistory;

    private java.util.Set<String> moduleHistory() throws java.io.IOException {
        if (moduleHistory == null) {
            java.util.Set<String> set = new java.util.HashSet<>();
            try (var in = getResource("modules/.history")) {
                if (in != null) {
                    for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
                        if (!line.isBlank()) set.add(line.strip());
                    }
                }
            }
            moduleHistory = set;
        }
        return moduleHistory;
    }

    private static void saveManifest(File file, java.util.Properties p) throws java.io.IOException {
        try (var w = java.nio.file.Files.newBufferedWriter(file.toPath())) {
            p.store(w, "SHA-1 of each module file as this plugin last wrote it");
        }
    }

    private static String sha1Hex(byte[] b) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1").digest(b));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public File jarFile() {
        return getFile();
    }

    /** Runs on the main thread (immediately if already on it). */
    public void sync(Runnable r) {
        if (Bukkit.isPrimaryThread()) r.run();
        else Bukkit.getScheduler().runTask(this, r);
    }

    public World mainWorld() {
        World w = Bukkit.getWorld(gg.resona.zone.terrain.WorldBootstrap.mainWorldName(getConfig().getString("world.main", "world")));
        return w != null ? w : Bukkit.getWorlds().getFirst();
    }

    /** Default spawn (hub). Zone module may override via config "world.spawn". */
    public Location spawnLocation() {
        World w = mainWorld();
        var sec = getConfig().getConfigurationSection("world.spawn");
        if (sec == null) return w.getSpawnLocation().add(0.5, 0, 0.5);
        return new Location(w, sec.getDouble("x"), sec.getDouble("y"), sec.getDouble("z"),
                (float) sec.getDouble("yaw"), (float) sec.getDouble("pitch"));
    }

    /** Where players without a character wait (character selection). */
    public Location limboLocation() {
        World w = mainWorld();
        var sec = getConfig().getConfigurationSection("world.limbo");
        if (sec == null) return spawnLocation();
        return new Location(w, sec.getDouble("x"), sec.getDouble("y"), sec.getDouble("z"),
                (float) sec.getDouble("yaw"), (float) sec.getDouble("pitch"));
    }

    /** False for temporary instance worlds whose locations must not be persisted. */
    public boolean isPersistentWorld(World w) {
        return !w.getName().startsWith(getConfig().getString("world.instance-prefix", "resona_instance"));
    }
}
