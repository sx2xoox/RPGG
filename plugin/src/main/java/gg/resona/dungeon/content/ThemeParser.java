package gg.resona.dungeon.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Parses {@code content/rifts/*.yml}. Block names are checked with {@code blockName} (the material part only; full
 * block-state strings are verified against the server by the module validator).
 */
public final class ThemeParser implements ContentParser<ThemeDef> {

    private final Predicate<String> blockName;

    public ThemeParser(Predicate<String> blockName) {
        this.blockName = blockName;
    }

    @Override
    public ThemeDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String zone = ctx.requireString(s, "zone");
        String color = ctx.string(s, "color", "primary");
        int weight = ctx.integer(s, "weight", 10);
        if (weight < 0) ctx.error(s, "weight", "must be >= 0");
        List<String> description = ctx.strings(s, "description");
        String ambient = s.getString("ambient");
        if (ambient != null) ambient = ambient.trim().toUpperCase(Locale.ROOT);

        List<String> normals = List.of(), elites = List.of();
        Map<String, Integer> guardians = new LinkedHashMap<>();
        ConfigurationSection mobs = ctx.section(s, "mobs");
        if (mobs == null) {
            ctx.error(s, "mobs", "required section missing");
        } else {
            normals = ctx.strings(mobs, "normal");
            elites = ctx.strings(mobs, "elite");
            if (normals.size() < 3) ctx.error(mobs, "normal", "at least 3 normal enemies required");
            if (elites.isEmpty()) ctx.error(mobs, "elite", "at least 1 elite required");
            ConfigurationSection g = mobs.getConfigurationSection("guardians");
            if (g != null) {
                for (String k : g.getKeys(false)) {
                    int w = g.getInt(k, 0);
                    if (w <= 0) ctx.error(g, k, "weight must be positive");
                    else guardians.put(k, w);
                }
            } else {
                for (String k : ctx.strings(mobs, "guardians")) guardians.put(k, 1);
            }
            if (guardians.isEmpty()) ctx.error(mobs, "guardians", "at least 1 guardian required");
        }

        ThemeStyle style = style(ctx.section(s, "style"), s, ctx);
        return new ThemeDef(id, name, zone, color, description, normals, elites, guardians, ambient, weight, style);
    }

    private ThemeStyle style(ConfigurationSection st, ConfigurationSection parent, ContentContext ctx) {
        Map<StyleRole, List<ThemeStyle.Entry>> roles = new EnumMap<>(StyleRole.class);
        if (st == null) {
            ctx.error(parent, "style", "required section missing");
            return new ThemeStyle(roles, false);
        }
        for (StyleRole role : StyleRole.values()) {
            List<ThemeStyle.Entry> list = entries(st, role, ctx);
            if (list.isEmpty()) {
                if (role.required) ctx.error(st, role.key(), "required palette role missing");
                continue;
            }
            roles.put(role, list);
        }
        if (roles.containsKey(StyleRole.PUZZLE) && roles.get(StyleRole.PUZZLE).size() != 4) {
            ctx.error(st, "puzzle", "exactly 4 lever colours required");
        }
        for (String k : st.getKeys(false)) {
            if (k.equals("beam_axis")) continue;
            boolean known = false;
            for (StyleRole r : StyleRole.values()) known |= r.key().equals(k);
            if (!known) ctx.warn(st, k, "unknown palette role");
        }
        return new ThemeStyle(roles, ctx.bool(st, "beam_axis", false));
    }

    private List<ThemeStyle.Entry> entries(ConfigurationSection st, StyleRole role, ContentContext ctx) {
        List<ThemeStyle.Entry> out = new ArrayList<>();
        for (String raw : ctx.strings(st, role.key())) {
            String v = raw.trim().toLowerCase(Locale.ROOT);
            int weight = 1;
            int c = v.lastIndexOf(':');
            int bracket = v.indexOf('[');
            if (c > 0 && (bracket < 0 || c > v.lastIndexOf(']'))) {
                String tail = v.substring(c + 1);
                if (tail.matches("\\d+")) {
                    weight = Integer.parseInt(tail);
                    v = v.substring(0, c);
                }
            }
            if (weight <= 0) {
                ctx.error(st, role.key(), "weight must be positive in '" + raw + "'");
                continue;
            }
            String base = ThemeStyle.baseName(v);
            if (!blockName.test(base)) {
                ctx.error(st, role.key(), "unknown block '" + base + "'");
                continue;
            }
            if (role.oriented && v.contains("[")) {
                ctx.error(st, role.key(), "oriented role takes a plain block name, got '" + raw + "'");
                continue;
            }
            out.add(new ThemeStyle.Entry(v, weight));
        }
        return out;
    }
}
