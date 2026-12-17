package gg.resona.clazz.talent;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.content.ClassContentValidator;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.skill.SkillDef;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledTalentsTest {

    @Test
    void everyClassHasFullTreesAndSynergies() {
        BundledClassContent c = BundledClassContent.get();
        TalentGraph.Rules rules = TalentGraph.Rules.DEFAULT;
        for (String classId : BundledClassContent.ADVANCED_CLASSES) {
            ClassDef def = c.classes.get(classId);
            List<TalentNode> mine = c.talents.values().stream().filter(n -> n.classId().equals(def.id())).toList();
            List<TalentNode> classTree = mine.stream().filter(TalentNode::isClassNode).toList();
            assertEquals(ClassContentValidator.CLASS_TALENTS, classTree.size(), def.id());
            int classRanks = classTree.stream().mapToInt(TalentNode::maxRank).sum();
            int specRanks = Integer.MAX_VALUE;
            for (SpecDef sp : def.specs().values()) {
                List<TalentNode> tree = mine.stream().filter(n -> sp.id().equals(n.spec())).toList();
                assertEquals(ClassContentValidator.SPEC_TALENTS, tree.size(), sp.id());
                specRanks = Math.min(specRanks, tree.stream().mapToInt(TalentNode::maxRank).sum());
            }
            assertTrue(classRanks + specRanks > TalentGraph.earned(rules, 100, 0) * 0.8,
                    def.id() + ": a level 100 character should not be able to take nearly everything");
            List<TalentNode> synergies = mine.stream().filter(TalentNode::synergy).toList();
            assertTrue(synergies.size() >= ClassContentValidator.MIN_SYNERGIES, def.id());
            for (TalentNode s : synergies) {
                for (String id : s.skills()) {
                    SkillDef sk = c.skills.get(id);
                    assertNotNull(sk, id);
                    assertTrue(sk.isBase(), s.id() + " uses spec skill " + id + " (synergies must work for both specs)");
                }
                for (TalentEffect fx : s.effects()) {
                    assertTrue(!(fx instanceof TalentEffect.StatBonus), s.id() + " synergies cannot grant stats");
                }
            }
        }
    }

    @Test
    void aGreedyPlayerCanReachTheTopTier() {
        BundledClassContent c = BundledClassContent.get();
        TalentGraph.Rules rules = TalentGraph.Rules.DEFAULT;
        for (String classId : BundledClassContent.ADVANCED_CLASSES) {
            ClassDef def = c.classes.get(classId);
            java.util.Map<String, Integer> ranks = new java.util.HashMap<>();
            int points = TalentGraph.earned(rules, 100, 0);
            boolean progress = true;
            while (points > 0 && progress) {
                progress = false;
                for (TalentNode n : c.talents.values()) {
                    if (!n.isClassNode() || !n.classId().equals(def.id())) continue;
                    if (TalentGraph.canRankUp(rules, n, ranks, c.talents::get, def.id(), null, 100, points) == TalentGraph.Check.OK) {
                        ranks.merge(n.id(), 1, Integer::sum);
                        points--;
                        progress = true;
                        break;
                    }
                }
            }
            boolean top = ranks.keySet().stream().anyMatch(id -> c.talents.get(id).tier() == TalentNode.CLASS_TIERS);
            assertTrue(top, def.id() + " tier 10 unreachable with " + TalentGraph.earned(rules, 100, 0) + " points");
            assertTrue(TalentGraph.legal(rules, ranks, c.talents::get, def.id(), null, 100, TalentGraph.earned(rules, 100, 0)));
        }
    }
}
