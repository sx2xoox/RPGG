package gg.resona.zone.build.belfry;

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
 * Fallen Belfry site plans (docs/WORLD.md §3.8, §25) against the build rules: every belfry site has a planner (the
 * hushing gargoyle in the statues package), plans are deterministic, copper is waxed, leaves persistent, the old chain
 * id unused, at most 20 ticking block entities, no water or lava up in the sky, both shrine clearings stay clear, the
 * gargoyle's r 32 is left to the statue, both bosses stand on a floor with headroom, every island link has a deck, and
 * the anchors exist.
 */
class BelfryPlansTest {

    private static final String REGION = "fallen_belfry";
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
    void everyBelfrySiteHasAPlan() {
        List<String> missing = new ArrayList<>();
        for (WorldLayout.Site s : model.layout.sites) {
            if (s.region().equals(REGION) && !PLANS.containsKey(s.id())) missing.add(s.id());
        }
        assertEquals(List.of(), missing, "belfry sites without a planner");
        for (String id : List.of("last_landing", "broken_choir", "crown_debris", "last_bellwarden_grave", "serbans_cathedral", "velkar_spire")) {
            assertTrue(Planners.get(id).getClass().getPackageName().endsWith(".belfry"), id);
        }
        assertTrue(Planners.get("hushing_gargoyle").getClass().getPackageName().endsWith(".statues"));
    }

    @Test
    void plansAreDeterministic() {
        for (String id : List.of("velkar_spire", "last_bellwarden_grave", "broken_choir")) {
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
                assertFalse(m.equals("WATER") || m.equals("LAVA") || b.state().contains("waterlogged=true"), e.getKey() + " places fluid in the sky: " + m);
                if (TICKING.contains(m)) ticking++;
            }
        }
        assertTrue(ticking <= 20, "ticking block entities in the belfry: " + ticking);
    }

    @Test
    void shrinesKeepTheirClearings() {
        Ground g = Ground.sky(model);
        for (String id : List.of("belfry_last_landing", "belfry_broken_choir")) {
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
    void theGargoyleKeepsItsClearing() {
        WorldLayout.Site statue = model.layout.site("hushing_gargoyle");
        assertNotNull(statue);
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            if (e.getKey().equals("hushing_gargoyle")) continue;
            for (long k : e.getValue().cells().keySet()) {
                int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
                if (e.getValue().cells().get(k).isAir()) continue;
                assertTrue(Math.hypot(x + 0.5 - statue.x(), z + 0.5 - statue.z()) > 32,
                        e.getKey() + " builds inside the gargoyle's clearing at " + x + "," + z);
            }
        }
    }

    @Test
    void bossesStandOnAFloorWithHeadroom() {
        Ground g = Ground.sky(model);
        for (String id : List.of("serbans_cathedral", "velkar_spire")) {
            BlockPlan p = PLANS.get(id);
            BlockPlan.Anchor boss = p.anchors().get("boss");
            assertNotNull(boss, id);
            int bx = (int) Math.floor(boss.x()), by = (int) Math.floor(boss.y()), bz = (int) Math.floor(boss.z());
            BlockSpec floor = p.cells().get(BlockPlan.key(bx, by - 1, bz));
            assertTrue(floor != null ? !floor.isAir() : g.top(bx, bz) == by - 1, id + " floor under the boss: " + floor);
            for (int dy = 0; dy < 5; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockSpec b = p.cells().get(BlockPlan.key(bx + dx, by + dy, bz + dz));
                        if (dy == 0 && b != null && (b.material().endsWith("_SLAB") || b.material().endsWith("_STAIRS")
                                || b.material().endsWith("_CARPET"))) continue;
                        assertTrue(b == null || b.isAir(), id + " headroom above the boss: " + b + " at +" + dx + "," + dy + "," + dz);
                    }
                }
            }
        }
    }

    @Test
    void everyIslandLinkHasADeck() {
        // each walkable link is planned by one site: between consecutive islands of its route (debris islets included)
        // there is a solid block within 3 columns of the gap's midpoint
        Sky sky = new Sky(model);
        for (WorldLayout.Link link : model.layout.links) {
            // stepping-stone links get no debris islets (the debris ids are per link start, so skip the route lookup)
            List<Sky.Isle> route = "steps".equals(link.type()) ? List.of(sky.isle(link.a()), sky.isle(link.b())) : sky.route(link.a(), link.b());
            for (int i = 0; i + 1 < route.size(); i++) {
                Sky.Isle a = route.get(i), b = route.get(i + 1);
                assertNotNull(a, link.a());
                assertNotNull(b, link.b());
                double dx = b.x() - a.x(), dz = b.z() - a.z(), l = Math.hypot(dx, dz);
                // the middle of the open gap between the two island rims
                double t = (a.r() + (l - a.r() - b.r()) / 2) / l;
                double mx = a.x() + dx * t, mz = a.z() + dz * t;
                boolean found = false;
                for (BlockPlan plan : PLANS.values()) {
                    for (Map.Entry<Long, BlockSpec> c : plan.cells().entrySet()) {
                        if (c.getValue().isAir()) continue;
                        if (Math.hypot(BlockPlan.keyX(c.getKey()) + 0.5 - mx, BlockPlan.keyZ(c.getKey()) + 0.5 - mz) <= 3) {
                            found = true;
                            break;
                        }
                    }
                    if (found) break;
                }
                assertTrue(found, "no deck between " + a.id() + " and " + b.id() + " near " + (int) mx + "," + (int) mz);
            }
        }
    }

    @Test
    void anchorsExist() {
        Map<String, List<String>> want = Map.of(
                "last_landing", List.of("arrival", "square", "seel", "quartermaster", "trainer", "lookout", "view"),
                "broken_choir", List.of("square", "lupo", "organ", "view"),
                "crown_debris", List.of("front", "under", "ring_top"),
                "last_bellwarden_grave", List.of("tomb", "steps_start", "steps_end"),
                "serbans_cathedral", List.of("boss", "entry", "nave", "porch", "view", "terrace"),
                "velkar_spire", List.of("boss", "entry", "base", "bridge", "view"),
                "hushing_gargoyle", List.of("view1", "view2", "view3", "drawing", "close_a", "close_b", "close_c", "close_d"));
        for (Map.Entry<String, List<String>> e : want.entrySet()) {
            for (String a : e.getValue()) assertTrue(PLANS.get(e.getKey()).anchors().containsKey(a), e.getKey() + " anchor " + a);
        }
    }
}
