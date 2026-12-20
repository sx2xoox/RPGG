package gg.resona.finale;

import gg.resona.finale.logic.Arena;
import gg.resona.finale.logic.EncounterLock;
import gg.resona.finale.logic.NameRoll;
import gg.resona.finale.logic.PartyScaling;
import gg.resona.finale.logic.TollClock;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure rules of the Velkar fight (docs/modules/velkar.md): toll clock, scaling, stage bounds, lock and queue, names. */
class FinaleLogicTest {

    @Test
    void tollCountsEveryTenSecondsAndMatchesTheBossEnrage() throws Exception {
        assertEquals(0, TollClock.toll(0));
        assertEquals(0, TollClock.toll(199));
        assertEquals(1, TollClock.toll(200));
        assertEquals(42, TollClock.toll(42 * 200));
        assertTrue(TollClock.announced(10));
        assertTrue(TollClock.announced(35));
        assertTrue(TollClock.announced(42));
        assertFalse(TollClock.announced(7));
        assertEquals("첫", TollClock.ordinal(1));
        assertEquals("열", TollClock.ordinal(10));
        assertEquals("스무", TollClock.ordinal(20));
        assertEquals("서른다섯", TollClock.ordinal(35));
        assertEquals("마흔두", TollClock.ordinal(42));
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(Path.of("src/main/resources/content/mobs/11_velkar.yml"), StandardCharsets.UTF_8));
        assertEquals(TollClock.ENRAGE_SECONDS, y.getInt("velkar.boss.enrage"), "the 42nd toll is the boss's hard enrage");
    }

    @Test
    void healthGrowsWithThePartyUpToACap() {
        assertEquals(1.0, PartyScaling.healthScale(1), 1e-9);
        assertEquals(1.7, PartyScaling.healthScale(2), 1e-9);
        assertEquals(PartyScaling.MAX, PartyScaling.healthScale(40), 1e-9);
        assertEquals(1.0, PartyScaling.healthScale(0), 1e-9);
    }

    @Test
    void stageBoundsAndRopeSpots() {
        assertTrue(Arena.inside(10, 0, 10));
        assertFalse(Arena.inside(15, 0, 15));
        assertFalse(Arena.inside(0, -6, 0));
        assertTrue(Arena.nearCentre(3, 1, 0));
        assertFalse(Arena.nearCentre(3, 10, 0));
        double[] r = Arena.ropes(0, 10);   // stair head due south: posts east and west
        assertEquals(Arena.ROPE, Math.abs(r[0]), 1e-9);
        assertEquals(0, r[1], 1e-9);
        assertEquals(-r[0], r[2], 1e-9);
        assertEquals(Arena.ROPE, Math.hypot(Arena.ropes(0, 0)[0], Arena.ropes(0, 0)[1]), 1e-9);
    }

    @Test
    void oneFightAtATimeThenTheQueueGetsTheStage() {
        EncounterLock lock = new EncounterLock();
        UUID a = UUID.randomUUID(), helper = UUID.randomUUID(), late = UUID.randomUUID(), later = UUID.randomUUID();
        assertTrue(lock.canStart(a, 0));
        assertTrue(lock.start(a, List.of(helper), 0));
        assertEquals(Set.of(a, helper), lock.participants());
        assertFalse(lock.canStart(late, 10));
        assertEquals(0, lock.enqueue(helper), "participants may climb back in");
        assertEquals(1, lock.enqueue(late));
        assertEquals(2, lock.enqueue(later));
        assertEquals(1, lock.enqueue(late), "queueing twice keeps the place");
        assertNull(lock.tick(20, id -> true), "nobody gets the stage while the fight runs");
        lock.finish(100, 200);
        assertFalse(lock.isParticipant(a));
        assertNull(lock.tick(250, id -> true), "cooldown");
        assertEquals(later, lock.tick(300, id -> !id.equals(late)), "gone players are skipped");
        assertFalse(lock.canStart(a, 310), "reserved for the head of the queue");
        assertTrue(lock.canStart(later, 310));
        assertNull(lock.tick(310 + EncounterLock.RESERVE_TICKS, id -> true));
        assertTrue(lock.canStart(a, 310 + EncounterLock.RESERVE_TICKS), "reservation ran out");
    }

    @Test
    void namesCalledInPhaseThreeFollowTheChoices() {
        assertEquals(List.of("하스", "몰리", "키트", "토마", "베르트"), NameRoll.pool(2, 3, 1));
        assertEquals(List.of("토마"), NameRoll.pool(1, 1, 1));
        assertEquals(List.of("하스", "몰리", "토마", "오르빈"), NameRoll.pool(3, 2, 2));
        assertTrue(NameRoll.pool(0, 0, 0).contains("키트"));
    }
}
