package gg.resona.cosmetic;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.cosmetic.content.ContentLookup;
import gg.resona.cosmetic.content.DyeParser;
import gg.resona.cosmetic.content.MountParser;
import gg.resona.cosmetic.content.PetParser;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.model.MountDef;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.economy.shop.ShopParser;
import gg.resona.item.content.LootTableParser;
import gg.resona.item.model.ItemDef;
import gg.resona.profession.content.RecipeParser;
import gg.resona.progression.achievement.AchievementParser;
import gg.resona.progression.reputation.FactionParser;
import gg.resona.progression.season.SeasonParser;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Bundled cosmetic content parsed with the plugin's parsers, plus the content it points at (items, loot tables,
 * shops, recipes, factions, seasons, achievements) so the validator runs against the real cross references.
 */
final class BundledCosmeticContent {

    static final Path ROOT = Path.of("src/main/resources/content");

    final ContentIssues issues = new ContentIssues();
    final Map<String, ItemDef> items;
    final Map<String, PetDef> pets;
    final Map<String, MountDef> mounts;
    final Map<String, DyeDef> dyes;
    final Map<String, Map<String, ?>> registries = new HashMap<>();

    private static BundledCosmeticContent cached;

    static synchronized BundledCosmeticContent get() {
        if (cached == null) cached = new BundledCosmeticContent();
        return cached;
    }

    private BundledCosmeticContent() {
        items = BundledClassContent.get().items;
        ContentIssues foreign = new ContentIssues();
        ContentContext other = new ContentContext(foreign);
        registries.put("loot_tables", load("loot_tables", new LootTableParser(), other, foreign));
        registries.put("shops", load("shops", new ShopParser(), other, foreign));
        registries.put("recipes", load("recipes", new RecipeParser(), other, foreign));
        registries.put("factions", load("factions", new FactionParser(), other, foreign));
        registries.put("seasons", load("seasons", new SeasonParser(() -> new SeasonParser.Clock(ZoneId.of("Asia/Seoul"), 6)), other, foreign));
        registries.put("achievements", load("achievements", new AchievementParser(), other, foreign));
        ContentContext ctx = new ContentContext(issues);
        pets = load("pets", new PetParser(), ctx, issues);
        mounts = load("mounts", new MountParser(), ctx, issues);
        dyes = load("dyes", new DyeParser(), ctx, issues);
    }

    ContentLookup lookup() {
        return new ContentLookup(items::get, registries::get);
    }

    private static <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentContext ctx, ContentIssues issues) {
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
                if (sec == null) continue;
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
