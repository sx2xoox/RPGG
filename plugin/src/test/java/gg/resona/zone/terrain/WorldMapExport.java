package gg.resona.zone.terrain;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Dev tool: exports the generated terrain for the pack's world map painter (tools/pack/gen/mapbook.py).
 * Runs only with {@code RESONA_MAP_EXPORT=<dir>}; writes {@code terrain.png} (one pixel = {@link #RES} blocks,
 * R = region index + 1, G = ground height, B = flags: 1 water, 2 sea, 4 frozen, 8 sky island, 16 bare rock)
 * and {@code roads.json}. Re-export after {@link TerrainModel#VERSION} or world/layout.yml changes.
 */
class WorldMapExport {

    private static final int RES = 4;

    @Test
    void export() throws Exception {
        String out = System.getenv("RESONA_MAP_EXPORT");
        if (out == null) return;
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        WorldLayout l = m.layout;
        int w = (l.maxX - l.minX) / RES, h = (l.maxZ - l.minZ) / RES;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, h).parallel().forEach(j -> {
            TerrainModel.Column c = new TerrainModel.Column();
            for (int i = 0; i < w; i++) {
                m.sample(l.minX + i * RES + RES / 2.0, l.minZ + j * RES + RES / 2.0, c);
                boolean sky = !Double.isNaN(c.skyTop);
                int flags = (c.water != TerrainModel.NONE ? 1 : 0) | (c.sea ? 2 : 0) | (c.frozenLake ? 4 : 0)
                        | (sky ? 8 : 0) | (c.rock > 0.5 ? 16 : 0);
                int region = sky ? m.rBelfry : c.region;
                int g = (int) Math.max(0, Math.min(255, sky ? c.skyTop : c.h));
                img.setRGB(i, j, (region + 1) << 16 | g << 8 | flags);
            }
        });
        File dir = new File(out);
        dir.mkdirs();
        ImageIO.write(img, "png", new File(dir, "terrain.png"));

        StringBuilder sb = new StringBuilder("{\"x0\": " + l.minX + ", \"z0\": " + l.minZ + ", \"res\": " + RES
                + ", \"terrain_version\": " + TerrainModel.VERSION + ", \"regions\": [");
        for (int i = 0; i < m.regionCount(); i++) sb.append(i == 0 ? "" : ", ").append('"').append(m.regionId(i)).append('"');
        sb.append("],\n\"roads\": {");
        for (int i = 0; i < m.roadCount(); i++) {
            sb.append(i == 0 ? "\n" : ",\n").append('"').append(m.roadId(i)).append("\": [");
            for (double p = 0; ; p += 12) {
                double[] q = m.roadPoint(i, Math.min(p, m.roadLength(i)));
                sb.append(p == 0 ? "" : ", ").append(String.format(Locale.ROOT, "[%.0f, %.0f]", q[0], q[1]));
                if (p >= m.roadLength(i)) break;
            }
            sb.append(']');
        }
        Files.writeString(Path.of(out, "roads.json"), sb.append("\n}}\n"));
    }
}
