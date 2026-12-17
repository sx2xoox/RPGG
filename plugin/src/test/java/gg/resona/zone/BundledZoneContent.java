package gg.resona.zone;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.zone.content.PoiParser;
import gg.resona.zone.content.WaystoneParser;
import gg.resona.zone.content.ZoneParser;
import gg.resona.zone.content.ZoneValidator;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.key.Key;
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

/**
 * Parses the bundled zone content with the module's own parsers and validator. Sound keys only need to parse (the
 * registry needs a running server); block materials are checked against {@link Material}.
 */
final class BundledZoneContent {

    static final Path ROOT = Path.of("src/main/resources/content");
    static final String MAIN_WORLD = "world";

    final ContentIssues issues = new ContentIssues();
    final Map<String, ZoneDef> zones;
    final Map<String, WaystoneDef> waystones;
    final Map<String, PoiDef> pois;

    private static BundledZoneContent cached;

    static synchronized BundledZoneContent get() {
        if (cached == null) cached = new BundledZoneContent();
        return cached;
    }

    private BundledZoneContent() {
        ContentContext ctx = new ContentContext(issues);
        zones = load("zones", new ZoneParser(BundledZoneContent::isBlock, Key::parseable), ctx);
        pois = load("points_of_interest", new PoiParser(), ctx);
        waystones = load("waystones", new WaystoneParser(), ctx);
        ZoneValidator.validate(zones, waystones, pois, ZoneModule.MAP_SOCKETS, MAIN_WORLD, issues);
    }

    static boolean isBlock(String name) {
        Material m = Material.matchMaterial(name);
        return m != null && !m.isLegacy() && !m.name().endsWith("_SPAWN_EGG");
    }

    private static List<Path> files(String dir) {
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            return s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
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
                ConfigurationSection sec = y.getConfigurationSection(id);
                try {
                    T v = parser.parse(id, sec, ctx);
                    if (v != null) out.put(id, v);
                } catch (Exception e) {
                    issues.error(dir + ":" + id, "parse failed: " + e);
                }
            }
        }
        return out;
    }
}
