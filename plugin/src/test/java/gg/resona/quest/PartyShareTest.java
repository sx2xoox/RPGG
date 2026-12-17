package gg.resona.quest;

import gg.resona.quest.logic.PartyShare;
import gg.resona.quest.logic.PartyShare.Credit;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyShareTest {

    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);

    private static final Function<UUID, Collection<UUID>> PARTY = p -> List.of(A, B, C);

    @Test
    void nearbyMembersGetTheKill() {
        Map<UUID, Map<String, Integer>> out = PartyShare.shares(List.of(new Credit(A, "field_boar", 1)), PARTY);
        assertEquals(Map.of("field_boar", 1), out.get(B));
        assertEquals(Map.of("field_boar", 1), out.get(C));
        assertFalse(out.containsKey(A));
    }

    @Test
    void directlyCreditedMembersAreNotCountedTwice() {
        Map<UUID, Map<String, Integer>> out = PartyShare.shares(
                List.of(new Credit(A, "field_boar", 1), new Credit(B, "field_boar", 1)), PARTY);
        assertFalse(out.containsKey(A));
        assertFalse(out.containsKey(B));
        assertEquals(Map.of("field_boar", 1), out.get(C));
    }

    @Test
    void sharedCountIsTheLargestMemberCount() {
        Map<UUID, Map<String, Integer>> out = PartyShare.shares(
                List.of(new Credit(A, "reed_wisp", 1), new Credit(A, "reed_wisp", 1), new Credit(B, "reed_wisp", 1)),
                PARTY);
        assertEquals(Map.of("reed_wisp", 2), out.get(C));
    }

    @Test
    void mobsAreSharedSeparately() {
        Map<UUID, Map<String, Integer>> out = PartyShare.shares(
                List.of(new Credit(A, "reed_wisp", 1), new Credit(B, "field_boar", 3)), PARTY);
        assertEquals(Map.of("field_boar", 3), out.get(A));
        assertEquals(Map.of("reed_wisp", 1), out.get(B));
        assertEquals(Map.of("reed_wisp", 1, "field_boar", 3), out.get(C));
    }

    @Test
    void soloPlayersAndEmptyCreditsShareNothing() {
        assertTrue(PartyShare.shares(List.of(new Credit(A, "x", 1)), p -> null).isEmpty());
        assertTrue(PartyShare.shares(List.of(new Credit(A, "x", 1)), p -> List.of()).isEmpty());
        assertTrue(PartyShare.shares(List.of(new Credit(A, "x", 0)), PARTY).isEmpty());
    }
}
