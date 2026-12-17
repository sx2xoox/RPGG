package gg.resona.item;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.item.content.AffixParser;
import gg.resona.item.content.ItemContentValidator;
import gg.resona.item.content.ItemDefParser;
import gg.resona.item.content.ItemSetParser;
import gg.resona.item.content.LootTableParser;
import gg.resona.item.forge.ForgeConfig;
import gg.resona.item.forge.GemFamily;
import gg.resona.item.forge.SalvageRule;
import gg.resona.item.forge.content.ForgeContentValidator;
import gg.resona.item.forge.content.GemFamilyParser;
import gg.resona.item.forge.content.SalvageRuleParser;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;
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

/** Parses the bundled item content exactly like the plugin does (same parsers, same validator). */
final class BundledContent {

    static final Path ROOT = Path.of("src/main/resources/content");

    final ContentIssues issues = new ContentIssues();
    final Map<String, ItemDef> items;
    final Map<String, AffixDef> affixes;
    final Map<String, ItemSetDef> sets;
    final Map<String, LootTable> tables;
    final Map<String, GemFamily> gems;
    final Map<String, SalvageRule> salvage;

    private static BundledContent cached;

    static synchronized BundledContent get() {
        if (cached == null) cached = new BundledContent();
        return cached;
    }

    private BundledContent() {
        ContentContext ctx = new ContentContext(issues);
        items = load("items", new ItemDefParser(BundledContent::materialExists), ctx);
        affixes = load("affixes", new AffixParser(), ctx);
        sets = load("item_sets", new ItemSetParser(), ctx);
        tables = load("loot_tables", new LootTableParser(), ctx);
        gems = load("gems", new GemFamilyParser(), ctx);
        salvage = load("salvage", new SalvageRuleParser(), ctx);
        ItemContentValidator.validate(items, affixes, sets, tables, issues);
        ForgeContentValidator.validate(items, gems, salvage, ForgeConfig.defaults().gems().combineGold().size(), issues);
    }

    static boolean materialExists(String id) {
        Material m = Material.matchMaterial(id);
        return m != null && !m.isLegacy();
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
