package gg.resona.zone.build.mire;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import org.junit.jupiter.api.Test;

/**
 * Dev tool (skipped unless RESONA_MIRE_SURVEY is set): prints the Ashen Mire site plateaus and, for the region's roads,
 * the bridge spans and the road centre line / profile every 8 blocks inside the mire, so plans can be fitted to the
 * generated ground without a server.
 */
class MireSurvey {
    @Test
    void survey() {
        if (System.getenv("RESONA_MIRE_SURVEY") == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        if (System.getenv("RESONA_MIRE_REGION") != null) {
            // the mire's land mask every 16 blocks, for tracing the zone polygon in content/zones/regions.yml
            TerrainModel.Column q = new TerrainModel.Column();
            for (int z = -2400; z <= 700; z += 16) {
                StringBuilder row = new StringBuilder();
                for (int x = -2800; x <= 0; x += 16) {
                    m.sample(x, z, q);
                    row.append(q.region >= 0 && "ashen_mire".equals(m.regionId(q.region)) ? '#' : '.');
                }
                System.out.println("MASK " + z + " " + row);
            }
            return;
        }
        for (WorldLayout.Site s : m.layout.sites) {
            if (!"ashen_mire".equals(s.region())) continue;
            System.out.printf("SITE %s (%.0f,%.0f) r%.0f plateau=%s y=%.1f%n", s.id(), s.x(), s.z(), s.radius(), s.plateau(), m.siteY(s.id()));
        }
        TerrainModel.Column c = new TerrainModel.Column();
        for (int i = 0; i < m.roadCount(); i++) {
            String id = m.roadId(i);
            if (!id.equals("west_road") && !id.equals("thaw_descent") && !id.equals("gorge_road")) continue;
            System.out.printf("ROAD %s len %.0f spans %s%n", id, m.roadLength(i),
                    m.roadSpans(i).stream().map(a -> String.format("[%.0f..%.0f]", a[0], a[1])).toList());
            for (double p = 0; p <= m.roadLength(i); p += 8) {
                double[] q = m.roadPoint(i, p);
                if (q[0] > -480 || q[1] < -1900) continue;
                m.sample(q[0], q[1], c);
                System.out.printf("  RP %s %.0f (%.1f,%.1f) prof=%.1f top=%d water=%s region=%s%n", id, p, q[0], q[1], m.roadProfile(i, p), c.top(),
                        c.water == TerrainModel.NONE ? "-" : String.valueOf(c.water), c.region >= 0 ? m.regionId(c.region) : "-");
            }
        }
    }
}
