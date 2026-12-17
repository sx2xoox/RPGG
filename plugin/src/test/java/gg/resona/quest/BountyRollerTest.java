package gg.resona.quest;

import gg.resona.quest.logic.BountyRoller;
import gg.resona.quest.logic.BountyRoller.Candidate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BountyRollerTest {

    private static final List<Candidate> POOL = List.of(
            new Candidate("boar_a", 10, "boar"),
            new Candidate("boar_b", 10, "boar"),
            new Candidate("wisp_a", 10, "wisp"),
            new Candidate("wisp_b", 10, "wisp"),
            new Candidate("crow", 10, "crow"),
            new Candidate("ram", 5, "ram"),
            new Candidate("never", 0, "never"));

    private static Set<String> groups(List<String> ids) {
        Set<String> out = new HashSet<>();
        for (String id : ids) for (Candidate c : POOL) if (c.id().equals(id)) out.add(c.group());
        return out;
    }

    @Test
    void sameSeedGivesTheSameBoardWhateverThePoolOrder() {
        long seed = BountyRoller.seed(42, 20_000, 0, 0);
        List<Candidate> shuffled = new ArrayList<>(POOL);
        Collections.reverse(shuffled);
        assertEquals(BountyRoller.roll(POOL, 3, seed, List.of(), Set.of()),
                BountyRoller.roll(shuffled, 3, seed, List.of(), Set.of()));
    }

    @Test
    void seedDependsOnEveryInput() {
        long base = BountyRoller.seed(1, 2, 0, 0);
        assertNotEquals(base, BountyRoller.seed(2, 2, 0, 0));
        assertNotEquals(base, BountyRoller.seed(1, 3, 0, 0));
        assertNotEquals(base, BountyRoller.seed(1, 2, 1, 0));
        assertNotEquals(base, BountyRoller.seed(1, 2, 0, 1));
    }

    @Test
    void offersComeFromDifferentGroupsAndNeverZeroWeight() {
        for (long s = 0; s < 200; s++) {
            List<String> board = BountyRoller.roll(POOL, 3, BountyRoller.seed(s, 1, 0, 0), List.of(), Set.of());
            assertEquals(3, board.size());
            assertEquals(3, groups(board).size());
            assertFalse(board.contains("never"));
        }
    }

    @Test
    void groupsRepeatOnlyWhenThePoolRunsOut() {
        List<Candidate> small = List.of(new Candidate("a1", 1, "a"), new Candidate("a2", 1, "a"), new Candidate("b", 1, "b"));
        List<String> board = BountyRoller.roll(small, 3, 7, List.of(), Set.of());
        assertEquals(Set.of("a1", "a2", "b"), new HashSet<>(board));
        assertEquals(2, BountyRoller.roll(small.subList(0, 2), 3, 7, List.of(), Set.of()).size());
    }

    @Test
    void rerollKeepsAcceptedOffersAndReplacesTheRest() {
        long seed = BountyRoller.seed(9, 100, 0, 0);
        List<String> first = BountyRoller.roll(POOL, 3, seed, List.of(), Set.of());
        String kept = first.getFirst();
        Set<String> replaced = new HashSet<>(first.subList(1, 3));
        List<String> second = BountyRoller.roll(POOL, 3, BountyRoller.seed(9, 100, 0, 1), List.of(kept), replaced);
        assertEquals(kept, second.getFirst());
        assertEquals(3, second.size());
        for (String id : second.subList(1, 3)) assertFalse(replaced.contains(id));
        assertEquals(3, new HashSet<>(second).size());
    }

    @Test
    void weightsShapeTheOdds() {
        List<Candidate> pool = List.of(new Candidate("heavy", 9, "h"), new Candidate("light", 1, "l"));
        Map<String, Integer> firsts = new HashMap<>();
        for (long s = 0; s < 2000; s++) {
            firsts.merge(BountyRoller.roll(pool, 1, BountyRoller.seed(s, 0, 0, 0), List.of(), Set.of()).getFirst(), 1, Integer::sum);
        }
        int heavy = firsts.getOrDefault("heavy", 0);
        assertTrue(heavy > 1650 && heavy < 1950, "heavy picked " + heavy + " of 2000");
    }
}
