package gg.resona.core.content;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Typed accessors for content parsing. Every read failure is recorded in {@link ContentIssues}
 * with the exact file/path and a sane fallback is returned, so a single typo never prevents the
 * server from starting but is always visible in the startup report and in {@code /rpgadmin validate}.
 */
public final class ContentContext {

    private final ContentIssues issues;
    private String file = "?";

    public ContentContext(ContentIssues issues) {
        this.issues = issues;
    }

    public void setFile(String file) {
        this.file = file;
    }

    public String file() {
        return file;
    }

    public ContentIssues issues() {
        return issues;
    }

    public String where(ConfigurationSection s, String key) {
        String path = s.getCurrentPath() == null || s.getCurrentPath().isEmpty() ? key : s.getCurrentPath() + "." + key;
        return file + ":" + path;
    }

    public void error(ConfigurationSection s, String key, String msg) {
        issues.error(where(s, key), msg);
    }

    public void warn(ConfigurationSection s, String key, String msg) {
        issues.warn(where(s, key), msg);
    }

    public String requireString(ConfigurationSection s, String key) {
        String v = s.getString(key);
        if (v == null || v.isBlank()) {
            error(s, key, "required string missing");
            return "";
        }
        return v;
    }

    public String string(ConfigurationSection s, String key, String def) {
        return s.getString(key, def);
    }

    public int integer(ConfigurationSection s, String key, int def) {
        if (!s.contains(key)) return def;
        if (!s.isInt(key) && !s.isLong(key)) {
            error(s, key, "expected integer, got '" + s.get(key) + "'");
            return def;
        }
        return s.getInt(key);
    }

    public int requireInt(ConfigurationSection s, String key, int min, int max) {
        if (!s.contains(key)) {
            error(s, key, "required integer missing");
            return min;
        }
        int v = integer(s, key, min);
        if (v < min || v > max) {
            error(s, key, "value " + v + " out of range [" + min + ", " + max + "]");
            return Math.clamp(v, min, max);
        }
        return v;
    }

    public double number(ConfigurationSection s, String key, double def) {
        if (!s.contains(key)) return def;
        Object o = s.get(key);
        if (o instanceof Number n) return n.doubleValue();
        error(s, key, "expected number, got '" + o + "'");
        return def;
    }

    public boolean bool(ConfigurationSection s, String key, boolean def) {
        if (!s.contains(key)) return def;
        if (!s.isBoolean(key)) {
            error(s, key, "expected boolean");
            return def;
        }
        return s.getBoolean(key);
    }

    public List<String> strings(ConfigurationSection s, String key) {
        if (!s.contains(key)) return List.of();
        if (s.isString(key)) return List.of(s.getString(key));
        if (!s.isList(key)) {
            error(s, key, "expected list of strings");
            return List.of();
        }
        return List.copyOf(s.getStringList(key));
    }

    public <E extends Enum<E>> E enumValue(ConfigurationSection s, String key, Class<E> type, E def) {
        String raw = s.getString(key);
        if (raw == null) return def;
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException e) {
            error(s, key, "unknown " + type.getSimpleName() + " '" + raw + "'");
            return def;
        }
    }

    public ConfigurationSection section(ConfigurationSection s, String key) {
        ConfigurationSection c = s.getConfigurationSection(key);
        if (c == null && s.contains(key)) {
            error(s, key, "expected a section");
        }
        return c;
    }

    /** Reads a list of maps (e.g. {@code objectives: [{type: kill, ...}]}) as sections. */
    public List<ConfigurationSection> sectionList(ConfigurationSection s, String key) {
        List<ConfigurationSection> out = new ArrayList<>();
        if (!s.contains(key)) return out;
        if (s.isConfigurationSection(key)) {
            ConfigurationSection parent = s.getConfigurationSection(key);
            for (String k : parent.getKeys(false)) {
                ConfigurationSection c = parent.getConfigurationSection(k);
                if (c != null) out.add(c);
            }
            return out;
        }
        List<Map<?, ?>> maps = s.getMapList(key);
        int i = 0;
        for (Map<?, ?> m : maps) {
            org.bukkit.configuration.MemoryConfiguration mc = new org.bukkit.configuration.MemoryConfiguration();
            ConfigurationSection child = mc.createSection(s.getCurrentPath() + "." + key + "[" + i + "]", m);
            out.add(child);
            i++;
        }
        return out;
    }
}
