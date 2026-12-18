package gg.resona.clazz;

import gg.resona.clazz.engine.SkillEngine;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every {@code clazz.*} message the module can show exists in {@code lang/ko_kr/clazz.yml}. */
class LangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/clazz");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/clazz.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(clazz\\.[a-z_]+\\.[a-z_.]*[a-z_])\"");
    /** Literal "clazz.*" strings that are data keys, not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("clazz.caster", "clazz.skills", "clazz.character", "clazz.settings",
            // build-layer data keys (docs/modules/diversity_builds.md §5)
            "clazz.build.account",
            // prefixes completed with a variant below
            "clazz.desc.heal", "clazz.desc.shield");

    @Test
    void everyUsedKeyExists() throws Exception {
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    if (!NOT_MESSAGES.contains(m.group(1))) used.add(m.group(1));
                }
            }
        }
        for (SkillEngine.Fail f : SkillEngine.Fail.values()) used.add(f.key());
        for (String state : List.of("empty", "silenced", "locked", "active", "cooldown", "gcd", "no_mana", "ready")) {
            used.add("clazz.bar.slot." + state);
        }
        for (String kind : List.of("heal", "shield")) {
            for (String variant : List.of("both", "weapon", "health")) used.add("clazz.desc." + kind + "." + variant);
        }
        List<String> missing = new ArrayList<>();
        for (String key : used) {
            if (!lang.isString(key)) missing.add(key);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyBundledSkillTagHasAName() throws Exception {
        // talent tooltips name their scope by tag; a missing name shows the raw id ("blade 위력 +6%")
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        Pattern tags = Pattern.compile("^\\s*tags:\\s*\\[([^\\]]*)\\]", Pattern.MULTILINE);
        Set<String> missing = new TreeSet<>();
        for (Path dir : List.of(Path.of("src/main/resources/content/skills"), Path.of("src/main/resources/content/talents"))) {
            try (Stream<Path> files = Files.list(dir)) {
                for (Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                    Matcher m = tags.matcher(Files.readString(f, StandardCharsets.UTF_8));
                    while (m.find()) {
                        for (String tag : m.group(1).split(",")) {
                            String t = tag.trim();
                            if (!t.isEmpty() && !lang.isString("clazz.talents.tag." + t)) missing.add(f.getFileName() + ": " + t);
                        }
                    }
                }
            }
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    void noYamlBooleanKeys() throws Exception {
        // YAML 1.1 reads bare yes/no/on/off keys as booleans; such messages would silently go missing
        for (String line : Files.readAllLines(LANG, StandardCharsets.UTF_8)) {
            String t = line.trim();
            for (String word : List.of("yes:", "no:", "on:", "off:", "true:", "false:")) {
                assertEquals(false, t.startsWith(word), line);
            }
        }
    }

    @Test
    void uiTextAvoidsPoliteChatEndings() throws Exception {
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        List<String> bad = new ArrayList<>();
        for (String key : lang.getKeys(true)) {
            if (!lang.isString(key)) continue;
            String plain = lang.getString(key).replaceAll("<[^>]+>", "").trim();
            if (plain.matches(".*(해요|에요|예요|어요|아요)[.!]?$")) bad.add(key + " = " + plain);
            if (lang.getString(key).matches(".*<(#|gradient|color)[^>]*>.*")) bad.add(key + " uses a raw color");
        }
        assertEquals(List.of(), bad);
    }
}
