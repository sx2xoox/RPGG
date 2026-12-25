package gg.resona.zone.build;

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
 * Dev tool: writes site plans plus the surrounding generated ground to text files for the offline preview renderer
 * (tools/world/planview.py). {@code RESONA_PLAN_DUMP} = comma-separated site ids, {@code RESONA_PLAN_OUT} = directory.
 * Skipped unless set. Format: "B x y z MATERIAL state" cells, "T x z top water road rock" ground columns.
 */
class PlanDump {
    @Test
    void dump() throws Exception {
        String ids = System.getenv("RESONA_PLAN_DUMP");
        String box = System.getenv("RESONA_GROUND_BOX");
        if (ids == null && box == null) return;
        Path out = Path.of(System.getenv().getOrDefault("RESONA_PLAN_OUT", "build/plans"));
        Files.createDirectories(out);
        TerrainModel model = new TerrainModel(WorldLayout.bundled());
        if (box != null) {
            // ground only: "x0,z0,x1,z1" -> ground.txt (top-down map: planview.py --map)
            String[] p = box.split(",");
            Ground g = new Ground(model);
            try (BufferedWriter w = Files.newBufferedWriter(out.resolve("ground.txt"))) {
                for (int x = Integer.parseInt(p[0].strip()); x <= Integer.parseInt(p[2].strip()); x++) {
                    for (int z = Integer.parseInt(p[1].strip()); z <= Integer.parseInt(p[3].strip()); z++) {
                        Ground.Col c = g.col(x, z);
                        w.write("T " + x + " " + z + " " + c.top() + " " + (c.water() == TerrainModel.NONE ? -999 : c.water())
                                + " " + (c.onRoad() ? c.roadClass() : 0) + " " + String.format("%.2f", c.rock()) + "\n");
                    }
                }
            }
            if (ids == null) return;
        }
        int margin = Integer.parseInt(System.getenv().getOrDefault("RESONA_PLAN_MARGIN", "16"));
        for (String id : ids.split(",")) {
            id = id.strip();
            SitePlanner p = Planners.get(id);
            boolean hub = id.equals("hub");   // the starter town disc is not a layout site (HubManager builds it)
            if (p == null && !hub) {
                System.out.println("no planner " + id);
                continue;
            }
            long t0 = System.nanoTime();
            BlockPlan plan = hub ? gg.resona.zone.worldgen.HubPlanner.plan(0, 66, 0, -64, 320)
                    : p.plan(new SiteContext(SitePlanner.site(p, model), model, -64, 320));
            if (!hub) plan.connect();
            else for (long k : new java.util.ArrayList<>(plan.cells().keySet())) {   // drop the character room far above
                if (BlockPlan.keyY(k) > 200) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
            }
            long ms = (System.nanoTime() - t0) / 1_000_000;
            int[] b = plan.bounds();
            System.out.printf("PLAN %s %d cells %d ms bounds %d,%d..%d,%d%n", id, plan.size(), ms, b[0], b[1], b[2], b[3]);
            Ground g = new Ground(model);
            try (BufferedWriter w = Files.newBufferedWriter(out.resolve(id + ".txt"))) {
                w.write("# site " + id + " cells " + plan.size() + "\n");
                for (int x = b[0] - margin; x <= b[2] + margin; x++) {
                    for (int z = b[1] - margin; z <= b[3] + margin; z++) {
                        Ground.Col c = g.col(x, z);
                        w.write("T " + x + " " + z + " " + c.top() + " " + (c.water() == TerrainModel.NONE ? -999 : c.water())
                                + " " + (c.onRoad() ? c.roadClass() : 0) + " " + String.format("%.2f", c.rock()) + "\n");
                    }
                }
                for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
                    long k = e.getKey();
                    BlockSpec s = e.getValue();
                    w.write("B " + BlockPlan.keyX(k) + " " + BlockPlan.keyY(k) + " " + BlockPlan.keyZ(k) + " " + s.material()
                            + (s.state().isEmpty() ? "" : " " + s.state()) + "\n");
                }
                for (BlockPlan.Anchor a : plan.anchors().values()) {
                    w.write(String.format("A %s %.1f %.1f %.1f %.0f%n", a.name(), a.x(), a.y(), a.z(), a.yaw()));
                }
            }
        }
    }
}
