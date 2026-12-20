package gg.resona.finale;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.finale.content.EndingParser;
import gg.resona.finale.content.EndingValidator;
import gg.resona.finale.logic.EndingScript;
import gg.resona.finale.model.EndingDef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bundled ending parses, names real NPCs, plays for every path, and the module's messages exist. */
class EndingContentTest {

    private static final Path CONTENT = Path.of("src/main/resources/content");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/finale.yml");
    private static final Path SOURCES = Path.of("src/main/java/gg/resona/finale");

    private static YamlConfiguration yaml(Path f) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
        return y;
    }

    private static Set<String> ids(String dir) throws Exception {
        Set<String> out = new HashSet<>();
        try (Stream<Path> s = Files.walk(CONTENT.resolve(dir))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = yaml(f);
                for (String k : y.getKeys(false)) if (y.isConfigurationSection(k)) out.add(k);
            }
        }
        return out;
    }

    private static Map<String, EndingDef> endings(ContentIssues issues) throws Exception {
        ContentContext ctx = new ContentContext(issues);
        Map<String, EndingDef> out = new HashMap<>();
        try (Stream<Path> s = Files.walk(CONTENT.resolve("endings"))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = yaml(f);
                for (String k : y.getKeys(false)) {
                    ConfigurationSection sec = y.getConfigurationSection(k);
                    if (sec == null) continue;
                    ctx.setFile("endings");
                    out.put(k, new EndingParser().parse(k, sec, ctx));
                }
            }
        }
        return out;
    }

    @Test
    void endingParsesAndValidatesAgainstTheNpcs() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, EndingDef> endings = endings(issues);
        Set<String> npcs = ids("npcs");
        EndingValidator.validate(endings.values(), npcs::contains, "velkar", issues);
        List<String> problems = new ArrayList<>();
        for (ContentIssues.Issue i : issues.all()) problems.add(i.toString());
        assertEquals(List.of(), problems);
    }

    @Test
    void everyPathHasItsBellRecordAndEvening() throws Exception {
        EndingDef d = endings(new ContentIssues()).get("velkar");
        assertNotNull(d);
        for (int toll = 0; toll <= 3; toll++) {
            for (int record = 1; record <= 3; record++) {
                Map<String, Integer> flags = Map.of("quest.ch7.toll", toll, "quest.ending.record", record,
                        "quest.ch6.names", 1 + record % 3, "quest.ch5.ledger", record, "quest.ch1.stones", 1 + toll % 2);
                List<String> seen = new ArrayList<>();
                for (int i = EndingScript.next(d, 0, k -> flags.getOrDefault(k, 0)); i >= 0;
                     i = EndingScript.next(d, i + 1, k -> flags.getOrDefault(k, 0))) {
                    seen.add(d.beats().get(i).id());
                }
                String where = "toll " + toll + " record " + record + ": " + seen;
                assertEquals(1, seen.stream().filter(s -> s.startsWith("bell_")).count(), where);
                assertEquals(1, seen.stream().filter(s -> s.startsWith("last_page_")).count(), where);
                assertEquals(1, seen.stream().filter(s -> s.startsWith("evening")).count(), where);
                assertEquals(1, seen.stream().filter(s -> s.startsWith("deep_") && !s.startsWith("deep_edel")).count(), where);
                assertTrue(seen.contains("record") && seen.indexOf("record") < seen.indexOf("last_page"), where);
                assertTrue(EndingScript.pages(d, k -> flags.getOrDefault(k, 0)) >= 30, where);
            }
        }
    }

    @Test
    void noBannedWordsInTheEnding() throws Exception {
        String raw = Files.readString(CONTENT.resolve("endings/velkar.yml"), StandardCharsets.UTF_8);
        for (String w : List.of("운명", "여정", "빛과 어둠", "힘이 깨어", "영원", "찬란", "용감한 모험가", "선택받은")) {
            assertTrue(!raw.contains(w), "banned word in ending: " + w);
        }
    }

    @Test
    void everyFinaleMessageExists() throws Exception {
        YamlConfiguration lang = yaml(LANG);
        Pattern key = Pattern.compile("\"(finale\\.[a-z0-9_.]+[a-z0-9_])\"");
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = key.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) used.add(m.group(1));
            }
        }
        List<String> missing = new ArrayList<>();
        for (String k : used) if (!lang.isString(k)) missing.add(k);
        assertEquals(List.of(), missing);
        assertTrue(used.size() > 40);
        for (String k : lang.getKeys(true)) {
            String v = lang.getString(k);
            if (v == null || k.startsWith("finale.fight.called_seel") || k.equals("finale.fight.velkar_word")) continue;
            assertTrue(!v.contains("해요") && !v.contains("세요"), "UI tone: " + k);
        }
    }
}
