package gg.resona.zone.build.deep;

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
 * Hollow Deep site plans (docs/WORLD.md §3.7, §24) against the build rules: every deep site has a planner (the lantern
 * moth included), plans are deterministic, copper is waxed, leaves persistent, at most 20 ticking block entities,
 * the deep keeps to cold light (no torches, lanterns or campfires), both shrine clearings stay clear, the moth's r 32
 * is left to the statue, the boss stands on the Clapper floor with headroom, and the anchors exist.
 */
class DeepPlansTest {

    private static final String REGION = "hollow_deep";
    private static final Set<String> TICKING = Set.of("CAMPFIRE", "SOUL_CAMPFIRE", "BELL", "FURNACE", "SMOKER",
            "BLAST_FURNACE", "BREWING_STAND", "HOPPER", "BEACON", "SPAWNER", "CONDUIT", "END_GATEWAY");
    private static final Set<String> WARM = Set.of("TORCH", "WALL_TORCH", "LANTERN", "CAMPFIRE", "GLOWSTONE", "SHROOMLIGHT",
            "JACK_O_LANTERN", "REDSTONE_LAMP", "FIRE", "LAVA");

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
    void everyDeepSiteHasAPlan() {
        List<String> missing = new ArrayList<>();
        for (WorldLayout.Site s : model.layout.sites) {
            if (s.region().equals(REGION) && !PLANS.containsKey(s.id())) missing.add(s.id());
        }
        assertEquals(List.of(), missing, "deep sites without a planner");
        for (String id : List.of("hanging_village", "priests_stair", "the_clapper", "chainside_stair", "edge_of_quiet",
                "entranced_mine", "deep_rift_scar")) {
            assertTrue(Planners.get(id).getClass().getPackageName().endsWith(".deep"), id);
        }
        assertTrue(Planners.get("lantern_moth").getClass().getPackageName().endsWith(".statues"));
    }

    @Test
    void plansAreDeterministic() {
        for (String id : List.of("hanging_village", "priests_stair", "chainside_stair", "lantern_moth", "edge_of_quiet")) {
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
                if (m.contains("COPPER") && !m.endsWith("_ORE") && !m.startsWith("RAW_")) assertTrue(m.startsWith("WAXED_"), e.getKey() + " unwaxed " + m);
                if (m.endsWith("_LEAVES")) assertTrue(b.state().contains("persistent=true"), e.getKey() + " decaying " + m);
                assertFalse(m.equals("CHAIN"), e.getKey() + " uses the old chain id");
                assertFalse(WARM.contains(m), e.getKey() + " brings warm light into the deep: " + m);
                assertFalse(m.equals("WATER") || b.state().contains("waterlogged=true"), e.getKey() + " places water");
                if (TICKING.contains(m)) ticking++;
            }
        }
        assertTrue(ticking <= 20, "ticking block entities in the deep: " + ticking);
    }

    @Test
    void shrinesKeepTheirClearings() {
        Ground g = new Ground(model);
        for (String id : List.of("deep_rim", "deep_descent")) {
            WorldLayout.Waystone w = model.layout.waystones.stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
            for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
                BlockPlan plan = e.getValue();
                for (long k : plan.cells().keySet()) {
                    int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
                    double d = Math.hypot(x + 0.5 - (Math.floor(w.x()) + 0.5), z + 0.5 - (Math.floor(w.z()) + 0.5));
                    if (d > 9.5) continue;
                    BlockSpec b = plan.cells().get(k);
                    String m = b.material();
                    boolean step = y == g.top(x, z) + 1 && (m.endsWith("_STAIRS") || m.endsWith("_SLAB") || m.endsWith("_CARPET"));
                    assertFalse(y > g.top(x, z) && !b.isAir() && !step,
                            id + " clearing has " + e.getKey() + " " + m + " at " + x + "," + y + "," + z);
                }
            }
        }
    }

    @Test
    void theMothKeepsItsClearing() {
        WorldLayout.Site moth = model.layout.site("lantern_moth");
        assertNotNull(moth);
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            if (e.getKey().equals("lantern_moth")) continue;
            for (long k : e.getValue().cells().keySet()) {
                int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
                if (e.getValue().cells().get(k).isAir()) continue;
                assertTrue(Math.hypot(x + 0.5 - moth.x(), z + 0.5 - moth.z()) > 32,
                        e.getKey() + " builds inside the moth's clearing at " + x + "," + z);
            }
        }
    }

    @Test
    void amurStandsOnTheClapperFloorWithHeadroom() {
        BlockPlan p = PLANS.get("the_clapper");
        BlockPlan.Anchor boss = p.anchors().get("boss");
        assertNotNull(boss);
        Ground g = new Ground(model);
        int bx = (int) Math.floor(boss.x()), by = (int) Math.floor(boss.y()), bz = (int) Math.floor(boss.z());
        BlockSpec floor = p.cells().get(BlockPlan.key(bx, by - 1, bz));
        assertTrue(floor != null ? !floor.isAir() : g.top(bx, bz) == by - 1, "floor under the boss: " + floor);
        for (int dy = 0; dy < 5; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockSpec b = p.cells().get(BlockPlan.key(bx + dx, by + dy, bz + dz));
                    if (dy == 0 && b != null && (b.material().endsWith("_SLAB") || b.material().endsWith("_STAIRS"))) continue;
                    assertTrue(b == null || b.isAir(), "headroom above the boss: " + b + " at +" + dx + "," + dy + "," + dz);
                }
            }
        }
    }

    @Test
    void anchorsExist() {
        Map<String, List<String>> want = Map.of(
                "hanging_village", List.of("plaza", "view", "guild", "door.guild", "chief", "guide", "lift_top", "lift_bottom",
                        "door.shack0", "door.shack5", "door.slope0"),
                "priests_stair", List.of("head", "foot", "ledge40", "ledge6", "view"),
                "the_clapper", List.of("entry", "boss", "view", "jetty"),
                "chainside_stair", List.of("foot", "top"),
                "edge_of_quiet", List.of("view"),
                "entranced_mine", List.of("entrance", "mouth", "view"),
                "deep_rift_scar", List.of("view"),
                "lantern_moth", List.of("view1", "view2", "view3", "drawing"));
        for (Map.Entry<String, List<String>> e : want.entrySet()) {
            for (String a : e.getValue()) assertTrue(PLANS.get(e.getKey()).anchors().containsKey(a), e.getKey() + " anchor " + a);
        }
    }
}
