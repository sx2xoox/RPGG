package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Planners;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import org.junit.jupiter.api.Test;

import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Dev tool: like {@code PlanDump} but for the sky islands — the ground columns written ("T x z top water road rock")
 * are the island tops only (no island = no column), so tools/world/statueview.py and planview.py draw the plans on
 * their islands over the void. {@code RESONA_BELFRY_DUMP} = comma-separated site ids, {@code RESONA_PLAN_OUT} =
 * directory. Skipped unless set.
 */
class BelfryDump {
    @Test
    void dump() throws Exception {
        String ids = System.getenv("RESONA_BELFRY_DUMP");
        if (ids == null) return;
        Path out = Path.of(System.getenv().getOrDefault("RESONA_PLAN_OUT", "build/plans"));
        Files.createDirectories(out);
        TerrainModel model = new TerrainModel(WorldLayout.bundled());
        Sky sky = new Sky(model);
        int margin = Integer.parseInt(System.getenv().getOrDefault("RESONA_PLAN_MARGIN", "24"));
        for (String id : ids.split(",")) {
            id = id.strip();
            SitePlanner p = Planners.get(id);
            if (p == null) {
                System.out.println("no planner " + id);
                continue;
            }
            long t0 = System.nanoTime();
            BlockPlan plan = p.plan(new SiteContext(model.layout.site(id), model, -64, 320));
            plan.connect();
            long ms = (System.nanoTime() - t0) / 1_000_000;
            int[] b = plan.bounds();
            int[] yr = plan.yRange();
            System.out.printf("PLAN %s v%d %d cells %d ms bounds %d,%d..%d,%d y %d..%d anchors %s%n", id, p.version(), plan.size(), ms,
                    b[0], b[1], b[2], b[3], yr[0], yr[1], plan.anchors().keySet());
            try (BufferedWriter w = Files.newBufferedWriter(out.resolve(id + ".txt"))) {
                w.write("# site " + id + " cells " + plan.size() + "\n");
                WorldLayout.Site s = model.layout.site(id);
                w.write("# facing " + s.facing() + "\n");
                for (int x = b[0] - margin; x <= b[2] + margin; x++) {
                    for (int z = b[1] - margin; z <= b[3] + margin; z++) {
                        int t = sky.top(x, z);
                        if (t == Sky.NONE) continue;
                        w.write("T " + x + " " + z + " " + t + " -999 0 0.00\n");
                    }
                }
                for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
                    long k = e.getKey();
                    BlockSpec c = e.getValue();
                    w.write("B " + BlockPlan.keyX(k) + " " + BlockPlan.keyY(k) + " " + BlockPlan.keyZ(k) + " " + c.material()
                            + (c.state().isEmpty() ? "" : " " + c.state()) + "\n");
                }
                for (BlockPlan.Anchor a : plan.anchors().values()) {
                    w.write(String.format("A %s %.1f %.1f %.1f %.0f %.0f%n", a.name(), a.x(), a.y(), a.z(), a.yaw(), a.pitch()));
                }
            }
        }
    }
}
