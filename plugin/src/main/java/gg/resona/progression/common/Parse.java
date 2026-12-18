package gg.resona.progression.common;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.event.Activity;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Shared content readers of the progression module (stats, activity filters, text lists, unknown keys). */
public final class Parse {

    private Parse() {
    }

    /** Warns about keys that the parser does not know (typos would otherwise be silently ignored). */
    public static void unknownKeys(ConfigurationSection s, Set<String> known, ContentContext ctx) {
        for (String k : s.getKeys(false)) if (!known.contains(k)) ctx.warn(s, k, "unknown key");
    }

    /** {@code stats: {strength: 5, crit_chance: 0.01}}. Percent stats are fractions. */
    public static Map<Stat, Double> stats(ConfigurationSection s, String key, ContentContext ctx) {
        Map<Stat, Double> out = new EnumMap<>(Stat.class);
        ConfigurationSection sec = ctx.section(s, key);
        if (sec == null) return out;
        for (String k : sec.getKeys(false)) {
            Stat stat;
            try {
                stat = Stat.parse(k);
            } catch (IllegalArgumentException e) {
                ctx.error(sec, k, "unknown stat '" + k + "'");
                continue;
            }
            double v = ctx.number(sec, k, 0);
            if (v == 0) {
                ctx.warn(sec, k, "zero value");
                continue;
            }
            if (stat.format() == Stat.Format.PERCENT && Math.abs(v) >= 1) {
                ctx.error(sec, k, "percent stats are fractions (0.05 = 5%), got " + v);
                continue;
            }
            out.put(stat, v);
        }
        return out;
    }

    /** A string or a list of strings as one text block (lines joined with {@code <newline>}). */
    public static String text(ConfigurationSection s, String key, ContentContext ctx) {
        List<String> lines = ctx.strings(s, key);
        return String.join("<newline>", lines);
    }

    /** Lower-snake id or null (records an error when present but malformed). */
    public static String id(ConfigurationSection s, String key, ContentContext ctx) {
        String v = s.getString(key);
        if (v == null || v.isBlank()) return null;
        v = v.trim();
        if (!ContentManager.ID_PATTERN.matcher(v).matches()) {
            ctx.error(s, key, "invalid id '" + v + "'");
            return null;
        }
        return v;
    }

    public static ValueMatcher matcher(ConfigurationSection s, String key, ContentContext ctx) {
        if (!s.contains(key)) return null;
        List<String> raw = s.isList(key) ? s.getStringList(key) : List.of(String.valueOf(s.get(key)));
        String[] problem = new String[1];
        ValueMatcher m = ValueMatcher.parse(raw, problem);
        if (m == null) ctx.error(s, key, problem[0]);
        return m;
    }

    /**
     * Activity filter from {@code activity: kill}, {@code key: echo_rat | [a, b] | "poi:*"}, {@code where: {rank: boss}}.
     * Returns null after recording an error.
     */
    public static ActivityFilter filter(ConfigurationSection s, ContentContext ctx) {
        String raw = s.getString("activity");
        if (raw == null) {
            ctx.error(s, "activity", "required activity missing");
            return null;
        }
        Activity a;
        try {
            a = Activity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            ctx.error(s, "activity", "unknown activity '" + raw + "'");
            return null;
        }
        ValueMatcher key = matcher(s, "key", ctx);
        if (s.contains("key") && key == null) return null;
        Map<String, ValueMatcher> where = new LinkedHashMap<>();
        ConfigurationSection w = ctx.section(s, "where");
        if (w != null) {
            for (String k : w.getKeys(false)) {
                ValueMatcher m = matcher(w, k, ctx);
                if (m == null) return null;
                where.put(k, m);
            }
        }
        return new ActivityFilter(a, key, where);
    }

    public static List<String> lines(ConfigurationSection s, String key, ContentContext ctx) {
        return new ArrayList<>(ctx.strings(s, key));
    }
}
