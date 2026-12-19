package gg.resona.adventure;

import org.bukkit.configuration.file.YamlConfiguration;

import java.time.ZoneId;
import java.util.logging.Logger;

/** {@code modules/adventure.yml}. Every value is clamped to a safe range. */
public record AdventureConfig(
        boolean eventsEnabled, int checkSeconds, double startChance, int globalCap, int zoneCap, int zoneGapSeconds,
        double announceRadius, double placeMin, double placeMax, int maxMobs, int abandonSeconds, int bootDelaySeconds,
        double minShare, int recentSeconds, double failXpShare, int busyPlayers, int busyZoneCap,
        double mapNormal, double mapElite, double mapChampion, double mapBoss, double mapFishing,
        double revealRadius, double sparkleRadius, double digRadius, double digSeconds,
        double puzzleActivation, int puzzleIdleReset, double puzzleCredit,
        int variantGroupCooldown, int variantServerCooldown, double variantChanceMultiplier,
        ZoneId zone) {

    public static AdventureConfig load(YamlConfiguration y, Logger log) {
        ZoneId tz;
        try {
            tz = ZoneId.of(y.getString("timezone", "Asia/Seoul"));
        } catch (Exception e) {
            log.warning("modules/adventure.yml timezone invalid; using Asia/Seoul");
            tz = ZoneId.of("Asia/Seoul");
        }
        return new AdventureConfig(
                y.getBoolean("events.enabled", true),
                Math.clamp(y.getInt("events.check-seconds", 75), 10, 3600),
                Math.clamp(y.getDouble("events.start-chance", 0.3), 0, 1),
                Math.clamp(y.getInt("events.global-cap", 8), 0, 32),
                Math.clamp(y.getInt("events.zone-cap", 1), 0, 8),
                Math.clamp(y.getInt("events.zone-gap-seconds", 300), 0, 86400),
                Math.clamp(y.getDouble("events.announce-radius", 240), 32, 1024),
                Math.clamp(y.getDouble("events.place-min", 28), 8, 200),
                Math.clamp(y.getDouble("events.place-max", 80), 16, 400),
                Math.clamp(y.getInt("events.max-mobs", 14), 1, 60),
                Math.clamp(y.getInt("events.abandon-seconds", 90), 10, 3600),
                Math.clamp(y.getInt("events.boot-delay-seconds", 180), 0, 3600),
                Math.clamp(y.getDouble("events.min-share", 0.10), 0, 1),
                Math.clamp(y.getInt("events.recent-seconds", 120), 10, 3600),
                Math.clamp(y.getDouble("events.fail-xp-share", 0.25), 0, 1),
                Math.clamp(y.getInt("events.busy-players", 12), 0, 500),
                Math.clamp(y.getInt("events.busy-zone-cap", 2), 0, 8),
                Math.clamp(y.getDouble("treasure.drop.normal", 0.0012), 0, 1),
                Math.clamp(y.getDouble("treasure.drop.elite", 0.012), 0, 1),
                Math.clamp(y.getDouble("treasure.drop.champion", 0.03), 0, 1),
                Math.clamp(y.getDouble("treasure.drop.boss", 0.10), 0, 1),
                Math.clamp(y.getDouble("treasure.drop.fishing", 0.006), 0, 1),
                Math.clamp(y.getDouble("treasure.reveal-radius", 48), 8, 256),
                Math.clamp(y.getDouble("treasure.sparkle-radius", 12), 2, 64),
                Math.clamp(y.getDouble("treasure.dig-radius", 2.5), 1, 8),
                Math.clamp(y.getDouble("treasure.dig-seconds", 2.5), 0.5, 10),
                Math.clamp(y.getDouble("puzzles.activation-radius", 48), 8, 128),
                Math.clamp(y.getInt("puzzles.idle-reset-seconds", 60), 10, 3600),
                Math.clamp(y.getDouble("puzzles.credit-radius", 16), 4, 64),
                Math.clamp(y.getInt("variants.group-cooldown-seconds", 600), 0, 86400),
                Math.clamp(y.getInt("variants.server-announce-cooldown-seconds", 900), 0, 86400),
                Math.clamp(y.getDouble("variants.chance-multiplier", 1.0), 0, 100),
                tz);
    }
}
