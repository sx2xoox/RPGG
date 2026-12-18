package gg.resona.admin;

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

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every {@code admin.*} key used by the admin module exists in {@code lang/ko_kr/admin.yml}; palette colours only. */
class AdminLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/admin");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/admin.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(admin\\.[a-z0-9_.]+)\"");

    @Test
    void everyUsedKeyExistsAndColoursArePalette() throws Exception {
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!m.group(1).endsWith(".")) used.add(m.group(1));
            }
        }
        assertTrue(used.size() > 50, "scan found " + used.size());
        List<String> missing = new ArrayList<>();
        for (String k : used) if (!lang.contains(k)) missing.add(k);
        assertTrue(missing.isEmpty(), "missing: " + missing);
        Pattern forbidden = Pattern.compile("<#|<color|<gradient|&[0-9a-fk-or]|§");
        List<String> bad = new ArrayList<>();
        for (String k : lang.getKeys(true)) {
            if (lang.isConfigurationSection(k)) continue;
            String v = lang.isList(k) ? String.join("\n", lang.getStringList(k)) : lang.getString(k, "");
            if (forbidden.matcher(v).find() || v.contains("해요")) bad.add(k);
        }
        assertTrue(bad.isEmpty(), bad.toString());
    }
}
