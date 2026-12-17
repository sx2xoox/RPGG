package gg.resona.clazz.talent;

import gg.resona.clazz.model.ClassDef;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static gg.resona.clazz.talent.TalentFixtures.index;
import static gg.resona.clazz.talent.TalentFixtures.node;
import static gg.resona.clazz.talent.TalentFixtures.specNode;
import static gg.resona.clazz.talent.TalentFixtures.synergy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TalentGraphTest {

    static final TalentGraph.Rules RULES = TalentGraph.Rules.DEFAULT;

    @Test
    void onePointPerLevelFromLevelTen() {
        assertEquals(0, TalentGraph.earned(RULES, 1, 0));
        assertEquals(0, TalentGraph.earned(RULES, 9, 0));
        assertEquals(1, TalentGraph.earned(RULES, 10, 0));
        assertEquals(21, TalentGraph.earned(RULES, 30, 0));
        assertEquals(91, TalentGraph.earned(RULES, 100, 0));
        assertEquals(94, TalentGraph.earned(RULES, 100, 3));
        assertEquals(91, TalentGraph.earned(RULES, 100, -5), "negative bonus is ignored");
    }

    @Test
    void rankUpChecksEveryRuleInOrder() {
        TalentNode a = node("a", 1, 0, 2, Map.of());
        TalentNode b = node("b", 2, 0, 3, Map.of("a", 2));
        Map<String, TalentNode> nodes = index(a, b);
        Map<String, Integer> ranks = new HashMap<>();
        assertEquals(TalentGraph.Check.LEVEL, TalentGraph.canRankUp(RULES, a, ranks, nodes::get, "vanguard", null, 9, 5));
        assertEquals(TalentGraph.Check.NO_POINTS, TalentGraph.canRankUp(RULES, a, ranks, nodes::get, "vanguard", null, 20, 0));
        assertEquals(TalentGraph.Check.OK, TalentGraph.canRankUp(RULES, a, ranks, nodes::get, "vanguard", null, 20, 1));
        // tier 2 needs 2 points below
        assertEquals(TalentGraph.Check.TIER, TalentGraph.canRankUp(RULES, b, ranks, nodes::get, "vanguard", null, 20, 5));
        ranks.put("a", 1);
        assertEquals(TalentGraph.Check.TIER, TalentGraph.canRankUp(RULES, b, ranks, nodes::get, "vanguard", null, 20, 5));
        ranks.put("a", 2);
        assertEquals(TalentGraph.Check.MAX_RANK, TalentGraph.canRankUp(RULES, a, ranks, nodes::get, "vanguard", null, 20, 5));
        assertEquals(TalentGraph.Check.OK, TalentGraph.canRankUp(RULES, b, ranks, nodes::get, "vanguard", null, 20, 5));
        assertEquals(TalentGraph.Check.WRONG_CLASS, TalentGraph.canRankUp(RULES, a, ranks, nodes::get, "seeker", null, 20, 5));
    }

    @Test
    void prerequisitesNeedTheirRank() {
        TalentNode a = node("a", 1, 0, 3, Map.of());
        TalentNode c = node("c", 1, 2, 3, Map.of());
        TalentNode b = node("b", 2, 0, 1, Map.of("a", 3));
        Map<String, TalentNode> nodes = index(a, b, c);
        Map<String, Integer> ranks = new HashMap<>(Map.of("a", 1, "c", 3));
        assertEquals(TalentGraph.Check.PREREQUISITE, TalentGraph.canRankUp(RULES, b, ranks, nodes::get, "vanguard", null, 30, 5));
        ranks.put("a", 3);
        assertEquals(TalentGraph.Check.OK, TalentGraph.canRankUp(RULES, b, ranks, nodes::get, "vanguard", null, 30, 5));
    }

    @Test
    void specNodesNeedTheSpecAndLevelThirty() {
        TalentNode s = specNode("s", "breaker", 1, 0, 3);
        Map<String, TalentNode> nodes = index(s);
        Map<String, Integer> ranks = Map.of();
        assertEquals(TalentGraph.Check.LEVEL, TalentGraph.canRankUp(RULES, s, ranks, nodes::get, "vanguard", "breaker", 29, 5));
        assertEquals(TalentGraph.Check.SPEC, TalentGraph.canRankUp(RULES, s, ranks, nodes::get, "vanguard", "guardian", 30, 5));
        assertEquals(TalentGraph.Check.SPEC, TalentGraph.canRankUp(RULES, s, ranks, nodes::get, "vanguard", null, 30, 5));
        assertEquals(TalentGraph.Check.OK, TalentGraph.canRankUp(RULES, s, ranks, nodes::get, "vanguard", "breaker", 30, 5));
        TalentNode syn = synergy("x", List.of("a", "b"));
        assertEquals(TalentGraph.Check.SYNERGY, TalentGraph.canRankUp(RULES, syn, ranks, index(syn)::get, "vanguard", null, 50, 5));
    }

    @Test
    void specTierGatesCountOnlyTheSpecTree() {
        TalentNode classNode = node("a", 1, 0, 5, Map.of());
        TalentNode s1 = specNode("s1", "breaker", 1, 0, 3);
        TalentNode s2 = specNode("s2", "breaker", 2, 0, 3);
        Map<String, TalentNode> nodes = index(classNode, s1, s2);
        Map<String, Integer> ranks = new HashMap<>(Map.of("a", 5));
        assertEquals(TalentGraph.Check.TIER, TalentGraph.canRankUp(RULES, s2, ranks, nodes::get, "vanguard", "breaker", 40, 5));
        ranks.put("s1", 3);
        assertEquals(TalentGraph.Check.OK, TalentGraph.canRankUp(RULES, s2, ranks, nodes::get, "vanguard", "breaker", 40, 5));
        assertEquals(3, TalentGraph.spentBelow(ranks, nodes::get, "vanguard", "breaker", 2));
        assertEquals(5, TalentGraph.spentBelow(ranks, nodes::get, "vanguard", null, 2));
    }

    @Test
    void legalityCatchesOverspendingAndBrokenChains() {
        TalentNode a = node("a", 1, 0, 3, Map.of());
        TalentNode b = node("b", 2, 0, 1, Map.of("a", 2));
        TalentNode s = specNode("s", "breaker", 1, 0, 3);
        Map<String, TalentNode> nodes = index(a, b, s);
        assertTrue(TalentGraph.legal(RULES, Map.of("a", 2, "b", 1), nodes::get, "vanguard", null, 30, 21));
        assertFalse(TalentGraph.legal(RULES, Map.of("a", 2, "b", 1), nodes::get, "vanguard", null, 30, 2), "overspent");
        assertFalse(TalentGraph.legal(RULES, Map.of("a", 1, "b", 1), nodes::get, "vanguard", null, 30, 21), "prerequisite");
        assertFalse(TalentGraph.legal(RULES, Map.of("a", 4), nodes::get, "vanguard", null, 30, 21), "above max rank");
        // other-spec ranks are pruned by the service, not counted here
        assertTrue(TalentGraph.legal(RULES, Map.of("a", 1, "s", 3), nodes::get, "vanguard", "guardian", 30, 1));
        assertEquals(1, TalentGraph.spent(Map.of("a", 1, "s", 3), nodes::get, "vanguard", "guardian"));
        assertEquals(4, TalentGraph.spent(Map.of("a", 1, "s", 3), nodes::get, "vanguard", "breaker"));
    }

    // ------------------------------------------------------------------ content validation

    private static List<String> validate(TalentNode... nodes) {
        List<String> errors = new ArrayList<>();
        Map<String, ClassDef> classes = Map.of("vanguard", TalentFixtures.vanguard());
        Map<String, String> skills = Map.of("earth_cleave", "vanguard", "charge_slash", "vanguard", "fireball", "arcanist");
        TalentGraph.validate(List.of(nodes), RULES, classes, skills::get, (id, msg) -> errors.add(id + ": " + msg));
        return errors;
    }

    @Test
    void validTreePasses() {
        assertEquals(List.of(), validate(node("a", 1, 0, 3, Map.of()), node("b", 2, 0, 1, Map.of("a", 2)),
                synergy("syn", List.of("earth_cleave", "charge_slash"))));
    }

    @Test
    void validationReportsStructuralErrors() {
        List<String> e = validate(
                node("a", 1, 0, 3, Map.of()),
                node("dup", 1, 0, 3, Map.of()),
                node("up", 2, 2, 1, Map.of("b", 1)),
                node("b", 2, 4, 1, Map.of("ghost", 1, "a", 9)),
                specNode("wrongspec", "sniper", 1, 0, 1),
                specNode("wide", "breaker", 1, 3, 1),
                synergy("lonely", List.of("earth_cleave")),
                synergy("foreign", List.of("earth_cleave", "fireball")));
        String all = String.join("\n", e);
        assertTrue(all.contains("dup: same tier and column as 'a'"), all);
        assertTrue(all.contains("up: requires 'b' which is not on a lower tier"), all);
        assertTrue(all.contains("b: requires unknown talent 'ghost'"), all);
        assertTrue(all.contains("b: requires rank 9 of 'a' (max 3)"), all);
        assertTrue(all.contains("wrongspec: class vanguard has no specialization 'sniper'"), all);
        assertTrue(all.contains("wide: column 3 outside 0..1"), all);
        assertTrue(all.contains("lonely: synergy needs at least two skills"), all);
        assertTrue(all.contains("foreign: skill 'fireball' belongs to class arcanist"), all);
    }

    @Test
    void validationFindsCyclesAndUnreachableTiers() {
        // a cycle needs equal tiers (a lower-tier rule already breaks it), so the tier error shows too
        List<String> cyc = validate(node("x", 3, 0, 5, Map.of("y", 1)), node("y", 3, 1, 5, Map.of("x", 1)),
                node("base", 1, 0, 5, Map.of()), node("base2", 2, 0, 5, Map.of()));
        assertTrue(cyc.stream().anyMatch(m -> m.contains("prerequisite cycle")), cyc.toString());
        List<String> gate = validate(node("a", 1, 0, 1, Map.of()), node("top", 3, 0, 1, Map.of()));
        assertTrue(gate.stream().anyMatch(m -> m.contains("top: tier 3 needs 5 points below it but only 1 ranks exist")), gate.toString());
    }
}
