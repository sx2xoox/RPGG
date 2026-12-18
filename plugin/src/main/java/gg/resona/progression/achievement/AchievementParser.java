package gg.resona.progression.achievement;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.progression.common.ActivityFilter;
import gg.resona.progression.common.Parse;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Parses {@code content/achievements/*.yml}.
 * <pre>
 * kill_many:
 *   name: 사냥꾼
 *   description: 몬스터 <goal>마리 처치
 *   category: combat
 *   criterion: {type: count, activity: kill, where: {rank: "!boss"}}
 *   tiers: [100, 1000, 10000]        # bronze / silver / gold (two tiers: bronze / silver) with default points
 *   title: hunter                     # optional, granted with the last tier
 * </pre>
 * Tiers may also be full sections: {@code - {goal: 5, medal: gold, points: 30, title: x, broadcast: true, tokens: 5}}.
 * {@code tokens} (cosmetic tokens, default by medal: bronze 0, silver 1, gold 3) at the top level applies to the last tier.
 */
public final class AchievementParser implements ContentParser<AchievementDef> {

    public static final int MAX_TIERS = 3;
    private static final Set<String> KEYS = Set.of("name", "description", "category", "order", "icon", "secret",
            "criterion", "tiers", "title", "broadcast", "medal", "points", "tokens");
    private static final Set<String> CRITERION_KEYS = Set.of("type", "activity", "key", "where", "sum", "metric", "param");
    private static final Set<String> TIER_KEYS = Set.of("goal", "medal", "points", "title", "broadcast", "tokens");

    @Override
    public AchievementDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Parse.unknownKeys(s, KEYS, ctx);
        String name = ctx.requireString(s, "name");
        String description = ctx.requireString(s, "description");
        AchievementCategory category = ctx.enumValue(s, "category", AchievementCategory.class, null);
        if (category == null) {
            ctx.error(s, "category", "category missing or unknown");
            return null;
        }
        int order = ctx.integer(s, "order", 0);
        String icon = ctx.string(s, "icon", null);
        boolean secret = ctx.bool(s, "secret", category == AchievementCategory.SECRET);

        ConfigurationSection c = ctx.section(s, "criterion");
        if (c == null) {
            ctx.error(s, "criterion", "criterion missing");
            return null;
        }
        Criterion criterion = criterion(c, ctx);
        if (criterion == null) return null;

        List<AchievementDef.Tier> tiers = tiers(s, ctx);
        if (tiers == null || tiers.isEmpty()) return null;
        return new AchievementDef(id, name, description, category, order, icon, secret, criterion, tiers);
    }

    static Criterion criterion(ConfigurationSection c, ContentContext ctx) {
        Parse.unknownKeys(c, CRITERION_KEYS, ctx);
        Criterion.Type type = ctx.enumValue(c, "type", Criterion.Type.class, Criterion.Type.COUNT);
        if (type == Criterion.Type.STATE) {
            StateMetric metric = StateMetric.parse(c.getString("metric"));
            if (metric == null) {
                ctx.error(c, "metric", "unknown or missing state metric '" + c.getString("metric") + "'");
                return null;
            }
            String param = c.getString("param");
            if (param != null && !metric.takesParam()) ctx.error(c, "param", metric.id() + " takes no param");
            if (c.contains("activity")) ctx.error(c, "activity", "state criteria take no activity");
            return new Criterion(type, null, false, metric, metric.takesParam() ? param : null);
        }
        if (c.contains("metric")) ctx.error(c, "metric", "metric only applies to type: state");
        ActivityFilter filter = Parse.filter(c, ctx);
        if (filter == null) return null;
        boolean sum = ctx.bool(c, "sum", false);
        if (sum && type != Criterion.Type.COUNT) ctx.error(c, "sum", "sum only applies to type: count");
        return new Criterion(type, filter, sum, null, null);
    }

    private static List<AchievementDef.Tier> tiers(ConfigurationSection s, ContentContext ctx) {
        String lastTitle = Parse.id(s, "title", ctx);
        List<AchievementDef.Tier> out = new ArrayList<>();
        List<?> raw = s.getList("tiers");
        if (raw == null) {
            // single tier from top-level keys
            if (!s.contains("goal") && !s.contains("tiers")) {
                ctx.error(s, "tiers", "tiers missing");
                return null;
            }
            ctx.error(s, "tiers", "tiers must be a list");
            return null;
        }
        if (raw.isEmpty() || raw.size() > MAX_TIERS) {
            ctx.error(s, "tiers", "1.." + MAX_TIERS + " tiers needed");
            return null;
        }
        boolean numeric = raw.stream().allMatch(o -> o instanceof Number);
        if (numeric) {
            Medal single = ctx.enumValue(s, "medal", Medal.class, Medal.BRONZE);
            for (int i = 0; i < raw.size(); i++) {
                long goal = ((Number) raw.get(i)).longValue();
                Medal medal = raw.size() == 1 ? single : Medal.values()[i];
                boolean last = i == raw.size() - 1;
                int points = last && s.contains("points") ? ctx.integer(s, "points", medal.defaultPoints()) : medal.defaultPoints();
                boolean broadcast = last ? ctx.bool(s, "broadcast", medal == Medal.GOLD) : false;
                int tokens = last && s.contains("tokens") ? ctx.integer(s, "tokens", medal.defaultTokens()) : medal.defaultTokens();
                out.add(new AchievementDef.Tier(goal, medal, points, last ? lastTitle : null, broadcast, tokens));
            }
        } else {
            if (s.contains("medal") || s.contains("points") || s.contains("broadcast") || s.contains("tokens")) {
                ctx.error(s, "tiers", "medal/points/broadcast/tokens go into the tier sections when tiers are sections");
            }
            List<ConfigurationSection> secs = ctx.sectionList(s, "tiers");
            if (secs.size() != raw.size()) {
                ctx.error(s, "tiers", "tiers must be all numbers or all sections");
                return null;
            }
            for (int i = 0; i < secs.size(); i++) {
                ConfigurationSection t = secs.get(i);
                Parse.unknownKeys(t, TIER_KEYS, ctx);
                if (!t.contains("goal")) {
                    ctx.error(t, "goal", "tier goal missing");
                    return null;
                }
                long goal = t.getLong("goal");
                Medal medal = ctx.enumValue(t, "medal", Medal.class, Medal.values()[Math.min(i, 2)]);
                int points = ctx.integer(t, "points", medal.defaultPoints());
                String title = Parse.id(t, "title", ctx);
                if (title == null && i == secs.size() - 1) title = lastTitle;
                boolean broadcast = ctx.bool(t, "broadcast", medal == Medal.GOLD);
                int tokens = ctx.integer(t, "tokens", medal.defaultTokens());
                out.add(new AchievementDef.Tier(goal, medal, points, title, broadcast, tokens));
            }
        }
        for (int i = 0; i < out.size(); i++) {
            AchievementDef.Tier t = out.get(i);
            if (t.goal() < 1) ctx.error(s, "tiers", "tier goal must be at least 1");
            if (i > 0 && t.goal() <= out.get(i - 1).goal()) ctx.error(s, "tiers", "tier goals must ascend");
            if (t.points() < 0 || t.points() > 1000) ctx.error(s, "tiers", "points must be 0..1000");
            if (t.tokens() < 0 || t.tokens() > 50) ctx.error(s, "tiers", "tokens must be 0..50");
        }
        return out;
    }
}
