package gg.resona.adventure;

import gg.resona.adventure.content.AdventureValidator;
import gg.resona.adventure.content.PuzzleParser;
import gg.resona.adventure.content.TreasureMapParser;
import gg.resona.adventure.content.VariantParser;
import gg.resona.adventure.content.WorldEventParser;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.adventure.model.VariantDef;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.mob.content.MobParser;
import gg.resona.mob.model.MobDef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Parses the bundled adventure content with the plugin's own parsers and validator. Cross references into other
 * modules (zones, mobs, items, loot tables, shops, points of interest, codex lore) resolve against their bundled YAML.
 */
final class BundledAdventureContent {

    static final Path ROOT = Path.of("src/main/resources/content");

    final ContentIssues issues = new ContentIssues();
    final Map<String, WorldEventDef> events;
    final Map<String, TreasureMapDef> maps;
    final Map<String, PuzzleDef> puzzles;
    final Map<String, VariantDef> variants;
    final Map<String, MobDef> mobs;
    final Map<String, YamlConfiguration> raw = new HashMap<>();
    final Set<String> hiddenPois = new HashSet<>();
    final Map<String, String> poiCodex = new HashMap<>();
    final Map<String, ConfigurationSection> lore = new HashMap<>();

    private static BundledAdventureContent cached;

    static synchronized BundledAdventureContent get() {
        if (cached == null) cached = new BundledAdventureContent();
        return cached;
    }

    private BundledAdventureContent() {
        ContentContext ctx = new ContentContext(issues);
        // other modules' content: parsed into a throwaway issue list (their own tests judge it)
        ContentContext quiet = new ContentContext(new ContentIssues());
        mobs = load("mobs", new MobParser(id -> {
            Material m = Material.matchMaterial(id);
            return m != null && !m.isLegacy();
        }), quiet);
        events = load("world_events", new WorldEventParser(), ctx);
        maps = load("treasure_maps", new TreasureMapParser(), ctx);
        puzzles = load("puzzles", new PuzzleParser(), ctx);
        variants = load("mob_variants", new VariantParser(), ctx);

        Set<String> zones = ids("zones");
        for (YamlConfiguration y : yamls("zones")) {
            for (String k : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(k);
                if (s != null && s.isList("aliases")) zones.addAll(s.getStringList("aliases"));
            }
        }
        Set<String> items = ids("items");
        Set<String> loot = ids("loot_tables");
        Set<String> shops = ids("shops");
        Set<String> pois = new HashSet<>();
        for (YamlConfiguration y : yamls("points_of_interest")) {
            for (String k : y.getKeys(false)) {
                pois.add(k);
                ConfigurationSection s = y.getConfigurationSection(k);
                if (s == null) continue;
                if (s.getBoolean("hidden", false)) hiddenPois.add(k);
                if (s.isString("codex")) poiCodex.put(k, s.getString("codex"));
            }
        }
        for (YamlConfiguration y : yamls("codex")) {
            for (String k : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(k);
                if (s != null && "lore".equals(s.getString("type"))) lore.put(k, s);
            }
        }
        AdventureValidator.validate(events, maps, puzzles, variants, new AdventureValidator.Refs() {
            @Override
            public boolean zone(String id) {
                return zones.contains(id);
            }

            @Override
            public boolean mob(String id) {
                return mobs.containsKey(id);
            }

            @Override
            public String entity(String mobId) {
                MobDef d = mobs.get(mobId);
                return d == null ? null : d.entity().name().toLowerCase(Locale.ROOT);
            }

            @Override
            public boolean item(String id) {
                return items.contains(id);
            }

            @Override
            public boolean lootTable(String id) {
                return loot.contains(id);
            }

            @Override
            public boolean shop(String id) {
                return shops.contains(id.split(":", 2)[0]);
            }

            @Override
            public boolean poi(String id) {
                return pois.contains(id);
            }

            @Override
            public boolean hiddenPoi(String id) {
                return hiddenPois.contains(id);
            }

            @Override
            public boolean lore(String id) {
                return lore.containsKey(id);
            }
        }, issues);
    }

    YamlConfiguration yaml(String relative) {
        return raw.computeIfAbsent(relative, r -> read(ROOT.resolve(r)));
    }

    static YamlConfiguration read(Path f) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(f + ": " + e.getMessage(), e);
        }
        return y;
    }

    private static List<YamlConfiguration> yamls(String dir) {
        return files(dir).stream().map(BundledAdventureContent::read).toList();
    }

    private static Set<String> ids(String dir) {
        Set<String> out = new HashSet<>();
        for (YamlConfiguration y : yamls(dir)) out.addAll(y.getKeys(false));
        return out;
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
            YamlConfiguration y;
            try {
                y = read(f);
            } catch (Exception e) {
                ctx.issues().error(f.toString(), "YAML syntax error: " + e.getMessage());
                continue;
            }
            for (String id : y.getKeys(false)) {
                if (!ContentManager.ID_PATTERN.matcher(id).matches()) ctx.issues().error(dir + ":" + id, "invalid id");
                if (out.containsKey(id)) ctx.issues().error(dir + ":" + id, "duplicate id");
                try {
                    T v = parser.parse(id, y.getConfigurationSection(id), ctx);
                    if (v != null) out.put(id, v);
                } catch (Exception e) {
                    ctx.issues().error(dir + ":" + id, "parse failed: " + e);
                }
            }
        }
        return out;
    }
}
