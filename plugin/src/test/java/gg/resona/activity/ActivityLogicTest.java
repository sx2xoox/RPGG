package gg.resona.activity;

import gg.resona.activity.logic.ArenaMath;
import gg.resona.activity.logic.Days;
import gg.resona.activity.logic.FishSize;
import gg.resona.activity.logic.RaceCheck;
import gg.resona.activity.logic.TournamentScore;
import gg.resona.activity.model.FishSpecies;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure rules of the activity module: fish sizes, tournament cards, arena rating and damage, race checks, periods. */
class ActivityLogicTest {

    static final FishSpecies CARP = new FishSpecies("golden_carp", 30, 90, 2.0);
    static final FishSpecies CHUB = new FishSpecies("pale_chub", 8, 20, 1.0);

    // ------------------------------------------------------------------ fish

    @Test
    void lengthStaysInRangeAndSmallFishAreCommon() {
        assertEquals(30.0, FishSize.length(CARP, 0));
        assertEquals(90.0, FishSize.length(CARP, 1));
        SplittableRandom rng = new SplittableRandom(7);
        int belowMid = 0;
        for (int i = 0; i < 10_000; i++) {
            double cm = FishSize.length(CARP, rng.nextDouble());
            assertTrue(cm >= 30 && cm <= 90, "length " + cm);
            if (cm < 60) belowMid++;
        }
        assertTrue(belowMid > 6000, "skewed toward small fish: " + belowMid);
    }

    @Test
    void gradesAreQuantilesSoEverySpeciesHasTheSameOdds() {
        for (FishSpecies f : List.of(CARP, CHUB)) {
            SplittableRandom rng = new SplittableRandom(11);
            int trophyOrBetter = 0;
            int n = 50_000;
            for (int i = 0; i < n; i++) {
                if (FishSize.grade(f, FishSize.length(f, rng.nextDouble())).ordinal() >= FishSize.Grade.TROPHY.ordinal()) trophyOrBetter++;
            }
            double share = trophyOrBetter / (double) n;
            assertTrue(share > 0.04 && share < 0.06, f.id() + " trophy share " + share);
        }
        assertEquals(FishSize.Grade.NORMAL, FishSize.grade(CARP, 30));
        assertEquals(FishSize.Grade.RECORD, FishSize.grade(CARP, 90));
    }

    @Test
    void pointsScaleWithLengthAndRarity() {
        assertEquals(200.0, FishSize.points(CARP, 90));
        assertEquals(100.0, FishSize.points(CHUB, 20));
        assertEquals(50.0, FishSize.points(CHUB, 10));
    }

    // ------------------------------------------------------------------ tournament

    @Test
    void tournamentCardCountsBestThreeAndRefusesRapidCatches() {
        TournamentScore card = new TournamentScore(6000);
        assertTrue(card.add(new TournamentScore.Catch("a", 10, 40), 0));
        assertFalse(card.add(new TournamentScore.Catch("b", 10, 99), 3000), "inside the gap");
        assertTrue(card.add(new TournamentScore.Catch("c", 10, 70), 6000));
        assertTrue(card.add(new TournamentScore.Catch("d", 10, 10), 12000));
        assertTrue(card.add(new TournamentScore.Catch("e", 10, 55), 18000));
        assertEquals(4, card.count());
        assertEquals(165.0, card.score(), "70 + 55 + 40");
    }

    @Test
    void rankingBreaksTiesByCatchCountThenArrival() {
        LinkedHashMap<String, TournamentScore> cards = new LinkedHashMap<>();
        TournamentScore first = new TournamentScore(0);
        first.add(new TournamentScore.Catch("x", 1, 50), 0);
        TournamentScore second = new TournamentScore(0);
        second.add(new TournamentScore.Catch("x", 1, 50), 0);
        TournamentScore more = new TournamentScore(0);
        more.add(new TournamentScore.Catch("x", 1, 50), 0);
        more.add(new TournamentScore.Catch("x", 1, 0), 1);
        TournamentScore top = new TournamentScore(0);
        top.add(new TournamentScore.Catch("x", 1, 80), 0);
        cards.put("first", first);
        cards.put("second", second);
        cards.put("more", more);
        cards.put("top", top);
        assertEquals(List.of("top", "more", "first", "second"), TournamentScore.rank(cards));
    }

    // ------------------------------------------------------------------ arena

    @Test
    void eloIsZeroSumAndDampingCutsRepeats() {
        int a = ArenaMath.delta(1200, 1200, 1, 1);
        int b = ArenaMath.delta(1200, 1200, 0, 1);
        assertEquals(16, a);
        assertEquals(-16, b);
        assertTrue(ArenaMath.delta(1600, 1200, 1, 1) < ArenaMath.delta(1200, 1600, 1, 1), "upsets pay more");
        assertEquals(1.0, ArenaMath.damping(0));
        assertEquals(0.5, ArenaMath.damping(1));
        assertEquals(0.0, ArenaMath.damping(5), "the sixth same pairing in a day pays nothing");
        assertEquals(0, ArenaMath.delta(1200, 1200, 1, ArenaMath.damping(7)));
    }

    @Test
    void normalizedDamageIgnoresGear() {
        // a full-power hit takes 7% of max health whether the target has 400 or 4000 health
        assertEquals(28.0, ArenaMath.normalized(150, 150, 400, 0.07), 1e-9);
        assertEquals(280.0, ArenaMath.normalized(150, 150, 4000, 0.07), 1e-9);
        // a huge raw number from a geared attacker is capped at 6x
        assertEquals(6 * 0.07 * 1000, ArenaMath.normalized(1_000_000, 100, 1000, 0.07), 1e-9);
        assertEquals(0.0, ArenaMath.normalized(-5, 100, 1000, 0.07));
    }

    @Test
    void bracketsWindowsAndRanks() {
        assertEquals(0, ArenaMath.bracket(10));
        assertEquals(1, ArenaMath.bracket(30));
        assertEquals(3, ArenaMath.bracket(100));
        assertEquals(100, ArenaMath.window(0));
        assertEquals(250, ArenaMath.window(60));
        assertEquals(0, ArenaMath.rank(1399));
        assertEquals(1, ArenaMath.rank(1400));
        assertEquals(3, ArenaMath.rank(2000));
    }

    // ------------------------------------------------------------------ race

    @Test
    void raceSpeedChecksAllowSprintingButNotTeleports() {
        assertTrue(RaceCheck.sampleOk(7.1, 1, false), "sprint-jumping");
        assertTrue(RaceCheck.sampleOk(11.5, 1, false), "burst allowance");
        assertFalse(RaceCheck.sampleOk(20, 1, false));
        assertTrue(RaceCheck.sampleOk(20, 1, true), "a fast horse");
        assertFalse(RaceCheck.sampleOk(40, 1, true));
        assertEquals(0, RaceCheck.minSegmentMillis(3, false));
        assertEquals(Math.round(96 / 9.5 * 1000), RaceCheck.minSegmentMillis(100, false));
        assertTrue(RaceCheck.inRing(2, 1, 2, 3));
        assertFalse(RaceCheck.inRing(3, 0, 3, 3));
        assertFalse(RaceCheck.inRing(0, 9, 0, 3));
        assertEquals("1:05.3", RaceCheck.format(65_340));
        assertEquals("0:00.0", RaceCheck.format(-5));
    }

    // ------------------------------------------------------------------ periods

    @Test
    void periodsFollowTheServerZone() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        long sundayLateUtc = java.time.Instant.parse("2026-12-20T16:30:00Z").toEpochMilli(); // Mon 01:30 in Seoul
        assertEquals("2026-12-21", Days.day(sundayLateUtc, seoul));
        assertEquals("2026-W52", Days.week(sundayLateUtc, seoul));
        assertEquals("2026-12", Days.season(sundayLateUtc, seoul));
        assertEquals("2026-W51", Days.week(sundayLateUtc, ZoneId.of("UTC")));
    }
}
