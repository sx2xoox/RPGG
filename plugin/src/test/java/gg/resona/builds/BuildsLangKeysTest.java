package gg.resona.builds;

import gg.resona.builds.model.UniqueEffectDef;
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

/** Every {@code builds.*} message the module shows exists in {@code lang/ko_kr/builds.yml}, including one name per axis. */
class BuildsLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/builds");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/builds.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(builds\\.[a-z_]+\\.[a-z_.]*[a-z_])\"");
    /** Literal "builds.*" strings that are data keys (session attachments), not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("builds.active");

    @Test
    void everyUsedKeyExists() throws Exception {
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!NOT_MESSAGES.contains(m.group(1))) used.add(m.group(1));
            }
        }
        for (UniqueEffectDef.Axis a : UniqueEffectDef.Axis.values()) used.add("builds.axis." + a.id());
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.isString(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }
}
