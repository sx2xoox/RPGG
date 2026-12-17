package gg.resona.clazz.engine;

import gg.resona.clazz.model.WeaponFamily;
import gg.resona.combat.status.StatusMechanic;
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
    }
}
