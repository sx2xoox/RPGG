package gg.resona.zone.build.tundra;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Planners;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Figures;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;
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
 * Hushed Tundra site plans (docs/WORLD.md §3.5, §20) against the build rules: every tundra site but the wolf statue
 * (statue workflow) has a planner here, plans are deterministic, copper is waxed, leaves persistent, at most 20
 * ticking block entities, no snow layer or plain ice where a light would melt it, both shrine clearings and the
 * statue's r 32 stay clear, and the anchors exist.
 */
class TundraPlansTest {

    private static final String REGION = "hushed_tundra";
    private static final Set<String> NOT_OURS = Set.of("last_howl");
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
            if (p == null || !p.getClass().getPackageName().endsWith(".tundra")) continue;
            BlockPlan plan = p.plan(new SiteContext(s, model, -64, 320));
            plan.connect();
            PLANS.put(s.id(), plan);
        }
    }

    @Test
    void everyTundraSiteHasAPlan() {
        List<String> missing = new ArrayList<>();
        for (WorldLayout.Site s : model.layout.sites) {
            if (s.region().equals(REGION) && !NOT_OURS.contains(s.id()) && !PLANS.containsKey(s.id())) missing.add(s.id());
        }
        assertEquals(List.of(), missing, "tundra sites without a planner");
        assertEquals(7, PLANS.size());
    }

    @Test
    void plansAreDeterministic() {
        for (String id : List.of("bellwarden_camp", "frozen_choir", "orvins_ice_throne", "soundless_lake")) {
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
                if (m.contains("COPPER")) assertTrue(m.startsWith("WAXED_"), e.getKey() + " unwaxed " + m);
                if (m.endsWith("_LEAVES")) assertTrue(b.state().contains("persistent=true"), e.getKey() + " decaying " + m);
                assertFalse(m.equals("CHAIN"), e.getKey() + " uses the old chain id");
                assertFalse(m.endsWith("_CARPET_CARPET"), e.getKey() + " " + m);
                if (TICKING.contains(m)) ticking++;
            }
        }
        assertTrue(ticking <= 20, "ticking block entities in the tundra: " + ticking);
    }

    @Test
    void lightsNeverMeltSnowOrIce() {
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            Map<Long, BlockSpec> cells = e.getValue().cells();
            List<int[]> lights = new ArrayList<>();
            for (Map.Entry<Long, BlockSpec> c : cells.entrySet()) {
                int l = Frost.light(c.getValue());
                if (l > 11) lights.add(new int[]{BlockPlan.keyX(c.getKey()), BlockPlan.keyY(c.getKey()), BlockPlan.keyZ(c.getKey()), l});
            }
            for (Map.Entry<Long, BlockSpec> c : cells.entrySet()) {
                String m = c.getValue().material();
                if (!m.equals("SNOW") && !m.equals("ICE")) continue;
                int x = BlockPlan.keyX(c.getKey()), y = BlockPlan.keyY(c.getKey()), z = BlockPlan.keyZ(c.getKey());
                for (int[] l : lights) {
                    int d = Math.abs(l[0] - x) + Math.abs(l[1] - y) + Math.abs(l[2] - z);
                    assertTrue(l[3] - d <= 11, e.getKey() + " " + m + " at " + x + "," + y + "," + z + " melts by light at " + l[0] + "," + l[1] + "," + l[2]);
                }
            }
        }
    }

    @Test
    void shrineClearingsStayOpen() {
        Ground g = new Ground(model);
        for (WorldLayout.Waystone w : model.layout.waystones) {
            if (!w.id().startsWith("tundra_")) continue;
            for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
                for (Map.Entry<Long, BlockSpec> c : e.getValue().cells().entrySet()) {
                    int x = BlockPlan.keyX(c.getKey()), y = BlockPlan.keyY(c.getKey()), z = BlockPlan.keyZ(c.getKey());
                    double d = Math.hypot(x + 0.5 - (Math.floor(w.x()) + 0.5), z + 0.5 - (Math.floor(w.z()) + 0.5));
                    if (d > 9.5) continue;
                    BlockSpec b = c.getValue();
                    String m = b.material();
                    boolean step = y == g.top(x, z) + 1 && (m.endsWith("_STAIRS") || m.endsWith("_SLAB") || m.endsWith("_CARPET") || m.equals("SNOW"));
                    assertFalse(y > g.top(x, z) && !b.isAir() && !step, w.id() + " clearing has " + m + " at " + x + "," + y + "," + z + " (" + e.getKey() + ")");
                }
            }
        }
    }

    @Test
    void theWolfKeepsItsGround() {
        WorldLayout.Site wolf = model.layout.site("last_howl");
        assertNotNull(wolf);
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            for (long k : e.getValue().cells().keySet()) {
                int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
                assertTrue(Math.hypot(x + 0.5 - wolf.x(), z + 0.5 - wolf.z()) > 32, e.getKey() + " builds inside the wolf's ground at " + x + "," + z);
            }
        }
    }

    @Test
    void anchorsExist() {
        Map<String, List<String>> want = Map.of(
                "bellwarden_camp", List.of("square", "gate_east", "gate_west", "commander", "quartermaster", "trainer", "bell", "view"),
                "frozen_bell_post", List.of("view"),
                "wolf_pass", List.of("statue_view", "refuge", "view"),
                "frozen_choir", List.of("view", "choirmaster"),
                "soundless_lake", List.of("view", "fisher"),
                "orvins_ice_throne", List.of("boss", "entry", "view"),
                "tundra_rift_scar", List.of("view"));
        for (Map.Entry<String, List<String>> e : want.entrySet()) {
            for (String a : e.getValue()) assertTrue(PLANS.get(e.getKey()).anchors().containsKey(a), e.getKey() + " anchor " + a);
        }
    }

    @Test
    void theKingStandsOnHisFloor() {
        BlockPlan p = PLANS.get("orvins_ice_throne");
        for (String id : List.of("boss", "entry")) {
            BlockPlan.Anchor a = p.anchors().get(id);
            BlockSpec floor = p.cells().get(BlockPlan.key((int) Math.floor(a.x()), (int) Math.floor(a.y()) - 1, (int) Math.floor(a.z())));
            assertNotNull(floor, "floor under " + id);
            assertFalse(floor.isAir(), "floor under " + id);
            for (int dy = 0; dy < 3; dy++) {
                BlockSpec b = p.cells().get(BlockPlan.key((int) Math.floor(a.x()), (int) Math.floor(a.y()) + dy, (int) Math.floor(a.z())));
                assertTrue(b == null || b.isAir(), "headroom above " + id);
            }
        }
    }

    @Test
    void snowLayersNeverStandOnIce() {
        // vanilla drops a snow layer standing on ice or packed ice at its first block update
        for (Map.Entry<String, BlockPlan> e : PLANS.entrySet()) {
            BlockPlan p = e.getValue();
            for (Map.Entry<Long, BlockSpec> c : p.cells().entrySet()) {
                if (!c.getValue().material().equals("SNOW")) continue;
                long k = c.getKey();
                BlockSpec below = p.get(BlockPlan.keyX(k), BlockPlan.keyY(k) - 1, BlockPlan.keyZ(k));
                if (below == null) continue;
                String m = below.material();
                assertFalse(m.equals("ICE") || m.equals("PACKED_ICE"), e.getKey() + " snow layer on " + m + " at "
                        + BlockPlan.keyX(k) + "," + BlockPlan.keyY(k) + "," + BlockPlan.keyZ(k));
            }
        }
    }

    @Test
    void gradedCutsAreSnowedOver() {
        // a trail or floor that cuts the snow cap away must not leave the soil under it as the new top
        for (String id : List.of("frozen_choir", "wolf_pass", "frozen_bell_post", "orvins_ice_throne")) {
            SiteContext ctx = new SiteContext(model.layout.site(id), model, -64, 320);
            BlockPlan p = Planners.get(id).plan(ctx);
            Ground g = ctx.ground;
            int cuts = 0;
            for (Map.Entry<Long, BlockSpec> c : p.cells().entrySet()) {
                if (!c.getValue().isAir()) continue;
                long k = c.getKey();
                int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
                if (y != g.top(x, z) || g.wet(x, z)) continue;
                int t = y;
                while (t > y - 24 && p.get(x, t, z) != null && p.get(x, t, z).isAir()) t--;
                assertNotNull(p.get(x, t, z), id + " bare cut at " + x + "," + t + "," + z);
                cuts++;
            }
            assertTrue(cuts > 0 || id.equals("orvins_ice_throne"), id + " has no cuts to check");
        }
    }

    @Test
    void carvedFiguresStandUprightInEveryFacing() {
        for (Dir d : Dir.values()) {
            for (Figures.Carve pose : Figures.Carve.values()) {
                BlockPlan p = new BlockPlan();
                Figures.carved(p, 0, 100, 0, d, pose, false, false, true, 7);
                int h = switch (pose) {
                    case CHILD -> 2;
                    case CONDUCTOR -> 5;
                    default -> 4;
                };
                String face = p.get(0, 100 + h, 0).material();
                assertTrue(face.equals("CALCITE") || face.equals("POLISHED_DIORITE"), pose + " " + d + " face " + face);
                assertEquals("BLUE_ICE", p.get(-d.dx, 100 + h, -d.dz).material(), pose + " " + d + " hood behind the face");
                BlockSpec song = p.get(d.dx, 100 + h, d.dz);
                assertEquals("ICE_CRYSTAL", song.material(), pose + " " + d + " song at the lips");
                assertEquals(d.id(), song.prop("facing"), pose + " " + d + " song points forward");
                for (long k : p.cells().keySet()) {
                    assertTrue(Math.abs(BlockPlan.keyX(k)) <= Figures.CARVED_REACH && Math.abs(BlockPlan.keyZ(k)) <= Figures.CARVED_REACH,
                            pose + " " + d + " cell outside the footprint");
                    assertTrue(BlockPlan.keyY(k) >= 100 && BlockPlan.keyY(k) <= 100 + h + 4, pose + " " + d + " height");
                }
                assertNotNull(p.get(0, 100, 0), pose + " " + d + " stands on its hem");
            }
        }
    }
}
