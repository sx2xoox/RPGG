package gg.resona.quest;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.quest.content.BountyParser;
import gg.resona.quest.content.QuestParser;
import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.SceneChoice;
import gg.resona.quest.runtime.Boards;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestText;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every {@code quest.*} message the module shows exists in {@code lang/ko_kr/quest.yml} (including the keys built
 * from enum names), every faction and title the content pays has a display name, colors come only from the palette
 * and system text keeps the UI tone.
 */
class QuestLangTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/quest");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/quest.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(quest\\.[a-z_]+(?:\\.[a-z_]+)*)\"");
    /** Literal "quest.*" strings that are data or attachment keys, not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("quest.progress", "quest.view", "quest.markers");

    /** quest.yml plus the per-chapter quest_*.yml files, merged the way Messages loads them (file name order). */
    private static YamlConfiguration lang() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        List<Path> extra;
        try (Stream<Path> s = Files.list(LANG.getParent())) {
            extra = s.filter(p -> p.getFileName().toString().matches("quest_.+\\.yml")).sorted().toList();
        }
        for (Path p : extra) {
            YamlConfiguration e = new YamlConfiguration();
            e.loadFromString(Files.readString(p, StandardCharsets.UTF_8));
            for (String k : e.getKeys(true)) if (!e.isConfigurationSection(k)) y.set(k, e.get(k));
        }
        return y;
    }

    private static String lower(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    @Test
    void everyUsedKeyExists() throws Exception {
        YamlConfiguration lang = lang();
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!NOT_MESSAGES.contains(m.group(1))) used.add(m.group(1));
            }
        }
        for (QuestType t : QuestType.values()) {
            used.add("quest.name." + QuestText.typeKey(t));
            used.add("quest.kind." + QuestText.typeKey(t));
            used.add("quest.tracker." + QuestText.typeKey(t));
        }
        for (QuestRules.Block b : QuestRules.Block.values()) used.add("quest.block." + lower(b));
        for (QuestEngine.AcceptResult r : QuestEngine.AcceptResult.values()) used.add("quest.accept." + lower(r));
        for (QuestEngine.TurnInResult r : QuestEngine.TurnInResult.values()) used.add("quest.turnin." + lower(r));
        for (Boards.RerollResult r : Boards.RerollResult.values()) used.add("quest.board.reroll_result." + lower(r));
        for (DayOfWeek d : DayOfWeek.values()) used.add("quest.board.day." + lower(d));
        for (QuestType.Tab t : QuestType.Tab.values()) {
            used.add("quest.journal.title." + t.id());
            used.add("quest.journal.tab." + t.id());
            used.add("quest.journal.empty." + t.id());
        }
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.isString(key) && !lang.isList(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }

    @Test
    void everyPaidFactionAndTitleHasAName() throws Exception {
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        Map<String, QuestDef> all = new java.util.LinkedHashMap<>(BundledQuestContentTest.load("quests", new QuestParser(), ctx));
        all.putAll(BundledQuestContentTest.load("bounties", new BountyParser(QuestConfig::defaults), ctx));
        Set<String> factions = new TreeSet<>(QuestConfig.defaults().factions());
        Set<String> titles = new TreeSet<>();
        for (QuestDef d : all.values()) {
            factions.addAll(d.rewards().reputation().keySet());
            titles.addAll(d.rewards().titles());
            for (Scene sc : List.of(d.offer(), d.progress(), d.complete())) {
                for (SceneChoice c : sc.choices()) factions.addAll(c.reputation().keySet());
            }
            for (var st : d.stages()) for (var o : st.objectives()) {
                if (o.scene() != null) for (SceneChoice c : o.scene().choices()) factions.addAll(c.reputation().keySet());
            }
        }
        YamlConfiguration lang = lang();
        List<String> missing = new ArrayList<>();
        for (String f : factions) if (!lang.isString("quest.faction." + f)) missing.add("quest.faction." + f);
        for (String t : titles) if (!lang.isString("quest.title_name." + t)) missing.add("quest.title_name." + t);
        assertEquals(List.of(), missing);
    }

    @Test
    void colorsOnlyComeFromThePaletteAndToneIsUi() throws Exception {
        YamlConfiguration lang = lang();
        List<String> bad = new ArrayList<>();
        Pattern raw = Pattern.compile("<(#|color|red|green|blue|yellow|gold>|gray|white|black|aqua|dark_|light_)");
        for (String key : lang.getKeys(true)) {
            if (!lang.isString(key) && !lang.isList(key)) continue;
            String v = lang.isString(key) ? lang.getString(key) : String.join("\n", lang.getStringList(key));
            if (raw.matcher(v).find() || v.contains("§") || v.contains("&")) bad.add(key);
            if (v.contains("해요") || v.contains("세요") || v.contains("—")) bad.add(key + " (tone)");
        }
        assertEquals(List.of(), bad);
    }
}
