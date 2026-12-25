package gg.resona.zone.build.lair;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.*;
import java.util.*;

@EnabledIfEnvironmentVariable(named = "RESONA_LAIR_SURVEY", matches = ".+")
class LairSurvey {
    @Test
    void survey() throws Exception {
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        List<double[]> avoid = new ArrayList<>();
        for (String l : Files.readAllLines(Path.of(System.getenv("RESONA_LAIR_SURVEY")))) {
            String[] p = l.split(",");
            avoid.add(new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[2]), 40});
        }
        for (WorldLayout.Site s : m.layout.sites) avoid.add(new double[]{s.x(), s.z(), s.radius() + 55});
        for (WorldLayout.Waystone s : m.layout.waystones) avoid.add(new double[]{s.x(), s.z(), 70});
        StringBuilder out = new StringBuilder();
        TerrainModel.Column c = new TerrainModel.Column();
        Map<String, List<double[]>> best = new TreeMap<>();
        for (int x = m.layout.minX + 40; x < m.layout.maxX - 40; x += 12) {
            next:
            for (int z = m.layout.minZ + 40; z < m.layout.maxZ - 40; z += 12) {
                for (double[] a : avoid) if (Math.hypot(a[0] - x, a[1] - z) < a[2]) continue next;
                m.sample(x, z, c);
                String r = m.regionId(c.region);
                double road = c.roadClass > 0 ? c.roadD : 999;
                double lo = 1e9, hi = -1e9;
                for (int d = 8; d <= 32; d += 8) for (int k = 0; k < 8; k++) {
                    m.sample(x + Math.cos(k * Math.PI / 4) * d, z + Math.sin(k * Math.PI / 4) * d, c);
                    if (!r.equals(m.regionId(c.region)) || c.sea || c.lake >= 0 || c.river >= 0 && c.riverD < c.riverHalf + 4 || c.water != TerrainModel.NONE && c.water > c.top()) continue next;
                    if (c.roadClass > 0 && c.roadD < c.roadHalf + 3) continue next;
                    lo = Math.min(lo, c.top());
                    hi = Math.max(hi, c.top());
                }
                best.computeIfAbsent(r, k -> new ArrayList<>()).add(new double[]{hi - lo, x, z, lo, hi, Math.min(road, 999)});
            }
        }
        best.forEach((r, l) -> {
            l.sort(Comparator.comparingDouble(a -> a[0]));
            out.append(r).append(' ').append(l.size()).append('\n');
            List<double[]> kept = new ArrayList<>();
            for (double[] a : l) {
                if (kept.stream().anyMatch(b -> Math.hypot(a[1] - b[1], a[2] - b[2]) < 90)) continue;
                kept.add(a);
                out.append(String.format("  relief %.0f at %.0f,%.0f y %.0f..%.0f road %.0f%n", a[0], a[1], a[2], a[3], a[4], a[5]));
                if (kept.size() >= 14) break;
            }
        });
        Files.writeString(Path.of(System.getenv("RESONA_LAIR_SURVEY") + ".out"), out.toString());
    }

}
