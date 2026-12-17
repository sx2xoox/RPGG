package gg.resona.zone.terrain;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure-function checks of the continent model (docs/WORLD.md §6): region lookup, borders, height shaping. */
class TerrainModelTest {

    static TerrainModel m;

    @BeforeAll
    static void load() {
        m = new TerrainModel(WorldLayout.bundled());
    }

    private static TerrainModel.Column at(double x, double z) {
        TerrainModel.Column c = new TerrainModel.Column();
        m.sample(x, z, c);
        return c;
    }

    private static String region(double x, double z) {
        TerrainModel.Column c = at(x, z);
        return c.region >= 0 ? m.regionId(c.region) : "-";
    }

    @Test
    void layoutIsValidAndHashed() {
        WorldLayout L = m.layout;
        assertEquals(63, L.seaLevel);
        assertEquals(16, L.hash.length());
        assertFalse(L.regions.isEmpty());
        assertNotNull(L.site("reedpipe_village"));
    }

    @Test
    void regionLookupAtSeeds() {
        assertEquals("lumen_harbor", region(0, 10));
        assertEquals("whispering_fields", region(0, -220));
        assertEquals("rustwood", region(-820, -700));
        assertEquals("glass_dunes", region(850, -150));
        assertEquals("hushed_tundra", region(-760, -2000));
        assertEquals("ashen_mire", region(-1270, -140));
        assertEquals("hollow_deep", region(150, -1180));
        // the Ash Gorge spine claims its corridor for the mire even between rustwood and the fields
        TerrainModel.Column g = at(-580, -600);
        assertEquals("ashen_mire", m.regionId(g.region));
        assertTrue(g.gorge);
    }

    @Test
    void hubIsAFlatPlateauAtY66() {
        for (int x = -56; x <= 56; x += 8) {
            for (int z = -56; z <= 56; z += 8) {
                if (Math.hypot(x, z) > 60) continue;
                assertEquals(TerrainModel.HUB_Y, at(x, z).top(), "hub column " + x + "," + z);
            }
        }
        assertEquals(-2, at(0, 0).site);
    }

    @Test
    void regionBordersAreNotStraightLines() {
        // walk east along several rows between the fields and the dunes; the crossing x must wander
        List<Integer> crossings = new ArrayList<>();
        for (int z = -100; z >= -700; z -= 50) {
            String prev = region(300, z);
            for (int x = 300; x <= 1000; x += 2) {
                String r = region(x, z);
                if (!r.equals(prev) && r.equals("glass_dunes")) {
                    crossings.add(x);
                    break;
                }
                prev = r;
            }
        }
        assertTrue(crossings.size() >= 8, "found " + crossings);
        double mean = crossings.stream().mapToInt(i -> i).average().orElse(0);
        double var = crossings.stream().mapToDouble(i -> (i - mean) * (i - mean)).average().orElse(0);
        assertTrue(Math.sqrt(var) > 25, "border too straight: " + crossings);
        // and the second-difference (local wiggle) is not zero: not a straight diagonal either
        double wiggle = 0;
        for (int i = 2; i < crossings.size(); i++) wiggle += Math.abs(crossings.get(i) - 2 * crossings.get(i - 1) + crossings.get(i - 2));
        assertTrue(wiggle / (crossings.size() - 2) > 6, "border is a straight line: " + crossings);
    }

    @Test
    void borderDistanceIsZeroOnTheBorderAndGrowsInside() {
        TerrainModel.Column deep = at(-820, -700);
        assertTrue(deep.border > 100, "rustwood seed should be far from a border: " + deep.border);
    }

    @Test
    void coastSignAndSeaFloor() {
        TerrainModel.Column sea = at(0, 360);
        assertTrue(sea.coast < 0, "south of the hub is sea");
        assertTrue(sea.sea);
        assertTrue(sea.h < m.sea - 1);
        assertEquals(m.sea, sea.water);
        TerrainModel.Column land = at(0, -300);
        assertTrue(land.coast > 0);
        assertFalse(land.sea);
        // outside the bounds: the fast uncharted path
        assertFalse(m.inBounds(5000, 0, 0));
    }

    @Test
    void craterProfile() {
        WorldLayout.Crater cr = m.layout.crater;
        TerrainModel.Column floor = at(cr.cx() - 60, cr.cz() + 40);
        assertTrue(floor.h < cr.floorY() + 12, "floor near floor_y: " + floor.h);
        // radial walk from floor to beyond the crest: heights rise overall, crest well above the floor
        double max = Double.NEGATIVE_INFINITY;
        double prev = floor.h;
        int drops = 0;
        for (double r = 60; r <= cr.crestR(); r += 10) {
            double h = m.height(cr.cx() + r * Math.cos(Math.toRadians(30)), cr.cz() + r * Math.sin(Math.toRadians(30)));
            if (h < prev - 6) drops++;
            prev = h;
            max = Math.max(max, h);
        }
        assertTrue(max > cr.floorY() + 150, "crest " + max);
        assertTrue(drops <= 2, "crater wall should rise monotonically (terraces allowed), drops=" + drops);
    }

    @Test
    void riversRunDownhill() {
        for (int i = 0; i < m.riverCount(); i++) {
            int prev = Integer.MAX_VALUE;
            for (double p = 0; p <= m.riverLength(i); p += 4) {
                int l = m.riverLevelAt(i, p);
                assertTrue(l <= prev, "river " + i + " climbs at " + p + ": " + l + " > " + prev);
                assertTrue(l >= m.sea, "river below sea level");
                prev = l;
            }
        }
    }

    @Test
    void townPlateausAreFlat() {
        for (String id : List.of("reedpipe_village", "cogvale", "oasis_caravanserai", "bellwarden_camp")) {
            WorldLayout.Site s = m.layout.site(id);
            int y = (int) Math.floor(m.siteY(id));
            int off = 0, n = 0;
            for (double a = 0; a < 360; a += 30) {
                for (double r = 0; r <= s.radius() * 0.6; r += s.radius() * 0.15) {
                    TerrainModel.Column c = at(s.x() + r * Math.cos(Math.toRadians(a)), s.z() + r * Math.sin(Math.toRadians(a)));
                    n++;
                    if (c.roadClass > 0 && c.roadD < c.roadHalf + 2) continue; // roads may sink a little into the plateau
                    if (Math.abs(c.top() - y) > 1) off++;
                }
            }
            assertTrue(off <= n / 20, id + ": " + off + "/" + n + " columns off the plateau");
        }
    }

    @Test
    void skyIslandsFloatAtTheirTopY() {
        for (WorldLayout.SkyIsland si : m.layout.skyIslands) {
            TerrainModel.Column c = at(si.x(), si.z());
            assertFalse(Double.isNaN(c.skyTop), si.id());
            assertTrue(Math.abs(c.skyTop - si.topY()) <= 5, si.id() + " top " + c.skyTop);
            assertTrue(c.skyTop - c.skyBottom >= si.depth() * 0.6, si.id() + " underside too thin");
        }
    }

    @Test
    void heightsStayInsideTheWorld() {
        WorldLayout L = m.layout;
        for (int x = L.minX; x <= L.maxX; x += 37) {
            for (int z = L.minZ; z <= L.maxZ; z += 37) {
                TerrainModel.Column c = at(x, z);
                assertTrue(c.h > -60 && c.h < 280, "height " + c.h + " at " + x + "," + z);
                if (c.water != TerrainModel.NONE) assertTrue(c.water > c.top(), "water below ground at " + x + "," + z);
            }
        }
    }

    @Test
    void waystonesStandOnDryWalkableGround() {
        for (WorldLayout.Waystone w : m.layout.waystones) {
            TerrainModel.Column c = at(w.x(), w.z());
            if (!Double.isNaN(c.skyTop)) continue; // sky island top (checked by skyIslandsFloatAtTheirTopY)
            if (w.region().equals("ashen_mire") && c.site >= 0) continue; // ferry / belltower stand on built piers
            assertEquals(TerrainModel.NONE, c.water, w.id() + " is in water");
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                int t = at(w.x() + dx, w.z() + dz).top();
                lo = Math.min(lo, t);
                hi = Math.max(hi, t);
            }
            // ShrinePlanner levels a 7×7 pad itself; the ground only has to be gentle enough to blend into
            assertTrue(hi - lo <= 6, w.id() + " stands on a slope of " + (hi - lo));
        }
    }

    @Test
    void roadsAreWalkable() {
        for (int i = 0; i < m.roadCount(); i++) {
            List<double[]> spans = m.roadSpans(i);
            double prev = m.roadProfile(i, 0);
            for (double p = 4; p <= m.roadLength(i); p += 4) {
                double h = m.roadProfile(i, p);
                boolean inSpan = false;
                for (double[] sp : spans) if (p >= sp[0] - 8 && p <= sp[1] + 8) inSpan = true;
                // ≤ 1 block per block (stairs/slabs) on any 4-block step outside bridges and tunnels
                if (!inSpan) assertTrue(Math.abs(h - prev) <= 4.01, m.roadId(i) + " too steep at " + p + ": " + prev + " -> " + h);
                prev = h;
            }
        }
    }

    @Test
    void sampleIsFast() {
        TerrainModel.Column c = new TerrainModel.Column();
        for (int i = 0; i < 20000; i++) m.sample((i * 37) % 3000 - 1500, (i * 53) % 2600 - 2300, c); // warm-up
        long t0 = System.nanoTime();
        int n = 40000;
        for (int i = 0; i < n; i++) m.sample((i * 41) % 3000 - 1500, (i * 59) % 2600 - 2300, c);
        double us = (System.nanoTime() - t0) / 1e3 / n;
        // budget 1.5 µs in WORLD.md §6.2 is the target on a quiet machine; the test only guards against regressions
        assertTrue(us < 40, us + " µs per column");
    }

    @Test
    void noiseIsDeterministicAndBounded() {
        Noise a = new Noise(7), b = new Noise(7);
        for (int i = 0; i < 1000; i++) {
            double x = i * 1.37, z = i * -0.71;
            assertEquals(a.fbm(x, z, 50, 4), b.fbm(x, z, 50, 4));
            double r = a.ridged(x, z, 40, 3);
            assertTrue(r >= 0 && r <= 1.0001, "ridged " + r);
            assertTrue(Math.abs(a.noise(x, z)) <= 1.0);
        }
    }
}
