package gg.resona.tutorial;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * E2E flow check (HANDOFF §7-1), content side: new character → tutorial (guide stops, training,
 * growth) → QUEST step accepts the first main quest from the guide NPC → depart into a field zone
 * completes both the tutorial and the quest's reach objective → turn in at the fields NPC → the
 * next main quest chains from that same NPC. Every link is asserted against the bundled content
 * and tutorial config so a rename or a new prerequisite breaks this test instead of a new player.
 */
class FirstMainQuestFlowTest {

    private static final Path CONTENT = Path.of("src/main/resources/content");

    private static YamlConfiguration yaml(Path f) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
        return y;
    }

    private static Map<String, ConfigurationSection> sections(String dir) throws Exception {
        Map<String, ConfigurationSection> out = new LinkedHashMap<>();
        try (Stream<Path> s = Files.walk(CONTENT.resolve(dir))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".yml")).sorted().toList()) {
                YamlConfiguration y = yaml(f);
                for (String k : y.getKeys(false)) if (y.isConfigurationSection(k)) out.put(k, y.getConfigurationSection(k));
            }
        }
        return out;
    }

    private static boolean hasExtensionsNode(ConfigurationSection dialogue) {
        ConfigurationSection nodes = dialogue.getConfigurationSection("nodes");
        if (nodes == null) return false;
        for (String node : nodes.getKeys(false)) {
            if (nodes.getBoolean(node + ".extensions")) return true;
        }
        return false;
    }

    @Test
    void tutorialHandsOffToFirstMainQuest() throws Exception {
        TutorialConfig cfg = TutorialConfig.load(
                yaml(Path.of("src/main/resources/modules/tutorial.yml")), Logger.getLogger("test"));
        Map<String, ConfigurationSection> quests = sections("quests");
        Map<String, ConfigurationSection> npcs = sections("npcs");
        Map<String, ConfigurationSection> dialogues = sections("dialogues");
        Map<String, ConfigurationSection> zones = sections("zones");
        Map<String, ConfigurationSection> waystones = sections("waystones");

        // The QUEST step's quest is the first main quest, given by the tutorial guide herself,
        // at level 1 with no prerequisite quest: a player arriving from the GROWTH step (or one
        // who skipped the tutorial) can accept it on the spot.
        ConfigurationSection main = quests.get(cfg.quest().main());
        assertNotNull(main, "tutorial quest.main exists: " + cfg.quest().main());
        assertEquals("main", main.getString("type"));
        assertEquals(1, main.getInt("chapter"));
        assertEquals(1, main.getInt("order"));
        assertEquals(cfg.guideNpc(), main.getString("giver"), "guide NPC gives the first main quest");
        assertEquals(1, main.getInt("level"));
        assertTrue(main.getStringList("requires.quests").isEmpty(),
                "first main quest must not be gated behind another quest: " + main.getStringList("requires.quests"));

        // The giver's dialogue can actually offer it (an extensions node), likewise the turn-in NPC.
        ConfigurationSection giverDialogue = dialogues.get(npcs.get(cfg.guideNpc()).getString("dialogue"));
        assertNotNull(giverDialogue, "guide dialogue");
        assertTrue(hasExtensionsNode(giverDialogue), "guide dialogue offers quests");

        String turnIn = main.getString("turn_in");
        assertNotNull(turnIn, "first main quest turn-in NPC");
        assertTrue(npcs.containsKey(turnIn), "turn-in NPC exists: " + turnIn);
        ConfigurationSection turnInDialogue = dialogues.get(npcs.get(turnIn).getString("dialogue"));
        assertNotNull(turnInDialogue, "turn-in dialogue");
        assertTrue(hasExtensionsNode(turnInDialogue), "turn-in dialogue accepts hand-ins");

        // Departing finishes the tutorial and the quest together: the reach objective's zone is a
        // depart-type zone, its marker waystone stands in that zone, and the turn-in NPC waits there.
        List<Map<?, ?>> stages = main.getMapList("stages");
        assertEquals(1, stages.size(), "first main quest is a single travel stage");
        List<?> objectives = (List<?>) stages.getFirst().get("objectives");
        assertEquals(1, objectives.size());
        Map<?, ?> reach = (Map<?, ?>) objectives.getFirst();
        assertEquals("reach", reach.get("type"));
        String reachZone = String.valueOf(reach.get("zone"));
        assertTrue(zones.containsKey(reachZone), "reach zone exists: " + reachZone);
        assertTrue(cfg.quest().departTypes().contains(zones.get(reachZone).getString("type")),
                "reach zone type finishes the tutorial depart objective");
        Map<?, ?> marker = (Map<?, ?>) reach.get("marker");
        String markerWaystone = String.valueOf(marker.get("waystone"));
        assertTrue(waystones.containsKey(markerWaystone), "marker waystone exists: " + markerWaystone);
        assertEquals(reachZone, waystones.get(markerWaystone).getString("zone"),
                "marker waystone stands in the reach zone");
        ConfigurationSection turnInLocation = npcs.get(turnIn).getConfigurationSection("location");
        assertNotNull(turnInLocation, "turn-in NPC location");
        assertEquals(markerWaystone, turnInLocation.getString("waystone"),
                "turn-in NPC waits at the marker waystone");

        // The chain continues from the turn-in NPC: chapter 1 order 2 requires this quest.
        ConfigurationSection second = quests.values().stream()
                .filter(q -> "main".equals(q.getString("type")) && q.getInt("chapter") == 1 && q.getInt("order") == 2)
                .findFirst().orElse(null);
        assertNotNull(second, "chapter 1 order 2 exists");
        assertEquals(List.of(cfg.quest().main()), second.getStringList("requires.quests"),
                "second main quest requires the first");
        assertEquals(turnIn, second.getString("giver"), "second main quest comes from the turn-in NPC");
    }

    @Test
    void harbourGuideQuestRunsAlongsideTutorial() throws Exception {
        // tut_first_day overlaps the GUIDE/TRAINING steps (same NPCs, training yard, a skill cast)
        // and is offered by the guide in parallel; it must stay completable with bundled content.
        Map<String, ConfigurationSection> quests = sections("quests");
        Map<String, ConfigurationSection> npcs = sections("npcs");
        Map<String, ConfigurationSection> zones = sections("zones");
        ConfigurationSection tut = quests.get("tut_first_day");
        assertNotNull(tut, "tut_first_day exists");
        assertEquals("tutorial", tut.getString("type"));
        assertEquals("mira", tut.getString("giver"));
        assertEquals(1, tut.getInt("level"));
        boolean skillCast = false;
        for (Map<?, ?> stage : tut.getMapList("stages")) {
            for (Object o : (List<?>) stage.get("objectives")) {
                Map<?, ?> objective = (Map<?, ?>) o;
                switch (String.valueOf(objective.get("type"))) {
                    case "talk" -> assertTrue(npcs.containsKey(String.valueOf(objective.get("npc"))),
                            "talk NPC exists: " + objective.get("npc"));
                    case "reach" -> assertTrue(zones.containsKey(String.valueOf(objective.get("zone"))),
                            "reach zone exists: " + objective.get("zone"));
                    case "skill_cast" -> skillCast = true;
                    default -> throw new AssertionError("unexpected tut objective: " + objective);
                }
            }
        }
        assertTrue(skillCast, "tut_first_day asks for a skill cast");
    }
}
