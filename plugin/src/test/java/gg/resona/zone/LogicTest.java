package gg.resona.zone;

import gg.resona.core.balance.Balance;
import gg.resona.zone.logic.Compass;
import gg.resona.zone.logic.DangerLevel;
import gg.resona.zone.logic.DiscoveryReward;
import gg.resona.zone.logic.TravelCost;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicTest {

    /** The bundled modules/zone.yml defaults. */
    private static final TravelCost COST = new TravelCost(20, 0.08, 10, 2000, 500, 2);

    @Test
    void travelCostGrowsWithDistanceAndIsClamped() {
        assertEquals(20, COST.cost(0, true, false));
        assertEquals(28, COST.cost(100, true, false));
        assertEquals(84, COST.cost(800, true, false));
        assertEquals(2000, COST.cost(100_000, true, false));
        assertEquals(20, COST.cost(-50, true, false), "negative distance counts as zero");
        assertEquals(10, new TravelCost(0, 0.01, 10, 50, 0, 1).cost(5, true, false), "minimum applies");
    }

    @Test
    void travelCostUsesHorizontalDistance() {
        assertEquals(COST.cost(500, true, false), COST.cost(0, 0, 300, -400, true, false));
        // Hub (16, 16) to the farthest bundled waystone (belfry_broken_choir, 1800, 1800).
        long far = COST.cost(16, 16, 1800, 1800, true, false);
        assertEquals(Math.round(20 + 0.08 * Math.hypot(1784, 1784)), far);
        assertTrue(far < 250, "a cross-map trip stays affordable mid-game: " + far);
    }

    @Test
    void crossWorldAndRemoteTravel() {
        assertEquals(500, COST.cost(10, false, false));
        assertEquals(1000, COST.cost(10, false, true));
        assertEquals(56, COST.cost(100, true, true));
        assertEquals(4000, COST.cost(1e9, true, true), "remote multiplier applies after clamping");
        assertEquals(32, new TravelCost(21, 0, 0, 100, 0, 1.5).cost(0, true, true), "rounded up");
    }

    @Test
    void travelCostRejectsBadConfig() {
        assertThrows(IllegalArgumentException.class, () -> new TravelCost(20, 0.08, 100, 10, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> new TravelCost(-1, 0.08, 0, 10, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> new TravelCost(1, 0.08, 0, 10, 0, 0.5));
    }

    @Test
    void compassBearingsAreClockwiseFromNorth() {
        assertEquals(0, Compass.bearing(0, 0, 0, -10), 1e-9);
        assertEquals(90, Compass.bearing(0, 0, 10, 0), 1e-9);
        assertEquals(180, Compass.bearing(0, 0, 0, 10), 1e-9);
        assertEquals(270, Compass.bearing(0, 0, -10, 0), 1e-9);
        assertEquals(45, Compass.bearing(5, 5, 15, -5), 1e-9);
        assertEquals(0, Compass.bearing(3, 3, 3, 3), 1e-9);
    }

    @Test
    void compassWindsAndYaw() {
        assertEquals("n", Compass.WINDS[Compass.wind8(0)]);
        assertEquals("n", Compass.WINDS[Compass.wind8(359)]);
        assertEquals("n", Compass.WINDS[Compass.wind8(22.4)]);
        assertEquals("ne", Compass.WINDS[Compass.wind8(22.5)]);
        assertEquals("e", Compass.WINDS[Compass.wind8(90)]);
        assertEquals("sw", Compass.WINDS[Compass.wind8(225)]);
        assertEquals("nw", Compass.WINDS[Compass.wind8(-45)]);
        // Minecraft yaw: 0 = south, 90 = west, 180 = north, -90 = east.
        assertEquals(180, Compass.yawToBearing(0), 1e-9);
        assertEquals(270, Compass.yawToBearing(90), 1e-9);
        assertEquals(0, Compass.yawToBearing(180), 1e-9);
        assertEquals(90, Compass.yawToBearing(-90), 1e-9);
    }

    @Test
    void compassRelativeAngleIsSignedToTheRight() {
        // Looking north (yaw 180): a target to the east is 90° to the right, west is 90° to the left.
        assertEquals(90, Compass.relative(180, 90), 1e-9);
        assertEquals(-90, Compass.relative(180, 270), 1e-9);
        assertEquals(180, Compass.relative(180, 180), 1e-9);
        Compass.Reading r = Compass.read(0, 64, 0, 180, 30, 70, -40);
        assertEquals(50, r.distance(), 1e-9);
        assertEquals(6, r.dy(), 1e-9);
        assertEquals("ne", r.wind());
        assertTrue(r.relative() > 0 && r.relative() < 45);
    }

    @Test
    void dangerLevelBands() {
        assertEquals(DangerLevel.NONE, DangerLevel.of(30, 0, 0));
        assertEquals(DangerLevel.DEADLY, DangerLevel.of(1, 12, 25));
        assertEquals(DangerLevel.DEADLY, DangerLevel.of(6, 12, 25));
        assertEquals(DangerLevel.HARD, DangerLevel.of(7, 12, 25));
        assertEquals(DangerLevel.HARD, DangerLevel.of(11, 12, 25));
        assertEquals(DangerLevel.FAIR, DangerLevel.of(12, 12, 25));
        assertEquals(DangerLevel.FAIR, DangerLevel.of(25, 12, 25));
        assertEquals(DangerLevel.EASY, DangerLevel.of(33, 12, 25));
        assertEquals(DangerLevel.TRIVIAL, DangerLevel.of(34, 12, 25));
        for (DangerLevel d : DangerLevel.values()) assertTrue(d.color().matches("[a-z]+"));
    }

    @Test
    void discoveryRewardScalesDownForUnderLeveledPlayers() {
        assertEquals(70, DiscoveryReward.xp(70, 1, 1), "starter zone pays the listed amount");
        assertEquals(70, DiscoveryReward.xp(70, 1, 50));
        assertEquals(0, DiscoveryReward.xp(0, 40, 40));
        assertEquals(12_000, DiscoveryReward.xp(12_000, 25, 25));
        assertEquals(12_000, DiscoveryReward.xp(12_000, 25, 60), "never more than listed");
        long early = DiscoveryReward.xp(12_000, 25, 1);
        assertEquals(Math.round(12_000.0 * Balance.xpToNext(1) / Balance.xpToNext(25)), early);
        assertTrue(early < Balance.xpToNext(1) * 2, "rushing a far zone at level 1 grants at most a level or two: " + early);
        assertTrue(DiscoveryReward.xp(5, 85, 1) >= 1, "at least 1 XP");
    }

    @Test
    void bundledDiscoveryRewardsAreAboutAQuarterLevelAtZoneEntry() {
        // regions.yml: discovery_xp per zone and its minimum level.
        long[][] zones = {{12, 9600}, {25, 45_000}, {40, 120_000}, {55, 250_000}, {70, 430_000}, {85, 670_000}};
        for (long[] z : zones) {
            double share = z[1] / (double) Balance.xpToNext((int) z[0]);
            assertTrue(share > 0.2 && share < 0.45, "level " + z[0] + " discovery is " + share + " of a level");
        }
    }
}
