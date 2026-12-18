package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Planners;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rustwood site plans (docs/WORLD.md §3.3, §19) against the build rules: every rustwood site has a planner (the stag
 * statue's lives in the statues package), plans are deterministic, copper is waxed, leaves persistent, at most 20
 * ticking block entities, waystone clearings and the stag's own r 32 stay clear, and the anchors exist.
 */
class RustwoodPlansTest {

    private static final String REGION = "rustwood";
    private static final Set<String> TICKING = Set.of("CAMPFIRE", "SOUL_CAMPFIRE", "BELL", "FURNACE", "SMOKER",
            "BLAST_FURNACE", "BREWING_STAND", "HOPPER", "BEACON", "SPAWNER", "CONDUIT", "END_GATEWAY");
    /** Copper that never oxidizes. */
    private static final Set<String> RAW = Set.of("RAW_COPPER_BLOCK", "COPPER_ORE", "DEEPSLATE_COPPER_ORE");

    private static TerrainModel model;
    private static final Map<String, BlockPlan> PLANS = new LinkedHashMap<>();

    @BeforeAll
    static void plan() {
        model = new TerrainModel(WorldLayout.bundled());
        for (WorldLayout.Site s : model.layout.sites) {
            if (!s.region().equals(REGION)) continue;
            SitePlanner p = Planners.get(s.id());
            if (p == null) continue;
            BlockPlan plan = p.plan(new SiteContext(s, model, -64, 320));
            plan.connect();
            PLANS.put(s.id(), plan);
        }
    }

    @Test
    void everyRustwoodSiteHasAPlan() {
        List<String> missing = new ArrayList<>();
        for (WorldLayout.Site s : model.layout.sites) {
            if (s.region().equals(REGION) && !PLANS.containsKey(s.id())) missing.add(s.id());
        }
        assertEquals(List.of(), missing, "rustwood sites without a planner");
        for (String id : List.of("cogvale", "iron_oak", "stopped_clockwork", "rustfall", "colossus_grave", "clocara_nest", "rustwood_rift_scar")) {
            assertTrue(Planners.get(id) instanceof SitePlanner && Planners.get(id).getClass().getPackageName().endsWith(".rust"), id);
        }
    }

    @Test
    void plansAreDeterministic() {
        for (String id : List.of("cogvale", "rustfall", "clocara_nest")) {
            BlockPlan again = Planners.get(id).plan(new SiteContext(model.layout.site(id), model, -64, 320));
            again.connect();
            assertEquals(PLANS.get(id).cells(), again.cells(), id);
        }
    }

    @Test
    void materialsFollowTheBuildRules() {
        int ticking = 0;
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            if (!e.getValue().cells().isEmpty() && Planners.get(e.getKey()).getClass().getPackageName().endsWith(".statues")) continue;
            for (BlockSpec b : e.getValue().cells().values()) {
                String m = b.material();
                if (m.contains("COPPER") && !RAW.contains(m)) assertTrue(m.startsWith("WAXED_"), e.getKey() + " unwaxed " + m);
                if (m.endsWith("_LEAVES")) assertTrue(b.state().contains("persistent=true"), e.getKey() + " decaying " + m);
                if (TICKING.contains(m)) ticking++;
            }
        }
        assertTrue(ticking <= 20, "ticking block entities in rustwood: " + ticking);
    }

    @Test
    void shrinesKeepTheirClearings() {
        Ground g = new Ground(model);
        Map<String, String> siteOf = Map.of("rustwood_gate", "cogvale", "rustwood_cog_hollow", "stopped_clockwork");
        for (WorldLayout.Waystone w : model.layout.waystones) {
            if (!w.region().equals(REGION)) continue;
            BlockPlan plan = PLANS.get(siteOf.get(w.id()));
            assertNotNull(plan, w.id());
            for (long k : plan.cells().keySet()) {
                int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
                double d = Math.hypot(x + 0.5 - (Math.floor(w.x()) + 0.5), z + 0.5 - (Math.floor(w.z()) + 0.5));
                if (d > 9.5) continue;
                BlockSpec b = plan.cells().get(k);
                String m = b.material();
                boolean step = y == g.top(x, z) + 1 && (m.endsWith("_STAIRS") || m.endsWith("_SLAB"));
                assertFalse(y > g.top(x, z) && !b.isAir() && !step, w.id() + " clearing has " + m + " at " + x + "," + y + "," + z);
            }
        }
    }

    @Test
    void theStagKeepsItsCliff() {
        WorldLayout.Site stag = model.layout.site("stag_rock");
        assertNotNull(stag);
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            if (e.getKey().equals("stag_rock")) continue;
            for (long k : e.getValue().cells().keySet()) {
                int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
                assertTrue(Math.hypot(x + 0.5 - stag.x(), z + 0.5 - stag.z()) > 32, e.getKey() + " builds inside the stag's clearing at " + x + "," + z);
            }
        }
    }

    @Test
    void anchorsExist() {
        Map<String, List<String>> want = Map.of(
                "cogvale", List.of("dorka", "smith", "trainer", "sawyer", "square", "gate_south", "gate_north", "view"),
                "stopped_clockwork", List.of("pippin", "view"),
                "clocara_nest", List.of("boss", "entry", "view"),
                "iron_oak", List.of("view"),
                "rustfall", List.of("view"),
                "colossus_grave", List.of("view"),
                "rustwood_rift_scar", List.of("view"));
        for (Map.Entry<String, List<String>> e : want.entrySet()) {
            for (String a : e.getValue()) assertTrue(PLANS.get(e.getKey()).anchors().containsKey(a), e.getKey() + " anchor " + a);
        }
    }

    @Test
    void bridgesCarryTheNorthRoad() {
        BlockPlan p = PLANS.get("rustfall");
        // the tarn causeway and the covered outlet bridge put a deck over the water
        Ground g = new Ground(model);
        int[][] probes = {{-893, -885}, {-901, -964}};
        for (int[] q : probes) {
            boolean deck = false;
            for (int dx = -2; dx <= 2 && !deck; dx++) {
                for (int y = g.top(q[0] + dx, q[1]); y < g.top(q[0] + dx, q[1]) + 20; y++) {
                    BlockSpec b = p.cells().get(BlockPlan.key(q[0] + dx, y, q[1]));
                    if (b != null && b.material().contains("DARK_OAK")) { deck = true; break; }
                }
            }
            assertTrue(deck, "no deck near " + q[0] + "," + q[1]);
        }
    }
}
