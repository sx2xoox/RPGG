package gg.resona.zone.build;

import gg.resona.zone.build.statues.StagStatue;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.BuiltState;
import org.bukkit.Material;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * (In this package for the footprint helpers of {@link StructureService}.) 톱니심장 사슴 (docs/world/statues/PLAN.md §3.3) against the statue rules: registered for its site, deterministic and
 * idempotent to rebuild, within the block and entity budgets, real 26.4 blocks only, waxed copper, persistent leaves,
 * no fluids or fire, static lights, everything inside the statue's radius-32 site and the harness anchors present.
 */
class StagStatueTest {

    private static final Set<String> TICKING = Set.of("CAMPFIRE", "SOUL_CAMPFIRE", "BELL", "FURNACE", "SMOKER",
            "BLAST_FURNACE", "BREWING_STAND", "HOPPER", "BEACON", "SPAWNER", "CONDUIT", "END_GATEWAY");
    private static final Set<String> BANNED = Set.of("WATER", "LAVA", "FIRE", "SOUL_FIRE", "REDSTONE_WIRE", "REDSTONE_BLOCK",
            "REDSTONE_TORCH", "OBSERVER", "PISTON");

    private static TerrainModel model;
    private static WorldLayout.Site site;
    private static BlockPlan plan;

    @BeforeAll
    static void setUp() {
        model = new TerrainModel(WorldLayout.bundled());
        site = model.layout.site(StagStatue.SITE);
        plan = planOnce();
    }

    private static BlockPlan planOnce() {
        SitePlanner p = Planners.get(StagStatue.SITE);
        BlockPlan b = p.plan(new SiteContext(site, model, -64, 320));
        b.connect();
        return b;
    }

    @Test
    void registeredForItsSite() {
        assertNotNull(site, "layout site stag_rock");
        SitePlanner p = Planners.get(StagStatue.SITE);
        assertTrue(p instanceof StagStatue, "stag_rock is planned by StagStatue");
        assertEquals(20, p.priority());
    }

    @Test
    void deterministicAndIdempotentRebuild() {
        BlockPlan again = planOnce();
        assertEquals(plan.cells(), again.cells(), "two plans of the same site are identical");
        // a rebuild over the first build restores the old footprint first: every column the first build wrote is in it,
        // and the second build writes the same cells, so building twice leaves the world as building once
        int[] b = plan.bounds();
        BuiltState.Structure rec = new BuiltState.Structure();
        rec.bbox = b;
        rec.footprint = StructureService.footprint(plan, b, null);
        BlockPlan.ColumnFilter cols = StructureService.restoreColumns(rec);
        for (long k : plan.cells().keySet()) {
            assertTrue(cols.has(BlockPlan.keyX(k), BlockPlan.keyZ(k)), "footprint covers every written column");
        }
        BlockPlan rebuilt = planOnce();
        rebuilt.restore(new BlockPlan.RestoreOp(b[0], b[1], b[2], b[3], 60, 160, (x, y, z) -> BlockSpec.AIR, cols));
        assertEquals(plan.cells(), rebuilt.cells(), "rebuild writes the same cells");
        BuiltState.Structure rec2 = new BuiltState.Structure();
        rec2.bbox = rebuilt.bounds();
        rec2.footprint = StructureService.footprint(rebuilt, rec2.bbox, rec);
        BlockPlan.ColumnFilter cols2 = StructureService.restoreColumns(rec2);
        for (long k : plan.cells().keySet()) assertTrue(cols2.has(BlockPlan.keyX(k), BlockPlan.keyZ(k)));
    }

    @Test
    void blockAndEntityBudgets() {
        int n = plan.size();
        assertTrue(n >= 4_000 && n <= 30_000, "cells " + n);
        int ticking = 0, lights = 0, glow = 0;
        for (BlockSpec s : plan.cells().values()) {
            if (TICKING.contains(s.material())) ticking++;
            if (s.material().equals("LIGHT")) lights++;
            if (s.material().equals("SHROOMLIGHT") || s.material().equals("OCHRE_FROGLIGHT")
                    || (s.material().endsWith("COPPER_BULB") && "true".equals(s.props().get("lit")))) glow++;
        }
        assertTrue(ticking <= 6, "ticking block entities " + ticking);
        assertTrue(lights <= 12, "hidden lights " + lights);
        assertTrue(glow >= 20, "the gear heart glows (" + glow + " lit blocks)");
        // no display entities: the statue is blocks only (PLAN.md §0.2 starts at 0, limit 10)
        assertEquals(0, displayEntities(plan));
    }

    private static int displayEntities(BlockPlan p) {
        // BlockPlan carries blocks, terrain and restore ops only; any entity stage would show up as a non-block cell
        int n = 0;
        for (BlockSpec s : p.cells().values()) if (s.material().endsWith("_DISPLAY")) n++;
        return n;
    }

    @Test
    void realBlocksAndBuildRules() {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            BlockSpec s = e.getValue();
            String m = s.material();
            Material mat = Material.matchMaterial(m);
            if (mat == null || mat.isLegacy()) bad.add("unknown " + m);
            if (BANNED.contains(m)) bad.add("banned " + m);
            if (m.contains("COPPER") && !m.startsWith("WAXED_") && !m.startsWith("RAW_")) bad.add("unwaxed " + m);
            if (m.endsWith("_LEAVES") && !"true".equals(s.props().get("persistent"))) bad.add("leaves not persistent " + m);
            if (m.endsWith("_STAIRS") && !(s.props().containsKey("facing") && s.props().containsKey("half"))) bad.add("stairs state " + m);
            if (m.endsWith("COPPER_BULB") && !"false".equals(s.props().get("powered"))) bad.add("bulb not static");
            long k = e.getKey();
            double d = Math.hypot(BlockPlan.keyX(k) + 0.5 - site.x(), BlockPlan.keyZ(k) + 0.5 - site.z());
            if (d > 32) bad.add("outside radius 32: " + m + " at " + d);
        }
        assertEquals(List.of(), bad.stream().distinct().limit(20).toList());
    }

    @Test
    void harnessAnchors() {
        for (String a : List.of("view1", "view2", "view3", "drawing", "close_a", "close_b", "close_c", "close_d", "stand", "scale")) {
            assertNotNull(plan.anchors().get(a), "anchor " + a);
        }
    }

    @Test
    void gearHeartOnBothFlanksAndLightningRodTines() {
        int hubs = 0, rods = 0, chains = 0;
        for (BlockSpec s : plan.cells().values()) {
            if (s.material().equals("OCHRE_FROGLIGHT")) hubs++;
            if (s.material().endsWith("LIGHTNING_ROD")) rods++;
            if (s.material().endsWith("_CHAIN")) chains++;
        }
        assertTrue(hubs >= 4, "heart hub (front + back, both flanks): " + hubs);
        assertTrue(rods >= 10, "lightning-rod tine tips: " + rods);
        assertTrue(chains >= 20, "hanging chains: " + chains);
    }
}
