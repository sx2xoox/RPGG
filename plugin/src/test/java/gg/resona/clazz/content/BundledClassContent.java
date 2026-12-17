package gg.resona.clazz.content;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.clazz.talent.TalentNode;
import gg.resona.clazz.talent.TalentParser;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.item.content.ItemDefParser;
import gg.resona.item.model.ItemDef;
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
 * Parses the bundled class and skill content with the plugin's parsers and validator, using the bundled
 * item and status-effect content for cross references. Sounds are not checked here (no server registry);
 * the test server run covers them.
 */
public final class BundledClassContent {

    static final Path ROOT = Path.of("src/main/resources/content");

    /** Classes with authored level-30+ content (spec skills, passives, ultimate, talents). */
    public static final java.util.List<String> ADVANCED_CLASSES = java.util.List.of("vanguard", "seeker", "arcanist", "cantor");

    public final ContentIssues issues = new ContentIssues();
    public final Map<String, ItemDef> items;
    public final Map<String, StatusEffectDef> effects;
    public final Map<String, ClassDef> classes;
    public final Map<String, SkillDef> skills;
    public final Map<String, TalentNode> talents;

    private static BundledClassContent cached;

    public static synchronized BundledClassContent get() {
        if (cached == null) cached = new BundledClassContent();
        return cached;
    }

    private BundledClassContent() {
        ContentIssues foreign = new ContentIssues();
        ContentContext other = new ContentContext(foreign);
        items = load("items", new ItemDefParser(BundledClassContent::materialOk), other, foreign);
        effects = load("status_effects", StatusEffectDef::parse, other, foreign);

        ContentContext ctx = new ContentContext(issues);
        FxParser fx = new FxParser(key -> true);
        classes = load("classes", new ClassParser(fx), ctx, issues);
        skills = load("skills", new SkillParser(fx), ctx, issues);
        talents = load("talents", new TalentParser(), ctx, issues);
        ClassContentValidator.validate(classes, skills, items::get, effects::containsKey, BundledClassContent::materialOk, issues);
        ClassContentValidator.validateTalents(classes, skills, talents.values(), effects::containsKey, TalentGraph.Rules.DEFAULT, issues);
    }

    /** Unit tests have no server registries, so {@code Material#isItem} is unavailable; the server run checks it. */
    static boolean materialOk(String id) {
        Material m = Material.matchMaterial(id);
        return m != null && !m.isLegacy();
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
