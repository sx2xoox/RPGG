package gg.resona.zone.build.belfry;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import org.junit.jupiter.api.Test;

/**
 * Dev tool (skipped unless RESONA_BELFRY_SURVEY is set): the Fallen Belfry sky islands as the generator makes them —
 * per island the walkable top range, real radius (8 bearings), underside depth, the generated debris islets on long
 * links, and an optional top-height table of a box ({@code RESONA_BELFRY_BOX} = "x0,z0,x1,z1,step").
 */
class BelfrySurvey {
    @Test
    void survey() {
        if (System.getenv("RESONA_BELFRY_SURVEY") == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        TerrainModel.Column c = new TerrainModel.Column();
        for (WorldLayout.SkyIsland i : m.layout.skyIslands) {
            int lo = 999, hi = -999, bot = 999;
            StringBuilder radii = new StringBuilder();
            for (int a = 0; a < 360; a += 45) {
                double r = 0;
                for (double rr = 0; rr < i.radius() * 1.4; rr += 0.5) {
                    m.sample(i.x() + Math.cos(Math.toRadians(a)) * rr, i.z() + Math.sin(Math.toRadians(a)) * rr, c);
                    if (Double.isNaN(c.skyTop) || !i.id().equals(m.skyIslandId(c.skyIsland))) break;
                    r = rr;
                }
                radii.append(String.format(" %d:%.0f", a, r));
            }
            for (int dx = -(int) i.radius(); dx <= i.radius(); dx += 2) {
                for (int dz = -(int) i.radius(); dz <= i.radius(); dz += 2) {
                    m.sample(i.x() + dx, i.z() + dz, c);
                    if (Double.isNaN(c.skyTop)) continue;
                    if (Math.hypot(dx, dz) < i.radius() * 0.75) {
                        lo = Math.min(lo, (int) Math.floor(c.skyTop));
                        hi = Math.max(hi, (int) Math.floor(c.skyTop));
                    }
                    bot = Math.min(bot, (int) Math.ceil(c.skyBottom));
                }
            }
            m.sample(i.x(), i.z(), c);
            System.out.printf("ISLE %-16s (%.0f,%.0f) R%.0f top %d..%d (centre %d) bottom %d ground %d radii%s%n", i.id(), i.x(), i.z(),
                    i.radius(), lo, hi, (int) Math.floor(c.skyTop), bot, (int) Math.floor(c.h), radii);
        }
        for (int k = 0; k < 400; k++) {
            String id = m.skyIslandId(k);
            if (id == null) break;
            if (!m.skyIslandIsDebris(k)) continue;
            System.out.println("DEBRIS " + id);
        }
        // debris islets: scan the links' lines
        for (WorldLayout.Link l : m.layout.links) {
            WorldLayout.SkyIsland a = m.layout.island(l.a()), b = m.layout.island(l.b());
            double dist = Math.hypot(b.x() - a.x(), b.z() - a.z());
            StringBuilder sb = new StringBuilder();
            String last = "";
            for (double t = 0; t <= 1; t += 1.0 / dist) {
                double x = a.x() + (b.x() - a.x()) * t, z = a.z() + (b.z() - a.z()) * t;
                m.sample(x, z, c);
                String id = Double.isNaN(c.skyTop) ? "." : m.skyIslandId(c.skyIsland);
                if (!id.equals(last)) {
                    sb.append(String.format(" [%.0f %s%s]", t * dist, id, Double.isNaN(c.skyTop) ? "" : "@" + (int) Math.floor(c.skyTop)));
                    last = id;
                }
            }
            System.out.printf("LINK %s->%s %s dist %.0f gap %.0f:%s%n", l.a(), l.b(), l.type(), dist, dist - a.radius() - b.radius(), sb);
        }
        for (WorldLayout.Site s : m.layout.sites) {
            if (!"fallen_belfry".equals(s.region())) continue;
            m.sample(s.x(), s.z(), c);
            System.out.printf("SITE %s (%.0f,%.0f) r%.0f isle=%s top=%s%n", s.id(), s.x(), s.z(), s.radius(),
                    m.skyIslandId(c.skyIsland), Double.isNaN(c.skyTop) ? "-" : String.format("%.1f", c.skyTop));
        }
        String box = System.getenv("RESONA_BELFRY_BOX");
        if (box != null) {
            String[] p = box.split(",");
            int x0 = Integer.parseInt(p[0]), z0 = Integer.parseInt(p[1]), x1 = Integer.parseInt(p[2]), z1 = Integer.parseInt(p[3]);
            int st = Integer.parseInt(p[4]);
            StringBuilder sb = new StringBuilder("BOX     ");
            for (int x = x0; x <= x1; x += st) sb.append(String.format("%4d", x % 1000));
            System.out.println(sb);
            for (int z = z0; z <= z1; z += st) {
                sb = new StringBuilder(String.format("BOX %5d", z));
                for (int x = x0; x <= x1; x += st) {
                    m.sample(x, z, c);
                    sb.append(Double.isNaN(c.skyTop) ? "   ." : String.format("%4d", (int) Math.floor(c.skyTop)));
                }
                System.out.println(sb);
            }
        }
    }
}
