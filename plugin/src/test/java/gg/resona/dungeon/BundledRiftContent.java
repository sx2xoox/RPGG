package gg.resona.dungeon;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ModifierParser;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.content.ThemeParser;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Parses the bundled rift content with the module's own parsers (no server: blocks are checked against Material). */
final class BundledRiftContent {

    static final Path ROOT = Path.of("src/main/resources/content");

    final ContentIssues issues = new ContentIssues();
    final Map<String, ThemeDef> themes;
    final Map<String, ModifierDef> modifiers;

    private static BundledRiftContent cached;

    static synchronized BundledRiftContent get() {
        if (cached == null) cached = new BundledRiftContent();
        return cached;
    }

    private BundledRiftContent() {
        ContentContext ctx = new ContentContext(issues);
        themes = load("rifts", new ThemeParser(BundledRiftContent::isBlock), ctx);
        modifiers = load("rift_modifiers", new ModifierParser(), ctx);
    }

    /** Material.isBlock() needs a running server's registries; the block registry check runs in RiftValidator. */
    static boolean isBlock(String name) {
        Material m = Material.matchMaterial(name);
        return m != null && !m.isLegacy() && !m.name().endsWith("_SPAWN_EGG");
    }

    static List<Path> files(String dir) {
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            return s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Every top-level section of a content directory, by id. */
    static Map<String, ConfigurationSection> sections(String dir) {
        Map<String, ConfigurationSection> out = new LinkedHashMap<>();
        for (Path f : files(dir)) {
            YamlConfiguration y = new YamlConfiguration();
            try {
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            } catch (Exception e) {
                throw new IllegalStateException(f + ": " + e.getMessage(), e);
            }
            for (String id : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(id);
                if (s != null) out.put(id, s);
            }
        }
        return out;
    }

    private <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentContext ctx) {
        Map<String, T> out = new LinkedHashMap<>();
        for (Path f : files(dir)) {
            ctx.setFile(dir + "/" + f.getFileName());
            YamlConfiguration y = new YamlConfiguration();
            try {
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            } catch (Exception e) {
                issues.error(f.toString(), "YAML syntax error: " + e.getMessage());
                continue;
            }
            for (String id : y.getKeys(false)) {
                if (!ContentManager.ID_PATTERN.matcher(id).matches()) issues.error(dir + ":" + id, "invalid id");
                if (out.containsKey(id)) issues.error(dir + ":" + id, "duplicate id");
                try {
                    T v = parser.parse(id, y.getConfigurationSection(id), ctx);
                    if (v != null) out.put(id, v);
                } catch (Exception e) {
                    issues.error(dir + ":" + id, "parse failed: " + e);
                }
            }
        }
        return out;
    }
}
