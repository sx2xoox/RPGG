package gg.resona.zone;

import gg.resona.zone.build.Planners;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.HubPlanner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lumen Harbor's site plans (docs/WORLD.md §3.1): the Listening Pilgrim statue and the hub outskirts. */
class HubSitesTest {

    private static TerrainModel model;

    @BeforeAll
    static void load() {
        model = new TerrainModel(WorldLayout.bundled());
    }

    private static BlockPlan plan(String site) {
        SitePlanner p = Planners.get(site);
        assertNotNull(p, "planner " + site);
        WorldLayout.Site s = model.layout.site(site);
        assertNotNull(s, "layout site " + site);
        BlockPlan plan = p.plan(new SiteContext(s, model, -64, 320));
        plan.connect();
        return plan;
    }

    @Test
    void pilgrimIsValidDeterministicAndReadsFromAfar() {
        BlockPlan a = plan("listening_pilgrim");
        BuildPlanTest.assertValid(a, "listening_pilgrim");
        assertEquals(a.cells(), plan("listening_pilgrim").cells());
        int sea = model.layout.seaLevel;
        int top = Integer.MIN_VALUE, lanterns = 0, lights = 0, white = 0, copper = 0;
        for (Map.Entry<Long, BlockSpec> e : a.cells().entrySet()) {
            String m = e.getValue().material();
            if (m.equals("AIR")) continue;
            int y = BlockPlan.keyY(e.getKey());
            if (!m.equals("LIGHT")) top = Math.max(top, y);
            if (m.equals("SEA_LANTERN")) lanterns++;
            if (m.equals("LIGHT")) lights++;
            if (m.contains("CALCITE") || m.contains("QUARTZ")) white++;
            if (m.contains("COPPER")) copper++;
        }
        // a colossus on the stack: its glowing shard is the highest point, 40+ blocks over the sea
        assertTrue(top >= sea + 40, "statue top " + top);
        assertTrue(lanterns >= 4, "the shard glows: " + lanterns);
        assertTrue(lights >= 4, "hidden night lights: " + lights);
        // white figure with a verdigris trim, not a copper figure
        assertTrue(white > 6 * copper && copper > 40, "white " + white + " copper " + copper);
    }

    @Test
    void outskirtsNeverTouchTheHubTown() {
        BlockPlan o = plan("lumen_outskirts");
        BuildPlanTest.assertValid(o, "lumen_outskirts");
        assertEquals(o.cells(), plan("lumen_outskirts").cells());
        for (long k : o.cells().keySet()) {
            double d = Math.hypot(BlockPlan.keyX(k) + 0.5, BlockPlan.keyZ(k) + 0.5);
            assertTrue(d > HubPlanner.RADIUS, "outskirts block inside the hub at r " + d);
            double ds = Math.hypot(BlockPlan.keyX(k) + 0.5 + 120, BlockPlan.keyZ(k) + 0.5 - 128);
            assertTrue(ds > 32, "outskirts block on the pilgrim's statue site at r " + ds);
        }
        // the outer harbour: a red light on the west pier head, a green one on the east, three huts with smokers
        long red = 0, green = 0, smokers = 0;
        for (var e : o.cells().entrySet()) {
            String m = e.getValue().material();
            int x = BlockPlan.keyX(e.getKey());
            if (m.equals("RED_STAINED_GLASS") && x < 0) red++;
            if (m.equals("LIME_STAINED_GLASS") && x > 0) green++;
            if (m.equals("SMOKER")) smokers++;
        }
        assertTrue(red >= 4 && green >= 4, "pier lights red " + red + " green " + green);
        assertEquals(3, smokers, "fishermen's huts");
    }
}
