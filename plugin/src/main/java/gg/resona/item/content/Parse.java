package gg.resona.item.content;

import gg.resona.core.content.ContentContext;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Shared helpers for the item content parsers. */
final class Parse {
    private Parse() {
    }

    /** Reads {@code key} as an int, a two-element list {@code [min, max]} or a section {@code {min, max}}. */
    static int[] range(ContentContext ctx, ConfigurationSection s, String key, int defMin, int defMax, int lo, int hi) {
        if (!s.contains(key)) return new int[]{defMin, defMax};
        int min, max;
        if (s.isInt(key)) {
            min = max = s.getInt(key);
        } else if (s.isList(key)) {
            List<?> l = s.getList(key);
            if (l == null || l.size() != 2 || !(l.get(0) instanceof Number a) || !(l.get(1) instanceof Number b)) {
                ctx.error(s, key, "expected [min, max]");
                return new int[]{defMin, defMax};
            }
            min = a.intValue();
            max = b.intValue();
        } else if (s.isConfigurationSection(key)) {
            ConfigurationSection r = s.getConfigurationSection(key);
            min = ctx.integer(r, "min", defMin);
            max = ctx.integer(r, "max", min);
        } else {
            ctx.error(s, key, "expected number, [min, max] or {min, max}");
            return new int[]{defMin, defMax};
        }
        if (min > max) {
            ctx.error(s, key, "min " + min + " > max " + max);
            int t = min;
            min = max;
            max = t;
        }
        if (min < lo || max > hi) {
            ctx.error(s, key, "range [" + min + ", " + max + "] outside [" + lo + ", " + hi + "]");
            min = Math.clamp(min, lo, hi);
            max = Math.clamp(max, lo, hi);
        }
        return new int[]{min, max};
    }

    static Stat stat(ContentContext ctx, ConfigurationSection s, String key, String raw) {
        try {
            return Stat.parse(raw);
        } catch (IllegalArgumentException e) {
            ctx.error(s, key, "unknown stat '" + raw + "'");
            return null;
        }
    }

    /** Reads a {@code {stat: value}} section. */
    static Map<Stat, Double> stats(ContentContext ctx, ConfigurationSection parent, String key) {
        Map<Stat, Double> out = new EnumMap<>(Stat.class);
        ConfigurationSection s = ctx.section(parent, key);
        if (s == null) return out;
        for (String k : s.getKeys(false)) {
            Stat st = stat(ctx, s, k, k);
            if (st == null) continue;
            double v = ctx.number(s, k, 0);
            if (v == 0) ctx.warn(s, k, "zero stat value");
            out.merge(st, v, Double::sum);
        }
        return out;
    }

    /** Text block: a single string or a list of lines. */
    static List<String> lines(ContentContext ctx, ConfigurationSection s, String key) {
        return ctx.strings(s, key);
    }

    static String lower(String s) {
        return s == null ? null : s.trim().toLowerCase(Locale.ROOT);
    }
}
