package gg.resona.zone.terrain;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Dev tool: renders the Java terrain model to a shaded biome map. Runs only with
 * {@code -Dresona.render=<dir>} (e.g. {@code ./gradlew test --tests '*TerrainMapRender*' -Dresona.render=/tmp/out}).
 */
class TerrainMapRender {

    @Test
    void render() throws Exception {
        String out = System.getenv("RESONA_RENDER");
        if (out == null) return;
        long t0 = System.nanoTime();
        TerrainModel m = new TerrainModel(WorldLayout.bundled());
        long t1 = System.nanoTime();
        TerrainRaster r = new TerrainRaster(m);
        long t2 = System.nanoTime();
        System.out.printf("model %d ms, raster %d ms (%dx%d)%n", (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000, r.w, r.h);
        // column timing
        TerrainModel.Column c = new TerrainModel.Column();
        long s0 = System.nanoTime();
        int n = 0;
        for (int x = -600; x < 600; x += 3) for (int z = -1400; z < 0; z += 7) {
            m.sample(x, z, c);
            n++;
        }
        long s1 = System.nanoTime();
        System.out.printf("sample: %.2f us/column (%d)%n", (s1 - s0) / 1000.0 / n, n);

        int res = Integer.parseInt(System.getenv().getOrDefault("RESONA_RENDER_RES", "4"));
        String area = System.getenv("RESONA_RENDER_AREA"); // x0,z0,x1,z1
        int ax0 = m.layout.minX, az0 = m.layout.minZ, ax1 = m.layout.maxX, az1 = m.layout.maxZ;
        if (area != null) {
            String[] p = area.split(",");
            ax0 = Integer.parseInt(p[0]);
            az0 = Integer.parseInt(p[1]);
            ax1 = Integer.parseInt(p[2]);
            az1 = Integer.parseInt(p[3]);
        }
        final int bx0 = ax0, bz0 = az0;
        int W = (ax1 - ax0) / res, Hh = (az1 - az0) / res;
        double[] hs = new double[W * Hh];
        int[] wl = new int[W * Hh];
        int[] bi = new int[W * Hh];
        boolean[] road = new boolean[W * Hh];
        boolean[] skyb = new boolean[W * Hh];
        BiomeRules rules = new BiomeRules(m);
        java.util.stream.IntStream.range(0, Hh).parallel().forEach(j -> {
            TerrainModel.Column cc = new TerrainModel.Column();
            for (int i = 0; i < W; i++) {
                double x = bx0 + i * res + res / 2.0, z = bz0 + j * res + res / 2.0;
                m.sample(x, z, cc);
                hs[j * W + i] = cc.h;
                wl[j * W + i] = cc.water;
                bi[j * W + i] = rules.classify(cc).ordinal();
                road[j * W + i] = cc.road >= 0 && cc.roadD <= cc.roadHalf;
                skyb[j * W + i] = !Double.isNaN(cc.skyTop);
            }
        });
        BufferedImage img = new BufferedImage(W, Hh, BufferedImage.TYPE_INT_RGB);
        for (int j = 0; j < Hh; j++) {
            for (int i = 0; i < W; i++) {
                int k = j * W + i;
                double h = hs[k];
                double hx = hs[j * W + Math.min(W - 1, i + 1)] - hs[j * W + Math.max(0, i - 1)];
                double hz = hs[Math.min(Hh - 1, j + 1) * W + i] - hs[Math.max(0, j - 1) * W + i];
                double nx = -hx / (2 * res) * 2.2, nz = -hz / (2 * res) * 2.2;
                double len = Math.sqrt(nx * nx + nz * nz + 1);
                double shade = Math.max(0, (nx * -0.6 + nz * -0.6 + 1 * 0.55) / len / 1.0);
                int col = color(BiomeKey.of(bi[k]));
                double cr = (col >> 16 & 255), cg = (col >> 8 & 255), cb = (col & 255);
                double alt = Math.max(0, Math.min(1, (h - 63) / 160));
                double f = (0.45 + 0.85 * shade) * (0.85 + 0.3 * alt);
                if (wl[k] != TerrainModel.NONE && wl[k] > Math.floor(h) + 1) {
                    double depth = Math.min(1, (wl[k] - h) / 30);
                    cr = 86 * (1 - depth) + 28 * depth;
                    cg = 140 * (1 - depth) + 52 * depth;
                    cb = 186 * (1 - depth) + 96 * depth;
                    f = 1;
                }
                if (road[k]) {
                    cr = 230;
                    cg = 205;
                    cb = 150;
                }
                int R = (int) Math.min(255, cr * f), G = (int) Math.min(255, cg * f), B = (int) Math.min(255, cb * f);
                if (skyb[k]) {
                    R = (R + 255) / 2;
                    G = (G + 180) / 2;
                    B = (B + 140) / 2;
                }
                img.setRGB(i, j, R << 16 | G << 8 | B);
            }
        }
        File f = new File(out, System.getenv().getOrDefault("RESONA_RENDER_NAME", "java_map") + ".png");
        f.getParentFile().mkdirs();
        ImageIO.write(img, "png", f);
        System.out.println("wrote " + f);
    }

    static int color(BiomeKey b) {
        return switch (b) {
            case LUMEN_COAST -> 0x9cc76a;
            case LUMEN_SEA, UNCHARTED_SEA, HUSHED_FJORD -> 0x4a7aa8;
            case WHISPERING_MEADOW -> 0x91c457;
            case GOLDEN_DOWNS -> 0xb4be4c;
            case SONGWATER_BANKS -> 0x7fbf55;
            case TOLL_RIDGE -> 0x98ad5a;
            case RUSTWOOD -> 0xc4642c;
            case COG_HOLLOW -> 0xa8481e;
            case IRON_CRAGS -> 0x9a8a5a;
            case RUSTWATER_GORGE -> 0x8a6a40;
            case GLASS_DUNES -> 0xe6cf96;
            case MIRROR_FLATS -> 0xd8ecf2;
            case PRISM_MESA -> 0xd08850;
            case OASIS -> 0x7fbf4a;
            case GLASS_STRAND -> 0xf0e0b0;
            case HUSHED_TUNDRA -> 0xe6eef6;
            case FROZEN_PEAKS -> 0xffffff;
            case RIME_TAIGA -> 0x9eb6ae;
            case SOUNDLESS_LAKE -> 0xbcd6ec;
            case ASHEN_MIRE -> 0x6b7355;
            case EMBER_BOG -> 0x8a6a52;
            case ASH_GORGE -> 0x7d776d;
            case CHARRED_WOOD -> 0x4a4a40;
            case HOLLOW_WALL -> 0x5a4a6e;
            case ABYSS_FLOOR -> 0x3a2e4a;
            case ABYSS_POOL -> 0x2a3d66;
            case FALLEN_BELFRY, BELFRY_ISLE -> 0xb08070;
            case COPPERBIRCH_VERGE -> 0xc9a040;
            case RIME_RUST -> 0xc8a090;
            case DRY_DOWNS -> 0xc8c070;
            case FROSTSAND_STEPPE -> 0xd8d8c0;
            case THAW_PEATLAND -> 0x6a6a5a;
        };
    }
}
