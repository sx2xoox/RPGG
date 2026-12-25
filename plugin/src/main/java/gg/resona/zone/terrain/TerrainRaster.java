package gg.resona.zone.terrain;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.IntStream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Coarse layers of the continent at {@link #CELL}-block resolution, computed once at start (parallel) from
 * {@link TerrainModel}: biome, region and ground height per cell. The biome provider, the generator's surface rules,
 * the zone shape {@code layout} and spawn-area sampling read these instead of re-evaluating the model
 * (docs/WORLD.md §11). Immutable after construction.
 */
public final class TerrainRaster {
    public static final int CELL = 4;
    public static final int MARGIN = 64;

    public final int x0, z0, w, h;
    private final byte[] biome;
    private final byte[] region;
    private final short[] ground;
    private final byte[] water;   // 1 = wet column (sea, lake, river)
    private final byte[] sky;     // 1 = a sky island hangs over this cell (or a neighbour)
    public final long buildMillis;

    public TerrainRaster(TerrainModel m) {
        long t0 = System.nanoTime();
        WorldLayout L = m.layout;
        x0 = Math.floorDiv(L.minX - MARGIN, CELL) * CELL;
        z0 = Math.floorDiv(L.minZ - MARGIN, CELL) * CELL;
        w = (L.maxX + MARGIN - x0) / CELL + 1;
        h = (L.maxZ + MARGIN - z0) / CELL + 1;
        biome = new byte[w * h];
        region = new byte[w * h];
        ground = new short[w * h];
        water = new byte[w * h];
        byte[] skyRaw = new byte[w * h];
        sky = new byte[w * h];
        BiomeRules rules = new BiomeRules(m);
        IntStream.range(0, h).parallel().forEach(j -> {
            TerrainModel.Column c = new TerrainModel.Column();
            for (int i = 0; i < w; i++) {
                double x = x0 + i * CELL + CELL / 2.0, z = z0 + j * CELL + CELL / 2.0;
                m.sample(x, z, c);
                int k = j * w + i;
                biome[k] = (byte) rules.classify(c).ordinal();
                region[k] = (byte) (m.inBounds(x, z, 0) && (c.coast >= -200 || c.coastIsland >= 0) ? c.region : -1);
                ground[k] = (short) Math.floor(c.h);
                water[k] = (byte) (c.water != TerrainModel.NONE ? 1 : 0);
                skyRaw[k] = (byte) (Double.isNaN(c.skyTop) ? 0 : 1);
            }
        });
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                boolean any = false;
                for (int dj = -1; dj <= 1 && !any; dj++) {
                    for (int di = -1; di <= 1 && !any; di++) {
                        int ii = i + di, jj = j + dj;
                        if (ii >= 0 && jj >= 0 && ii < w && jj < h && skyRaw[jj * w + ii] != 0) any = true;
                    }
                }
                sky[j * w + i] = (byte) (any ? 1 : 0);
            }
        }
        buildMillis = (System.nanoTime() - t0) / 1_000_000;
    }

    private TerrainRaster(int x0, int z0, int w, int h, byte[] biome, byte[] region, short[] ground, byte[] water, byte[] sky, long ms) {
        this.x0 = x0;
        this.z0 = z0;
        this.w = w;
        this.h = h;
        this.biome = biome;
        this.region = region;
        this.ground = ground;
        this.water = water;
        this.sky = sky;
        this.buildMillis = ms;
    }

    private static final int MAGIC = 0x52535452; // "RSTR"

    /** Cache key: model version, layout hash and the biome table size (a new biome invalidates the cache). */
    private static String key(TerrainModel m) {
        return TerrainModel.VERSION + ":" + m.layout.hash + ":" + BiomeKey.values().length + ":" + CELL + ":" + MARGIN;
    }

    /**
     * Loads the raster from {@code file} when it was written for the same model and layout; otherwise builds it and
     * writes the cache (failures to write are ignored — the raster is then rebuilt next start).
     */
    public static TerrainRaster cached(TerrainModel m, Path file) {
        if (file != null && Files.isRegularFile(file)) {
            long t0 = System.nanoTime();
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file), 1 << 16)))) {
                if (in.readInt() == MAGIC && in.readUTF().equals(key(m))) {
                    int x0 = in.readInt(), z0 = in.readInt(), w = in.readInt(), h = in.readInt();
                    int n = w * h;
                    byte[] b = new byte[n], r = new byte[n], wa = new byte[n], sk = new byte[n];
                    short[] g = new short[n];
                    in.readFully(b);
                    in.readFully(r);
                    in.readFully(wa);
                    in.readFully(sk);
                    for (int i = 0; i < n; i++) g[i] = in.readShort();
                    return new TerrainRaster(x0, z0, w, h, b, r, g, wa, sk, (System.nanoTime() - t0) / 1_000_000);
                }
            } catch (IOException | RuntimeException ignored) {
                // stale or broken cache: rebuild
            }
        }
        TerrainRaster r = new TerrainRaster(m);
        if (file != null) {
            try {
                Files.createDirectories(file.getParent());
                Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp), 1 << 16)))) {
                    out.writeInt(MAGIC);
                    out.writeUTF(key(m));
                    out.writeInt(r.x0);
                    out.writeInt(r.z0);
                    out.writeInt(r.w);
                    out.writeInt(r.h);
                    out.write(r.biome);
                    out.write(r.region);
                    out.write(r.water);
                    out.write(r.sky);
                    for (short v : r.ground) out.writeShort(v);
                }
                Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
        return r;
    }

    private int index(int bx, int bz) {
        int i = Math.floorDiv(bx - x0, CELL), j = Math.floorDiv(bz - z0, CELL);
        if (i < 0 || j < 0 || i >= w || j >= h) return -1;
        return j * w + i;
    }

    public BiomeKey biome(int bx, int bz) {
        int k = index(bx, bz);
        return k < 0 ? BiomeKey.UNCHARTED_SEA : BiomeKey.of(biome[k]);
    }

    /** Region index, or -1 for the uncharted sea. */
    public int region(int bx, int bz) {
        int k = index(bx, bz);
        return k < 0 ? -1 : region[k];
    }

    public int ground(int bx, int bz) {
        int k = index(bx, bz);
        return k < 0 ? Integer.MIN_VALUE : ground[k];
    }

    public boolean wet(int bx, int bz) {
        int k = index(bx, bz);
        return k < 0 || water[k] != 0;
    }

    /** A sky island footprint covers (or touches) this cell. */
    public boolean sky(int bx, int bz) {
        int k = index(bx, bz);
        return k >= 0 && sky[k] != 0;
    }

    /** Height difference of the ground within {@code radius}; infinity when the circle holds water or leaves the map. */
    public double relief(double x, double z, double radius) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (double dx = -radius; dx <= radius; dx += CELL) {
            for (double dz = -radius; dz <= radius; dz += CELL) {
                if (dx * dx + dz * dz > radius * radius) continue;
                int bx = (int) Math.floor(x + dx), bz = (int) Math.floor(z + dz);
                if (wet(bx, bz)) return Double.POSITIVE_INFINITY;
                int y = ground(bx, bz);
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
            }
        }
        return hi - lo;
    }

    public long bytes() {
        return (long) w * h * 6;
    }
}
