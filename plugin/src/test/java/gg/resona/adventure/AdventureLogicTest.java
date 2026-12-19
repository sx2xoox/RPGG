package gg.resona.adventure;

import gg.resona.adventure.logic.BeamGrid;
import gg.resona.adventure.logic.Bearing;
import gg.resona.adventure.logic.Contribution;
import gg.resona.adventure.logic.DayClock;
import gg.resona.adventure.logic.EventPicker;
import gg.resona.adventure.logic.RewardMath;
import gg.resona.adventure.logic.RoutePlanner;
import gg.resona.adventure.logic.SequenceLock;
import gg.resona.adventure.logic.VariantRules;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.RewardSpec;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.adventure.treasure.TreasureService;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdventureLogicTest {

    // ------------------------------------------------------------------ participation

    @Test
    void crowdOfEqualContributorsAllGetFullShare() {
        Contribution c = new Contribution();
        UUID star = UUID.randomUUID();
        c.add(star, 400, 1000);
        List<UUID> crowd = new java.util.ArrayList<>();
        for (int i = 0; i < 20; i++) {
            UUID u = UUID.randomUUID();
            crowd.add(u);
            c.add(u, 40, 1000);
        }
        // one heavy hitter no longer cuts everyone else to 10%: the reference is max(35% of top, 2 x mean) = 140, not 400
        assertEquals(140, c.reference(), 1e-9);
        for (UUID u : crowd) assertEquals(40 / 140.0, c.share(u), 1e-9);
        assertEquals(21, c.eligible(0.10, 1000, 60_000).size());
    }

    @Test
    void referenceFloorStopsAltDilution() {
        Contribution c = new Contribution();
        UUID main = UUID.randomUUID();
        c.add(main, 1000, 0);
        for (int i = 0; i < 50; i++) c.add(UUID.randomUUID(), 0.5, 0); // alts that hit once
        assertEquals(350, c.reference(), 1e-9);
        assertEquals(1.0, c.share(main), 1e-9);
    }

    @Test
    void supportCountsTowardShareAndIsTrackedApart() {
        Contribution c = new Contribution();
        UUID dps = UUID.randomUUID(), healer = UUID.randomUUID();
        c.add(dps, 200, 0);
        c.addSupport(healer, RewardMath.healScore(120), 0);
        c.addSupport(healer, RewardMath.tankScore(40), 0);
        assertEquals(140, c.score(healer), 1e-9);
        assertEquals(140, c.supportScore(healer), 1e-9);
        assertEquals(0, c.supportScore(dps), 1e-9);
        assertTrue(c.share(healer) >= 0.7);
        assertTrue(RewardMath.buffScore(10) >= 1);
    }

    @Test
    void cappedWavesCarryTheMissingHealth() {
        assertEquals(new RewardMath.Wave(6, 1), RewardMath.wave(6, 10));
        RewardMath.Wave w = RewardMath.wave(12, 4);
        assertEquals(4, w.count());
        assertEquals(3.0, w.hpScale(), 1e-9);
        assertEquals(2.0, RewardMath.wave(8, 4).hpScale(), 1e-9);
        assertEquals(0, RewardMath.wave(5, 0).count());
    }

    @Test
    void busyZonesMayHoldASecondEvent() {
        assertEquals(1, EventPicker.zoneCap(1, 2, 12, 5));
        assertEquals(2, EventPicker.zoneCap(1, 2, 12, 12));
        assertEquals(1, EventPicker.zoneCap(1, 2, 0, 40)); // busy-players 0 turns it off
        assertEquals(3, EventPicker.zoneCap(3, 2, 12, 40));
    }

    @Test
    void dailyPuzzleVariantsAreStableAndKeepTheRules() {
        List<Integer> melody = List.of(0, 3, 1, 4, 2, 5, 6);
        long seed = gg.resona.adventure.logic.PuzzleDaily.seed("crown_debris_bells", 20_000);
        List<Integer> today = gg.resona.adventure.logic.PuzzleDaily.melody(melody, seed);
        assertEquals(today, gg.resona.adventure.logic.PuzzleDaily.melody(melody, seed));
        assertEquals(0, today.getFirst());
        assertEquals(6, today.getLast());
        assertEquals(new java.util.HashSet<>(melody), new java.util.HashSet<>(today));
        boolean changed = false;
        for (long day = 20_000; day < 20_010; day++) {
            if (!gg.resona.adventure.logic.PuzzleDaily.melody(melody, gg.resona.adventure.logic.PuzzleDaily.seed("x", day)).equals(melody)) changed = true;
        }
        assertTrue(changed, "the middle of the melody changes across days");

        int[] perm = gg.resona.adventure.logic.PuzzleDaily.plateRunes(5, seed);
        List<Integer> authored = List.of(1, 3, 0, 2, 4);
        List<Integer> walk = gg.resona.adventure.logic.PuzzleDaily.plateSolution(authored, perm);
        for (int i = 0; i < authored.size(); i++) assertEquals(authored.get(i), perm[walk.get(i)]);
        for (int v = 0; v < 3; v++) {
            int r = gg.resona.adventure.logic.PuzzleDaily.riddle(2, gg.resona.adventure.logic.PuzzleDaily.seed("p", v));
            assertTrue(r >= 0 && r <= 2);
        }
        assertEquals(0, gg.resona.adventure.logic.PuzzleDaily.riddle(0, seed));
    }

    @Test
    void contributionNeedsShareAndRecentActivity() {
        Contribution c = new Contribution();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), idle = UUID.randomUUID(), late = UUID.randomUUID();
        c.add(a, 100, 1000);
        c.add(b, 15, 1000);
        c.add(idle, 5, 1000);       // under 10% of the top
        c.add(late, 60, 0);          // contributed too long ago
        c.add(a, Double.NaN, 1000);  // ignored
        c.add(a, -5, 1000);          // ignored
        List<UUID> ok = c.eligible(0.10, 120_500, 120_000);
        assertEquals(List.of(a, b), ok);
        assertEquals(1.0, c.share(a), 1e-9);
        // reference = max(35% of top, min(top, 2 x mean)) = min(100, 90) = 90
        assertEquals(15 / 90.0, c.share(b), 1e-9);
        assertEquals(0, c.share(UUID.randomUUID()));
        assertTrue(new Contribution().eligible(0.1, 0, 1000).isEmpty());
    }

    @Test
    void rewardFactorIsHalfAtTheFloorAndFullFromHalfTheTop() {
        assertEquals(0, RewardMath.factor(0));
        assertEquals(0.6, RewardMath.factor(0.10), 1e-9);
        assertEquals(0.5, RewardMath.factor(1e-9), 1e-6);
        assertEquals(1.0, RewardMath.factor(0.5), 1e-9);
        assertEquals(1.0, RewardMath.factor(1.0), 1e-9);
        assertEquals(0, RewardMath.factor(Double.NaN));
    }

    @Test
    void eventXpDoublesOnTheFirstSuccessAndShrinksOnFailure() {
        long base = RewardMath.xp(30, 30, 20, 1, false, true, 0.25);
        assertTrue(base > 0);
        assertEquals(base * 2, RewardMath.xp(30, 30, 20, 1, true, true, 0.25), 1);
        assertEquals(Math.round(base * 0.25), RewardMath.xp(30, 30, 20, 1, true, false, 0.25), 1);
        assertTrue(RewardMath.xp(30, 60, 20, 1, false, true, 0.25) < base, "over-levelled players get less");
    }

    @Test
    void goldScalesWithTheFactorAndNeverGoesNegative() {
        assertEquals(0, RewardMath.gold(10, 0, 1, 0.5));
        assertEquals(100, RewardMath.gold(100, 200, 1, 0));
        assertEquals(200, RewardMath.gold(100, 200, 1, 1));
        assertEquals(75, RewardMath.gold(100, 200, 0.5, 0.5));
        assertEquals(200, RewardMath.gold(300, 200, 1, 2), "min above max clamps to max");
    }

    // ------------------------------------------------------------------ scheduler

    private static WorldEventDef ev(String id, String zone, double weight, int cooldown, int minPlayers) {
        return new WorldEventDef(id, EventType.SHARD_FALL, List.of(zone), weight, 300, cooldown, minPlayers, RewardSpec.NONE,
                new EventParams.ShardFall(4, 3, 2, 3, List.of("m")), null);
    }

    @Test
    void zoneCapsAndGapsCloseTheZone() {
        EventPicker.Limits l = new EventPicker.Limits(4, 1, 300_000);
        assertTrue(EventPicker.zoneOpen(l, 0, 0, 0, 1_000_000));
        assertFalse(EventPicker.zoneOpen(l, 4, 0, 0, 1_000_000), "global cap");
        assertFalse(EventPicker.zoneOpen(l, 1, 1, 0, 1_000_000), "zone cap");
        assertFalse(EventPicker.zoneOpen(l, 0, 0, 900_000, 1_000_000), "zone gap");
        assertTrue(EventPicker.zoneOpen(l, 0, 0, 700_000, 1_000_000));
    }

    @Test
    void pickerSkipsCooldownsOtherZonesAndSmallCrowds() {
        List<WorldEventDef> defs = List.of(ev("a", "z", 1, 600, 1), ev("b", "z", 1, 600, 3), ev("c", "other", 1, 600, 1));
        Map<String, Long> last = new HashMap<>();
        Random rng = new Random(7);
        for (int i = 0; i < 50; i++) assertEquals("a", EventPicker.pick(defs, "z", 1, last, 10_000_000, rng).id());
        last.put("a", 9_900_000L);
        assertNull(EventPicker.pick(defs, "z", 1, last, 10_000_000, rng), "a cooling down, b needs 3 players");
        assertEquals("b", EventPicker.pick(defs, "z", 3, last, 10_000_000, rng).id());
    }

    @Test
    void pickerFollowsWeights() {
        List<WorldEventDef> defs = List.of(ev("heavy", "z", 9, 0, 1), ev("light", "z", 1, 0, 1));
        Random rng = new Random(1);
        int heavy = 0;
        for (int i = 0; i < 2000; i++) if (EventPicker.pick(defs, "z", 1, Map.of(), 0, rng).id().equals("heavy")) heavy++;
        assertTrue(heavy > 1650 && heavy < 1950, "heavy " + heavy);
    }

    @Test
    void variantsRespectTheGroupLimitAndCooldown() {
        assertTrue(VariantRules.allowed(0, 0, 600_000, 1));
        assertFalse(VariantRules.allowed(1, 0, 600_000, 1));
        assertFalse(VariantRules.allowed(0, 500_000, 600_000, 1_000_000));
        assertTrue(VariantRules.allowed(0, 400_000, 600_000, 1_000_000));
        assertTrue(VariantRules.roll(0.006, 1, 0.005));
        assertFalse(VariantRules.roll(0.006, 1, 0.007));
        assertTrue(VariantRules.roll(0.6, 10, 0.99), "capped at 1");
        assertFalse(VariantRules.roll(0.5, 0, 0));
    }

    @Test
    void dailyLimitsTurnOverAtLocalMidnight() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        long before = ZonedDateTime.of(2026, 12, 18, 23, 59, 0, 0, seoul).toInstant().toEpochMilli();
        long after = ZonedDateTime.of(2026, 12, 19, 0, 1, 0, 0, seoul).toInstant().toEpochMilli();
        assertEquals(DayClock.day(before, seoul) + 1, DayClock.day(after, seoul));
    }

    // ------------------------------------------------------------------ puzzles

    @Test
    void sequenceLockResetsOnMistakesAndIgnoresRepeats() {
        SequenceLock l = new SequenceLock(List.of(2, 0, 3));
        assertEquals(SequenceLock.Result.PROGRESS, l.press(2));
        assertEquals(SequenceLock.Result.IGNORED, l.press(2), "standing on the same plate");
        assertEquals(SequenceLock.Result.WRONG, l.press(1));
        assertEquals(0, l.progress());
        assertEquals(1, l.mistakes());
        assertEquals(SequenceLock.Result.WRONG, l.press(0));
        assertEquals(2, l.mistakes());
        assertEquals(SequenceLock.Result.PROGRESS, l.press(2));
        assertEquals(SequenceLock.Result.PROGRESS, l.press(0));
        assertEquals(SequenceLock.Result.SOLVED, l.press(3));
        assertEquals(SequenceLock.Result.IGNORED, l.press(1));
        assertTrue(l.solved());
        l.reset();
        assertEquals(0, l.mistakes());
        assertFalse(l.solved());
    }

    @Test
    void wrongPressThatStartsTheSequenceCountsAsTheFirstStep() {
        SequenceLock l = new SequenceLock(List.of(1, 2, 3));
        l.press(1);
        l.press(2);
        assertEquals(SequenceLock.Result.WRONG, l.press(1));
        assertEquals(1, l.progress());
    }

    @Test
    void beamReflectsOffMirrorsAndStopsAtBlockers() {
        BeamGrid.Cell e = new BeamGrid.Cell(0, 0), t = new BeamGrid.Cell(3, -3);
        Map<BeamGrid.Cell, Integer> m = new HashMap<>();
        m.put(new BeamGrid.Cell(3, 0), 0); // '/' turns east-going light north
        BeamGrid.Trace tr = BeamGrid.trace(e, 0, m, t, Set.of(), 32);
        assertTrue(tr.hit());
        assertEquals(List.of(e, new BeamGrid.Cell(3, 0), t), tr.corners());
        m.put(new BeamGrid.Cell(3, 0), 1);
        assertFalse(BeamGrid.trace(e, 0, m, t, Set.of(), 32).hit());
        m.put(new BeamGrid.Cell(3, 0), 0);
        assertFalse(BeamGrid.trace(e, 0, m, t, Set.of(new BeamGrid.Cell(3, -1)), 32).hit());
        assertTrue(BeamGrid.solvable(e, 0, List.of(new BeamGrid.Cell(3, 0)), t, Set.of(), 32));
        // a mirror always turns the beam by 90 degrees; light coming back the way it left retraces its path
        for (int d = 0; d < 4; d++) {
            for (int st = 0; st < 2; st++) {
                int out = BeamGrid.reflect(d, st);
                assertEquals(1, Math.abs(out - d) % 2, "turn " + d + "/" + st);
                assertEquals((d + 2) % 4, BeamGrid.reflect((out + 2) % 4, st), "reversible " + d + "/" + st);
            }
        }
    }

    // ------------------------------------------------------------------ treasure

    @Test
    void compassWordsAndRoughDistances() {
        assertEquals("n", Bearing.point(0, -10));
        assertEquals("e", Bearing.point(10, 0));
        assertEquals("se", Bearing.point(10, 10));
        assertEquals("w", Bearing.point(-10, 1));
        assertEquals("here", Bearing.point(1, 1));
        assertEquals(5, Bearing.roughSteps(2));
        assertEquals(25, Bearing.roughSteps(24));
        assertEquals(90, Bearing.roughSteps(87));
        assertEquals(250, Bearing.roughSteps(240));
    }

    @Test
    void mapDataRoundTripsAndRejectsGarbage() {
        TreasureService.MapData d = new TreasureService.MapData("treasure_fields", "b", "world", 123.4, -56.6, "u1");
        TreasureService.MapData back = TreasureService.MapData.decode(d.encode());
        assertEquals("treasure_fields", back.map());
        assertEquals(123, back.x());
        assertEquals(-57, back.z());
        assertEquals("u1", back.uid());
        assertNull(TreasureService.MapData.decode(null));
        assertNull(TreasureService.MapData.decode("a|b|c"));
        assertNull(TreasureService.MapData.decode("a|b|c|x|1|u"));
    }

    @Test
    void routesAvoidWaterAndCliffs() {
        // a pond at (5, 0) straight ahead; the walk must bend around it
        RoutePlanner.Terrain t = (x, z) -> {
            if (x == 5 && z == 0) return Integer.MIN_VALUE;
            return x >= 12 ? 90 : 64; // a cliff further east
        };
        List<RoutePlanner.Point> r = RoutePlanner.plan(t, 0.5, 0.5, 0, 40, 1);
        assertTrue(r.size() > 5);
        for (int i = 1; i < r.size(); i++) {
            RoutePlanner.Point p = r.get(i);
            assertNotEquals(Integer.MIN_VALUE, t.ground((int) Math.floor(p.x()), (int) Math.floor(p.z())));
            assertTrue(Math.abs(p.y() - r.get(i - 1).y()) <= 1, "no step over 1 block");
        }
        assertTrue(RoutePlanner.plan((x, z) -> Integer.MIN_VALUE, 0, 0, 0, 10, 1).isEmpty());
    }
}
