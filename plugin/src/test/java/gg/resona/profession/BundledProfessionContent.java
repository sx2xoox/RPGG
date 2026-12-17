package gg.resona.profession;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.item.content.ItemDefParser;
import gg.resona.item.content.LootTableParser;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.ItemDef;
import gg.resona.profession.content.Blocks;
import gg.resona.profession.content.BuffParser;
import gg.resona.profession.content.GatheringParser;
import gg.resona.profession.content.ProfessionParser;
import gg.resona.profession.content.ProfessionValidator;
import gg.resona.profession.content.RecipeParser;
import gg.resona.profession.model.BuffDef;
import gg.resona.profession.model.GatheringDef;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.RecipeDef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** Parses the bundled profession content with the plugin's parsers and validator, against the bundled items and zones. */
final class BundledProfessionContent {

    static final Path ROOT = Path.of("src/main/resources/content");

    final ContentIssues issues = new ContentIssues();
    final ContentIssues itemIssues = new ContentIssues();
    final Map<String, ItemDef> items;
    final Map<String, LootTable> tables;
    final Map<String, String> zones = new HashMap<>();
    final Map<String, ProfessionDef> professions;
    final Map<String, GatheringDef> gathering;
    final Map<String, RecipeDef> recipes;
    final Map<String, BuffDef> buffs;

    private static BundledProfessionContent cached;

    static synchronized BundledProfessionContent get() {
        if (cached == null) cached = new BundledProfessionContent();
        return cached;
    }

    /** Without a server Material.isBlock() is unavailable; names are still checked (the live server checks block-ness). */
    static final Blocks BLOCKS = new Blocks(m -> true);

    private BundledProfessionContent() {
        ContentContext itemCtx = new ContentContext(itemIssues);
        items = load("items", new ItemDefParser(id -> {
            Material m = Material.matchMaterial(id);
            return m != null && !m.isLegacy();
        }), itemCtx);
        tables = load("loot_tables", new LootTableParser(), itemCtx);
        loadZones();

        ContentContext ctx = new ContentContext(issues);
        professions = load("professions", new ProfessionParser(BLOCKS), ctx);
        gathering = load("gathering_nodes", new GatheringParser(BLOCKS), ctx);
        recipes = load("recipes", new RecipeParser(), ctx);
        buffs = load("buffs", new BuffParser(), ctx);
        ProfessionValidator.validate(professions, gathering, recipes, buffs, lookup(), issues);
    }

    ProfessionValidator.Lookup lookup() {
        return new ProfessionValidator.Lookup() {
            @Override
            public ProfessionValidator.ItemInfo item(String id) {
                ItemDef d = id == null ? null : items.get(id);
                return d == null ? null : new ProfessionValidator.ItemInfo(d.isGear(), d.consume() != null);
            }

            @Override
            public boolean lootTable(String id) {
                return tables.containsKey(id);
            }

            @Override
            public String zone(String idOrAlias) {
                return idOrAlias == null ? null : zones.get(idOrAlias.toLowerCase(Locale.ROOT));
            }
        };
    }

    private void loadZones() {
        try (Stream<Path> s = Files.walk(ROOT.resolve("zones"))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                for (String id : y.getKeys(false)) {
                    zones.put(id, id);
                    for (String a : y.getStringList(id + ".aliases")) zones.put(a.toLowerCase(Locale.ROOT), id);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentContext ctx) {
        Map<String, T> out = new LinkedHashMap<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        for (Path f : files) {
            ctx.setFile(dir + "/" + f.getFileName());
            YamlConfiguration y = new YamlConfiguration();
            try {
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            } catch (Exception e) {
                ctx.issues().error(f.toString(), "YAML syntax error: " + e.getMessage());
                continue;
            }
            for (String id : y.getKeys(false)) {
                if (!ContentManager.ID_PATTERN.matcher(id).matches()) ctx.issues().error(dir + ":" + id, "invalid id");
                if (out.containsKey(id)) ctx.issues().error(dir + ":" + id, "duplicate id");
                ConfigurationSection sec = y.getConfigurationSection(id);
                try {
                    T v = parser.parse(id, sec, ctx);
                    if (v != null) out.put(id, v);
                } catch (Exception e) {
                    ctx.issues().error(dir + ":" + id, "parse failed: " + e);
                }
            }
        }
        return out;
    }
}
