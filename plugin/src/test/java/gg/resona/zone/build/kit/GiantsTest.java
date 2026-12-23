package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GiantsTest {
    private static final TerrainModel MODEL = new TerrainModel(WorldLayout.bundled());

    private static List<int[]> build(BlockPlan plan, String site, String region, Waysides.Style st) {
        SiteContext ctx = new SiteContext(MODEL.layout.site(site), MODEL, -64, 320);
        return Giants.build(plan, ctx, region, st, ctx.seed);
    }

    /** Great shapes stand in every region's own set, and never on a road, a site or a hidden place. */
    @Test
    void giantsKeepOffRoadsSitesAndHiddenPlaces() {
        BlockPlan plan = new BlockPlan();
        List<int[]> l = build(plan, "fields_pilgrim_arch", "whispering_fields", Waysides.FIELDS);
        Set<Integer> kinds = new HashSet<>();
        for (int[] d : l) if (d[2] < 200) kinds.add(d[2]);
        assertEquals(5, kinds.size(), "kinds of giant in the fields");
        Ground g = new Ground(MODEL);
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
            assertTrue(!g.col(x, z).onRoad() || BlockPlan.keyY(k) > g.top(x, z) + 4, "block on the road at " + x + ", " + z);
            for (int[] h : Waysides.HIDDEN) assertTrue(Math.hypot(h[0] - x, h[1] - z) > 8, "block on a hidden place at " + x + ", " + z);
            for (WorldLayout.Site s : MODEL.layout.sites) {
                assertTrue(Math.hypot(s.x() - x, s.z() - z) > s.radius(), "block inside " + s.id() + " at " + x + ", " + z);
            }
        }
    }

    /** A plan is rebuilt after a restart and compared block by block, so it must come out the same every time. */
    @Test
    void plansAreRepeatable() {
        BlockPlan a = new BlockPlan(), b = new BlockPlan();
        assertTrue(build(a, "deep_rift_scar", "hollow_deep", null).size() >= 6);
        build(b, "deep_rift_scar", "hollow_deep", null);
        assertEquals(a.cells(), b.cells());
    }
}
