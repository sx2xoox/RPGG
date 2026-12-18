package gg.resona.ui;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** {@code modules/ui.yml}. Invalid values fall back to defaults with a warning. */
public record UiConfig(boolean menuKey, Map<Integer, String> columns, int mailCacheSeconds,
                       boolean tabEnabled, int tabIntervalTicks, String tabLogoGlyph, boolean tabSort, boolean tabNames,
                       boolean joinBroadcast, boolean welcome, int welcomeDelayTicks, boolean welcomeMail,
                       boolean motdEnabled, boolean motdHidePlayers) {

    public static UiConfig load(YamlConfiguration y, Consumer<String> warn) {
        Map<Integer, String> columns = new TreeMap<>();
        ConfigurationSection cs = y.getConfigurationSection("hub.columns");
        if (cs != null) {
            for (String k : cs.getKeys(false)) {
                try {
                    int slot = Integer.parseInt(k.trim());
                    String id = cs.getString(k, "");
                    if (slot < 0 || slot > 44 || !id.matches("[a-z0-9_]+")) throw new IllegalArgumentException();
                    columns.put(slot, id);
                } catch (IllegalArgumentException e) {
                    warn.accept("hub.columns." + k + ": expected '<slot 0-44>: <id>'; ignored");
                }
            }
        }
        return new UiConfig(
                y.getBoolean("menu-key.sneak-swap", true),
                Map.copyOf(columns),
                range(y, "hub.mail-cache-seconds", 30, 5, 600, warn),
                y.getBoolean("tab.enabled", true),
                range(y, "tab.interval-ticks", 40, 10, 400, warn),
                y.getString("tab.logo-glyph", "tab.logo"),
                y.getBoolean("tab.sort", true),
                y.getBoolean("tab.names", true),
                y.getBoolean("join.broadcast", true),
                y.getBoolean("join.welcome", true),
                range(y, "join.welcome-delay-ticks", 40, 0, 400, warn),
                y.getBoolean("join.show-mail", false),
                y.getBoolean("motd.enabled", true),
                y.getBoolean("motd.hide-players", false));
    }

    private static int range(YamlConfiguration y, String key, int def, int min, int max, Consumer<String> warn) {
        if (!y.contains(key)) return def;
        if (!y.isInt(key)) {
            warn.accept(key + ": expected an integer; using " + def);
            return def;
        }
        int v = y.getInt(key);
        if (v < min || v > max) {
            warn.accept(key + ": " + v + " outside [" + min + ", " + max + "]; using " + def);
            return def;
        }
        return v;
    }
}
