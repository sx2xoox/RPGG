package gg.resona.social.guild;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentParser;
import gg.resona.core.event.Activity;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Parsers of {@code content/guild_goals} and {@code content/guild_perks} (formats in docs/modules/social.md) and their
 * cross checks.
 */
public final class GuildContent {

    /** Activities a weekly goal can count. */
    private static final Set<Activity> GOAL_ACTIVITIES = Set.of(Activity.KILL, Activity.GATHER, Activity.CRAFT, Activity.QUEST_COMPLETE,
            Activity.DUNGEON_CLEAR, Activity.WORLD_BOSS, Activity.ENHANCE, Activity.SALVAGE, Activity.MARKET_SELL, Activity.COLLECT,
            Activity.REACH, Activity.ACHIEVEMENT);

    private GuildContent() {
    }

    public static ContentParser<GuildGoalDef> goals() {
        return GuildContent::goal;
    }

    public static ContentParser<GuildPerkDef> perks() {
        return GuildContent::perk;
    }

    static GuildGoalDef goal(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String desc = ctx.string(s, "description", "");
        String icon = ctx.string(s, "icon", "gui/feature/guild");
        Activity act = ctx.enumValue(s, "activity", Activity.class, null);
        if (act == null) {
            ctx.error(s, "activity", "required activity missing");
            return null;
        }
        if (!GOAL_ACTIVITIES.contains(act)) {
            ctx.error(s, "activity", "activity " + act.name().toLowerCase(Locale.ROOT) + " cannot be a guild goal");
            return null;
        }
        Set<String> keys = new HashSet<>();
        for (String k : ctx.strings(s, "keys")) keys.add(k.trim().toLowerCase(Locale.ROOT));
        Map<String, String> context = new LinkedHashMap<>();
        ConfigurationSection cs = ctx.section(s, "context");
        if (cs != null) for (String k : cs.getKeys(false)) context.put(k, String.valueOf(cs.get(k)).toLowerCase(Locale.ROOT));
        boolean useAmount = ctx.bool(s, "use-amount", false);
        long target = ctx.requireInt(s, "target", 1, 10_000_000);
        ConfigurationSection rw = ctx.section(s, "reward");
        long xp = rw == null ? 0 : Math.max(0, ctx.integer(rw, "xp", 0));
        long treasury = rw == null ? 0 : Math.max(0, ctx.integer(rw, "treasury", 0));
        if (xp == 0 && treasury == 0) ctx.warn(s, "reward", "goal gives no reward");
        int weight = ctx.integer(s, "weight", 10);
        if (weight <= 0) {
            ctx.error(s, "weight", "weight must be positive");
            weight = 1;
        }
        int minLevel = ctx.integer(s, "min-level", 1);
        return new GuildGoalDef(id, name, desc, icon, act, Set.copyOf(keys), Map.copyOf(context), useAmount, target, xp, treasury, weight,
                Math.max(1, minLevel));
    }

    static GuildPerkDef perk(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String desc = ctx.string(s, "description", "");
        String icon = ctx.string(s, "icon", "gui/feature/guild");
        int level = ctx.requireInt(s, "level", 1, 100);
        Map<Stat, Double> stats = new EnumMap<>(Stat.class);
        ConfigurationSection ss = ctx.section(s, "stats");
        if (ss != null) {
            for (String k : ss.getKeys(false)) {
                Stat st;
                try {
                    st = Stat.parse(k);
                } catch (IllegalArgumentException e) {
                    st = null;
                }
                if (st == null) {
                    ctx.error(ss, k, "unknown stat '" + k + "'");
                    continue;
                }
                double v = ctx.number(ss, k, 0);
                if (v != 0) stats.put(st, v);
            }
        }
        int tabs = Math.max(0, ctx.integer(s, "bank-tabs", 0));
        int slots = Math.max(0, ctx.integer(s, "member-slots", 0));
        if (stats.isEmpty() && tabs == 0 && slots == 0) ctx.warn(s, "stats", "perk does nothing");
        return new GuildPerkDef(id, name, desc, icon, level, Map.copyOf(stats), tabs, slots);
    }

    /** Cross checks against the module configuration. */
    public static void validate(Collection<GuildGoalDef> goals, Collection<GuildPerkDef> perks, int maxLevel, int weeklyGoals,
                                Set<String> iconModels, ContentIssues issues) {
        for (GuildPerkDef p : perks) {
            if (p.level() > maxLevel) issues.warn("guild_perks:" + p.id(), "level " + p.level() + " is above guild.max-level " + maxLevel + "; never unlocks");
            if (!iconModels.isEmpty() && !iconModels.contains(p.icon())) issues.warn("guild_perks:" + p.id(), "icon model '" + p.icon() + "' not in the resource pack");
        }
        for (GuildGoalDef g : goals) {
            if (g.minLevel() > maxLevel) issues.warn("guild_goals:" + g.id(), "min-level " + g.minLevel() + " is above guild.max-level; never picked");
            if (!iconModels.isEmpty() && !iconModels.contains(g.icon())) issues.warn("guild_goals:" + g.id(), "icon model '" + g.icon() + "' not in the resource pack");
        }
        long level1 = goals.stream().filter(g -> g.minLevel() <= 1).count();
        if (weeklyGoals > 0 && level1 < weeklyGoals) {
            issues.warn("guild_goals", "only " + level1 + " goals for level 1 guilds; guild.weekly-goals is " + weeklyGoals);
        }
    }
}
