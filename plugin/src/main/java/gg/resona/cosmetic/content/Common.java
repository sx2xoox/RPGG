package gg.resona.cosmetic.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.cosmetic.model.Source;
import gg.resona.item.model.Rarity;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Shared keys of pets, mounts and dyes: name, description, rarity, region, item, sources, hidden, order. */
final class Common {

    static final Set<String> KEYS = Set.of("name", "description", "rarity", "region", "item", "sources", "hidden", "order");
    static final Set<String> REGIONS = Set.of("fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "harbor", "any");
    /** Longest visible name (fits a menu tooltip title and a dialogue choice). */
    static final int MAX_NAME = 14;

    record Base(String name, List<String> description, Rarity rarity, String region, String item, List<Source> sources,
                boolean hidden, int order) {
    }

    private Common() {
    }

    static Base parse(ConfigurationSection s, ContentContext ctx, Set<String> extra) {
        for (String k : s.getKeys(false)) {
            if (!KEYS.contains(k) && !extra.contains(k)) ctx.warn(s, k, "unknown key '" + k + "'");
        }
        String name = ctx.requireString(s, "name");
        if (name.length() > MAX_NAME) ctx.error(s, "name", "name longer than " + MAX_NAME + " characters");
        if (name.contains("<")) ctx.error(s, "name", "plain text only");
        List<String> description = s.isList("description") ? ctx.strings(s, "description")
                : s.isString("description") ? List.of(s.getString("description")) : List.of();
        Rarity rarity = ctx.enumValue(s, "rarity", Rarity.class, Rarity.COMMON);
        String region = ctx.string(s, "region", "any").toLowerCase(Locale.ROOT);
        if (!REGIONS.contains(region)) {
            ctx.error(s, "region", "unknown region '" + region + "' (" + REGIONS + ")");
            region = "any";
        }
        String item = ctx.requireString(s, "item");
        if (item != null && !ContentManager.ID_PATTERN.matcher(item).matches()) ctx.error(s, "item", "invalid item id '" + item + "'");
        List<Source> sources = sources(s, ctx);
        if (sources.isEmpty()) ctx.error(s, "sources", "every cosmetic needs at least one source");
        return new Base(name, description, rarity, region, item == null ? "" : item, sources, ctx.bool(s, "hidden", false),
                ctx.integer(s, "order", 0));
    }

    static List<Source> sources(ConfigurationSection s, ContentContext ctx) {
        List<Source> out = new ArrayList<>();
        List<?> raw = s.getList("sources");
        if (raw == null) return out;
        Set<String> seen = new HashSet<>();
        for (Object o : raw) {
            if (!(o instanceof Map<?, ?> m)) {
                ctx.error(s, "sources", "each source must be a map {type: ...}");
                continue;
            }
            Source src = source(m, s, ctx);
            if (src == null) continue;
            String key = src.type() + ":" + src.ref() + ":" + src.number();
            if (!seen.add(key)) ctx.warn(s, "sources", "duplicate source " + key);
            out.add(src);
        }
        return out;
    }

    static Source source(Map<?, ?> m, ConfigurationSection s, ContentContext ctx) {
        Object t = m.get("type");
        Source.Type type = Source.Type.parse(t == null ? null : t.toString());
        if (type == null) {
            ctx.error(s, "sources", "unknown source type '" + t + "'");
            return null;
        }
        String ref = null;
        if (type.refKey() != null) {
            Object r = m.get(type.refKey());
            if (r == null || r.toString().isBlank()) {
                ctx.error(s, "sources", type.id() + " source needs '" + type.refKey() + "'");
                return null;
            }
            ref = r.toString();
        }
        int number = 0;
        String numKey = switch (type) {
            case REPUTATION -> "rank";
            case SEASON, ACHIEVEMENT -> "tier";
            case TOKENS -> "cost";
            default -> null;
        };
        if (numKey != null) {
            Object n = m.get(numKey);
            if (n instanceof Number num) number = num.intValue();
            else if (type == Source.Type.ACHIEVEMENT && n == null) number = 1;
            else {
                ctx.error(s, "sources", type.id() + " source needs a number '" + numKey + "'");
                return null;
            }
        }
        if (type == Source.Type.TOKENS && (number < 1 || number > 200)) {
            ctx.error(s, "sources", "token cost must be 1..200");
            return null;
        }
        if ((type == Source.Type.REPUTATION || type == Source.Type.SEASON || type == Source.Type.ACHIEVEMENT) && number < 1) {
            ctx.error(s, "sources", type.id() + " " + numKey + " must be at least 1");
            return null;
        }
        Object note = m.get("note");
        return new Source(type, ref, number, note == null ? null : note.toString());
    }

    static List<String> models(ConfigurationSection s, ContentContext ctx, String key, int min, int max) {
        List<String> out = ctx.strings(s, key);
        if (out.size() < min || out.size() > max) ctx.error(s, key, key + " needs " + min + ".." + max + " entries");
        for (String m : out) model(s, ctx, key, m);
        return out;
    }

    static String model(ConfigurationSection s, ContentContext ctx, String key, String m) {
        if (m == null || !m.matches("[a-z0-9_]+(/[a-z0-9_]+)*")) ctx.error(s, key, "invalid model path '" + m + "'");
        return m;
    }

    static double range(ConfigurationSection s, ContentContext ctx, String key, double def, double min, double max) {
        double v = ctx.number(s, key, def);
        if (v < min || v > max) {
            ctx.error(s, key, key + " must be " + min + ".." + max);
            return Math.clamp(v, min, max);
        }
        return v;
    }
}
