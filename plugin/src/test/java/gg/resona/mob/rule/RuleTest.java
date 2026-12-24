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
}
