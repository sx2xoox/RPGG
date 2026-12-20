package gg.resona.mob;

import gg.resona.mob.logic.LeashRules;
import org.junit.jupiter.api.Test;

import static gg.resona.mob.logic.LeashRules.Verdict.EVADE;
import static gg.resona.mob.logic.LeashRules.Verdict.FIGHT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Return-home (leash/evade) rules. Regression coverage for the playtest report that mobs kept resetting
 * invulnerable mid-fight: caravan ambushes spawned past their fixed home anchor, kiting fights crossing the
 * soft leash, instant resets on target loss, and one bad path check after 8 s without dealing damage.
 */
class LeashRulesTest {

    @Test
    void caravanAmbushNeverReturns() {
        // Route length 110-140, old home = route start with leash 48: the second ambush spawned ~73 blocks
        // from home and evaded on its first think. Leashless event mobs fight wherever they are.
        assertEquals(FIGHT, LeashRules.leashVerdict(73, 0, false, 0, 10_000));
        assertEquals(FIGHT, LeashRules.leashVerdict(500, 0, false, 10_000, 10_000));
        assertFalse(LeashRules.targetLostEvade(10_000, 10_000, 73, true, false, true));
        assertFalse(LeashRules.unreachableEvade(10_000, 10_000, 0, 0, true));
    }

    @Test
    void leashlessBossDefNeverReturnsOrTurnsInvulnerable() {
        // A boss-def mob in a caravan ambush pool (explicit event mob list) is spawned leashless: the arena
        // leash must not be substituted back in, and evade invulnerability must not apply to it.
        assertEquals(FIGHT, LeashRules.leashVerdict(500, 0, true, 10_000, 10_000));
        assertEquals(FIGHT, LeashRules.leashVerdict(500, -1, true, 0, 10_000));
        assertFalse(LeashRules.evadeInvulnerable(true, true));
        assertTrue(LeashRules.hitCancelsEvade(true, true));
        // A normally leashed boss still resets invulnerable and cannot be pulled back by a hit.
        assertTrue(LeashRules.evadeInvulnerable(true, false));
        assertFalse(LeashRules.hitCancelsEvade(true, false));
    }

    @Test
    void liveFightIgnoresSoftLeash() {
        // Default leash 32: kiting backwards across it while exchanging damage must not reset the mob.
        assertEquals(FIGHT, LeashRules.leashVerdict(40, 32, false, 0, 0));
        assertEquals(FIGHT, LeashRules.leashVerdict(40, 32, false, 199, 5_000));
        assertEquals(FIGHT, LeashRules.leashVerdict(79, 32, false, 10, 5_000));
        // Inside the leash nothing ever evades.
        assertEquals(FIGHT, LeashRules.leashVerdict(32, 32, false, 10_000, 10_000));
    }

    @Test
    void insideLeashNeverEvades() {
        // Whatever the combat/breach history, a mob at or inside its leash keeps fighting.
        for (boolean boss : new boolean[]{false, true}) {
            for (double dist : new double[]{0, 3, 31.9, 32}) {
                for (long sinceCombat : new long[]{0, 199, 200, 10_000}) {
                    assertEquals(FIGHT, LeashRules.leashVerdict(dist, 32, boss, sinceCombat, 10_000),
                            "boss=" + boss + " dist=" + dist + " sinceCombat=" + sinceCombat);
                }
            }
        }
    }

    @Test
    void staleChasePastLeashGivesUp() {
        // Chasing a fleeing player without exchanging damage for 10 s, already past the leash: go home.
        assertEquals(EVADE, LeashRules.leashVerdict(40, 32, false, 200, 0));
        assertEquals(EVADE, LeashRules.leashVerdict(40, 32, false, 10_000, 0));
    }

    @Test
    void hardLeashNeedsSustainedBreach() {
        double hard = LeashRules.hardLeash(32); // 80
        // Knockback past the hard leash during a live fight: no instant reset.
        assertEquals(FIGHT, LeashRules.leashVerdict(hard + 10, 32, false, 0, 0));
        assertEquals(FIGHT, LeashRules.leashVerdict(hard + 10, 32, false, 0,
                LeashRules.HARD_BREACH_GRACE_TICKS - 1));
        // Dragged truly far and kept there: reset even mid-fight.
        assertEquals(EVADE, LeashRules.leashVerdict(hard + 10, 32, false, 0,
                LeashRules.HARD_BREACH_GRACE_TICKS));
    }

    @Test
    void bossArenaLeashHasGrace() {
        // Arena 30 + 4: stepping out mid-fight gives 5 s to pull the boss back in, then it resets.
        assertEquals(FIGHT, LeashRules.leashVerdict(40, 34, true, 0, 0));
        assertEquals(FIGHT, LeashRules.leashVerdict(40, 34, true, 0,
                LeashRules.BOSS_ARENA_GRACE_TICKS - 1));
        assertEquals(EVADE, LeashRules.leashVerdict(40, 34, true, 0, LeashRules.BOSS_ARENA_GRACE_TICKS));
        assertEquals(FIGHT, LeashRules.leashVerdict(34, 34, true, 0, 10_000));
    }

    @Test
    void targetLossWaitsOutGrace() {
        // Old rule: damaged or >3 blocks from home meant instant invulnerable return on target loss.
        assertFalse(LeashRules.targetLostEvade(0, 0, 20, true, false, false));
        assertFalse(LeashRules.targetLostEvade(99, 99, 20, true, false, false));
        // A recent hit restarts the wait even if the target has been gone a while.
        assertFalse(LeashRules.targetLostEvade(500, 20, 20, true, false, false));
        assertFalse(LeashRules.targetLostGraceExpired(500, 20));
        // Grace fully expired: return to reset when damaged / displaced / holding summons.
        assertTrue(LeashRules.targetLostEvade(100, 100, 20, true, false, false));
        assertTrue(LeashRules.targetLostEvade(100, 100, 20, false, false, false));
        assertTrue(LeashRules.targetLostEvade(100, 100, 0, false, true, false));
        // Already home and whole: just disengage, no return trip.
        assertFalse(LeashRules.targetLostEvade(100, 100, 2, false, false, false));
        assertTrue(LeashRules.targetLostGraceExpired(100, 100));
    }

    @Test
    void unreachableNeedsSustainedEvidence() {
        // Old rule: 8 s without dealing damage + one failed path check reset the mob mid-fight.
        assertFalse(LeashRules.unreachableEvade(160, 0, 0, 0, false));
        assertFalse(LeashRules.unreachableEvade(300, 40, 0, 0, false));
        // Kiting player (target moved) or a mob still closing in: never a cheese reset.
        assertFalse(LeashRules.unreachableEvade(600, 400, 12, 0, false));
        assertFalse(LeashRules.unreachableEvade(600, 400, 1, 6, false));
        // Pillar camper: no damage dealt, paths failing for 8 s+, target put, mob no closer.
        assertTrue(LeashRules.unreachableEvade(300, 160, 1, 0, false));
        assertTrue(LeashRules.unreachableEvade(1_000, 800, 3.9, 2.9, false));
    }

    @Test
    void returningNormalMobIsHittableAndTurnsBack() {
        assertFalse(LeashRules.evadeInvulnerable(false));
        assertTrue(LeashRules.hitCancelsEvade(false));
        // Boss resets stay invulnerable and cannot be pulled back by a hit.
        assertTrue(LeashRules.evadeInvulnerable(true));
        assertFalse(LeashRules.hitCancelsEvade(true));
    }

    @Test
    void combatMemoryWindow() {
        assertTrue(LeashRules.combatActive(0, 10_000));
        assertTrue(LeashRules.combatActive(10_000, 199));
        assertFalse(LeashRules.combatActive(200, 200));
        assertFalse(LeashRules.combatActive(10_000, 10_000));
    }
}
