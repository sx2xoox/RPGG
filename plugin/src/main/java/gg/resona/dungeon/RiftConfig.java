package gg.resona.dungeon;

import gg.resona.dungeon.layout.LayoutSpec;
import gg.resona.dungeon.logic.WavePlanner;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/** {@code modules/dungeon.yml}. Immutable snapshot; reloaded with {@code /rpgadmin reload}. */
public record RiftConfig(
        String worldSuffix, int spacing, int perRow, int baseY, int maxInstances, int buildBlocksPerTick,
        int clearBlocksPerTick, int viewDistance,
        double gateRadius, int countdownSeconds, double veilRadius, double commandRadius,
        int timeBase, int timePerRoom, int overtimeCap, int exitCountdown, int deathPenalty, int disconnectGrace,
        int roomReset, double meterFraction, double puzzleBonus, LayoutSpec layout,
        double healthPerMember, double bossHealthPerMember, WavePlanner.Tuning waves,
        int keystoneCap, int ascendThreshold, int maxItemLevel,
        long crystalsBase, double crystalsPerTier, long shardsBase, double shardsPerTier, double clearXpPerTier,
        String guardianTable, String overtimeTable, String normalTable, String eliteTable, String treasureTable,
        String puzzleTable, double afkDamageShare, int afkSkillCasts, long activityWindowMillis,
        int modifierCount, long modifierSalt, List<String> forcedModifiers,
        ZoneId seasonZone, DayOfWeek seasonDay, LocalTime seasonTime,
        int boardSize, int broadcastTop, int cacheSeconds) {

    public static RiftConfig load(YamlConfiguration y, Logger log) {
        ConfigurationSection w = sec(y, "world"), g = sec(y, "gate"), r = sec(y, "run"), sc = sec(y, "scaling"),
                wv = sec(y, "waves"), k = sec(y, "keystone"), rw = sec(y, "rewards"), m = sec(y, "modifiers"),
                se = sec(y, "season"), lb = sec(y, "leaderboard");
        ConfigurationSection lay = r.getConfigurationSection("layout");
        if (lay == null) lay = new YamlConfiguration();
        ZoneId zone;
        try {
            zone = ZoneId.of(se.getString("zone", "Asia/Seoul"));
        } catch (Exception e) {
            log.warning("dungeon.yml season.zone invalid, using Asia/Seoul");
            zone = ZoneId.of("Asia/Seoul");
        }
        DayOfWeek day;
        try {
            day = DayOfWeek.valueOf(se.getString("day", "MONDAY").toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            log.warning("dungeon.yml season.day invalid, using MONDAY");
            day = DayOfWeek.MONDAY;
        }
        LocalTime time;
        try {
            time = LocalTime.parse(se.getString("time", "06:00"));
        } catch (Exception e) {
            log.warning("dungeon.yml season.time invalid, using 06:00");
            time = LocalTime.of(6, 0);
        }
        return new RiftConfig(
                w.getString("suffix", "rift"), Math.max(512, w.getInt("spacing", 1024)), Math.max(1, w.getInt("per-row", 16)),
                Math.clamp(w.getInt("base-y", 64), 0, 250), Math.max(1, w.getInt("max-instances", 12)),
                Math.max(500, w.getInt("build-blocks-per-tick", 6000)), Math.max(500, w.getInt("clear-blocks-per-tick", 8000)),
                Math.clamp(w.getInt("view-distance", 8), 3, 32),
                Math.max(2, g.getDouble("radius", 12)), Math.clamp(g.getInt("countdown", 5), 0, 30),
                Math.max(2, g.getDouble("veil-radius", 9)), Math.max(2, g.getDouble("command-radius", 14)),
                Math.max(60, r.getInt("time-base", 540)), Math.max(0, r.getInt("time-per-room", 70)),
                Math.max(0, r.getInt("overtime-cap", 900)), Math.clamp(r.getInt("exit-countdown", 45), 5, 300),
                Math.max(0, r.getInt("death-penalty", 10)), Math.max(0, r.getInt("disconnect-grace", 180)),
                Math.max(3, r.getInt("room-reset", 8)), Math.clamp(r.getDouble("meter-fraction", 0.8), 0.1, 1.0),
                Math.clamp(r.getDouble("puzzle-bonus", 0.1), 0, 1),
                new LayoutSpec(lay.getInt("combat-rooms", 4), lay.getInt("corridors", 2), lay.getBoolean("elite", true),
                        lay.getBoolean("treasure", true), lay.getBoolean("puzzle", true), lay.getInt("gap", 6)),
                Math.max(0, sc.getDouble("health-per-member", 0.35)), Math.max(0, sc.getDouble("boss-health-per-member", 0.5)),
                new WavePlanner.Tuning(Math.max(1, wv.getInt("base", 4)), Math.max(0, wv.getDouble("per-member", 1.5)),
                        Math.max(1, wv.getInt("count", 2)), Math.max(1, wv.getInt("extra-wave-tier", 8)),
                        Math.max(1, wv.getInt("champion-tier", 4)), Math.max(2, wv.getInt("max", 14))),
                Math.max(1, k.getInt("cap", 200)), Math.max(1, k.getInt("ascend-threshold", 10)),
                Math.clamp(k.getInt("max-item-level", 150), 100, 150),
                Math.max(0, rw.getLong("crystals-base", 6)), Math.max(0, rw.getDouble("crystals-per-tier", 1.5)),
                Math.max(0, rw.getLong("shards-base", 3)), Math.max(0, rw.getDouble("shards-per-tier", 0.8)),
                Math.max(0, rw.getDouble("clear-xp-per-tier", 0.06)),
                rw.getString("guardian-table", "rift_guardian"), rw.getString("overtime-table", "rift_elite"),
                rw.getString("normal-table", "rift_normal"), rw.getString("elite-table", "rift_elite"),
                rw.getString("treasure-table", "rift_elite"), rw.getString("puzzle-table", "rift_normal"),
                Math.clamp(rw.getDouble("afk-damage-share", 0.05), 0, 1), Math.max(0, rw.getInt("afk-skill-casts", 3)),
                Math.max(5, rw.getLong("activity-window", 30)) * 1000L,
                Math.clamp(m.getInt("count", 2), 0, 4), m.getLong("salt", 7919), m.getStringList("force"),
                zone, day, time,
                Math.clamp(lb.getInt("size", 28), 7, 28), Math.clamp(lb.getInt("broadcast-top", 3), 0, 10),
                Math.max(1, lb.getInt("cache-seconds", 20)));
    }

    private static ConfigurationSection sec(YamlConfiguration y, String key) {
        ConfigurationSection s = y.getConfigurationSection(key);
        return s != null ? s : new YamlConfiguration();
    }
}
