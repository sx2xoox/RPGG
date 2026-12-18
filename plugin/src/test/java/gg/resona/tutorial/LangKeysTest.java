package gg.resona.tutorial;

import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TipTrigger;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every {@code tutorial.*} message the module can show exists in {@code lang/ko_kr/tutorial.yml}, colored via the
 * palette, in game UI tone (NPC lines under {@code tutorial.voice} keep the speaker's own register), and without the
 * words docs/WRITING.md bans.
 */
class LangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/tutorial");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/tutorial.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(tutorial\\.[a-z0-9_]+(?:\\.[a-z0-9_]+)*)\"");
    /** Literal "tutorial.*" strings that are data keys, not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("tutorial.state", "tutorial.settings");
    private static final List<String> BANNED = List.of("여정", "운명", "찬란", "영원", "신비로운", "숙명", "전설이 될", "용감한 모험가",
            "선택받은", "물론이죠", "도움이 되었길");

    private static YamlConfiguration yaml(Path p) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(p, StandardCharsets.UTF_8));
        return y;
    }

    @Test
    void everyLiteralKeyExists() throws Exception {
        YamlConfiguration lang = yaml(LANG);
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!NOT_MESSAGES.contains(m.group(1))) used.add(m.group(1));
            }
        }
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.isString(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }

    @Test
    void everyComputedKeyExists() throws Exception {
        YamlConfiguration lang = yaml(LANG);
        List<String> keys = new ArrayList<>();
        for (StepId s : StepId.values()) {
            for (String part : List.of("name", "hint", "text")) keys.add("tutorial.step." + s.id() + "." + part);
            keys.add("tutorial.voice.guide." + s.id());
        }
        for (ObjectiveKind k : ObjectiveKind.values()) {
            String id = switch (k) {
                case INTRO -> "intro";
                case CLASS_WELCOME -> "class_welcome";
                case TALK -> "talk";
                case WAYSTONE -> "waystone";
                case DUMMY_HITS -> "dummy_hits";
                case STANCE -> "stance";
                case SKILL -> "skill";
                case DODGE -> "dodge";
                case ATTRIBUTES -> "attributes";
                case EQUIP -> "equip";
                case QUEST_ACCEPT -> "quest_accept";
                case DEPART -> "depart";
            };
            keys.add("tutorial.objective." + id);
        }
        for (TipTrigger t : TipTrigger.values()) keys.add("tutorial.tips.trigger." + t.name().toLowerCase(Locale.ROOT));
        for (String st : List.of("strength", "dexterity", "intelligence", "vitality", "spirit")) keys.add("tutorial.attributes.desc." + st);
        for (String st : List.of("done", "current", "todo", "skipped")) keys.add("tutorial.list.state." + st);
        YamlConfiguration cfg = yaml(Path.of("src/main/resources/modules/tutorial.yml"));
        for (TutorialConfig.Scene sc : TutorialConfig.load(cfg, Logger.getLogger("test")).intro().scenes()) {
            keys.add("tutorial.intro." + sc.id() + ".title");
            keys.add("tutorial.intro." + sc.id() + ".subtitle");
            keys.add("tutorial.voice.intro." + sc.id());
        }
        List<String> missing = new ArrayList<>();
        for (String key : keys) if (!lang.isString(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }

    @Test
    void paletteColorsUiToneAndNoBannedWords() throws Exception {
        YamlConfiguration lang = yaml(LANG);
        List<String> bad = new ArrayList<>();
        Pattern raw = Pattern.compile("<(#|color|red|green|blue|yellow|gold|gray|white|black|aqua|dark_|light_)");
        for (String key : lang.getKeys(true)) {
            if (!lang.isString(key)) continue;
            String v = lang.getString(key);
            if (raw.matcher(v).find() || v.contains("§") || v.contains("&")) bad.add(key);
            if (!key.startsWith("tutorial.voice.") && (v.contains("해요") || v.contains("세요"))) bad.add(key + " (tone)");
            for (String w : BANNED) if (v.contains(w)) bad.add(key + " (" + w + ")");
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void contentTextHasNoBannedWords() throws Exception {
        List<String> bad = new ArrayList<>();
        for (String dir : List.of("tutorial_stops", "tutorial_tips")) {
            try (Stream<Path> files = Files.walk(Path.of("src/main/resources/content", dir))) {
                for (Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                    String text = Files.readString(f, StandardCharsets.UTF_8);
                    for (String w : BANNED) if (text.contains(w)) bad.add(f.getFileName() + " (" + w + ")");
                    if (text.contains("해요") || text.contains("세요")) bad.add(f.getFileName() + " (tone)");
                }
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void placeholdersInUseAreDeclared() throws Exception {
        // spot checks on the messages with arguments the runtime always passes
        YamlConfiguration lang = yaml(LANG);
        Map<String, List<String>> need = Map.of(
                "tutorial.bar.line", List.of("<pos>", "<step>", "<objective>"),
                "tutorial.chat.step", List.of("<pos>", "<step>", "<button>"),
                "tutorial.objective.dummy_hits", List.of("<count>", "<required>"),
                "tutorial.objective.quest_accept", List.of("<quest>", "<npc>"),
                "tutorial.reward.item", List.of("<item>", "<amount>"));
        List<String> bad = new ArrayList<>();
        need.forEach((k, ph) -> {
            for (String p : ph) if (!lang.getString(k, "").contains(p)) bad.add(k + " " + p);
        });
        assertEquals(List.of(), bad);
    }
}
