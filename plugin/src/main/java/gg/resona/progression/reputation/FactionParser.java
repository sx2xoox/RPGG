package gg.resona.progression.reputation;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.core.event.Activity;
import gg.resona.progression.common.ActivityFilter;
import gg.resona.progression.common.Parse;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Parses {@code content/factions/*.yml}.
 * <pre>
 * bellwardens:
 *   name: 종지기 기사단
 *   floor: -3000
 *   thresholds: [0, 300, 1200, ...]     # rank 1..n
 *   ranks: [불신, 이방인, ...]           # names of rank 0..n
 *   kills: [{activity: kill, where: {mob_category: cultist}, amount: 3}]
 *   kill_daily_cap: 400
 *   titles: {4: bell_friend}
 *   rewards: {2: [{item: health_potion_lumen, amount: 3}]}
 *   shop: quartermaster
 *   hostile_to: glass_consortium
 * </pre>
 */
public final class FactionParser implements ContentParser<FactionDef> {

    public static final int MAX_RANKS = 12;
    private static final Set<String> KEYS = Set.of("name", "description", "icon", "order", "floor", "thresholds", "ranks",
            "kills", "kill_daily_cap", "titles", "rewards", "shop", "hostile_to");

    @Override
    public FactionDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Parse.unknownKeys(s, KEYS, ctx);
        String name = ctx.requireString(s, "name");
        String description = Parse.text(s, "description", ctx);
        String icon = ctx.string(s, "icon", "gui/reputation/" + id);
        int order = ctx.integer(s, "order", 0);

        List<Integer> th = s.getIntegerList("thresholds");
        if (th.isEmpty() || th.size() > MAX_RANKS) {
            ctx.error(s, "thresholds", "1.." + MAX_RANKS + " thresholds needed");
            return null;
        }
        int floor = ctx.integer(s, "floor", Math.min(0, th.getFirst()));
        RankTable table;
        try {
            table = new RankTable(th.stream().mapToInt(Integer::intValue).toArray(), floor);
        } catch (IllegalArgumentException e) {
            ctx.error(s, "thresholds", e.getMessage());
            return null;
        }
        List<String> rankNames = ctx.strings(s, "ranks");
        if (rankNames.size() != table.ranks() + 1) {
            ctx.error(s, "ranks", "expected " + (table.ranks() + 1) + " rank names (rank 0.." + table.ranks() + "), got " + rankNames.size());
            return null;
        }

        List<FactionDef.KillRule> kills = new ArrayList<>();
        for (ConfigurationSection k : ctx.sectionList(s, "kills")) {
            Parse.unknownKeys(k, Set.of("activity", "key", "where", "amount"), ctx);
            ActivityFilter f = Parse.filter(k, ctx);
            if (f == null) continue;
            if (f.activity() != Activity.KILL) {
                ctx.error(k, "activity", "kill rules must use activity: kill");
                continue;
            }
            int amount = ctx.integer(k, "amount", 1);
            if (amount == 0 || Math.abs(amount) > 1000) {
                ctx.error(k, "amount", "amount must be non-zero and at most 1000");
                continue;
            }
            kills.add(new FactionDef.KillRule(f, amount));
        }
        int cap = ctx.integer(s, "kill_daily_cap", 0);
        if (!kills.isEmpty() && cap <= 0) ctx.error(s, "kill_daily_cap", "kill rules need a positive kill_daily_cap");

        Map<Integer, String> titles = new HashMap<>();
        ConfigurationSection ts = ctx.section(s, "titles");
        if (ts != null) {
            for (String k : ts.getKeys(false)) {
                Integer rank = rank(k, table, ts, ctx);
                String t = Parse.id(ts, k, ctx);
                if (rank != null && t != null) titles.put(rank, t);
            }
        }
        Map<Integer, List<FactionDef.ItemReward>> rewards = new HashMap<>();
        ConfigurationSection rs = ctx.section(s, "rewards");
        if (rs != null) {
            for (String k : rs.getKeys(false)) {
                Integer rank = rank(k, table, rs, ctx);
                if (rank == null) continue;
                List<FactionDef.ItemReward> list = new ArrayList<>();
                for (ConfigurationSection r : ctx.sectionList(rs, k)) {
                    Parse.unknownKeys(r, Set.of("item", "amount"), ctx);
                    String item = Parse.id(r, "item", ctx);
                    int amount = ctx.integer(r, "amount", 1);
                    if (item == null) {
                        ctx.error(r, "item", "item missing");
                        continue;
                    }
                    if (amount < 1 || amount > 640) {
                        ctx.error(r, "amount", "amount must be 1..640");
                        continue;
                    }
                    list.add(new FactionDef.ItemReward(item, amount));
                }
                if (!list.isEmpty()) rewards.put(rank, list);
            }
        }
        String shop = Parse.id(s, "shop", ctx);
        String hostile = Parse.id(s, "hostile_to", ctx);
        if (id.equals(hostile)) ctx.error(s, "hostile_to", "a faction cannot be hostile to itself");
        return new FactionDef(id, name, description, icon, order, table, rankNames, kills, cap, titles, rewards, shop, hostile);
    }

    private static Integer rank(String key, RankTable table, ConfigurationSection s, ContentContext ctx) {
        try {
            int r = Integer.parseInt(key);
            if (r < 1 || r > table.ranks()) {
                ctx.error(s, key, "rank must be 1.." + table.ranks());
                return null;
            }
            return r;
        } catch (NumberFormatException e) {
            ctx.error(s, key, "rank keys are numbers");
            return null;
        }
    }
}
