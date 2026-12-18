package gg.resona.progression.season;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.progression.common.ActivityFilter;
import gg.resona.progression.common.Parse;
import org.bukkit.configuration.ConfigurationSection;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Parses {@code content/seasons/*.yml}. Dates are {@code yyyy-MM-dd} in the configured time zone at the configured
 * reset hour; the end date is exclusive.
 * <pre>
 * s1:
 *   name: 첫 서리 시즌
 *   start: "2026-11-30"
 *   end: "2027-03-01"
 *   points_per_tier: 1000
 *   weekly_count: 5
 *   weekly: [{id: hunt, text: "몬스터 <goal>마리 처치", activity: kill, goal: 150, points: 400}]
 *   seasonal: [...]
 *   rewards: [{tier: 1, gold: 500}, {tier: 2, item: health_potion_lumen, amount: 5}, {tier: 10, title: frost_walker}]
 *   finish_title: first_frost_finisher
 * </pre>
 */
public final class SeasonParser implements ContentParser<SeasonDef> {

    public static final int MAX_TIER = 100;
    private static final Set<String> KEYS = Set.of("name", "description", "start", "end", "points_per_tier", "weekly_count",
            "weekly", "seasonal", "rewards", "finish_title");
    private static final Set<String> OBJECTIVE_KEYS = Set.of("id", "text", "activity", "key", "where", "sum", "distinct",
            "goal", "points");
    private static final Set<String> REWARD_KEYS = Set.of("tier", "gold", "bounty_token", "item", "amount", "title");

    /** Time zone and reset hour; read on every parse so a config reload applies. */
    public record Clock(ZoneId zone, int resetHour) {
    }

    private final Supplier<Clock> clock;

    public SeasonParser(Supplier<Clock> clock) {
        this.clock = clock;
    }

    @Override
    public SeasonDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Parse.unknownKeys(s, KEYS, ctx);
        Clock c = clock.get();
        String name = ctx.requireString(s, "name");
        String description = Parse.text(s, "description", ctx);
        LocalDate startDate = date(s, "start", ctx);
        LocalDate endDate = date(s, "end", ctx);
        if (startDate == null || endDate == null) return null;
        long start = SeasonClock.instant(startDate, c.zone(), c.resetHour());
        long end = SeasonClock.instant(endDate, c.zone(), c.resetHour());
        if (end <= start) {
            ctx.error(s, "end", "end must be after start");
            return null;
        }
        if (end - start < SeasonClock.WEEK_MILLIS) ctx.error(s, "end", "a season lasts at least one week");
        int ppt = ctx.requireInt(s, "points_per_tier", 10, 1_000_000);
        int weeklyCount = ctx.integer(s, "weekly_count", 5);

        Set<String> ids = new HashSet<>();
        List<SeasonDef.Objective> weekly = objectives(s, "weekly", ids, ctx);
        List<SeasonDef.Objective> seasonal = objectives(s, "seasonal", ids, ctx);
        if (weekly.isEmpty() && seasonal.isEmpty()) ctx.error(s, "weekly", "season without objectives");
        if (weeklyCount < 0 || weeklyCount > weekly.size()) {
            ctx.error(s, "weekly_count", "weekly_count must be 0.." + weekly.size());
            weeklyCount = Math.clamp(weeklyCount, 0, weekly.size());
        }

        List<SeasonDef.Reward> rewards = new ArrayList<>();
        for (ConfigurationSection r : ctx.sectionList(s, "rewards")) {
            Parse.unknownKeys(r, REWARD_KEYS, ctx);
            int tier = ctx.requireInt(r, "tier", 1, MAX_TIER);
            int kinds = 0;
            if (r.contains("gold")) {
                kinds++;
                long amount = r.getLong("gold");
                if (amount < 1 || amount > 1_000_000) ctx.error(r, "gold", "gold must be 1..1000000");
                else rewards.add(new SeasonDef.Reward(tier, SeasonDef.RewardKind.GOLD, null, amount));
            }
            if (r.contains("bounty_token")) {
                kinds++;
                long amount = r.getLong("bounty_token");
                if (amount < 1 || amount > 10_000) ctx.error(r, "bounty_token", "bounty_token must be 1..10000");
                else rewards.add(new SeasonDef.Reward(tier, SeasonDef.RewardKind.BOUNTY_TOKEN, null, amount));
            }
            if (r.contains("item")) {
                kinds++;
                String item = Parse.id(r, "item", ctx);
                int amount = ctx.integer(r, "amount", 1);
                if (amount < 1 || amount > 640) ctx.error(r, "amount", "amount must be 1..640");
                else if (item != null) rewards.add(new SeasonDef.Reward(tier, SeasonDef.RewardKind.ITEM, item, amount));
            } else if (r.contains("amount")) {
                ctx.error(r, "amount", "amount only applies to item rewards");
            }
            if (r.contains("title")) {
                kinds++;
                String title = Parse.id(r, "title", ctx);
                if (title != null) rewards.add(new SeasonDef.Reward(tier, SeasonDef.RewardKind.TITLE, title, 1));
            }
            if (kinds != 1) ctx.error(r, "tier", "each reward entry needs exactly one of gold, bounty_token, item, title");
        }
        String finish = Parse.id(s, "finish_title", ctx);
        SeasonDef def = new SeasonDef(id, name, description, start, end, ppt, weeklyCount, weekly, seasonal, rewards, finish);
        int max = def.maxTier();
        if (max == 0) ctx.error(s, "rewards", "season without a reward track");
        for (int t = 1; t <= max; t++) {
            if (def.rewardsAt(t).isEmpty()) ctx.warn(s, "rewards", "tier " + t + " has no reward");
        }
        return def;
    }

    private static List<SeasonDef.Objective> objectives(ConfigurationSection s, String key, Set<String> ids, ContentContext ctx) {
        List<SeasonDef.Objective> out = new ArrayList<>();
        for (ConfigurationSection o : ctx.sectionList(s, key)) {
            Parse.unknownKeys(o, OBJECTIVE_KEYS, ctx);
            String oid = Parse.id(o, "id", ctx);
            if (oid == null) {
                ctx.error(o, "id", "objective id missing");
                continue;
            }
            if (!ids.add(oid)) {
                ctx.error(o, "id", "duplicate objective id '" + oid + "'");
                continue;
            }
            String text = ctx.requireString(o, "text");
            ActivityFilter f = Parse.filter(o, ctx);
            if (f == null) continue;
            boolean sum = ctx.bool(o, "sum", false);
            boolean distinct = ctx.bool(o, "distinct", false);
            if (sum && distinct) ctx.error(o, "distinct", "sum and distinct exclude each other");
            if (!o.contains("goal")) {
                ctx.error(o, "goal", "goal missing");
                continue;
            }
            long goal = o.getLong("goal");
            if (goal < 1) {
                ctx.error(o, "goal", "goal must be at least 1");
                continue;
            }
            int points = ctx.requireInt(o, "points", 1, 100_000);
            out.add(new SeasonDef.Objective(oid, text, f, sum, distinct, goal, points));
        }
        return out;
    }

    private static LocalDate date(ConfigurationSection s, String key, ContentContext ctx) {
        Object v = s.get(key);
        if (v == null) {
            ctx.error(s, key, "date missing (yyyy-MM-dd)");
            return null;
        }
        if (v instanceof Date d) return d.toInstant().atZone(ZoneOffset.UTC).toLocalDate();
        try {
            return LocalDate.parse(v.toString().trim());
        } catch (DateTimeParseException e) {
            ctx.error(s, key, "expected yyyy-MM-dd, got '" + v + "'");
            return null;
        }
    }
}
