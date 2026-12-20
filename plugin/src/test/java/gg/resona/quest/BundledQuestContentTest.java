package gg.resona.quest;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentParser;
import gg.resona.npc.content.DialogueParser;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.DialogueNode;
import gg.resona.quest.content.BountyParser;
import gg.resona.quest.content.QuestParser;
import gg.resona.quest.content.QuestValidator;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Stage;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.core.text.Text;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bundled quests and bounties parse and pass the cross-reference checks with zero errors and zero warnings
 * against the bundled NPCs, dialogues, mobs, items, zones, points of interest, waystones, skills and classes, and the
 * writing rules the content guide asks for hold (counts per chapter and zone, banned words).
 */
class BundledQuestContentTest {

    static final Path ROOT = Path.of("src/main/resources/content");
    static final ContentIssues issues = new ContentIssues();
    static Map<String, QuestDef> quests;
    static Map<String, QuestDef> bounties;
    static final Map<String, QuestDef> all = new LinkedHashMap<>();

    @BeforeAll
    static void load() throws Exception {
        ContentContext ctx = new ContentContext(issues);
        quests = load("quests", new QuestParser(), ctx);
        bounties = load("bounties", new BountyParser(QuestConfig::defaults), ctx);
        all.putAll(quests);
        for (String id : bounties.keySet()) if (all.containsKey(id)) issues.error("bounties:" + id, "id also used by a quest");
        all.putAll(bounties);
        QuestValidator.validate(all, lookup(), issues);
    }

    // ------------------------------------------------------------------ loading

    static List<Path> files(String dir) throws Exception {
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            return s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
    }

    static YamlConfiguration yaml(Path f) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
        return y;
    }

    static <T> Map<String, T> load(String dir, ContentParser<T> parser, ContentContext ctx) throws Exception {
        Map<String, T> out = new LinkedHashMap<>();
        for (Path f : files(dir)) {
            ctx.setFile(dir + "/" + f.getFileName());
            YamlConfiguration y = yaml(f);
            for (String id : y.getKeys(false)) {
                ConfigurationSection sec = y.getConfigurationSection(id);
                if (sec == null) {
                    issues.error(dir + ":" + id, "not a section");
                    continue;
                }
                if (out.containsKey(id)) issues.error(dir + ":" + id, "duplicate id");
                T v = parser.parse(id, sec, ctx);
                if (v != null) out.put(id, v);
            }
        }
        return out;
    }

    static Set<String> ids(String dir) throws Exception {
        Set<String> out = new HashSet<>();
        for (Path f : files(dir)) out.addAll(yaml(f).getKeys(false));
        return out;
    }

    static QuestValidator.Lookup lookup() throws Exception {
        Set<String> npcs = ids("npcs");
        Map<String, String> npcDialogue = new HashMap<>();
        for (Path f : files("npcs")) {
            YamlConfiguration y = yaml(f);
            for (String id : y.getKeys(false)) npcDialogue.put(id, y.getString(id + ".dialogue"));
        }
        ContentIssues dIssues = new ContentIssues();
        Map<String, DialogueDef> dialogues = new LinkedHashMap<>();
        ContentContext dctx = new ContentContext(dIssues);
        DialogueParser dp = new DialogueParser();
        for (Path f : files("dialogues")) {
            YamlConfiguration y = yaml(f);
            for (String id : y.getKeys(false)) {
                DialogueDef d = dp.parse(id, y.getConfigurationSection(id), dctx);
                if (d != null) dialogues.put(id, d);
            }
        }
        Set<String> mobs = ids("mobs");
        Set<String> items = ids("items");
        Set<String> gear = new HashSet<>();
        for (Path f : files("items")) {
            String n = f.getFileName().toString();
            if (n.startsWith("weapons") || n.startsWith("armor_") || n.startsWith("accessories") || n.startsWith("legendary")
                    || n.startsWith("set_items")) {
                gear.addAll(yaml(f).getKeys(false));
            }
        }
        Map<String, String> canonical = new HashMap<>();
        Map<String, int[]> levels = new HashMap<>();
        for (Path f : files("zones")) {
            YamlConfiguration y = yaml(f);
            for (String id : y.getKeys(false)) {
                canonical.put(id, id);
                for (String a : y.getStringList(id + ".aliases")) canonical.put(a, id);
                List<Integer> l = y.getIntegerList(id + ".level");
                if (l.size() == 2) levels.put(id, new int[]{l.get(0), l.get(1)});
            }
        }
        Set<String> pois = ids("points_of_interest");
        Set<String> waystones = ids("waystones");
        Set<String> skills = ids("skills");
        Set<String> classes = ids("classes");
        Set<String> factions = QuestConfig.defaults().factions();
        FontMetrics fonts = FontMetrics.bundled();
        return new QuestValidator.Lookup() {
            public boolean npc(String id) { return npcs.contains(id); }

            public boolean npcTakesQuests(String id) {
                DialogueDef d = dialogues.get(npcDialogue.getOrDefault(id, ""));
                if (d == null) return false;
                for (DialogueNode n : d.nodes().values()) if (n.extensions()) return true;
                return false;
            }

            public boolean dialogue(String id, String node) {
                DialogueDef d = dialogues.get(id);
                return d != null && (node == null || d.nodes().containsKey(node));
            }

            public boolean mob(String id) { return mobs.contains(id); }
            public boolean item(String id) { return items.contains(id); }
            public boolean gear(String id) { return gear.contains(id); }
            public boolean zone(String id) { return canonical.containsKey(id); }
            public String canonicalZone(String id) { return canonical.get(id); }
            public int[] zoneLevels(String id) { return levels.get(canonical.get(id)); }
            public boolean poi(String id) { return pois.contains(id); }
            public boolean waystone(String id) { return waystones.contains(id); }
            public boolean skill(String id) { return skills.contains(id); }
            public boolean recipe(String id) { return true; }
            public boolean classId(String id) { return classes.contains(id); }
            public boolean faction(String id) { return factions.contains(id); }
            public boolean title(String id) { return true; }
            public boolean emitted(ObjectiveType type) { return type != ObjectiveType.DUNGEON_CLEAR; }
            public int labelWidth(String mm) { return fonts.body().width(Text.plain(Text.mm(mm))); }
        };
    }

    // ------------------------------------------------------------------ checks

    @Test
    void contentHasNoErrorsOrWarnings() {
        List<String> lines = issues.all().stream().map(Object::toString).toList();
        assertEquals(List.of(), lines, String.join("\n", lines));
    }

    @Test
    void chaptersHaveTheirQuests() {
        Map<Integer, Integer> perChapter = new HashMap<>();
        for (QuestDef d : quests.values()) if (d.type() == QuestType.MAIN) perChapter.merge(d.chapter(), 1, Integer::sum);
        assertTrue(perChapter.getOrDefault(1, 0) >= 8 && perChapter.getOrDefault(1, 0) <= 10, "chapter 1: " + perChapter);
        assertEquals(8, perChapter.getOrDefault(2, 0), "chapter 2: " + perChapter);
        assertEquals(6, perChapter.getOrDefault(3, 0), "chapter 3: " + perChapter);
        assertEquals(10, perChapter.getOrDefault(4, 0), "chapter 4: " + perChapter);
        assertEquals(12, perChapter.getOrDefault(5, 0), "chapter 5: " + perChapter);
        assertEquals(14, perChapter.getOrDefault(6, 0), "chapter 6: " + perChapter);
        assertEquals(16, perChapter.getOrDefault(7, 0), "chapter 7: " + perChapter);
        assertTrue(quests.values().stream().anyMatch(d -> d.type() == QuestType.TUTORIAL), "a tutorial quest");
    }

    @Test
    void mainChaptersChainWithoutGaps() {
        // Every main quest after the first of chapter 1 needs an earlier main quest, so the story is one line.
        for (QuestDef d : quests.values()) {
            if (d.type() != QuestType.MAIN) continue;
            if (d.chapter() == 1 && d.order() == 1) continue;
            assertFalse(d.requires().quests().isEmpty(), d.id() + " has no previous quest");
            for (String q : d.requires().quests()) {
                QuestDef prev = quests.get(q);
                assertTrue(prev != null && prev.type() == QuestType.MAIN, d.id() + " follows " + q);
            }
        }
    }

    @Test
    void sideQuestsPerZone() {
        Map<String, Integer> per = new HashMap<>();
        for (QuestDef d : quests.values()) if (d.type() == QuestType.SIDE && d.zone() != null) per.merge(d.zone(), 1, Integer::sum);
        for (String z : List.of("whispering_fields", "rustwood", "glass_dunes")) {
            assertTrue(per.getOrDefault(z, 0) >= 6, z + ": " + per);
        }
        for (String z : List.of("hushed_tundra", "ashen_mire", "hollow_deep", "fallen_belfry")) {
            assertTrue(per.getOrDefault(z, 0) >= 3, z + ": " + per);
        }
    }

    @Test
    void everyZoneHasEnoughBounties() {
        for (String z : List.of("whispering_fields", "rustwood", "glass_dunes", "hushed_tundra", "ashen_mire", "hollow_deep", "fallen_belfry")) {
            for (QuestType k : List.of(QuestType.DAILY_BOUNTY, QuestType.WEEKLY_BOUNTY)) {
                Set<String> groups = new HashSet<>();
                for (QuestDef d : bounties.values()) if (d.type() == k && z.equals(d.zone())) groups.add(d.bounty().group());
                assertTrue(groups.size() >= 3, z + " " + k + " has " + groups.size() + " groups");
            }
        }
    }

    @Test
    void everyLevelGetsAFullBoard() {
        for (int level = 1; level <= 100; level++) {
            for (QuestType k : List.of(QuestType.DAILY_BOUNTY, QuestType.WEEKLY_BOUNTY)) {
                Set<String> groups = new HashSet<>();
                for (QuestDef d : bounties.values()) if (d.type() == k && d.bounty().offers(level)) groups.add(d.bounty().group());
                assertTrue(groups.size() >= 3, "level " + level + " " + k + ": " + groups);
            }
        }
    }

    /** Words the writing guide bans (docs/WRITING.md §1, §7) and the quest formula it names. */
    static final List<Pattern> SLOP = List.of(
            Pattern.compile("운명"), Pattern.compile("여정"), Pattern.compile("찬란"), Pattern.compile("신비로"),
            Pattern.compile("영원"), Pattern.compile("정수"), Pattern.compile("용감한 모험가"), Pattern.compile("선택받은"),
            Pattern.compile("보상을 드리겠"), Pattern.compile("돌아와 주세요"), Pattern.compile("물론이죠"),
            Pattern.compile("것이 중요합니다"), Pattern.compile("고대의 힘"), Pattern.compile("깃든"), Pattern.compile("세계의 균형"),
            Pattern.compile("—"));

    @Test
    void writingAvoidsBannedWords() {
        List<String> hits = new ArrayList<>();
        for (QuestDef d : all.values()) {
            for (String s : texts(d)) {
                for (Pattern p : SLOP) if (p.matcher(s).find()) hits.add(d.id() + ": '" + p + "' in " + s);
            }
        }
        assertEquals(List.of(), hits, String.join("\n", hits));
    }

    @Test
    void objectiveTextIsSystemStyle() {
        // HUD and journal lines are short noun phrases: no sentence endings, no quotes, no colour tags.
        for (QuestDef d : all.values()) {
            for (Stage st : d.stages()) {
                for (Objective o : st.objectives()) {
                    String t = o.text();
                    assertTrue(t.length() <= 18, d.id() + " objective too long: " + t);
                    assertFalse(t.endsWith(".") || t.endsWith("요") || t.endsWith("다") || t.contains("\"") || t.contains("<"),
                            d.id() + " objective is not system style: " + t);
                }
            }
        }
    }

    static List<String> texts(QuestDef d) {
        List<String> out = new ArrayList<>();
        out.add(d.title());
        out.add(d.summary());
        out.addAll(d.description());
        out.addAll(d.offer().lines());
        out.addAll(d.progress().lines());
        out.addAll(d.complete().lines());
        for (var c : d.complete().choices()) {
            out.add(c.label());
            out.addAll(c.reply());
        }
        for (Stage st : d.stages()) {
            out.add(st.journal());
            for (Objective o : st.objectives()) {
                out.add(o.text());
                if (o.scene() != null) {
                    out.addAll(o.scene().lines());
                    for (var c : o.scene().choices()) {
                        out.add(c.label());
                        out.addAll(c.reply());
                    }
                }
            }
        }
        return out;
    }
}
