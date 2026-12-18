package gg.resona.social;

import gg.resona.social.party.PartyXp;
import gg.resona.social.party.PartyXp.Candidate;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyXpTest {

    private static final double BONUS = 0.10;

    @Test
    void soloCreditedKeepsFullXp() {
        Map<String, PartyXp.Share> s = PartyXp.split(List.of(new Candidate<>("a", 10, true)), BONUS, 10);
        assertEquals(1.0, s.get("a").xpFactor(), 1e-9);
        assertTrue(s.get("a").loot());
    }

    @Test
    void everyoneFightingGetsTheBonus() {
        List<Candidate<String>> c = List.of(new Candidate<>("a", 20, true), new Candidate<>("b", 20, true),
                new Candidate<>("c", 21, true), new Candidate<>("d", 19, true), new Candidate<>("e", 20, true));
        Map<String, PartyXp.Share> s = PartyXp.split(c, BONUS, 10);
        assertEquals(5, s.size());
        for (PartyXp.Share sh : s.values()) {
            assertEquals(1.4, sh.xpFactor(), 1e-9);
            assertTrue(sh.loot());
        }
    }

    @Test
    void onlookersSplitTheFightersShare() {
        List<Candidate<String>> c = List.of(new Candidate<>("a", 20, true), new Candidate<>("b", 20, false),
                new Candidate<>("c", 20, false), new Candidate<>("d", 20, false), new Candidate<>("e", 20, false));
        Map<String, PartyXp.Share> s = PartyXp.split(c, BONUS, 10);
        double total = 0;
        for (PartyXp.Share sh : s.values()) {
            assertEquals(0.28, sh.xpFactor(), 1e-9);
            total += sh.xpFactor();
        }
        assertEquals(1.4, total, 1e-9);
        assertTrue(s.get("a").loot());
        assertFalse(s.get("b").loot(), "onlookers do not roll loot");
    }

    @Test
    void twoOfThreeFight() {
        List<Candidate<String>> c = List.of(new Candidate<>("a", 30, true), new Candidate<>("b", 30, true), new Candidate<>("c", 30, false));
        Map<String, PartyXp.Share> s = PartyXp.split(c, BONUS, 10);
        assertEquals(1.2 * 2 / 3, s.get("c").xpFactor(), 1e-9);
    }

    @Test
    void lowLevelOnlookerIsNotPowerLevelled() {
        List<Candidate<String>> c = List.of(new Candidate<>("main", 40, true), new Candidate<>("alt", 5, false));
        Map<String, PartyXp.Share> s = PartyXp.split(c, BONUS, 10);
        assertEquals(1, s.size());
        assertEquals(1.0, s.get("main").xpFactor(), 1e-9);
    }

    @Test
    void lowLevelFighterStillShares() {
        List<Candidate<String>> c = List.of(new Candidate<>("main", 40, true), new Candidate<>("low", 5, true));
        Map<String, PartyXp.Share> s = PartyXp.split(c, BONUS, 10);
        assertEquals(2, s.size());
        assertEquals(1.1, s.get("low").xpFactor(), 1e-9);
    }

    @Test
    void levelGapBoundaryIsInclusive() {
        List<Candidate<String>> c = List.of(new Candidate<>("a", 30, true), new Candidate<>("b", 20, false), new Candidate<>("x", 19, false));
        Map<String, PartyXp.Share> s = PartyXp.split(c, BONUS, 10);
        assertTrue(s.containsKey("b"));
        assertFalse(s.containsKey("x"));
    }

    @Test
    void noCreditNoShare() {
        assertTrue(PartyXp.split(List.of(new Candidate<>("a", 10, false)), BONUS, 10).isEmpty());
        assertTrue(PartyXp.split(List.<Candidate<String>>of(), BONUS, 10).isEmpty());
        assertEquals(0, PartyXp.factor(0, 1, BONUS));
    }
}
