package gg.resona.zone.build.dunes;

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
 * Glass Dunes site plans (docs/WORLD.md §3.4, §20) against the build rules: every dunes site has a planner (the
 * scorpion statue's lives in the statues package; the glass lake's only lays the spur to the statue yard), plans are deterministic, copper is
 * waxed, leaves persistent, at most 20 ticking block entities, the oasis shrine clearing and the scorpion's r 32 stay
 * clear, the well is dry, and the anchors exist.
 */
class DunesPlansTest {

    private static final String REGION = "glass_dunes";
    private static final Set<String> TERRAIN_ONLY = Set.of();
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

    private static boolean ours(String id) {
        return Planners.get(id).getClass().getPackageName().endsWith(".dunes");
    }

    @Test
    void everyDunesSiteHasAPlan() {
        List<String> missing = new ArrayList<>();
        for (WorldLayout.Site s : model.layout.sites) {
            if (s.region().equals(REGION) && !TERRAIN_ONLY.contains(s.id()) && !PLANS.containsKey(s.id())) missing.add(s.id());
        }
        assertEquals(List.of(), missing, "dunes sites without a planner");
        for (String id : List.of("oasis_caravanserai", "consortium_well", "prism_spires", "buried_caravan",
                "shattered_mirror_palace", "dunes_rift_scar", "sand_rim_overlook", "glass_lake")) {
            assertNotNull(Planners.get(id), id);
            assertTrue(ours(id), id);
        }
    }

    @Test
    void plansAreDeterministic() {
        for (String id : List.of("oasis_caravanserai", "prism_spires", "shattered_mirror_palace")) {
            BlockPlan again = Planners.get(id).plan(new SiteContext(model.layout.site(id), model, -64, 320));
            again.connect();
            assertEquals(PLANS.get(id).cells(), again.cells(), id);
        }
    }

    @Test
    void materialsFollowTheBuildRules() {
        int ticking = 0;
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            if (!ours(e.getKey())) continue;
            for (BlockSpec b : e.getValue().cells().values()) {
                String m = b.material();
                if (m.contains("COPPER")) assertTrue(m.startsWith("WAXED_"), e.getKey() + " unwaxed " + m);
                if (m.endsWith("_LEAVES")) assertTrue(b.state().contains("persistent=true"), e.getKey() + " decaying " + m);
                assertFalse(m.equals("CHAIN"), e.getKey() + " uses the old chain id");
                if (TICKING.contains(m)) ticking++;
            }
        }
        assertTrue(ticking <= 20, "ticking block entities in the dunes: " + ticking);
    }

    @Test
    void theOasisShrineKeepsItsClearing() {
        Ground g = new Ground(model);
        WorldLayout.Waystone w = model.layout.waystones.stream().filter(s -> s.id().equals("dunes_oasis")).findFirst().orElseThrow();
        BlockPlan plan = PLANS.get("oasis_caravanserai");
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            double d = Math.hypot(x + 0.5 - (Math.floor(w.x()) + 0.5), z + 0.5 - (Math.floor(w.z()) + 0.5));
            if (d > 9.5) continue;
            BlockSpec b = plan.cells().get(k);
            String m = b.material();
            boolean step = y == g.top(x, z) + 1 && (m.endsWith("_STAIRS") || m.endsWith("_SLAB") || m.endsWith("_CARPET"));
            assertFalse(y > g.top(x, z) && !b.isAir() && !step, "dunes_oasis clearing has " + m + " at " + x + "," + y + "," + z);
        }
    }

    @Test
    void theScorpionKeepsItsYard() {
        WorldLayout.Site scorpion = model.layout.site("sundial_scorpion");
        assertNotNull(scorpion);
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            if (!ours(e.getKey())) continue;
            for (long k : e.getValue().cells().keySet()) {
                int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
                assertTrue(Math.hypot(x + 0.5 - scorpion.x(), z + 0.5 - scorpion.z()) > 32,
                        e.getKey() + " builds inside the scorpion's clearing at " + x + "," + z);
            }
        }
    }

    @Test
    void theConsortiumWellIsDryAndHidesTheLedger() {
        BlockPlan p = PLANS.get("consortium_well");
        boolean chest = false;
        WorldLayout.Site well = model.layout.site("consortium_well");
        for (Map.Entry<Long, BlockSpec> e : p.cells().entrySet()) {
            // the plan also carries the region's open-country scenes, pools among them
            if (Math.hypot(BlockPlan.keyX(e.getKey()) - well.x(), BlockPlan.keyZ(e.getKey()) - well.z()) > well.radius() + 8) continue;
            BlockSpec b = e.getValue();
            assertFalse(b.material().equals("WATER"), "the consortium well is a dry well");
            chest |= b.material().equals("CHEST");
        }
        assertTrue(chest, "the ledger chest is buried in the well");
    }

    @Test
    void anchorsExist() {
        Map<String, List<String>> want = Map.of(
                "oasis_caravanserai", List.of("caravanserai.gate", "caravanserai.court", "innkeeper", "quartermaster",
                        "warehouse.clerk", "trainer", "training_yard", "camel_pen", "pier", "gate_north"),
                "consortium_well", List.of("well_keeper", "view"),
                "prism_spires", List.of("view"),
                "buried_caravan", List.of("view", "cache"),
                "shattered_mirror_palace", List.of("boss", "entry", "view"),
                "dunes_rift_scar", List.of("view"),
                "sand_rim_overlook", List.of("view"),
                "glass_lake", List.of("spur"));
        for (Map.Entry<String, List<String>> e : want.entrySet()) {
            for (String a : e.getValue()) assertTrue(PLANS.get(e.getKey()).anchors().containsKey(a), e.getKey() + " anchor " + a);
        }
    }

    @Test
    void thePalaceBossStandsOnTheCourtFloor() {
        BlockPlan p = PLANS.get("shattered_mirror_palace");
        BlockPlan.Anchor boss = p.anchors().get("boss");
        BlockSpec floor = p.cells().get(BlockPlan.key((int) Math.floor(boss.x()), (int) Math.floor(boss.y()) - 1, (int) Math.floor(boss.z())));
        assertNotNull(floor, "court floor under the boss");
        assertFalse(floor.isAir(), "court floor under the boss");
        for (int dy = 0; dy < 3; dy++) {
            BlockSpec b = p.cells().get(BlockPlan.key((int) Math.floor(boss.x()), (int) Math.floor(boss.y()) + dy, (int) Math.floor(boss.z())));
            assertTrue(b == null || b.isAir(), "headroom above the boss");
        }
    }
}
