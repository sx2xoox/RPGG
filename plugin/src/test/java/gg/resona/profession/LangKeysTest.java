package gg.resona.profession;

import gg.resona.profession.buff.BuffRules;
import gg.resona.profession.content.RecipeParser;
import gg.resona.profession.craft.CraftController;
import gg.resona.profession.model.BuffKind;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every lang key the module uses exists in lang/ko_kr/profession.yml, and the file has no stale keys. */
class LangKeysTest {

    private static final Path SRC = Path.of("src/main/java/gg/resona/profession");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/profession.yml");
    /** Literals that are toast replace-keys or data keys, not lang keys. */
    private static final Set<String> NOT_LANG = Set.of("profession.data", "profession.buffs", "profession.craft", "profession.gather",
            "profession.fishing", "profession.buff.confirm", "profession.craft.done", "profession.gather.warn", "profession.yml",
            "profession.level.", "profession.buff.");

    @Test
    void usedKeysExistAndNoKeyIsStale() throws Exception {
        Set<String> literals = new HashSet<>();
        Pattern p = Pattern.compile("\"(profession\\.[a-z0-9_.]+)\"");
        try (Stream<Path> s = Files.walk(SRC)) {
            for (Path f : s.filter(x -> x.toString().endsWith(".java")).toList()) {
                Matcher m = p.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) literals.add(m.group(1));
            }
        }
        literals.removeAll(NOT_LANG);

        Set<String> used = new HashSet<>();
        for (String k : literals) {
            if (k.endsWith(".") || k.endsWith("_")) continue;
            used.add(k);
        }
        for (Profession pr : Profession.VALUES) used.add("profession.name." + pr.id());
        for (String cat : RecipeParser.CATEGORIES) used.add("profession.category." + cat);
        for (PerkEffect e : PerkEffect.values()) used.add("profession.perk_effect." + e.id());
        for (CraftController.Refusal r : CraftController.Refusal.values()) used.add("profession.craft.refuse." + r.name().toLowerCase(Locale.ROOT));
        for (BuffKind k : BuffKind.values()) {
            used.add("profession.buff.kind." + k.id());
            used.add("profession.menu.buff.empty_" + k.id());
        }
        for (int q = 0; q <= 4; q++) {
            used.add("profession.craft.result.quality_gear_" + q);
            used.add("profession.craft.result.quality_stack_" + q);
        }
        // every dynamic prefix in the code is covered above
        for (String k : literals) {
            if (!k.endsWith(".") && !k.endsWith("_")) continue;
            assertTrue(used.stream().anyMatch(u -> u.startsWith(k)), "dynamic key prefix without expansion: " + k);
        }

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        Set<String> defined = new TreeSet<>();
        for (String k : y.getKeys(true)) if (!y.isConfigurationSection(k)) defined.add(k);

        Set<String> missing = new TreeSet<>(used);
        missing.removeAll(defined);
        assertTrue(missing.isEmpty(), "missing lang keys: " + missing);
        Set<String> stale = new TreeSet<>(defined);
        stale.removeAll(used);
        assertTrue(stale.isEmpty(), "unused lang keys: " + stale);
        assertTrue(BuffRules.CONFIRM_MILLIS == 3000, "lang confirm_replace text says three seconds");
    }

    @Test
    void colorsOnlyThroughPaletteTags() throws Exception {
        String text = Files.readString(LANG, StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("<(/?)([a-z_]+)(?::[^>]*)?>").matcher(text);
        Set<String> allowed = Set.of("c", "newline", "prefix");
        while (m.find()) {
            String tag = m.group(2);
            if (allowed.contains(tag)) continue;
            // placeholders are lower_snake names without a closing tag
            assertTrue(m.group(1).isEmpty() && !Set.of("color", "red", "green", "blue", "gold", "yellow", "gray", "white", "bold", "b", "i",
                    "italic", "u", "gradient", "rainbow", "#").contains(tag), "raw formatting tag <" + m.group(1) + tag + ">");
        }
    }
}
