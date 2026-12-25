package gg.resona.zone.build.lair;

import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The dens and rings are built into a world people already live in: they must not touch anything that stands there. */
class LairPlansTest {

    @Test
    void everyDenAndRingIsPlannedAwayFromTheRest() {
        TerrainModel model = new TerrainModel(WorldLayout.bundled());
        List<SitePlanner> all = new ArrayList<>();
        LairPlanners.register(all::add);
        List<String> bad = new ArrayList<>();
        Map<String, BlockPlan> others = new HashMap<>();
        List<int[]> seen = new ArrayList<>();
        for (SitePlanner p : all) {
            BlockPlan plan = p.plan(new SiteContext(p.own(), model, -64, 320));
            plan.connect();
            int[] b = plan.bounds();
            for (int i = 0; i < seen.size(); i++) {
                int[] o = seen.get(i);
                if (b[0] <= o[2] && o[0] <= b[2] && b[1] <= o[3] && o[1] <= b[3]) bad.add(p.site() + " overlaps " + all.get(i).site());
            }
            seen.add(b);
            for (SitePlanner o : gg.resona.zone.build.Planners.all()) {
                WorldLayout.Site s = SitePlanner.site(o, model);
                if (o instanceof Lair || s == null || Math.hypot(s.x() - p.own().x(), s.z() - p.own().z()) > 260) continue;
                BlockPlan near = others.computeIfAbsent(o.site(), k -> {
                    BlockPlan q = o.plan(new SiteContext(s, model, -64, 320));
                    q.connect();
                    return q;
                });
                long both = plan.cells().keySet().stream().filter(near.cells()::containsKey).count();
                if (both > 5) /* a boulder's edge at most */ bad.add(p.site() + " shares " + both + " blocks with " + s.id());
            }
            for (WorldLayout.Waystone s : model.layout.waystones) {
                if (s.x() > b[0] - 12 && s.x() < b[2] + 12 && s.z() > b[1] - 12 && s.z() < b[3] + 12) bad.add(p.site() + " crowds shrine " + s.id());
            }
            assertFalse(plan.anchors().isEmpty(), p.site());
            for (BlockPlan.Anchor a : plan.anchors().values()) {
                if (a.x() < b[0] - 8 || a.x() > b[2] + 8 || a.z() < b[1] - 8 || a.z() > b[3] + 8) bad.add(p.site() + "." + a.name() + " is outside");
            }
        }
        assertEquals(14, seen.size());
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }
}
