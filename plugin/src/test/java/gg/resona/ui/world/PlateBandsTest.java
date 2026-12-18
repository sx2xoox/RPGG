package gg.resona.ui.world;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlateBandsTest {

    static PlateBands.Seen2d plate(String id, double az, double el, double halfW, double halfH, double rank, boolean shown) {
        return new PlateBands.Seen2d(id, az, el, halfW, halfH, rank, shown);
    }

    @Test
    void bandsKeepTheirBandInsideTheHysteresis() {
        double[] edges = {0, 4, 8, 16};
        assertEquals(0, PlateBands.band(3.9, edges, -1, 0.5));
        assertEquals(1, PlateBands.band(4.2, edges, -1, 0.5));
        assertEquals(0, PlateBands.band(4.2, edges, 0, 0.5));
        assertEquals(1, PlateBands.band(3.7, edges, 1, 0.5));
        assertEquals(2, PlateBands.band(16.3, edges, 2, 0.5));
        assertEquals(-1, PlateBands.band(16.6, edges, 2, 0.5));
    }

    @Test
    void theFartherOfTwoOverlappingPlatesIsHidden() {
        // lu at 3 blocks in front of mira at 15 (critic1/g2c/11): same direction, rectangles overlap
        Set<String> c = PlateBands.covered(List.of(
                plate("mira", 0.02, 0.05, 0.05, 0.02, 15, true),
                plate("lu", 0.0, 0.04, 0.12, 0.05, 3, true)));
        assertEquals(Set.of("mira"), c);
    }

    @Test
    void separatedPlatesStayVisible() {
        Set<String> c = PlateBands.covered(List.of(
                plate("a", 0.0, 0.0, 0.05, 0.02, 5, true),
                plate("b", 0.2, 0.0, 0.05, 0.02, 6, true)));
        assertTrue(c.isEmpty());
    }

    @Test
    void aHiddenPlateNeedsAClearGapBeforeItReturns() {
        // edges 0.004 apart: a shown plate stays shown, a hidden one stays hidden (no flicker on the edge)
        double az = 0.05 + 0.05 + 0.004;
        assertTrue(PlateBands.covered(List.of(plate("near", 0, 0, 0.05, 0.02, 3, true),
                plate("far", az, 0, 0.05, 0.02, 9, true))).isEmpty());
        assertEquals(Set.of("far"), PlateBands.covered(List.of(plate("near", 0, 0, 0.05, 0.02, 3, true),
                plate("far", az, 0, 0.05, 0.02, 9, false))));
        double clear = 0.05 + 0.05 + PlateBands.CLEAR_GAP + 0.001;
        assertTrue(PlateBands.covered(List.of(plate("near", 0, 0, 0.05, 0.02, 3, true),
                plate("far", clear, 0, 0.05, 0.02, 9, false))).isEmpty());
    }

    @Test
    void aHiddenPlateDoesNotHideOthers() {
        // b is covered by a; c overlaps only b, so c stays
        Set<String> c = PlateBands.covered(List.of(
                plate("a", 0.0, 0, 0.05, 0.02, 2, true),
                plate("b", 0.08, 0, 0.05, 0.02, 4, true),
                plate("c", 0.16, 0, 0.05, 0.02, 6, true)));
        assertEquals(Set.of("b"), c);
    }

    @Test
    void weightRanksNpcPlatesAheadOfNearerObjects() {
        // a training dummy plate at 8 blocks (weight 1) against the trainer at 12 (weight 2): 8 > 6, the dummy hides;
        // the same dummy at 3 blocks (3 < 6) is the one kept
        Set<String> far = PlateBands.covered(List.of(plate("ivan", 0, 0.05, 0.07, 0.03, 12 / 2.0, true),
                plate("dummy", 0.1, 0.07, 0.15, 0.04, 8, true)));
        assertEquals(Set.of("dummy"), far);
        Set<String> near = PlateBands.covered(List.of(plate("ivan", 0, 0.05, 0.07, 0.03, 12 / 2.0, true),
                plate("dummy", 0.05, 0.2, 0.2, 0.2, 3, true)));
        assertEquals(Set.of("ivan"), near);
    }

    @Test
    void azimuthWrapsAround() {
        Set<String> c = PlateBands.covered(List.of(plate("a", Math.PI - 0.01, 0, 0.05, 0.02, 3, true),
                plate("b", -Math.PI + 0.01, 0, 0.05, 0.02, 5, true)));
        assertEquals(Set.of("b"), c);
    }
}
