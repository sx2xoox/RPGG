package gg.resona.zone.build;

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
 * Whispering Fields site plans (docs/WORLD.md §3.2, §18) against the build rules: every fields site has a planner that
 * plans deterministically, copper is waxed, leaves are persistent, the region stays under 20 ticking block entities,
 * the shrines keep their clearings and the anchors NPCs, bosses and the client harness use exist.
 */
class FieldsPlansTest {

    private static final String REGION = "whispering_fields";
    private static final Set<String> TICKING = Set.of("CAMPFIRE", "SOUL_CAMPFIRE", "BELL", "FURNACE", "SMOKER",
            "BLAST_FURNACE", "BREWING_STAND", "HOPPER", "BEACON", "SPAWNER", "CONDUIT", "END_GATEWAY");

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
    void everyFieldsSiteHasAPlan() {
        List<String> missing = new ArrayList<>();
        for (WorldLayout.Site s : model.layout.sites) {
            if (s.region().equals(REGION) && !PLANS.containsKey(s.id())) missing.add(s.id());
        }
        assertEquals(List.of(), missing, "fields sites without a planner");
        assertTrue(PLANS.size() >= 10);
    }

    @Test
    void plansAreDeterministic() {
        for (String id : List.of("singing_stones", "scarecrow_hill", "toll_ridge_overlook", "fields_pilgrim_arch")) {
            BlockPlan again = Planners.get(id).plan(new SiteContext(model.layout.site(id), model, -64, 320));
            again.connect();
            assertEquals(PLANS.get(id).cells(), again.cells(), id);
        }
    }

    @Test
    void materialsFollowTheBuildRules() {
        int ticking = 0;
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            for (BlockSpec b : e.getValue().cells().values()) {
                String m = b.material();
                if (m.contains("COPPER") && !m.endsWith("_ORE")) assertTrue(m.startsWith("WAXED_"), e.getKey() + " unwaxed " + m);
                if (m.endsWith("_LEAVES")) assertTrue(b.state().contains("persistent=true"), e.getKey() + " decaying " + m);
                if (TICKING.contains(m)) ticking++;
            }
        }
        assertTrue(ticking <= 20, "ticking block entities in the fields: " + ticking);
    }

    @Test
    void shrinesKeepTheirClearings() {
        Ground g = new Ground(model);
        Map<String, String> siteOf = Map.of("fields_wayside", "reedpipe_village", "fields_old_mill", "old_mill_race");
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
                boolean step = y == g.top(x, z) + 1 && (m.endsWith("_STAIRS") || m.endsWith("_SLAB"));   // path steps
                assertFalse(y > g.top(x, z) && !b.isAir() && !step, w.id() + " clearing has " + b.material() + " at " + x + "," + y + "," + z);
            }
        }
    }

    @Test
    void anchorsExist() {
        Map<String, List<String>> want = Map.of(
                "reedpipe_village", List.of("chief", "merchant", "baker", "trainer", "green", "miller", "gate_south", "gate_north"),
                "ram_knoll", List.of("view"),
                "brans_quarry", List.of("boss", "entry", "view"),
                "toll_ridge_overlook", List.of("view"));
        for (Map.Entry<String, List<String>> e : want.entrySet()) {
            for (String a : e.getValue()) {
                assertTrue(PLANS.get(e.getKey()).anchors().containsKey(a), e.getKey() + " anchor " + a);
            }
        }
    }
}
