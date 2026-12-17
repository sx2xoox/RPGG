package gg.resona.zone.content;

import gg.resona.core.content.ContentContext;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/** Small typed readers shared by the zone parsers. */
final class Yaml {
    private Yaml() {
    }

    /** A list of numbers of length {@code min..max}; records an error and returns null otherwise. */
    static double[] numbers(ContentContext ctx, ConfigurationSection s, String key, int min, int max) {
        if (!s.contains(key)) return null;
        List<?> raw = s.getList(key);
        if (raw == null || raw.size() < min || raw.size() > max) {
            ctx.error(s, key, "expected a list of " + (min == max ? min : min + "–" + max) + " numbers");
            return null;
        }
        double[] out = new double[raw.size()];
        for (int i = 0; i < out.length; i++) {
            if (!(raw.get(i) instanceof Number n)) {
                ctx.error(s, key, "element " + i + " is not a number: '" + raw.get(i) + "'");
                return null;
            }
            out[i] = n.doubleValue();
        }
        return out;
    }

    /** Optional number that may also be the word "infinite". */
    static double numberOrInfinite(ContentContext ctx, ConfigurationSection s, String key, double def) {
        if (!s.contains(key)) return def;
        Object o = s.get(key);
        if (o instanceof Number n) return n.doubleValue();
        if (o instanceof String str && (str.equalsIgnoreCase("infinite") || str.equalsIgnoreCase("inf"))) {
            return Double.POSITIVE_INFINITY;
        }
        ctx.error(s, key, "expected a number or 'infinite', got '" + o + "'");
        return def;
    }

    /** Lower-case id or null when blank. */
    static String id(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return raw.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
