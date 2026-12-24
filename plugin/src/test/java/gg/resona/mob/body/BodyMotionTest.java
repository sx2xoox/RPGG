package gg.resona.mob.body;

import gg.resona.mob.logic.GaitMath;
import gg.resona.mob.logic.SpawnRules;
import gg.resona.mob.model.AttackStyle;
import gg.resona.mob.model.Gait;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Own movement of the mobs: frame order, whole-body poses, paces, and when a mob may be removed unseen. */
class BodyMotionTest {

    private static final BodySpec.Part P = new BodySpec.Part("k", 0, 1, 0, 1, List.of("k_a", "k_b"), "k_atk", 0);
    private static final Set<String> PACK = Set.of("k_a_in", "k_b_in", "k_atk_in", "k_atk_wind");

    @Test
    void walkCyclePassesThroughTheRestPose() {
        List<String> eight = List.of("k_a", "k_a_in", "k", "k_b_in", "k_b", "k_b_in", "k", "k_a_in");
        assertEquals(eight, BodyFrames.of(P, null, PACK::contains).walk());
        assertEquals(eight, BodyFrames.cycle("k", List.of("k_a", "k", "k_b", "k"), PACK::contains));
        assertEquals(List.of("k_a", "k_b"), BodyFrames.of(P, null, m -> false).walk());
    }

    @Test
    void blowDrawsBackStrikesAndRecovers() {
        BodyFrames f = BodyFrames.of(P, null, PACK::contains);
        assertEquals("k_atk_wind", f.at(true, 0, false, false, 2, 5, 11));
        assertEquals("k_atk_in", f.at(false, 0, false, false, 4, 5, 11));
        assertEquals("k_atk", f.at(false, 0, false, false, 5, 5, 11));
        assertEquals("k_atk_in", f.at(false, 0, false, false, 12, 5, 11));
        assertEquals("k", f.at(false, 0, false, false, 15, 5, 11));
        assertEquals("k_atk", f.at(false, 0, true, true, -1, 0, 0));
        assertTrue(BodyPose.blow(3, 5) < -0.9);
        assertEquals(1, BodyPose.blow(5, 5), 1e-6);
        assertEquals(0, BodyPose.blow(5 + BodyPose.RECOVER, 5), 1e-6);
    }

    @Test
    void restingBodyKeepsItsTransformationAndLeanGoesForward() {
        Transformation t = BodyMath.transform(P, 1, 90, 0, 0.5f, 0, 0, 1);
        assertSame(t, BodyPose.REST.on(t, 90, 0.5f, 0));
        // leaning forward moves the centre (1 above ground) toward the heading: yaw 90 faces -X
        Transformation l = new BodyPose(0, 0, 90, 0, 1).on(t, 90, 0.5f, 0);
        assertEquals(-1, l.getTranslation().x, 1e-3);
        assertEquals(-0.5, l.getTranslation().y, 1e-3);
        assertEquals(0, l.getTranslation().z, 1e-3);
        Vector3f f = new BodyPose(0.5f, 0, 0, 0, 1).on(t, 0, 0.5f, 0).getTranslation();
        assertEquals(0.5, f.z, 1e-3);
    }

    @Test
    void everyGaitMovesItsBodyWithinReason() {
        for (Gait g : Gait.values()) {
            BodyPose.Input in = new BodyPose.Input();
            in.gait = g;
            in.speed = 0.25;
            in.turn = 6;
            BodyPose first = null;
            boolean moves = false;
            for (int i = 0; i < 60; i++) {
                in.cycle = i / 16.0;
                in.clock = i;
                in.grounded = g != Gait.LEAP || i % 20 < 10;
                BodyPose p = BodyPose.of(in);
                if (first == null) first = p;
                moves |= p.differs(first);
                assertTrue(p.squash() > 0.75 && p.squash() < 1.25 && Math.abs(p.pitch()) < 30 && Math.abs(p.roll()) < 40, g + " " + p);
            }
            assertTrue(moves || g == Gait.SOAR, g.name()); // birds beat their wings by frames
        }
    }

    @Test
    void pacesAverageOneAndSwingsFitTheInterval() {
        for (Gait g : List.of(Gait.LUMBER, Gait.SURGE)) {
            int n = g == Gait.LUMBER ? GaitMath.LUMBER_PERIOD : GaitMath.SURGE_PERIOD;
            double sum = 0;
            for (int i = 0; i < n; i++) sum += GaitMath.pace(g, i);
            assertEquals(1, sum / n, 1e-6);
        }
        assertEquals(5, GaitMath.windup(AttackStyle.MELEE, false, 20));
        assertEquals(2, GaitMath.windup(AttackStyle.RANGED, false, 5));
        assertTrue(GaitMath.runUp(0) < 1 && GaitMath.runUp(60) > 1.4);
        assertEquals(10, GaitMath.turn(0, 90, 10), 1e-6);
        assertEquals(-5, GaitMath.turn(0, 355, 10), 1e-6);
    }

    @Test
    void mobsAreOnlyRemovedOutOfSight() {
        double r2 = 64 * 64;
        assertTrue(SpawnRules.seesRemoval(0, 40, 0, -1, r2, false));   // near, even behind
        assertTrue(SpawnRules.seesRemoval(0, 80, 0, 1, r2, true));     // walking up to it
        assertFalse(SpawnRules.seesRemoval(0, 80, 0, -1, r2, true));   // behind
        assertFalse(SpawnRules.seesRemoval(0, 200, 0, 1, r2, false));  // not loaded by the client
        assertTrue(SpawnRules.seesRemoval(0, 80, 0, 0.1, r2, true));   // looking at the sky
    }
}
