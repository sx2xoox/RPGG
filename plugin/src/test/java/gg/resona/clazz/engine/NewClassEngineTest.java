package gg.resona.clazz.engine;

import gg.resona.clazz.model.WeaponFamily;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.balance.Balance;
import gg.resona.mob.model.AbilityType;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure rules behind the lasher/dancer engine features (swing, return, dash to target, conditions, root). */
class NewClassEngineTest {

    private static WeaponFamily.Swing whip() {
        return new WeaponFamily.Swing(WeaponFamily.Swing.Shape.LINE, 6.5, 0.9, 0, 1, 1, 0.7, 0.6,
                new WeaponFamily.Swing.Tip(4.5, 1.0, 0.10), new WeaponFamily.Swing.Close(2.0, 0.6), null,
                null, null, null, List.of(), List.of(), List.of());
    }

    private static WeaponFamily.Swing sickle() {
        return new WeaponFamily.Swing(WeaponFamily.Swing.Shape.CONE, 4.5, 0, 100, 3, 0.5, 0.75, 0.5, null, null,
                new WeaponFamily.Swing.Combo(3, 2.0, 1.0, List.of(), null), null, null, null, List.of(), List.of(), List.of());
    }

    @Test
    void whipTipBodyAndCloseZones() {
        WeaponFamily.Swing w = whip();
        assertEquals(1.0, SwingAttack.hitCoefficient(w, 5.0, 0, false), 1e-9);
        assertEquals(1.0, SwingAttack.hitCoefficient(w, 4.5, 0, false), 1e-9);
        assertEquals(0.7, SwingAttack.hitCoefficient(w, 3.0, 0, false), 1e-9);
        assertEquals(0.42, SwingAttack.hitCoefficient(w, 1.5, 0, false), 1e-9);
        assertEquals(0.10, w.critBonusAt(6.0), 1e-9);
        assertEquals(0, w.critBonusAt(3.0), 1e-9);
    }

    @Test
    void sickleSecondaryTargetsAndComboCoefficient() {
        WeaponFamily.Swing s = sickle();
        assertEquals(0.75, SwingAttack.hitCoefficient(s, 2, 0, false), 1e-9);
        assertEquals(0.375, SwingAttack.hitCoefficient(s, 2, 1, false), 1e-9);
        assertEquals(1.0, SwingAttack.hitCoefficient(s, 2, 0, true), 1e-9);
        assertEquals(0.5, SwingAttack.hitCoefficient(s, 2, 2, true), 1e-9);
    }

    @Test
    void comboChainsWithinTheWindowOnly() {
        assertEquals(1, SwingAttack.nextCombo(0, 0, 10_000, 2.0));
        assertEquals(2, SwingAttack.nextCombo(1, 10_000, 11_500, 2.0));
        assertEquals(3, SwingAttack.nextCombo(2, 11_500, 13_500, 2.0));
        assertEquals(1, SwingAttack.nextCombo(2, 11_500, 13_501, 2.0));
    }

    @Test
    void returningProjectileHomesAtOutboundSpeedWithoutOvershoot() {
        Vector v = SkillRuntime.homing(new Vector(10, 1, 0), new Vector(0, 1, 0), 1.8);
        assertEquals(-1.8, v.getX(), 1e-9);
        assertEquals(0, v.getY(), 1e-9);
        Vector close = SkillRuntime.homing(new Vector(0.5, 1, 0), new Vector(0, 1, 0), 1.8);
        assertEquals(-0.5, close.getX(), 1e-9);
        assertEquals(0, SkillRuntime.homing(new Vector(1, 1, 1), new Vector(1, 1, 1), 2).length(), 1e-9);
    }

    @Test
    void targetDashArrivalNeedsTheTargetWithinReach() {
        assertTrue(SkillEngine.arrivalWithin(1.5, 0, 1.5));
        assertTrue(SkillEngine.arrivalWithin(3.5, 2.5, 1.5));
        assertFalse(SkillEngine.arrivalWithin(3.6, 0, 1.5), "dash cut short by a wall: no hit from afar");
        assertFalse(SkillEngine.arrivalWithin(1.0, 3.5, 1.5), "target on a ledge above");
    }

    @Test
    void targetDashClimbsToALedgeButNotOverSteps() {
        assertEquals(0, SkillEngine.climbFor(0), 1e-9);
        assertEquals(0, SkillEngine.climbFor(1.0), 1e-9, "a block step is walked over");
        assertEquals(0, SkillEngine.climbFor(-4), 1e-9, "a target below: the dash drops down by itself");
        assertEquals(4, SkillEngine.climbFor(4), 1e-9, "a bandit on a 4-block rock");
        assertEquals(SkillEngine.MAX_CLIMB, SkillEngine.climbFor(12), 1e-9);
    }

    @Test
    void climbingDashArcsOverTheLipAndEndsAtTheTargetHeight() {
        Vector start = new Vector(0, 0, 0), end = new Vector(0, 4, 4.5);
        double arc = SkillEngine.climbArc(4);
        assertTrue(arc >= 1.0 && arc <= 1.75);
        Vector mid = SkillEngine.climbPoint(start, end, arc, 0.5);
        assertEquals(2 + arc, mid.getY(), 1e-9, "middle of the path is above the straight line");
        Vector last = SkillEngine.climbPoint(start, end, arc, 1.0);
        assertEquals(4, last.getY(), 1e-9);
        assertEquals(4.5, last.getZ(), 1e-9);
        // the arrival after a full climb is within reach of the target standing on the ledge
        assertTrue(SkillEngine.arrivalWithin(1.5, 0, 1.5));
        // a ledge 7 above: the climb stops at 5, the rest is beyond the vertical reach only past 3 blocks
        assertTrue(SkillEngine.arrivalWithin(1.5, 7 - SkillEngine.climbFor(7), 1.5));
    }

    @Test
    void dashToTargetStopsShortAndNeverExceedsTheDistance() {
        assertEquals(6.5, SkillEngine.dashToTargetDistance(8, 10, 1.5), 1e-9);
        assertEquals(10, SkillEngine.dashToTargetDistance(14, 10, 1.5), 1e-9);
        assertEquals(0, SkillEngine.dashToTargetDistance(1, 10, 1.5), 1e-9);
    }

    @Test
    void stackScalingAndPreviousSkillConditions() {
        assertEquals(1.0, ActionExecutor.stackScale(0, 0.2, 5), 1e-9);
        assertEquals(1.6, ActionExecutor.stackScale(3, 0.2, 5), 1e-9);
        assertEquals(2.0, ActionExecutor.stackScale(9, 0.2, 5), 1e-9);
        assertTrue(ActionExecutor.previousMatches(null, "wind_blade", false), "first cast counts as different");
        assertFalse(ActionExecutor.previousMatches(null, "wind_blade", true));
        assertTrue(ActionExecutor.previousMatches("wind_blade", "wind_blade", true));
        assertTrue(ActionExecutor.previousMatches("fan_step", "wind_blade", false));
    }

    @Test
    void rootSharesDiminishingReturnsButAllowsActing() {
        assertTrue(StatusMechanic.ROOT.diminished());
        assertTrue(StatusMechanic.STUN.diminished());
        assertFalse(StatusMechanic.SILENCE.diminished());
        assertFalse(StatusMechanic.ROOT.control(), "rooted targets may still attack and cast");
        assertTrue(StatusMechanic.ROOT.affectsAttributes());
        assertTrue(StatusMechanic.ROOT.harmfulByDefault());
        // a bound mob keeps attacking but may not dash, jump or blink out of the bind
        assertTrue(AbilityType.CHARGE.movesCaster());
        assertTrue(AbilityType.LEAP_SLAM.movesCaster());
        assertTrue(AbilityType.TELEPORT_BEHIND.movesCaster());
        assertFalse(AbilityType.PROJECTILE_VOLLEY.movesCaster());
        assertFalse(AbilityType.AOE_PULSE.movesCaster());
    }

    @Test
    void whipTipCritBonusRespectsTheCritCap() {
        assertEquals(0.40, Balance.critChanceWithBonus(0.30, 0.10), 1e-9);
        assertEquals(0.75, Balance.critChanceWithBonus(0.70, 0.10), 1e-9, "tip bonus stops at the 75% cap");
        assertEquals(0.75, Balance.critChanceWithBonus(0.75, 0.10), 1e-9);
        assertEquals(0.80, Balance.critChanceWithBonus(0.80, 0.10), 1e-9, "a sheet above the cap is not lowered");
        assertEquals(0.30, Balance.critChanceWithBonus(0.30, 0), 1e-9);
    }

    @Test
    void drawnComboStepsInOrderAndRestartsAfterAPause() {
        assertEquals(0, SwingAttack.strikeStep(0, 0, 1000, 3));
        assertEquals(1, SwingAttack.strikeStep(1, 1000, 1800, 3));
        assertEquals(2, SwingAttack.strikeStep(2, 1800, 2600, 3));
        assertEquals(0, SwingAttack.strikeStep(3, 2600, 3400, 3));
        assertEquals(0, SwingAttack.strikeStep(1, 1000, 3600, 3), "a pause starts the combo over");
    }

    @Test
    void aimedEnemyIsTheOneNearestTheCrosshair() {
        org.bukkit.util.Vector south = new org.bukkit.util.Vector(0, 0, 1);
        assertEquals(0, SwingAttack.aimOffset(south, 0, 3), 1e-9);
        assertTrue(SwingAttack.aimOffset(south, 0.3, 3) < SwingAttack.aimOffset(south, 1.5, 1.5));
    }

    @Test
    void greatswordComboKeepsItsSingleTargetDamage() {
        WeaponFamily g = gg.resona.clazz.content.BundledClassContent.get().classes.get("vanguard").weapons()
                .get(gg.resona.item.model.WeaponType.GREATSWORD);
        WeaponFamily.Swing sw = g.swingAttack();
        assertEquals(3, sw.strikes().size());
        assertEquals(1.0, sw.coefficient() * sw.meanStrikeFactor() / sw.cooldown(), 1e-6);
        for (WeaponFamily.Swing.Strike st : sw.strikes()) {
            // what is drawn is what is hit: the rim ends at the judged reach, give or take a body's half width
            assertEquals(sw.reach(), st.books().getFirst().scale(), 0.3);
        }
    }
}
