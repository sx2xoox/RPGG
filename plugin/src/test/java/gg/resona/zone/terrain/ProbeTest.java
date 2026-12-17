package gg.resona.zone.terrain;

import org.junit.jupiter.api.Test;

/** Dev tool: prints the model column at RESONA_PROBE="x,z;x,z;..." points. Skipped unless set. */
class ProbeTest {
    @Test
    void probe() {
        String spec = System.getenv("RESONA_PROBE");
        if (spec == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        TerrainModel.Column c = new TerrainModel.Column();
        for (String p : spec.split(";")) {
            String[] xz = p.trim().split(",");
            int x = Integer.parseInt(xz[0].trim()), z = Integer.parseInt(xz[1].trim());
            m.sample(x, z, c);
            System.out.printf("PROBE %d,%d h=%.2f top=%d water=%d site=%d region=%s river=%d riverD=%.1f%n", x, z, c.h, c.top(), c.water, c.site,
                    c.region >= 0 ? m.regionId(c.region) : "-", c.river, c.riverD);
        }
    }
}
