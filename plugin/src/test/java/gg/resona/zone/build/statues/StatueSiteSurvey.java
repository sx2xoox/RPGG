package gg.resona.zone.build.statues;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dev tool for the statue plan (docs/world/statues/PLAN.md): prints the generated terrain at each of the eight statue
 * sites (site Y, ground top percentiles in rings r 8/16/24/32, water, sky-island top) and, for every view corridor
 * point of docs/WORLD.md §3, the viewer's eye height, distance, bearing relative to the statue's facing and the lowest
 * statue height (blocks above the site Y) that the terrain between viewer and statue does not hide.
 * Skipped unless {@code RESONA_STATUE_SURVEY} is set. Pure: reads the terrain model only.
 */
class StatueSiteSurvey {

    /** site id -> view points {x, z, eyeYOverride or NaN} (WORLD.md §3 view corridor tables). */
    static final Map<String, double[][]> VIEWS = new LinkedHashMap<>();

    static {
        double n = Double.NaN;
        VIEWS.put("listening_pilgrim", new double[][]{{-190, 95, n}, {-10, 45, n}, {-60, 180, 64.6}});
        VIEWS.put("ram_knoll", new double[][]{{-140, -455, n}, {-290, -430, n}, {-90, -410, n}});
        VIEWS.put("stag_rock", new double[][]{{-905, -955, n}, {-870, -1080, n}, {-840, -1125, n}});
        VIEWS.put("sundial_scorpion", new double[][]{{1120, -930, n}, {1295, -960, n}, {1190, -835, n}});
        VIEWS.put("last_howl", new double[][]{{-420, -2010, n}, {-330, -2060, n}, {-270, -2090, n}});
        VIEWS.put("bellringer_heron", new double[][]{{-1040, -185, n}, {-1012, -342, n}, {-1160, -250, n}, {-960, -280, n}});
        VIEWS.put("lantern_moth", new double[][]{{-70, -985, 40}, {90, -1100, n}, {-100, -930, 75.6}});
        VIEWS.put("hushing_gargoyle", new double[][]{{1320, -1845, n}, {1335, -1990, n}, {1290, -1780, n}});
    }

    @Test
    void survey() {
        if (System.getenv("RESONA_STATUE_SURVEY") == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        TerrainModel.Column c = new TerrainModel.Column();
        for (Map.Entry<String, double[][]> e : VIEWS.entrySet()) {
            WorldLayout.Site s = m.layout.site(e.getKey());
            int cx = (int) Math.floor(s.x()), cz = (int) Math.floor(s.z());
            m.sample(cx, cz, c);
            double siteY = Double.isNaN(c.skyTop) ? m.siteY(s.id()) : Math.floor(c.skyTop);
            System.out.printf("SITE %s at %d,%d radius %.0f plateau %s facing %.0f siteY %.1f top %d water %s sky %s%n",
                    s.id(), cx, cz, s.radius(), s.plateau(), s.facing(), siteY, c.top(),
                    c.water == TerrainModel.NONE ? "-" : String.valueOf(c.water),
                    Double.isNaN(c.skyTop) ? "-" : String.format("%.0f..%.0f", c.skyBottom, c.skyTop));
            for (int r : new int[]{4, 8, 12, 16, 24, 32, 40}) {
                List<Integer> tops = new ArrayList<>();
                int wet = 0, sky = 0, n = 0;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        double d = Math.hypot(dx, dz);
                        if (d > r || d <= r - 4 && r > 4) continue;
                        m.sample(cx + dx, cz + dz, c);
                        tops.add(surface(c));
                        n++;
                        if (c.water != TerrainModel.NONE && c.water > c.top() + 1) wet++;
                        if (!Double.isNaN(c.skyTop)) sky++;
                    }
                }
                int[] t = tops.stream().mapToInt(Integer::intValue).sorted().toArray();
                System.out.printf("  ring r%-2d (%d cols) surface min %d p10 %d p50 %d p90 %d max %d  wet %d%%  island %d%%%n", r, n,
                        t[0], t[t.length / 10], t[t.length / 2], t[t.length * 9 / 10], t[t.length - 1], wet * 100 / n, sky * 100 / n);
            }
            // a coarse profile along the facing (front) and behind
            StringBuilder prof = new StringBuilder("  profile along facing (d:surface)");
            double fx = Math.cos(Math.toRadians(s.facing())), fz = Math.sin(Math.toRadians(s.facing()));
            for (int d = -40; d <= 40; d += 5) {
                m.sample((int) Math.floor(cx + fx * d), (int) Math.floor(cz + fz * d), c);
                prof.append(' ').append(d).append(':').append(surface(c));
            }
            System.out.println(prof);
            int k = 1;
            for (double[] v : e.getValue()) {
                int vx = (int) Math.floor(v[0]), vz = (int) Math.floor(v[1]);
                m.sample(vx, vz, c);
                // a view point over open sea/void next to a sky island stands on the bridge at island height
                boolean skySite = s.plateau().equals("island");
                double eye = !Double.isNaN(v[2]) ? v[2] : skySite && Double.isNaN(c.skyTop) ? siteY + 1.62 : surface(c) + 1.62;
                double dist = Math.hypot(v[0] - cx, v[1] - cz);
                double bearing = Math.toDegrees(Math.atan2(v[1] - cz, v[0] - cx));
                double rel = ((bearing - s.facing()) % 360 + 540) % 360 - 180;
                // lowest visible height above siteY at the statue: max over samples of the ray elevation needed
                double need = -1e9, at = 0;
                StringBuilder ray = new StringBuilder();
                for (int i = 1; i < 400; i++) {
                    double t = i / 400.0;
                    double px = v[0] + (cx - v[0]) * t, pz = v[1] + (cz - v[1]) * t;
                    if (Math.hypot(px - cx, pz - cz) < 10) break;   // the statue's own plinth
                    m.sample((int) Math.floor(px), (int) Math.floor(pz), c);
                    double h = surface(c) + 1;
                    if (skySite && Double.isNaN(c.skyTop)) continue;   // void between islands
                    double atStatue = eye + (h - eye) / t;      // ray from the eye over this column, extended to the statue
                    if (atStatue > need) {
                        need = atStatue;
                        at = t * dist;
                    }
                    if (i % 40 == 0) ray.append(String.format(" %.0f:%d", t * dist, (int) h - 1));
                }
                double angTop30 = Math.toDegrees(Math.atan2(siteY + 30 - eye, dist));
                System.out.printf("  V%d (%.0f,%.0f) eye %.1f dist %.0f bearing %.0f rel-facing %+.0f  hidden below siteY%+.1f  (pitch to +30: %.1f°)%n",
                        k++, v[0], v[1], eye, dist, bearing, rel, need - siteY, angTop30);
                System.out.printf("     worst blocker %.0f from viewer; ray (from viewer:surface)%s%n", at, ray);
            }
        }
    }

    /**
     * Better view points near a blocked one: {@code RESONA_STATUE_VIEWFIX="site:k;site:k"} scans a 24-block square
     * round view k (1-based) and prints the five least hidden points (ties: closest to the original).
     */
    @Test
    void viewFix() {
        String spec = System.getenv("RESONA_STATUE_VIEWFIX");
        if (spec == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        TerrainModel.Column c = new TerrainModel.Column();
        for (String one : spec.split(";")) {
            String[] p = one.split(":");
            WorldLayout.Site s = m.layout.site(p[0]);
            double[] v = VIEWS.get(p[0])[Integer.parseInt(p[1]) - 1];
            int cx = (int) Math.floor(s.x()), cz = (int) Math.floor(s.z());
            double siteY = m.siteY(s.id());
            List<double[]> best = new ArrayList<>();
            for (int dx = -40; dx <= 40; dx += 4) {
                for (int dz = -40; dz <= 40; dz += 4) {
                    double vx = v[0] + dx, vz = v[1] + dz;
                    m.sample((int) Math.floor(vx), (int) Math.floor(vz), c);
                    if (System.getenv("RESONA_STATUE_WET") == null && c.water != TerrainModel.NONE && c.water > c.top() + 1) continue;
                    double eye = surface(c) + 1.62, dist = Math.hypot(vx - cx, vz - cz), need = -1e9;
                    for (int i = 1; i < 300; i++) {
                        double t = i / 300.0;
                        if (t * dist < 3) continue;
                        double px = vx + (cx - vx) * t, pz = vz + (cz - vz) * t;
                        if (Math.hypot(px - cx, pz - cz) < 10) break;
                        m.sample((int) Math.floor(px), (int) Math.floor(pz), c);
                        need = Math.max(need, eye + (surface(c) + 1 - eye) / t);
                    }
                    best.add(new double[]{need - siteY, Math.hypot(dx, dz), vx, vz, eye, dist});
                }
            }
            best.sort((a, b) -> a[0] != b[0] ? Double.compare(Math.round(a[0]), Math.round(b[0])) == 0
                    ? Double.compare(a[1], b[1]) : Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
            System.out.println("VIEWFIX " + one);
            for (int i = 0; i < 5 && i < best.size(); i++) {
                double[] b = best.get(i);
                System.out.printf("   (%.0f, %.0f) eye %.1f dist %.0f moved %.0f  hidden below siteY%+.1f%n", b[2], b[3], b[4], b[5], b[1], b[0]);
            }
        }
    }

    /** Standing surface: the sky-island top where there is one, else water or ground. */
    static int surface(TerrainModel.Column c) {
        if (!Double.isNaN(c.skyTop)) return (int) Math.floor(c.skyTop);
        int t = c.top();
        if (c.water != TerrainModel.NONE && c.water > t + 1) return c.water - 1;
        return t;
    }
}
