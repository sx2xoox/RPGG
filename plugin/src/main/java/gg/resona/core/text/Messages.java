package gg.resona.core.text;

import gg.resona.ResonaPlugin;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Player-facing strings from {@code lang/ko_kr/<module>.yml}. Keys are dotted and prefixed by module id
 * ({@code combat.no_target}). Bundled defaults are merged under the server copy so new keys appear
 * automatically after updates while operator edits are preserved.
 *
 * <p>The special key {@code prefix} is inserted for the {@code <prefix>} tag.
 */
public final class Messages {

    private static volatile Map<String, String> strings = Map.of();
    private static final Set<String> missing = ConcurrentHashMap.newKeySet();

    private Messages() {
    }

    /**
     * Loads every bundled {@code lang/ko_kr/*.yml} (one file per module) and then every file in the
     * server's {@code plugins/Resona/lang/ko_kr/} folder, later values overriding earlier ones.
     * Server files are only created for operators who want to override; bundled defaults always load.
     */
    public static void load(ResonaPlugin plugin) {
        Map<String, String> map = new HashMap<>();
        java.io.File jar = plugin.jarFile();
        if (jar != null && jar.isFile()) {
            try (java.util.jar.JarFile jf = new java.util.jar.JarFile(jar)) {
                var entries = java.util.Collections.list(jf.entries());
                entries.sort(java.util.Comparator.comparing(java.util.jar.JarEntry::getName));
                for (var e : entries) {
                    if (e.isDirectory() || !e.getName().startsWith("lang/ko_kr/") || !e.getName().endsWith(".yml")) continue;
                    YamlConfiguration y = new YamlConfiguration();
                    try (InputStream in = jf.getInputStream(e)) {
                        y.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                    } catch (Exception ex) {
                        plugin.getLogger().severe("Bundled lang file " + e.getName() + " invalid: " + ex);
                        continue;
                    }
                    merge(map, y);
                }
            } catch (java.io.IOException ex) {
                plugin.getLogger().severe("Cannot read bundled lang files: " + ex);
            }
        }
        File dir = new File(plugin.getDataFolder(), "lang/ko_kr");
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files != null) {
            java.util.Arrays.sort(files);
            for (File f : files) {
                YamlConfiguration y = new YamlConfiguration();
                try {
                    y.load(f);
                    merge(map, y);
                } catch (Exception ex) {
                    plugin.getLogger().severe("lang override " + f.getName() + " invalid: " + ex);
                }
            }
        }
        strings = Map.copyOf(map);
        missing.clear();
    }

    private static void merge(Map<String, String> map, YamlConfiguration y) {
        for (String k : y.getKeys(true)) {
            if (!y.isConfigurationSection(k)) map.put(k, join(y, k));
        }
    }

    private static String join(YamlConfiguration y, String k) {
        if (y.isList(k)) {
            List<String> l = y.getStringList(k);
            return String.join("<newline>", l);
        }
        return y.getString(k, "");
    }

    public static boolean has(String key) {
        return strings.containsKey(key);
    }

    public static String raw(String key) {
        String s = strings.get(key);
        if (s == null) {
            missing.add(key);
            return "<c:error>" + key + "</c:error>";
        }
        return s;
    }

    public static Component get(String key, TagResolver... resolvers) {
        TagResolver prefix = Text.ph("prefix", Text.mm(strings.getOrDefault("prefix", "")));
        TagResolver[] all = new TagResolver[resolvers.length + 1];
        System.arraycopy(resolvers, 0, all, 0, resolvers.length);
        all[resolvers.length] = prefix;
        return Text.mm(raw(key), all);
    }

    public static Component item(String key, TagResolver... resolvers) {
        return Text.noItalic(get(key, resolvers)).colorIfAbsent(Palette.TEXT);
    }

    public static void send(Audience to, String key, TagResolver... resolvers) {
        to.sendMessage(get(key, resolvers));
    }

    /** Number of loaded lang keys (status and self-check output). */
    public static int size() {
        return strings.size();
    }

    public static Set<String> missing() {
        return Set.copyOf(missing);
    }
}
