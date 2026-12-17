package gg.resona.clazz.talent;

import gg.resona.clazz.model.ClassDef;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a character's compiled modifiers are built from ({@link TalentService#entries}): ranked nodes of the
 * class tree and the chosen spec tree, the chosen spec's passive at rank 1, and the active synergies.
 */
class TalentEntriesTest {

    static final double EPS = 1e-9;

    static Set<String> sources(List<TalentModifiers.Entry> entries) {
        Set<String> out = new java.util.TreeSet<>();
        for (TalentModifiers.Entry e : entries) out.add(e.source());
        return out;
    }

    @Test
    void buildsFromTheClassTreeTheChosenSpecAndActiveSynergies() {
        ClassDef c = TalentFixtures.vanguard();
        TalentNode a = TalentFixtures.node("a", 1, 0, 3, Map.of());
        TalentNode br = TalentFixtures.specNode("br", "breaker", 1, 0, 3);
        TalentNode gu = TalentFixtures.specNode("gu", "guardian", 1, 0, 3);
        TalentNode syn = TalentFixtures.synergy("syn", List.of("x", "y"));
        Map<String, TalentNode> nodes = TalentFixtures.index(a, br, gu, syn);
        Map<String, Integer> ranks = new HashMap<>(Map.of("a", 2, "br", 1, "gu", 3, "unknown", 2, "syn", 1));

        List<TalentModifiers.Entry> built = TalentService.entries(c, "breaker", ranks, List.of(syn), nodes);
        // the other spec's ranks, unknown ids and stored synergy ranks are ignored; the passive and the active
        // synergy come in at rank 1
        assertEquals(Set.of("a", "br", "spec:breaker", "syn"), sources(built));
        for (TalentModifiers.Entry e : built) {
            int expected = switch (e.source()) {
                case "a" -> 2;
                default -> 1;
            };
            assertEquals(expected, e.rank(), e.source());
        }
        // every source here is a +2% damage effect: 2 ranks + 1 + passive + synergy = +10%
        TalentModifiers m = TalentModifiers.compile(built);
        TalentModifiers.Hit hit = new TalentModifiers.Hit(null, Set.of(), HitFilter.Kind.BASIC, gg.resona.combat.Element.PHYSICAL, false);
        assertEquals(1.10, m.damage(hit, TalentFixtures.View.plain()), EPS);
    }

    @Test
    void noSpecMeansNoSpecTreeAndNoPassive() {
        ClassDef c = TalentFixtures.vanguard();
        TalentNode a = TalentFixtures.node("a", 1, 0, 3, Map.of());
        TalentNode br = TalentFixtures.specNode("br", "breaker", 1, 0, 3);
        List<TalentModifiers.Entry> built = TalentService.entries(c, null, Map.of("a", 1, "br", 2), List.of(),
                TalentFixtures.index(a, br));
        assertEquals(Set.of("a"), sources(built));
    }

    @Test
    void storedRanksAreClampedToTheNodeMaximum() {
        ClassDef c = TalentFixtures.vanguard();
        TalentNode a = TalentFixtures.node("a", 1, 0, 2, Map.of());
        List<TalentModifiers.Entry> built = TalentService.entries(c, null, Map.of("a", 9), List.of(), TalentFixtures.index(a));
        assertEquals(1, built.size());
        assertEquals(2, built.getFirst().rank());
        assertTrue(TalentService.entries(null, null, Map.of("a", 1), List.of(), TalentFixtures.index(a)).isEmpty());
    }
}
