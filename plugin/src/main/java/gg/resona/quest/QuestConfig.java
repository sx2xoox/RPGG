package gg.resona.quest;

import gg.resona.quest.logic.ResetSchedule;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/** {@code modules/quest.yml}. */
public record QuestConfig(int maxActive, int maxTracked, ResetSchedule schedule, int dailyCount, int weeklyCount,
                          BountyRewards daily, BountyRewards weekly, long rerollGold, long rerollGoldPerLevel, int rerollsPerDay,
                          String boardNpc, Set<String> factions, boolean partyShare, double partyRadius, int scanTicks,
                          long markerCacheMillis, double dialogueDistance, int upcomingLevels, int timerWarnSeconds) {

    /** Defaults paid by bounties whose entry does not say otherwise. */
    public record BountyRewards(long gold, long goldPerLevel, double xpShare, long tokens) {
    }

    public static QuestConfig defaults() {
        return new QuestConfig(25, 3, ResetSchedule.DEFAULT, 3, 3,
                new BountyRewards(40, 12, 0.03, 2), new BountyRewards(200, 60, 0.12, 8),
                200, 20, 1, "nuri", Set.of("bellwardens", "glass_consortium", "wildbloom"), true, 48, 100, 2000, 12, 3, 60);
    }

    public static QuestConfig read(ConfigurationSection y, Logger log) {
        QuestConfig d = defaults();
        ResetSchedule schedule = d.schedule();
        ConfigurationSection r = y.getConfigurationSection("reset");
        if (r != null) {
            ZoneId zone = schedule.zone();
            LocalTime time = schedule.time();
            DayOfWeek day = schedule.weeklyDay();
            try {
                zone = ZoneId.of(r.getString("zone", zone.getId()));
            } catch (DateTimeException e) {
                log.warning("[quest] reset.zone invalid, using " + zone + ": " + e.getMessage());
            }
            try {
                time = LocalTime.parse(r.getString("time", "06:00"));
            } catch (DateTimeParseException e) {
                log.warning("[quest] reset.time invalid (HH:mm), using " + time);
            }
            try {
                day = DayOfWeek.valueOf(r.getString("weekly-day", day.name()).trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                log.warning("[quest] reset.weekly-day invalid, using " + day);
            }
            schedule = new ResetSchedule(zone, time, day);
        }
        ConfigurationSection b = y.getConfigurationSection("bounty");
        int dailyCount = d.dailyCount(), weeklyCount = d.weeklyCount(), rerolls = d.rerollsPerDay();
        long rerollGold = d.rerollGold(), rerollPer = d.rerollGoldPerLevel();
        String board = d.boardNpc();
        BountyRewards daily = d.daily(), weekly = d.weekly();
        if (b != null) {
            dailyCount = Math.clamp(b.getInt("daily-count", dailyCount), 1, 6);
            weeklyCount = Math.clamp(b.getInt("weekly-count", weeklyCount), 1, 6);
            rerolls = Math.clamp(b.getInt("rerolls-per-day", rerolls), 0, 10);
            rerollGold = Math.max(0, b.getLong("reroll-gold", rerollGold));
            rerollPer = Math.max(0, b.getLong("reroll-gold-per-level", rerollPer));
            board = b.getString("board-npc", board);
            daily = rewards(b.getConfigurationSection("daily"), daily);
            weekly = rewards(b.getConfigurationSection("weekly"), weekly);
        }
        List<String> factions = y.getStringList("factions");
        ConfigurationSection p = y.getConfigurationSection("party-share");
        return new QuestConfig(Math.clamp(y.getInt("max-active", d.maxActive()), 1, 25),
                Math.clamp(y.getInt("max-tracked", d.maxTracked()), 1, 5), schedule, dailyCount, weeklyCount, daily, weekly,
                rerollGold, rerollPer, rerolls, board, factions.isEmpty() ? d.factions() : Set.copyOf(factions),
                p == null ? d.partyShare() : p.getBoolean("enabled", true),
                p == null ? d.partyRadius() : Math.clamp(p.getDouble("radius", d.partyRadius()), 4, 256),
                Math.clamp(y.getInt("scan-ticks", d.scanTicks()), 20, 1200),
                Math.clamp(y.getLong("marker-cache-ms", d.markerCacheMillis()), 250, 60_000),
                Math.clamp(y.getDouble("dialogue-distance", d.dialogueDistance()), 3, 64),
                Math.clamp(y.getInt("upcoming-levels", d.upcomingLevels()), 0, 10),
                Math.clamp(y.getInt("timer-warn-seconds", d.timerWarnSeconds()), 0, 3600));
    }

    private static BountyRewards rewards(ConfigurationSection s, BountyRewards def) {
        if (s == null) return def;
        return new BountyRewards(Math.max(0, s.getLong("gold", def.gold())), Math.max(0, s.getLong("gold-per-level", def.goldPerLevel())),
                Math.clamp(s.getDouble("xp-share", def.xpShare()), 0, 3), Math.max(0, s.getLong("tokens", def.tokens())));
    }

    /** Gold a daily reroll costs at a level. */
    public long rerollCost(int level) {
        return rerollGold + rerollGoldPerLevel * Math.max(1, level);
    }
}
