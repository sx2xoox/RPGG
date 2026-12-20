package gg.resona.quest;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.progression.codex.CodexEntry;
import gg.resona.progression.codex.CodexParser;
import gg.resona.progression.codex.LoreDef;
import gg.resona.quest.content.QuestParser;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.Scene;
import gg.resona.quest.model.SceneChoice;
import gg.resona.quest.model.Stage;
import gg.resona.quest.model.StageCondition;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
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
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Quest choices have lasting effects (GDD §0.5, docs/modules/diversity_activities.md §1): enough main chapters and side
 * quests branch, branched stages are reachable, every choice value has its codex entry, and NPCs react to the
 * choices in later dialogue.
 */
class QuestBranchingTest {

    static Map<String, QuestDef> quests;
    /** flag → values a choice can set */
    static final Map<String, Set<Integer>> choiceFlags = new HashMap<>();
    /** quest → number of choices with lasting effects */
    static final Map<String, Integer> branching = new HashMap<>();

    @BeforeAll
    static void load() throws Exception {
        quests = BundledQuestContentTest.load("quests", new QuestParser(), new ContentContext(new ContentIssues()));
        for (QuestDef q : quests.values()) {
            List<SceneChoice> cs = new ArrayList<>();
            for (Scene sc : List.of(q.offer(), q.progress(), q.complete())) cs.addAll(sc.choices());
            for (Stage st : q.stages()) for (var o : st.objectives()) if (o.scene() != null) cs.addAll(o.scene().choices());
            int lasting = 0;
            for (SceneChoice c : cs) {
                for (Map.Entry<String, Integer> e : c.flags().entrySet()) {
                    if (!e.getKey().startsWith("quest.")) continue;
                    choiceFlags.computeIfAbsent(e.getKey(), k -> new TreeSet<>()).add(e.getValue());
                    lasting++;
                }
            }
            if (lasting >= 2) branching.put(q.id(), lasting);
        }
    }

    @Test
    void stageConditionMatchesExactValues() {
        StageCondition c = new StageCondition(Map.of("quest.ch1.stones", 2), List.of("quest.ch1.bran"));
        assertTrue(c.test(k -> k.equals("quest.ch1.stones") ? 2 : 0));
        assertFalse(c.test(k -> k.equals("quest.ch1.stones") ? 1 : 0), "other choice");
        assertFalse(c.test(k -> 0), "no choice made");
        assertFalse(c.test(k -> k.equals("quest.ch1.stones") ? 2 : 3), "a no_flag is set");
    }

    @Test
    void enoughQuestsBranch() {
        long main = branching.keySet().stream().filter(id -> quests.get(id).type() == QuestType.MAIN)
                .map(id -> quests.get(id).chapter()).distinct().count();
        long side = branching.keySet().stream().filter(id -> quests.get(id).type() == QuestType.SIDE).count();
        assertTrue(main >= 3, "chapters with a branching main quest: " + main + " " + branching);
        assertTrue(side >= 4, "branching side quests: " + side + " " + branching);
    }

    @Test
    void designedSideQuestsAllBranch() {
        // the side quests named in docs/modules/diversity_activities.md §1.1
        for (String id : List.of("fields_lost_sheep", "fields_old_ram", "rust_colossus_core",
                "dune_guide_token", "mire_witch_recipe", "deep_three_names")) {
            assertTrue(branching.getOrDefault(id, 0) >= 2,
                    id + " has no lasting choice: " + branching);
        }
    }

    @Test
    void branchedStagesComeInPairsAndAreNotFirst() {
        int branches = 0;
        for (QuestDef q : quests.values()) {
            List<Stage> st = q.stages();
            for (int i = 0; i < st.size(); i++) {
                if (st.get(i).when() == null) continue;
                branches++;
                assertTrue(i > 0, q.id() + ": first stage has a condition");
                // a lone conditional stage would just be optional; a branch offers an alternative next to it
                boolean sibling = (i > 0 && st.get(i - 1).when() != null) || (i + 1 < st.size() && st.get(i + 1).when() != null);
                assertTrue(sibling, q.id() + "." + st.get(i).id() + " has no alternative stage next to it");
                for (String k : st.get(i).when().flags().keySet()) {
                    assertTrue(choiceFlags.containsKey(k), q.id() + ": no choice sets " + k);
                    assertTrue(choiceFlags.get(k).contains(st.get(i).when().flags().get(k)), q.id() + ": no choice sets " + k + " to that value");
                }
            }
        }
        assertTrue(branches >= 7, "conditional stages " + branches);
    }

    @Test
    void everyChoiceValueHasItsCodexEntry() throws Exception {
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        CodexParser parser = new CodexParser();
        Set<String> unlocked = new HashSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/content/codex"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yml")).sorted().toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                for (String id : y.getKeys(false)) {
                    CodexEntry e = parser.parse(id, y.getConfigurationSection(id), ctx);
                    if (e == null || e.lore() == null) continue;
                    for (LoreDef.Unlock u : e.lore().unlocks()) {
                        if (u.kind() == LoreDef.UnlockKind.FLAG && u.eq() > 0) unlocked.add(u.value() + "=" + u.eq());
                    }
                }
            }
        }
        assertEquals(0, issues.errorCount(), issues.all().toString());
        List<String> missing = new ArrayList<>();
        choiceFlags.forEach((k, vals) -> {
            for (int v : vals) if (!unlocked.contains(k + "=" + v)) missing.add(k + "=" + v);
        });
        java.util.Collections.sort(missing);
        assertEquals(List.of(), missing);
    }

    @Test
    void npcsReactToChoicesLater() throws Exception {
        Set<String> reacting = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/content/dialogues"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                for (String npc : y.getKeys(false)) {
                    for (Object start : y.getList(npc + ".start", List.of())) {
                        String s = String.valueOf(start);
                        for (String flag : choiceFlags.keySet()) if (s.contains(flag)) reacting.add(npc);
                    }
                }
            }
        }
        assertTrue(reacting.size() >= 6, "NPCs with later lines for choices: " + reacting);
    }
}
