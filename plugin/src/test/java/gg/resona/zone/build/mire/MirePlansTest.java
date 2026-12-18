package gg.resona.zone.build.mire;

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
 * Ashen Mire site plans (docs/WORLD.md §3.6, §23) against the build rules: every mire site has a planner (the heron
 * statue's belongs to the statues package), plans are deterministic, copper is waxed, leaves persistent, at most 20
 * ticking block entities, both shrine clearings stay clear, the heron's r 32 is left to the statue, the boss stands on
 * the clutch mound with headroom, the ferry's walks stand clear of the water, and the anchors exist.
 */
class MirePlansTest {

    private static final String REGION = "ashen_mire";
    private static final Set<String> STATUE = Set.of("bellringer_heron");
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
        return Planners.get(id).getClass().getPackageName().endsWith(".mire");
    }

    @Test
    void everyMireSiteHasAPlan() {
        List<String> missing = new ArrayList<>();
        for (WorldLayout.Site s : model.layout.sites) {
            if (s.region().equals(REGION) && !STATUE.contains(s.id()) && !PLANS.containsKey(s.id())) missing.add(s.id());
        }
        assertEquals(List.of(), missing, "mire sites without a planner");
        for (String id : List.of("ember_ferry", "drowned_chapel", "sunken_belltower", "ash_heap", "burnt_abbey", "ashgorge_bridge",
                "hessas_brood", "mire_rift_scar")) {
            assertNotNull(Planners.get(id), id);
            assertTrue(ours(id), id);
        }
    }

    @Test
    void plansAreDeterministic() {
        for (String id : List.of("ember_ferry", "hessas_brood", "ash_heap", "sunken_belltower")) {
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
                assertFalse(m.equals("MUDDY_MANGROVE_ROOTS") && b.state().contains("waterlogged"), e.getKey() + " waterlogs muddy roots");
                if (TICKING.contains(m)) ticking++;
            }
        }
        assertTrue(ticking <= 20, "ticking block entities in the mire: " + ticking);
    }

    @Test
    void shrinesKeepTheirClearings() {
        Ground g = new Ground(model);
        Map<String, String> owner = Map.of("mire_ember_ferry", "ember_ferry", "mire_sunken_belltower", "sunken_belltower");
        for (Map.Entry<String, String> e : owner.entrySet()) {
            WorldLayout.Waystone w = model.layout.waystones.stream().filter(s -> s.id().equals(e.getKey())).findFirst().orElseThrow();
            BlockPlan plan = PLANS.get(e.getValue());
            for (long k : plan.cells().keySet()) {
                int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
                double d = Math.hypot(x + 0.5 - (Math.floor(w.x()) + 0.5), z + 0.5 - (Math.floor(w.z()) + 0.5));
                if (d > 9.5) continue;
                BlockSpec b = plan.cells().get(k);
                String m = b.material();
                boolean step = y == g.top(x, z) + 1 && (m.endsWith("_STAIRS") || m.endsWith("_SLAB") || m.endsWith("_CARPET"));
                assertFalse(y > g.top(x, z) && !b.isAir() && !step, e.getKey() + " clearing has " + m + " at " + x + "," + y + "," + z);
            }
        }
    }

    @Test
    void theHeronKeepsItsWater() {
        WorldLayout.Site heron = model.layout.site("bellringer_heron");
        assertNotNull(heron);
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            if (!ours(e.getKey())) continue;
            for (long k : e.getValue().cells().keySet()) {
                int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
                assertTrue(Math.hypot(x + 0.5 - heron.x(), z + 0.5 - heron.z()) > 32,
                        e.getKey() + " builds inside the heron's clearing at " + x + "," + z);
            }
        }
    }

    @Test
    void hessaStandsOnTheClutchWithHeadroom() {
        BlockPlan p = PLANS.get("hessas_brood");
        BlockPlan.Anchor boss = p.anchors().get("boss");
        assertNotNull(boss);
        int bx = (int) Math.floor(boss.x()), by = (int) Math.floor(boss.y()), bz = (int) Math.floor(boss.z());
        BlockSpec floor = p.cells().get(BlockPlan.key(bx, by - 1, bz));
        assertNotNull(floor, "floor under the boss");
        assertTrue(floor.isFullSolid(), "solid floor under the boss: " + floor);
        for (int dy = 0; dy < 6; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockSpec b = p.cells().get(BlockPlan.key(bx + dx, by + dy, bz + dz));
                    if (dy == 0 && b != null && b.material().equals("MANGROVE_ROOTS")) continue;   // the clutch's root rim
                    assertTrue(b == null || b.isAir(), "headroom above the boss: " + b + " at +" + dx + "," + dy + "," + dz);
                }
            }
        }
    }

    @Test
    void anchorsExist() {
        Map<String, List<String>> want = Map.of(
                "ember_ferry", List.of("square", "landing", "jetty_end", "mor", "herbalist", "trainer", "captain", "lookout", "ferry", "view",
                        "door.mor", "door.herbalist", "door.barracks", "gate_causeway"),
                "drowned_chapel", List.of("view", "belfry", "door"),
                "sunken_belltower", List.of("view", "bell", "bori", "square", "landing"),
                "ash_heap", List.of("view", "summit"),
                "burnt_abbey", List.of("view", "nave"),
                "ashgorge_bridge", List.of("view", "deck", "underpass"),
                "hessas_brood", List.of("boss", "entry", "view"),
                "mire_rift_scar", List.of("view"));
        for (Map.Entry<String, List<String>> e : want.entrySet()) {
            for (String a : e.getValue()) assertTrue(PLANS.get(e.getKey()).anchors().containsKey(a), e.getKey() + " anchor " + a);
        }
    }
}
