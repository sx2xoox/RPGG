package gg.resona.mob.rule;

import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuleTest {

    @Test
    void discAndRingHitWhatIsDrawn() {
        assertTrue(Blows.inside(null, 0, 0, 3, 0, 3.2, 0));
        assertFalse(Blows.inside(null, 0, 0, 3, 0, 3.4, 0));
        assertFalse(Blows.inside(null, 0, 0, 6, 2, 1.9, 0));
        assertTrue(Blows.inside(null, 0, 0, 6, 2, 2.1, 0));
    }

    @Test
    void laneRunsForwardOnly() {
        Vector z = new Vector(0, 0, 1);
        assertTrue(Blows.inside(z, 0, 0, 10, 1, 1.2, 5));
        assertFalse(Blows.inside(z, 0, 0, 10, 1, 1.4, 5));
        assertFalse(Blows.inside(z, 0, 0, 10, 1, 0, -0.5));
        assertFalse(Blows.inside(z, 0, 0, 10, 1, 0, 10.5));
    }

    @Test
    void clocaraQuickensAsHerSpringUnwinds() {
        assertEquals(1, ClocaraRule.tempoAt(0), 1e-9);
        assertTrue(ClocaraRule.tempoAt(200) < ClocaraRule.tempoAt(100));
        assertEquals(0.62, ClocaraRule.tempoAt(100000), 1e-9);
    }

    @Test
    void orvinFeelsOnlyTheLastSteps() {
        List<Location> path = new ArrayList<>();
        for (int i = 0; i < 5; i++) path.add(new Location(null, i, 0, 0));
        for (int i = 0; i < 5; i++) path.add(new Location(null, 4, 0, 0));
        assertEquals(0, OrvinRule.walked(path, 4), 1e-9);
        assertEquals(4, OrvinRule.walked(path, 100), 1e-9);
    }

    private static Location at(double x, double z) {
        return new Location(null, x, 0, z);
    }

    @Test
    void furrowsCrossOnlyWhereBothReach() {
        BadgerRule.Furrow a = new BadgerRule.Furrow(at(0, 0), new Vector(0, 0, 1), 10, List.of());
        BadgerRule.Furrow b = new BadgerRule.Furrow(at(-5, 4), new Vector(1, 0, 0), 10, List.of());
        Location c = BadgerRule.Furrow.cross(a, b);
        assertNotNull(c);
        assertEquals(0, c.getX(), 1e-9);
        assertEquals(4, c.getZ(), 1e-9);
        assertNull(BadgerRule.Furrow.cross(a, new BadgerRule.Furrow(at(-5, 4), new Vector(1, 0, 0), 4, List.of())), "stops short");
        assertNull(BadgerRule.Furrow.cross(a, a), "side by side");
        assertEquals(2, a.off(at(2, 5)), 1e-9);
        assertEquals(3, a.off(at(0, 13)), 1e-9);
    }

    @Test
    void everySideOfNailbackHasItsOwnBundle() {
        assertEquals(4, java.util.stream.Stream.of(45.0, 135.0, -45.0, -135.0).map(NailbackRule::bundle).distinct().count());
    }

    @Test
    void theRealShadowIsAwayFromTheLight() {
        Vector east = new Vector(1, 0, 0);
        assertEquals(1, ShadowRule.real(ShadowRule.LIGHT, east.clone().multiply(-1)));
        assertEquals(-1, ShadowRule.real(ShadowRule.LIGHT, east));
    }

    @Test
    void theOwlTurnsToTheLoudestOnly() {
        java.util.UUID a = new java.util.UUID(0, 1), b = new java.util.UUID(0, 2);
        assertEquals(b, OwlRule.loudest(java.util.Map.of(a, 1.0, b, 2.0)));
        assertNull(OwlRule.loudest(java.util.Map.of(a, 0.4)));
        assertNull(OwlRule.loudest(java.util.Map.of()));
    }

    @Test
    void coldEmbersPoolsAreTheOnesInItsDen() throws Exception {
        java.lang.reflect.Field f = Class.forName("gg.resona.zone.build.lair.CinderDen").getDeclaredField("POOLS");
        f.setAccessible(true);
        assertArrayEquals((double[][]) f.get(null), EmberRule.POOLS);
    }

    @Test
    void theSpireCoversWhoeverIsBehindIt() {
        assertTrue(CloudRule.covered(at(0, 0), at(0, 5), at(0, 9), 1));
        assertFalse(CloudRule.covered(at(0, 0), at(0, 5), at(0, 3), 1));
        assertFalse(CloudRule.covered(at(0, 0), at(3, 5), at(0, 9), 1));
    }

    @Test
    void isoldeNeverWritesOneLineThreeTimes() {
        List<String> lines = List.of("ice", "ice");
        for (int i = 0; i < DuelRule.SPELLS.size(); i++) assertNotEquals("ice", DuelRule.next(lines, i));
        assertEquals("fire", DuelRule.next(List.of("fire"), 0));
    }
}
