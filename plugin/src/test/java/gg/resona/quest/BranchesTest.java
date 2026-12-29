package gg.resona.quest;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.profession.model.Profession;
import gg.resona.quest.content.QuestParser;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.logic.Branches;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.SceneChoice;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Choices that lead to gathering or crafting: the levels they ask for, and changing them later. */
class BranchesTest {

    static Map<String, QuestDef> quests;
    static final Map<String, Branches.Need> levels = new HashMap<>();

    @BeforeAll
    static void load() throws Exception {
        quests = BundledQuestContentTest.load("quests", new QuestParser(), new ContentContext(new ContentIssues()));
        for (String dir : List.of("gathering_nodes", "recipes")) {
            for (Path f : BundledQuestContentTest.files(dir)) {
                YamlConfiguration y = BundledQuestContentTest.yaml(f);
                for (String id : y.getKeys(false)) {
                    String p = y.getString(id + ".profession");
                    if (p != null) levels.put(id, new Branches.Need(Profession.valueOf(p.toUpperCase()), y.getInt(id + ".level", 1)));
                }
            }
        }
    }

    static Branches.Need need(ObjectiveType t, String key) {
        return levels.get(key);
    }

    static Objective talk(QuestDef d) {
        return d.stages().stream().flatMap(s -> s.objectives().stream()).filter(o -> o.scene() != null && !o.scene().choices().isEmpty())
                .findFirst().orElseThrow();
    }

    static ActiveQuest at(QuestDef d, int stage) {
        ActiveQuest a = new ActiveQuest(d.id(), d.stage(stage).objectives().size(), 0, 1);
        a.stage = stage;
        return a;
    }

    @Test
    void salveBrewingNeedsHerbalismAndAlchemy() {
        QuestDef d = quests.get("ch5_03_ear_salve");
        List<SceneChoice> cs = talk(d).scene().choices();
        assertEquals(Map.of(Profession.HERBALISM, 48, Profession.ALCHEMY, 48), Branches.needs(d, cs.get(0), BranchesTest::need));
        assertEquals(Map.of(), Branches.needs(d, cs.get(1), BranchesTest::need));
    }

    @Test
    void everySkillChoiceHasAWayWithoutSkillAndCanBeChanged() {
        Set<String> found = new TreeSet<>();
        for (QuestDef d : quests.values()) {
            for (int i = 0; i < d.stages().size(); i++) {
                for (Objective o : d.stage(i).objectives()) {
                    if (o.scene() == null) continue;
                    List<SceneChoice> cs = o.scene().choices();
                    if (cs.stream().allMatch(c -> Branches.needs(d, c, BranchesTest::need).isEmpty())) continue;
                    found.add(d.id());
                    assertTrue(cs.stream().anyMatch(c -> Branches.needs(d, c, BranchesTest::need).isEmpty()), d.id() + ": every way needs a skill");
                    for (int j = i + 1; j < d.stages().size(); j++) {
                        Branches.Origin from = Branches.changeable(d, at(d, j), BranchesTest::need);
                        if (d.stage(j).when() == null) {
                            assertNull(from, d.id() + ": the branch is over");
                        } else {
                            assertNotNull(from, d.id() + "." + d.stage(j).id());
                            assertEquals(i, from.stage());
                            assertEquals(o, from.talk());
                        }
                    }
                }
            }
        }
        assertEquals(Set.of("ch5_03_ear_salve", "ch6_02_lamps", "ch7_02_rations", "ch7_07c_barge"), found);
    }

    @Test
    void storyDecisionsStayFinal() {
        for (String id : List.of("ch5_07_thirty_eighth", "ch4_07_name_on_ice", "ch4_04_choir_roll")) {
            QuestDef d = quests.get(id);
            for (int i = 0; i < d.stages().size(); i++) assertNull(Branches.changeable(d, at(d, i), BranchesTest::need), id);
        }
    }

    @Test
    void aFinishedBranchCannotBeChanged() {
        QuestDef d = quests.get("ch5_03_ear_salve");
        ActiveQuest a = at(d, d.stages().size() - 1);
        for (int i = 0; i < Progression.stage(d, a).objectives().size(); i++) a.set(i, Progression.stage(d, a).objectives().get(i).count());
        assertNull(Branches.changeable(d, a, BranchesTest::need));
    }

    @Test
    void theChoiceInEffectIsReadFromItsFlags() {
        List<SceneChoice> cs = talk(quests.get("ch5_03_ear_salve")).scene().choices();
        assertNull(Branches.chosen(cs, k -> 0));
        assertEquals(cs.get(0), Branches.chosen(cs, k -> 1));
        assertEquals(cs.get(1), Branches.chosen(cs, k -> 2));
    }
}
