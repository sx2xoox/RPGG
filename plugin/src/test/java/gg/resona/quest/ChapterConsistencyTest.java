package gg.resona.quest;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every main chapter has the same shape as chapters 1-3, which were built first: chapters added later must not miss a
 * touchpoint the early ones have (chapters 4-7 once shipped without a completion achievement).
 * <ul>
 *   <li>the last quest sets {@code quest.ch<N>.done}, grants a title that exists and has a nameplate name, and a
 *       progression achievement counts its completion;</li>
 *   <li>the first quest follows the previous chapter's last quest, opens with a zone arrival whose marker waystone is
 *       where its turn-in NPC stands;</li>
 *   <li>codex lore entries never share an {@code order}, so chapters list in story order.</li>
 * </ul>
 */
class ChapterConsistencyTest {

    static final Path CONTENT = Path.of("src/main/resources/content");
    static final Path LANG = Path.of("src/main/resources/lang/ko_kr");

    /** chapter → quests sorted by order. */
    static final Map<Integer, List<ConfigurationSection>> chapters = new TreeMap<>();

    static YamlConfiguration yaml(Path f) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
        return y;
    }

    static List<Path> files(Path dir) throws Exception {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
    }

    static Map<String, ConfigurationSection> sections(String dir) throws Exception {
        Map<String, ConfigurationSection> out = new LinkedHashMap<>();
        for (Path f : files(CONTENT.resolve(dir))) {
            YamlConfiguration y = yaml(f);
            for (String k : y.getKeys(false)) if (y.isConfigurationSection(k)) out.put(k, y.getConfigurationSection(k));
        }
        return out;
    }

    @BeforeAll
    static void load() throws Exception {
        for (ConfigurationSection q : sections("quests").values()) {
            if (!"main".equals(q.getString("type"))) continue;
            chapters.computeIfAbsent(q.getInt("chapter"), k -> new ArrayList<>()).add(q);
        }
        for (List<ConfigurationSection> l : chapters.values()) l.sort(Comparator.comparingInt(q -> q.getInt("order")));
    }

    static ConfigurationSection last(int chapter) {
        return chapters.get(chapter).getLast();
    }

    @Test
    void chaptersAreNumberedWithoutGaps() {
        assertTrue(chapters.size() >= 7, "main chapters: " + chapters.keySet());
        int expected = 1;
        for (int c : chapters.keySet()) assertEquals(expected++, c, "chapters: " + chapters.keySet());
    }

    @Test
    void everyChapterEndsWithDoneFlagAndTitle() throws Exception {
        Map<String, ConfigurationSection> titles = sections("titles");
        Map<String, String> names = new HashMap<>();
        for (Path f : files(LANG)) {
            if (!f.getFileName().toString().startsWith("quest")) continue;
            ConfigurationSection s = yaml(f).getConfigurationSection("quest.title_name");
            if (s != null) for (String k : s.getKeys(false)) names.put(k, s.getString(k));
        }
        for (int c : chapters.keySet()) {
            ConfigurationSection q = last(c);
            String where = "chapter " + c + " last quest " + q.getName();
            assertEquals(1, q.getInt("rewards.flags.quest.ch" + c + ".done"), where + " sets quest.ch" + c + ".done");
            List<String> granted = q.getStringList("rewards.titles");
            assertFalse(granted.isEmpty(), where + " grants a title");
            for (String t : granted) {
                ConfigurationSection def = titles.get(t);
                assertNotNull(def, where + ": title " + t + " exists in content/titles");
                assertEquals("quest", def.getString("source"), where + ": title " + t + " is a quest title");
                assertTrue(def.getString("description", "").startsWith(c + "장 "), where + ": title " + t + " says which chapter");
                assertNotNull(names.get(t), where + ": quest.title_name." + t + " (nameplate and chat name)");
            }
        }
    }

    @Test
    void everyChapterEndHasAProgressionAchievement() throws Exception {
        Map<String, List<String>> byQuest = new HashMap<>();
        for (Map.Entry<String, ConfigurationSection> e : sections("achievements").entrySet()) {
            ConfigurationSection a = e.getValue();
            if (!"progression".equals(a.getString("category"))) continue;
            if (!"quest_complete".equals(a.getString("criterion.activity"))) continue;
            String key = a.getString("criterion.key");
            if (key != null) byQuest.computeIfAbsent(key, k -> new ArrayList<>()).add(e.getKey());
        }
        for (int c : chapters.keySet()) {
            String id = last(c).getName();
            List<String> found = byQuest.getOrDefault(id, List.of());
            assertEquals(List.of("prog_chapter_" + c), found, "chapter " + c + " (" + id + ") completion achievement");
        }
    }

    @Test
    void everyChapterStartsWithAnArrivalAtItsTurnInNpc() throws Exception {
        Map<String, ConfigurationSection> npcs = sections("npcs");
        Map<String, ConfigurationSection> zones = sections("zones");
        Map<String, ConfigurationSection> waystones = sections("waystones");
        for (int c : chapters.keySet()) {
            ConfigurationSection q = chapters.get(c).getFirst();
            String where = "chapter " + c + " first quest " + q.getName();
            if (c > 1) {
                assertEquals(List.of(last(c - 1).getName()), q.getStringList("requires.quests"),
                        where + " follows the previous chapter's last quest");
            }
            List<Map<?, ?>> stages = q.getMapList("stages");
            assertFalse(stages.isEmpty(), where);
            Map<?, ?> reach = (Map<?, ?>) ((List<?>) stages.getFirst().get("objectives")).getFirst();
            assertEquals("reach", reach.get("type"), where + " opens with an arrival");
            String zone = String.valueOf(reach.get("zone"));
            assertTrue(zones.containsKey(zone), where + ": zone " + zone);
            Object marker = reach.get("marker");
            assertTrue(marker instanceof Map<?, ?>, where + ": arrival has a map marker");
            String waystone = String.valueOf(((Map<?, ?>) marker).get("waystone"));
            assertTrue(waystones.containsKey(waystone), where + ": marker waystone " + waystone);
            String turnIn = q.getString("turn_in", q.getString("giver"));
            ConfigurationSection npc = npcs.get(turnIn);
            assertNotNull(npc, where + ": turn-in npc " + turnIn);
            assertEquals(waystone, npc.getString("location.waystone"), where + ": " + turnIn + " waits at the marker waystone");
        }
    }

    @Test
    void codexLoreOrdersDoNotCollide() throws Exception {
        Map<Integer, String> seen = new HashMap<>();
        List<String> clashes = new ArrayList<>();
        for (Map.Entry<String, ConfigurationSection> e : sections("codex").entrySet()) {
            if (!"lore".equals(e.getValue().getString("type"))) continue;
            int order = e.getValue().getInt("order");
            String prev = seen.putIfAbsent(order, e.getKey());
            if (prev != null) clashes.add(order + ": " + prev + " / " + e.getKey());
        }
        assertEquals(List.of(), clashes, String.join("\n", clashes));
    }
}
