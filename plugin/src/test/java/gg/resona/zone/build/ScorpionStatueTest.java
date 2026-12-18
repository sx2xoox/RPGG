package gg.resona.zone.build;

import gg.resona.zone.build.statues.ScorpionStatue;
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
 * (In this package for the footprint helpers of {@link StructureService}.) 해시계 전갈 (docs/world/statues/PLAN.md §3.4)
 * against the statue rules: registered for its site, deterministic and idempotent to rebuild, within the block and
 * entity budgets, real 26.4 blocks only, no fluids or fire, static lights, inside the radius-32 site, the twelve hour
 * stones and the tail prism present, and the harness anchors.
 */
class ScorpionStatueTest {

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
        site = model.layout.site(ScorpionStatue.SITE);
        plan = planOnce();
    }

    private static BlockPlan planOnce() {
        SitePlanner p = Planners.get(ScorpionStatue.SITE);
        BlockPlan b = p.plan(new SiteContext(site, model, -64, 320));
        b.connect();
        return b;
    }

    @Test
    void registeredForItsSite() {
        assertNotNull(site, "layout site sundial_scorpion");
        SitePlanner p = Planners.get(ScorpionStatue.SITE);
        assertTrue(p instanceof ScorpionStatue, "sundial_scorpion is planned by ScorpionStatue");
        assertEquals(20, p.priority());
    }

    @Test
    void deterministicAndIdempotentRebuild() {
        BlockPlan again = planOnce();
        assertEquals(plan.cells(), again.cells(), "two plans of the same site are identical");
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
        int ticking = 0, display = 0;
        for (BlockSpec s : plan.cells().values()) {
            if (TICKING.contains(s.material())) ticking++;
            if (s.material().endsWith("_DISPLAY")) display++;
        }
        assertTrue(ticking <= 6, "ticking block entities " + ticking);
        assertEquals(0, display, "blocks only: no display entities");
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
            if (m.endsWith("_STAIRS") && !(s.props().containsKey("facing") && s.props().containsKey("half"))) bad.add("stairs state " + m);
            long k = e.getKey();
            double d = Math.hypot(BlockPlan.keyX(k) + 0.5 - site.x(), BlockPlan.keyZ(k) + 0.5 - site.z());
            if (d > 32) bad.add("outside radius 32: " + m + " at " + d);
        }
        assertEquals(List.of(), bad.stream().distinct().limit(20).toList());
    }

    @Test
    void harnessAnchors() {
        for (String a : List.of("view1", "view2", "view3", "drawing", "close_a", "close_b", "close_c", "close_d")) {
            assertNotNull(plan.anchors().get(a), "anchor " + a);
        }
    }

    @Test
    void hourStonesAndPrism() {
        int glyphs = 0, knobs = 0, glass = 0, lanterns = 0, gold = 0;
        for (BlockSpec s : plan.cells().values()) {
            String m = s.material();
            if (m.equals("OCHRE_FROGLIGHT")) glyphs++;
            if (m.equals("ANDESITE_WALL")) knobs++;
            if (m.endsWith("STAINED_GLASS") || m.equals("GLASS")) glass++;
            if (m.equals("SEA_LANTERN")) lanterns++;
            if (m.equals("GOLD_BLOCK")) gold++;
        }
        // twelve stones round the dial: eleven carry a glowing glyph (the rest hour is dark), plus the two eyes
        assertEquals(11 + 2, glyphs, "eleven lit hour glyphs and two eyes");
        assertTrue(knobs >= 6, "standing stones with cap knobs: " + knobs);
        assertTrue(glass >= 60, "tail prism glass: " + glass);
        assertTrue(lanterns >= 1, "prism heart");
        assertTrue(gold >= 200, "gold rims and dial lines: " + gold);
    }
}
