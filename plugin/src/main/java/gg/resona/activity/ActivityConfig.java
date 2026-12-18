package gg.resona.activity;

import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

import java.time.ZoneId;
import java.util.logging.Logger;

/** {@code modules/activity.yml}. Every value is clamped to a safe range. */
public record ActivityConfig(ZoneId zone,
                             boolean tournamentsEnabled, int tournamentGapSeconds, int tournamentBroadcastSeconds,
                             int dailyCommissions, int weeklyCommissions, int rerollsPerDay, @Nullable BoardSpot board,
                             boolean racesEnabled, int raceDailyRewards, double raceRepeatShare, double raceActivation,
                             boolean arenaEnabled, boolean normalized, double normalizedShare, double bracketDamage,
                             int prepSeconds, int matchSeconds, int resultSeconds, int fullMatches, double tailFactor,
                             double winXp, double lossXp, double minDamageShare, int pads,
                             double exploreBonusCap) {

    public record BoardSpot(String world, double x, double y, double z, float yaw) {
    }

    public static ActivityConfig load(YamlConfiguration y, Logger log) {
        ZoneId tz;
        try {
            tz = ZoneId.of(y.getString("timezone", "Asia/Seoul"));
        } catch (Exception e) {
            log.warning("modules/activity.yml timezone invalid; using Asia/Seoul");
            tz = ZoneId.of("Asia/Seoul");
        }
        BoardSpot spot = null;
        if (y.isConfigurationSection("commissions.board")) {
            spot = new BoardSpot(y.getString("commissions.board.world", ""), y.getDouble("commissions.board.x"),
                    y.getDouble("commissions.board.y", Double.NaN), y.getDouble("commissions.board.z"),
                    (float) y.getDouble("commissions.board.yaw", 0));
        }
        return new ActivityConfig(tz,
                y.getBoolean("tournaments.enabled", true),
                Math.clamp(y.getInt("tournaments.catch-gap-seconds", 6), 0, 120),
                Math.clamp(y.getInt("tournaments.broadcast-seconds", 30), 5, 600),
                Math.clamp(y.getInt("commissions.daily", 3), 0, 6),
                Math.clamp(y.getInt("commissions.weekly", 1), 0, 3),
                Math.clamp(y.getInt("commissions.rerolls-per-day", 1), 0, 5),
                spot,
                y.getBoolean("races.enabled", true),
                Math.clamp(y.getInt("races.daily-rewards", 10), 0, 100),
                Math.clamp(y.getDouble("races.repeat-share", 0.2), 0, 1),
                Math.clamp(y.getDouble("races.activation-radius", 48), 8, 160),
                y.getBoolean("arena.enabled", true),
                !"bracketed".equalsIgnoreCase(y.getString("arena.mode", "normalized")),
                Math.clamp(y.getDouble("arena.normalized-share", 0.07), 0.01, 0.5),
                Math.clamp(y.getDouble("arena.bracket-damage", 0.4), 0.05, 1),
                Math.clamp(y.getInt("arena.prep-seconds", 10), 3, 60),
                Math.clamp(y.getInt("arena.match-seconds", 180), 30, 900),
                Math.clamp(y.getInt("arena.result-seconds", 5), 1, 30),
                Math.clamp(y.getInt("arena.full-reward-matches", 20), 0, 200),
                Math.clamp(y.getDouble("arena.tail-factor", 0.25), 0, 1),
                Math.clamp(y.getDouble("arena.win-xp", 32), 0, 200),
                Math.clamp(y.getDouble("arena.loss-xp", 14), 0, 200),
                Math.clamp(y.getDouble("arena.min-damage-share", 0.05), 0, 1),
                Math.clamp(y.getInt("arena.pads", 4), 1, 16),
                Math.clamp(y.getDouble("explore.bonus-cap", 0.08), 0, 0.2));
    }
}
