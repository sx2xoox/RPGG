package gg.resona.social;

import gg.resona.social.chat.ChatChannel;
import gg.resona.social.chat.ChatGuard;
import gg.resona.social.common.ResetClock;
import gg.resona.social.guild.GuildLevels;
import gg.resona.social.guild.GuildNameRules;
import gg.resona.social.guild.GuildPermission;
import gg.resona.social.guild.GuildRank;
import gg.resona.social.guild.GuildXpRules;
import gg.resona.social.guild.RankSettings;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * {@code modules/social.yml}. Invalid values are reported through {@code warn} and replaced by the defaults.
 * Immutable; a reload builds a new instance.
 */
public record SocialConfig(ResetClock clock, Party party, Guild guild, Trade trade, Chat chat, Friends friends) {

    public record Party(int maxSize, long inviteMs, long offlineGraceMs, double xpRadius, double bonusPerMember,
                        int maxLevelGap, double lootReleaseDistance, boolean hud, int hudTicks, boolean markers,
                        boolean friendlyFire, List<String> goals, long requestMs) {
    }

    public record Guild(long createCost, int createMinLevel, GuildNameRules names, int baseMembers, int baseBankTabs,
                        int maxBankTabs, long inviteMs, int motdMax, boolean friendlyFire, boolean skillAllies,
                        int flushSeconds, GuildLevels levels, GuildXpRules xp, int weeklyGoals, int logDays,
                        Map<GuildRank, RankSettings> defaultRanks, long treasuryMax) {
    }

    public record Trade(long requestMs, double maxDistance, long countdownMs, long changeLockMs, int maxItems,
                        long idleTimeoutMs, long inputTimeoutMs) {
    }

    public record Chat(ChatChannel defaultChannel, double localRadius, Map<ChatChannel, String> shortcuts,
                       ChatGuard.Settings guard, int maxLength, long autoMuteMs, boolean consoleLog) {
    }

    public record Friends(int max, long requestMs) {
    }

    public static SocialConfig load(YamlConfiguration y, Consumer<String> warn) {
        ZoneId zone;
        try {
            zone = ZoneId.of(y.getString("reset.timezone", "Asia/Seoul"));
        } catch (Exception e) {
            warn.accept("reset.timezone invalid; using Asia/Seoul");
            zone = ZoneId.of("Asia/Seoul");
        }
        DayOfWeek day;
        try {
            day = DayOfWeek.valueOf(y.getString("reset.weekly-day", "MONDAY").toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            warn.accept("reset.weekly-day invalid; using MONDAY");
            day = DayOfWeek.MONDAY;
        }
        ResetClock clock = new ResetClock(zone, range(y, "reset.daily-hour", 6, 0, 23, warn), day);

        Party party = new Party(
                range(y, "party.max-size", 5, 2, 10, warn),
                range(y, "party.invite-seconds", 60, 5, 600, warn) * 1000L,
                range(y, "party.offline-grace-seconds", 300, 0, 3600, warn) * 1000L,
                rangeD(y, "party.xp.radius", 40, 1, 256, warn),
                rangeD(y, "party.xp.bonus-per-member", 0.10, 0, 1, warn),
                range(y, "party.xp.max-level-gap", 10, -1, 100, warn),
                rangeD(y, "party.loot.release-distance", 48, 0, 512, warn),
                y.getBoolean("party.hud.enabled", true),
                range(y, "party.hud.update-ticks", 10, 2, 100, warn),
                y.getBoolean("party.hud.markers", true),
                y.getBoolean("party.friendly-fire", false),
                ids(y.getStringList("party.finder.goals"), List.of("hunting", "quest", "rift", "boss", "gathering", "social")),
                range(y, "party.finder.request-seconds", 60, 5, 600, warn) * 1000L);

        GuildNameRules names = new GuildNameRules(
                range(y, "guild.name.min", 2, 1, 16, warn), range(y, "guild.name.max", 12, 2, 24, warn),
                range(y, "guild.tag.min", 2, 1, 8, warn), range(y, "guild.tag.max", 4, 1, 8, warn),
                y.getStringList("guild.banned-words"), y.getStringList("guild.reserved-words"));
        GuildLevels levels = new GuildLevels(rangeD(y, "guild.xp-curve.base", 900, 1, 1e9, warn),
                rangeD(y, "guild.xp-curve.exponent", 1.5, 0.1, 5, warn), rangeD(y, "guild.xp-curve.linear", 600, 0, 1e9, warn),
                range(y, "guild.max-level", 30, 1, 100, warn));
        Map<String, Long> kill = new LinkedHashMap<>();
        ConfigurationSection ks = y.getConfigurationSection("guild.activity.kill");
        if (ks != null) for (String k : ks.getKeys(false)) kill.put(k.toLowerCase(Locale.ROOT), Math.max(0, ks.getLong(k)));
        Map<String, Long> caps = new LinkedHashMap<>();
        ConfigurationSection cs = y.getConfigurationSection("guild.daily-cap");
        if (cs != null) for (String k : cs.getKeys(false)) caps.put(k.toLowerCase(Locale.ROOT).replace('-', '_'), Math.max(0, cs.getLong(k)));
        GuildXpRules xp = new GuildXpRules(kill, Math.max(0, y.getLong("guild.activity.bounty", 40)),
                Math.max(0, y.getLong("guild.activity.quest", 15)), Math.max(0, y.getLong("guild.activity.dungeon.base", 50)),
                Math.max(0, y.getLong("guild.activity.dungeon.per-tier", 10)), Math.max(0, y.getLong("guild.activity.world-boss", 80)), caps);
        Map<GuildRank, RankSettings> ranks = new EnumMap<>(GuildRank.class);
        for (GuildRank r : List.of(GuildRank.OFFICER, GuildRank.MEMBER, GuildRank.RECRUIT)) {
            String base = "guild.default-ranks." + r.id();
            EnumSet<GuildPermission> perms = EnumSet.noneOf(GuildPermission.class);
            for (String p : y.getStringList(base + ".perms")) {
                GuildPermission gp = GuildPermission.parse(p);
                if (gp == null || gp.masterOnly()) warn.accept(base + ".perms: '" + p + "' is not a grantable permission");
                else perms.add(gp);
            }
            ranks.put(r, new RankSettings(perms, y.getInt(base + ".bank-items-per-day", 0), y.getLong(base + ".treasury-per-day", 0)));
        }
        Guild guild = new Guild(
                Math.max(0, y.getLong("guild.create-cost", 10_000)),
                range(y, "guild.create-min-level", 10, 1, 100, warn),
                names,
                range(y, "guild.base-members", 20, 2, 500, warn),
                range(y, "guild.base-bank-tabs", 1, 1, 9, warn),
                range(y, "guild.max-bank-tabs", 6, 1, 9, warn),
                range(y, "guild.invite-seconds", 120, 5, 3600, warn) * 1000L,
                range(y, "guild.motd-max", 50, 10, 200, warn),
                y.getBoolean("guild.friendly-fire", false),
                y.getBoolean("guild.skill-allies", true),
                range(y, "guild.flush-seconds", 30, 5, 600, warn),
                levels, xp,
                range(y, "guild.weekly-goals", 3, 0, 9, warn),
                range(y, "guild.log-days", 30, 1, 365, warn),
                ranks,
                Math.max(0, y.getLong("guild.treasury-max", 100_000_000_000L)));

        Trade trade = new Trade(
                range(y, "trade.request-seconds", 30, 5, 300, warn) * 1000L,
                rangeD(y, "trade.max-distance", 10, 1, 64, warn),
                range(y, "trade.countdown-ms", 3000, 0, 30_000, warn),
                range(y, "trade.change-lock-ms", 1000, 0, 10_000, warn),
                range(y, "trade.max-items", 16, 1, 16, warn),
                range(y, "trade.idle-timeout-seconds", 180, 10, 3600, warn) * 1000L,
                range(y, "trade.input-timeout-seconds", 60, 10, 600, warn) * 1000L);

        ChatChannel def = ChatChannel.parse(y.getString("chat.default-channel", "local"));
        if (def == null || def == ChatChannel.PARTY || def == ChatChannel.GUILD) {
            warn.accept("chat.default-channel must be global, local or trade; using local");
            def = ChatChannel.LOCAL;
        }
        Map<ChatChannel, String> shortcuts = new EnumMap<>(ChatChannel.class);
        ConfigurationSection sc = y.getConfigurationSection("chat.shortcuts");
        if (sc != null) {
            for (String k : sc.getKeys(false)) {
                ChatChannel c = ChatChannel.parse(k);
                String v = sc.getString(k, "");
                if (c == null || v.isEmpty() || v.length() > 2) warn.accept("chat.shortcuts." + k + " ignored");
                else shortcuts.put(c, v);
            }
        }
        Map<ChatChannel, Long> cooldowns = new EnumMap<>(ChatChannel.class);
        ConfigurationSection cd = y.getConfigurationSection("chat.cooldown-ms");
        if (cd != null) {
            for (String k : cd.getKeys(false)) {
                ChatChannel c = ChatChannel.parse(k);
                if (c == null) warn.accept("chat.cooldown-ms." + k + ": unknown channel");
                else cooldowns.put(c, Math.max(0, cd.getLong(k)));
            }
        }
        ChatGuard.Settings guard = new ChatGuard.Settings(
                range(y, "chat.rate.burst", 4, 1, 50, warn), range(y, "chat.rate.refill-ms", 1500, 50, 60_000, warn), cooldowns,
                range(y, "chat.repeat.history", 3, 1, 20, warn), range(y, "chat.repeat.window-ms", 30_000, 0, 600_000, warn),
                range(y, "chat.strikes.count", 6, 0, 100, warn), range(y, "chat.strikes.window-ms", 30_000, 1000, 600_000, warn));
        Chat chat = new Chat(def, rangeD(y, "chat.local-radius", 100, 8, 1000, warn), shortcuts, guard,
                range(y, "chat.max-length", 256, 16, 256, warn), range(y, "chat.strikes.mute-seconds", 120, 0, 86_400, warn) * 1000L,
                y.getBoolean("chat.console-log", true));

        Friends friends = new Friends(range(y, "friends.max", 100, 1, 500, warn), range(y, "friends.request-seconds", 120, 5, 3600, warn) * 1000L);
        return new SocialConfig(clock, party, guild, trade, chat, friends);
    }

    private static List<String> ids(List<String> raw, List<String> def) {
        List<String> out = new ArrayList<>();
        for (String s : raw) {
            String id = s.trim().toLowerCase(Locale.ROOT);
            if (id.matches("[a-z0-9_]+") && !out.contains(id)) out.add(id);
        }
        return out.isEmpty() ? def : List.copyOf(out);
    }

    private static int range(YamlConfiguration y, String path, int def, int min, int max, Consumer<String> warn) {
        if (!y.contains(path)) return def;
        int v = y.getInt(path, def);
        if (!y.isInt(path) || v < min || v > max) {
            warn.accept(path + " must be an integer in [" + min + ", " + max + "]; using " + def);
            return def;
        }
        return v;
    }

    private static double rangeD(YamlConfiguration y, String path, double def, double min, double max, Consumer<String> warn) {
        if (!y.contains(path)) return def;
        Object o = y.get(path);
        if (!(o instanceof Number n) || n.doubleValue() < min || n.doubleValue() > max) {
            warn.accept(path + " must be a number in [" + min + ", " + max + "]; using " + def);
            return def;
        }
        return n.doubleValue();
    }
}
