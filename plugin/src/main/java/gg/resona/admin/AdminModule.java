package gg.resona.admin;

import gg.resona.ResonaPlugin;
import gg.resona.core.debug.DebugFlags;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.PackModels;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;

import java.io.InputStream;
import java.util.logging.Level;

/**
 * Admin tooling: {@code /rpgadmin}, the startup self-check, the reference scanner, the performance watchdog and the
 * {@code activity}/{@code perf} debug flags. Enabled last, so its self-check sees every other module.
 */
public final class AdminModule implements RpgModule {

    public static final String PERMISSION = "resona.admin";
    public static final String FLAG_ACTIVITY = "activity";
    public static final String FLAG_PERF = "perf";

    /** {@code modules/admin.yml}. */
    record Settings(int pageSize, boolean selfCheck, boolean scan, PerfWatchdog.Settings watchdog) {
        static Settings load(YamlConfiguration y) {
            return new Settings(
                    Math.clamp(y.getInt("validate.page-size", ChatPager.DEFAULT_PER_PAGE), 3, 30),
                    y.getBoolean("startup.self-check", true),
                    y.getBoolean("startup.reference-scan", true),
                    new PerfWatchdog.Settings(
                            y.getBoolean("watchdog.enabled", true),
                            Math.clamp(y.getDouble("watchdog.tick-budget-ms", 50.0), 10.0, 1000.0),
                            Math.clamp(y.getInt("watchdog.sample-after-ms", 25), 5, 1000),
                            Math.clamp(y.getInt("watchdog.sample-interval-ms", 5), 1, 100),
                            Math.clamp(y.getInt("watchdog.log-interval-seconds", 30), 5, 3600),
                            Math.clamp(y.getInt("watchdog.startup-grace-seconds", 60), 0, 3600),
                            Math.clamp(y.getInt("watchdog.history", 20), 1, 200)));
        }
    }

    private ResonaPlugin plugin;
    private volatile Settings settings;
    private volatile ReferenceScanner.Result scan;
    private volatile boolean selfCheckLogged;
    private PerfWatchdog watchdog;
    private ActivityTracer tracer;

    @Override
    public String id() {
        return "admin";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        this.plugin = plugin;
        settings = Settings.load(plugin.moduleConfig("admin"));
        DebugFlags.register(FLAG_ACTIVITY, "RpgActivityEvent 추적 (퀘스트 · 업적 · 도감 훅)");
        DebugFlags.register(FLAG_PERF, "느린 틱마다 모듈별 표본 보고");
        tracer = new ActivityTracer();
        watchdog = new PerfWatchdog(plugin, settings.watchdog());
        plugin.getServer().getPluginManager().registerEvents(tracer, plugin);
        plugin.getServer().getPluginManager().registerEvents(watchdog, plugin);
        watchdog.start();
        new AdminCommand(plugin, this).register();
        if (!PackModels.indexed()) {
            try (InputStream in = plugin.getResource(PackModels.PACK_RESOURCE)) {
                if (in != null) PackModels.load(in, plugin.getLogger());
            } catch (java.io.IOException e) {
                plugin.getLogger().warning("Cannot read the bundled resource pack: " + e);
            }
        }
        if (settings.scan()) {
            var jar = plugin.jarFile();
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                ReferenceScanner.Result r = ReferenceScanner.scan(jar);
                scan = r;
                plugin.sync(this::logScanIfLate);
            });
        }
        // Content is loaded after every module enabled; the first tick sees the final state.
        if (settings.selfCheck()) Bukkit.getScheduler().runTask(plugin, this::logSelfCheck);
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        settings = Settings.load(plugin.moduleConfig("admin"));
        if (watchdog != null) watchdog.settings(settings.watchdog());
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (watchdog != null) {
            watchdog.stop();
            HandlerList.unregisterAll(watchdog);
        }
        if (tracer != null) HandlerList.unregisterAll(tracer);
        DebugFlags.unregister(FLAG_ACTIVITY);
        DebugFlags.unregister(FLAG_PERF);
    }

    Settings settings() {
        return settings;
    }

    ReferenceScanner.Result scan() {
        return scan;
    }

    PerfWatchdog watchdog() {
        return watchdog;
    }

    private void logSelfCheck() {
        selfCheckLogged = true;
        for (String line : StartupSelfCheck.lines(plugin, scan)) plugin.getLogger().log(Level.INFO, "[self-check] " + line);
    }

    private void logScanIfLate() {
        if (!selfCheckLogged || scan == null) return;
        // The self-check ran before the scan finished: report the scan line on its own.
        for (String line : StartupSelfCheck.lines(plugin, scan)) {
            if (line.startsWith("references:")) plugin.getLogger().log(Level.INFO, "[self-check] " + line);
        }
    }
}
