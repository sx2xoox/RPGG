package gg.resona.pack;

import gg.resona.pack.check.PackReference;
import gg.resona.pack.source.PackArtifact;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every {@code pack.*} message the module shows exists in {@code lang/ko_kr/pack.yml}; colours only via palette tags. */
class PackLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/pack");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/pack.yml");
    private static final Pattern CALL = Pattern.compile("Messages\\.(?:get|send|has)\\((?:[^\"()]*,\\s*)?\"(pack\\.[a-z0-9_.]+)\"");

    @Test
    void everyUsedKeyExists() throws Exception {
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = CALL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!m.group(1).endsWith(".")) used.add(m.group(1));
            }
        }
        // keys built from a prefix in code
        for (String r : List.of("declined", "failed_download", "invalid_url", "timeout")) {
            used.add("pack.kick." + r);
            used.add("pack.notice." + r);
        }
        used.add("pack.notice.failed_reload");
        for (PackState s : PackState.values()) used.add("pack.state." + s.name().toLowerCase(Locale.ROOT));
        for (PackReference.Kind k : PackReference.Kind.values()) used.add("pack.kind." + k.id());
        for (PackArtifact.Origin o : PackArtifact.Origin.values()) used.add("pack.cmd.origin." + o.name().toLowerCase(Locale.ROOT));
        for (PackConfig.Phase p : PackConfig.Phase.values()) used.add("pack.cmd.phase." + p.name().toLowerCase(Locale.ROOT));
        assertTrue(used.size() > 50, "scan found " + used.size() + " keys");
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.isString(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }

    @Test
    void noRawColoursOrPoliteEndings() throws Exception {
        String text = Files.readString(LANG, StandardCharsets.UTF_8);
        assertTrue(!Pattern.compile("<#[0-9a-fA-F]{6}>|<(red|green|blue|yellow|gold|aqua|white|gray|dark_[a-z]+)>|&[0-9a-fk-or]").matcher(text).find(),
                "colours must use <c:palette> tags");
        assertTrue(!text.contains("해요"), "UI text uses 평서/명사형");
    }
}
