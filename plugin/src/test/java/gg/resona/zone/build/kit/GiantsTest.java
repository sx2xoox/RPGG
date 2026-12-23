package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GiantsTest {
    private static final TerrainModel MODEL = new TerrainModel(WorldLayout.bundled());

    private static List<int[]> build(BlockPlan plan, String site, String region, Waysides.Style st) {
        SiteContext ctx = new SiteContext(MODEL.layout.site(site), MODEL, -64, 320);
        return Giants.build(plan, ctx, region, st, ctx.seed);
    }

    /** Great shapes stand in every region's own set, and never on a road, a site or a hidden place. */
    @Test
    void giantsKeepOffRoadsSitesAndHiddenPlaces() {
        BlockPlan plan = new BlockPlan();
        List<int[]> l = build(plan, "fields_pilgrim_arch", "whispering_fields", Waysides.FIELDS);
        Set<Integer> kinds = new HashSet<>();
        for (int[] d : l) if (d[2] < 200) kinds.add(d[2]);
        assertEquals(5, kinds.size(), "kinds of giant in the fields");
        Ground g = new Ground(MODEL);
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
            assertTrue(!g.col(x, z).onRoad() || BlockPlan.keyY(k) > g.top(x, z) + 4, "block on the road at " + x + ", " + z);
            for (int[] h : Waysides.HIDDEN) assertTrue(Math.hypot(h[0] - x, h[1] - z) > 8, "block on a hidden place at " + x + ", " + z);
            for (WorldLayout.Site s : MODEL.layout.sites) {
                assertTrue(Math.hypot(s.x() - x, s.z() - z) > s.radius(), "block inside " + s.id() + " at " + x + ", " + z);
            }
        }
    }

    /** A plan is rebuilt after a restart and compared block by block, so it must come out the same every time. */
    @Test
    void plansAreRepeatable() {
        BlockPlan a = new BlockPlan(), b = new BlockPlan();
        assertTrue(build(a, "deep_rift_scar", "hollow_deep", null).size() >= 6);
        build(b, "deep_rift_scar", "hollow_deep", null);
        assertEquals(a.cells(), b.cells());
    }

    /** The landmarks named after great shapes (landmarks.yml, below the "큰 지형물" line) stand where the plans put them. */
    @Test
    void namedGiantsStandWhereTheMapSays() throws Exception {
        String yml;
        try (var in = getClass().getResourceAsStream("/content/points_of_interest/landmarks.yml")) {
            yml = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        yml = yml.substring(yml.indexOf("큰 지형물"));
        Set<String> at = new HashSet<>();
        Object[][] sites = {{"fields_pilgrim_arch", Waysides.FIELDS, 0}, {"rustfall", Waysides.RUST, 0}, {"consortium_well", Waysides.DUNES, 0},
                {"frozen_bell_post", Waysides.TUNDRA, 0xBE11}, {"ashgorge_bridge", Waysides.MIRE, 0xB41D}, {"deep_rift_scar", null, 0xD1F7}};
        for (Object[] r : sites) {
            SiteContext ctx = new SiteContext(MODEL.layout.site((String) r[0]), MODEL, -64, 320);
            Waysides.Style st = (Waysides.Style) r[1];
            long salt = (ctx.seed ^ (int) r[2]) + 7000 + (st == null ? 0 : 900_000);
            for (int[] d : Giants.build(new BlockPlan(), ctx, st == null ? "hollow_deep" : st.region(), st, salt)) {
                if (d[2] < 200) at.add(d[0] + ", " + d[1]);
            }
        }
        var m = java.util.regex.Pattern.compile("location: \\[([^]]+)]").matcher(yml);
        int n = 0;
        while (m.find()) {
            assertTrue(at.contains(m.group(1)), "no great shape at " + m.group(1));
            n++;
        }
        assertEquals(22, n);
    }
}
