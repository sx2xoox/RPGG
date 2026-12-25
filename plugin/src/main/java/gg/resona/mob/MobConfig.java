package gg.resona.mob;

import gg.resona.mob.logic.RingLayout;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** {@code modules/mob.yml}. Immutable snapshot; replaced on reload. */
public record MobConfig(
        List<String> worlds, boolean manageGamerules, boolean allowPassiveAnimals,
        boolean spawnerEnabled, int spawnerInterval, int spawnsPerCycle, double activationRange, double minPlayerDistance,
        double viewDistance, double viewCos, int attempts, int globalCap, int chunkCap,
        double despawnRange, int despawnTicks, int bossDespawnTicks,
        double nameplateRange, float nameplateHeight,
        double creditShare, double minionXp, double groupAggroRadius,
        RingLayout rings, WorldBossSettings worldBoss, RegionBossSettings regionBoss) {

    /** One scheduled world boss. {@code days} = weekdays its daily times apply on (empty = every day). */
    public record WorldBossEntry(String mob, List<LocalTime> times, java.util.Set<java.time.DayOfWeek> days, Duration interval,
                                 String world, double[] location, String zone, int level) {
    }

    public record WorldBossSettings(ZoneId timezone, double healthPerPlayer, double maxHealthScale, List<Integer> announce,
                                    int leaderboardSize, int lifetimeMinutes, double participationRadius,
                                    List<WorldBossEntry> bosses) {
    }

    /** A region boss and the den it lives in: a structure whose anchors are {@code <site>.boss} and so on. */
    public record RegionBossEntry(String mob, String site) {
    }

    public record RegionBossSettings(int respawnMinutes, double healthPerPlayer, int maxPlayers, List<RegionBossEntry> bosses) {
        public RegionBossEntry of(String mob) {
            for (RegionBossEntry e : bosses) if (e.mob().equals(mob)) return e;
            return null;
        }
    }

    public static MobConfig load(YamlConfiguration y, String mainWorld, Consumer<String> warn) {
        List<String> worlds = y.getStringList("worlds");
        if (worlds.isEmpty()) worlds = List.of(mainWorld);
        double cx = 0, cz = 0;
        List<Double> center = y.getDoubleList("zones.center");
        if (center.size() == 2) {
            cx = center.get(0);
            cz = center.get(1);
        }
        List<RingLayout.Ring> rings = new ArrayList<>();
        ConfigurationSection rs = y.getConfigurationSection("zones.rings");
        if (rs != null) {
            for (String id : rs.getKeys(false)) {
                List<Double> r = rs.getDoubleList(id);
                if (r.size() != 2 || r.get(0) >= r.get(1) || r.get(0) < 0) {
                    warn.accept("zones.rings." + id + ": expected [inner, outer] with inner < outer");
                    continue;
                }
                rings.add(new RingLayout.Ring(id, r.get(0), r.get(1)));
            }
        }
        RingLayout layout = new RingLayout(cx, cz, RingLayout.sorted(rings));

        ZoneId tz;
        try {
            tz = ZoneId.of(y.getString("world-boss.timezone", "Asia/Seoul"));
        } catch (Exception e) {
            warn.accept("world-boss.timezone: unknown time zone, using Asia/Seoul");
            tz = ZoneId.of("Asia/Seoul");
        }
        List<WorldBossEntry> entries = new ArrayList<>();
        for (var m : y.getMapList("world-boss.bosses")) {
            Object mob = m.get("mob");
            if (!(mob instanceof String mobId)) {
                warn.accept("world-boss.bosses: entry without mob id");
                continue;
            }
            List<LocalTime> times = new ArrayList<>();
            if (m.get("times") instanceof List<?> l) {
                for (Object o : l) {
                    try {
                        times.add(LocalTime.parse(String.valueOf(o)));
                    } catch (DateTimeParseException e) {
                        warn.accept("world-boss.bosses." + mobId + ": invalid time '" + o + "' (HH:mm)");
                    }
                }
            }
            java.util.Set<java.time.DayOfWeek> days = java.util.EnumSet.noneOf(java.time.DayOfWeek.class);
            if (m.get("days") instanceof List<?> l) {
                for (Object o : l) {
                    try {
                        days.add(java.time.DayOfWeek.valueOf(String.valueOf(o).trim().toUpperCase(java.util.Locale.ROOT)));
                    } catch (IllegalArgumentException e) {
                        warn.accept("world-boss.bosses." + mobId + ": invalid day '" + o + "' (MONDAY..SUNDAY)");
                    }
                }
            }
            Duration interval = m.get("interval-minutes") instanceof Number n && n.intValue() > 0 ? Duration.ofMinutes(n.intValue()) : null;
            if (times.isEmpty() && interval == null) {
                warn.accept("world-boss.bosses." + mobId + ": needs times or interval-minutes");
                continue;
            }
            double[] loc = null;
            if (m.get("location") instanceof List<?> l && l.size() == 3 && l.stream().allMatch(o -> o instanceof Number)) {
                loc = new double[]{((Number) l.get(0)).doubleValue(), ((Number) l.get(1)).doubleValue(), ((Number) l.get(2)).doubleValue()};
            }
            String zone = m.get("zone") instanceof String z ? z : null;
            if (loc == null && zone == null) {
                warn.accept("world-boss.bosses." + mobId + ": needs location [x, y, z] or zone");
                continue;
            }
            String world = m.get("world") instanceof String w ? w : mainWorld;
            int level = m.get("level") instanceof Number n ? n.intValue() : 0;
            entries.add(new WorldBossEntry(mobId, List.copyOf(times), java.util.Set.copyOf(days), interval, world, loc, zone, level));
        }
        List<Integer> announce = y.getIntegerList("world-boss.announce-seconds");
        if (announce.isEmpty()) announce = List.of(300, 60);
        WorldBossSettings wb = new WorldBossSettings(tz,
                clamp(y.getDouble("world-boss.health-per-extra-player", 0.25), 0, 5),
                clamp(y.getDouble("world-boss.max-health-scale", 8), 1, 100),
                announce.stream().filter(i -> i > 0).sorted((a, b) -> b - a).toList(),
                (int) clamp(y.getInt("world-boss.leaderboard-size", 10), 1, 50),
                (int) clamp(y.getInt("world-boss.lifetime-minutes", 30), 1, 600),
                clamp(y.getDouble("world-boss.participation-radius", 64), 8, 256),
                List.copyOf(entries));

        List<RegionBossEntry> dens = new ArrayList<>();
        ConfigurationSection rb = y.getConfigurationSection("region-bosses.dens");
        // a server whose file is older than the dens (edited, so kept) still has them
        if ((rb == null || rb.getKeys(false).isEmpty()) && y.getDefaults() != null) rb = y.getDefaults().getConfigurationSection("region-bosses.dens");
        if (rb != null) for (String mob : rb.getKeys(false)) dens.add(new RegionBossEntry(mob, rb.getString(mob, "")));
        RegionBossSettings region = new RegionBossSettings(
                (int) clamp(y.getInt("region-bosses.respawn-minutes", 30), 1, 1440),
                clamp(y.getDouble("region-bosses.health-per-extra-player", 0.75), 0, 5),
                (int) clamp(y.getInt("region-bosses.max-players", 4), 1, 20), List.copyOf(dens));

        double halfFov = clamp(y.getDouble("spawner.view-half-angle", 70), 10, 180);
        return new MobConfig(
                List.copyOf(worlds),
                y.getBoolean("natural-spawning.manage-gamerules", true),
                y.getBoolean("natural-spawning.allow-passive-animals", false),
                y.getBoolean("spawner.enabled", true),
                (int) clamp(y.getInt("spawner.interval-ticks", 20), 5, 200),
                (int) clamp(y.getInt("spawner.max-spawns-per-cycle", 24), 1, 500),
                clamp(y.getDouble("spawner.activation-range", 48), 16, 128),
                clamp(y.getDouble("spawner.min-player-distance", 24), 0, 64),
                clamp(y.getDouble("spawner.view-distance", 36), 0, 128),
                Math.cos(Math.toRadians(halfFov)),
                (int) clamp(y.getInt("spawner.attempts", 6), 1, 32),
                (int) clamp(y.getInt("spawner.global-cap", 1500), 1, 20000),
                (int) clamp(y.getInt("spawner.chunk-cap", 8), 1, 200),
                clamp(y.getDouble("despawn.range", 64), 24, 256),
                (int) clamp(y.getInt("despawn.after-seconds", 60), 5, 3600) * 20,
                (int) clamp(y.getInt("despawn.boss-after-seconds", 300), 10, 7200) * 20,
                clamp(y.getDouble("nameplate.view-distance", 24), 4, 128),
                (float) clamp(y.getDouble("nameplate.height", 0.3), -2, 4),
                clamp(y.getDouble("rewards.credit-share", 0.10), 0, 1),
                clamp(y.getDouble("rewards.minion-xp", 0.25), 0, 1),
                clamp(y.getDouble("ai.group-aggro-radius", 6), 0, 32),
                layout, wb, region);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.clamp(v, lo, hi);
    }

    public boolean isRpgWorld(String name) {
        return worlds.contains(name);
    }
}
