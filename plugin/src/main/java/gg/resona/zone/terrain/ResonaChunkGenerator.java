package gg.resona.zone.terrain;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The RESONA continent generator (docs/WORLD.md §6). Every block of a chunk comes from {@link TerrainModel} (shape),
 * {@link TerrainRaster} (biome per 4×4 cell) and {@link Surface} (materials); vanilla only adds decorations from the
 * datapack biomes, and {@link FloraPopulator} adds the hand-made flora. Thread-safe: Paper calls the {@code generate*}
 * methods from several world-generation threads at once; all shared state is immutable.
 */
public final class ResonaChunkGenerator extends ChunkGenerator {

    private final TerrainModel model;
    private final TerrainRaster raster;
    private final Surface surface;
    private final Blocks blocks = new Blocks();
    private final FloraPopulator flora;
    private final double[][] noDecor; // x, z, radius² of decoration-free sites

    private final AtomicLong chunks = new AtomicLong();
    private final AtomicLong nanos = new AtomicLong();

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    private static final class Scratch {
        final TerrainModel.Column[] cols = new TerrainModel.Column[18 * 18];
        final int[] top = new int[18 * 18];
        final int[] water = new int[18 * 18];
        final boolean[] sill = new boolean[18 * 18];
        final Surface.Ctx ctx = new Surface.Ctx();

        Scratch() {
            for (int i = 0; i < cols.length; i++) cols[i] = new TerrainModel.Column();
        }
    }

    public ResonaChunkGenerator(TerrainModel model, TerrainRaster raster) {
        this.model = model;
        this.raster = raster;
        this.surface = new Surface(model);
        this.flora = new FloraPopulator(model, raster);
        List<WorldLayout.Site> sites = model.layout.sites;
        java.util.ArrayList<double[]> nd = new java.util.ArrayList<>();
        nd.add(new double[]{0, 0, Math.pow(TerrainModel.HUB_RADIUS + 10, 2)});
        for (WorldLayout.Site s : sites) {
            switch (s.kind()) {
                case "town", "arena", "statue", "overlook" -> nd.add(new double[]{s.x(), s.z(), Math.pow(s.radius() + 10, 2)});
                default -> {
                }
            }
        }
        noDecor = nd.toArray(new double[0][]);
    }

    public TerrainModel model() {
        return model;
    }

    public TerrainRaster raster() {
        return raster;
    }

    /** Chunks generated since start and the mean terrain time per chunk (ms), for /rpgworld pregen status. */
    public long generatedChunks() {
        return chunks.get();
    }

    public double meanChunkMillis() {
        long c = chunks.get();
        return c == 0 ? 0 : nanos.get() / 1e6 / c;
    }

    // ------------------------------------------------------------------ generation

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        long t0 = System.nanoTime();
        int bx = chunkX << 4, bz = chunkZ << 4;
        int minY = data.getMinHeight();
        int maxY = data.getMaxHeight();
        if (!model.inBounds(bx + 8, bz + 8, TerrainRaster.MARGIN - 16)) {
            openSea(data, minY);
            record(t0);
            return;
        }
        Scratch s = SCRATCH.get();
        TerrainModel.Column[] cols = s.cols;
        int[] top = s.top, water = s.water;
        boolean[] sill = s.sill;
        java.util.Arrays.fill(sill, false);
        for (int dz = -1; dz <= 16; dz++) {
            for (int dx = -1; dx <= 16; dx++) {
                int k = (dz + 1) * 18 + (dx + 1);
                TerrainModel.Column c = cols[k];
                model.sample(bx + dx, bz + dz, c);
                top[k] = Math.max(minY + 2, Math.min(maxY - 40, (int) Math.floor(c.h)));
                water[k] = c.water;
            }
        }
        // seal: water never sits next to an air pocket lower than itself (no flowing water after generation)
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int k = (dz + 1) * 18 + (dx + 1);
                int need = Integer.MIN_VALUE;
                for (int n = 0; n < 4; n++) {
                    int kk = k + (n == 0 ? 1 : n == 1 ? -1 : n == 2 ? 18 : -18);
                    int wn = water[kk];
                    if (wn == TerrainModel.NONE) continue;
                    if (water[k] != TerrainModel.NONE && water[k] >= wn) continue;
                    if (top[k] >= wn - 1) continue;
                    need = Math.max(need, wn - 1);
                }
                if (need != Integer.MIN_VALUE) {
                    s.ctx.slope = 0;
                    top[k] = need;
                    water[k] = TerrainModel.NONE;
                    cols[k].rock = Math.max(cols[k].rock, 0.3);
                }
            }
        }
        // dry ground inside a river channel is the lip where the water steps down a block: a riffle
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int k = (dz + 1) * 18 + (dx + 1);
                TerrainModel.Column sc = cols[k];
                sill[k] = water[k] == TerrainModel.NONE && sc.river >= 0 && sc.riverD < sc.riverHalf && sc.lake < 0;
            }
        }
        // bulk fill below the lowest column (one call), then the columns
        int lowest = Integer.MAX_VALUE;
        for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) lowest = Math.min(lowest, top[(dz + 1) * 18 + dx + 1]);
        int bulkTop = Math.max(minY + 1, lowest - 12);
        if (bulkTop > minY + 1) {
            int deep = Math.min(bulkTop, 0);
            if (deep > minY + 1) data.setRegion(0, minY + 1, 0, 16, deep, 16, blocks.get(Material.DEEPSLATE));
            if (bulkTop > Math.max(deep, minY + 1)) data.setRegion(0, Math.max(deep, minY + 1), 0, 16, bulkTop, 16, blocks.get(Material.STONE));
        }
        data.setRegion(0, minY, 0, 16, minY + 1, 16, blocks.get(Material.BEDROCK));
        Surface.Ctx ctx = s.ctx;
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int k = (dz + 1) * 18 + (dx + 1);
                TerrainModel.Column c = cols[k];
                int t = top[k];
                int slope = 0;
                slope = Math.max(slope, Math.abs(t - top[k + 1]));
                slope = Math.max(slope, Math.abs(t - top[k - 1]));
                slope = Math.max(slope, Math.abs(t - top[k + 18]));
                slope = Math.max(slope, Math.abs(t - top[k - 18]));
                fillCtx(ctx, c, bx + dx, bz + dz, t, water[k], slope);
                ctx.sill = sill[k];
                int soil = surface.soilDepth(ctx);
                for (int y = bulkTop; y <= t; y++) {
                    Material mtl = surface.block(ctx, y, t - y, soil);
                    data.setBlock(dx, y, dz, blocks.get(mtl));
                }
                if (ctx.tile >= 0 && !ctx.seam && t - 1 >= bulkTop) data.setBlock(dx, t - 1, dz, blocks.get(surface.glassBed(ctx)));
                int wl = water[k];
                if (wl != TerrainModel.NONE) {
                    BlockData w = blocks.get(Material.WATER);
                    for (int y = t + 1; y < wl; y++) data.setBlock(dx, y, dz, w);
                    if (c.frozenLake) frozenSurface(data, dx, wl - 1, dz, bx + dx, bz + dz);
                    else if (ctx.biome == BiomeKey.HUSHED_FJORD) floes(data, dx, wl - 1, dz, bx + dx, bz + dz);
                }
                if (!Double.isNaN(c.skyTop)) skyColumn(data, dx, dz, c, ctx);
            }
        }
        record(t0);
    }

    /**
     * The generated column at (x, z) from {@code y0} to {@code y1} (terrain, water, air), for restoring a structure's
     * old footprint before a changed plan is built (docs/WORLD.md §8). Same rules as {@link #generateNoise} for the
     * ground; vanilla decorations, lake ice details and sky islands are not reproduced.
     */
    public Material[] column(int x, int z, int y0, int y1, int minY, int maxY) {
        TerrainModel.Column[] n = new TerrainModel.Column[5];
        int[] top = new int[5], water = new int[5];
        int[][] off = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int i = 0; i < 5; i++) {
            n[i] = new TerrainModel.Column();
            model.sample(x + off[i][0], z + off[i][1], n[i]);
            top[i] = Math.max(minY + 2, Math.min(maxY - 40, (int) Math.floor(n[i].h)));
            water[i] = n[i].water;
        }
        int need = Integer.MIN_VALUE;
        for (int i = 1; i < 5; i++) {
            if (water[i] == TerrainModel.NONE) continue;
            if (water[0] != TerrainModel.NONE && water[0] >= water[i]) continue;
            if (top[0] >= water[i] - 1) continue;
            need = Math.max(need, water[i] - 1);
        }
        TerrainModel.Column c = n[0];
        int t = top[0], wl = water[0];
        if (need != Integer.MIN_VALUE) {
            t = need;
            wl = TerrainModel.NONE;
            c.rock = Math.max(c.rock, 0.3);
        }
        int slope = 0;
        for (int i = 1; i < 5; i++) slope = Math.max(slope, Math.abs(t - top[i]));
        Surface.Ctx ctx = new Surface.Ctx();
        fillCtx(ctx, c, x, z, t, wl, slope);
        ctx.sill = wl == TerrainModel.NONE && c.river >= 0 && c.riverD < c.riverHalf && c.lake < 0;
        int soil = surface.soilDepth(ctx);
        Material[] out = new Material[y1 - y0 + 1];
        for (int y = y0; y <= y1; y++) {
            Material m;
            if (y <= minY) m = Material.BEDROCK;
            else if (y <= t) m = surface.block(ctx, y, t - y, soil);
            else if (wl != TerrainModel.NONE && y < wl) m = Material.WATER;
            else m = Material.AIR;
            out[y - y0] = m;
        }
        return out;
    }

    private void record(long t0) {
        chunks.incrementAndGet();
        nanos.addAndGet(System.nanoTime() - t0);
    }

    private void fillCtx(Surface.Ctx ctx, TerrainModel.Column c, int x, int z, int t, int water, int slope) {
        ctx.x = x;
        ctx.z = z;
        ctx.top = t;
        ctx.water = water;
        ctx.slope = slope;
        ctx.rock = c.rock;
        ctx.biome = raster.biome(x, z);
        ctx.sea = c.sea;
        ctx.frozenLake = c.frozenLake;
        ctx.roadClass = c.roadClass;
        ctx.roadD = c.roadD;
        ctx.roadHalf = c.roadHalf;
        ctx.roadSpan = c.roadSpan;
        ctx.inLake = c.lake >= 0;
        ctx.region = c.region;
        ctx.coast = c.coast;
        ctx.craterR = c.craterR;
        ctx.tile = -1;
        ctx.seam = false;
        ctx.shore = (c.lake >= 0 || (c.river >= 0 && c.riverD < c.riverHalf + 4)) && water == TerrainModel.NONE;
        surface.prepare(ctx);
        if (ctx.biome == BiomeKey.MIRROR_FLATS && water == TerrainModel.NONE) mirrorTile(ctx, c);
    }

    /** Cracked salt-glass: jittered Voronoi tiles (6–14 blocks), one material each, seams half a block lower. */
    private void mirrorTile(Surface.Ctx ctx, TerrainModel.Column c) {
        WorldLayout.Site gl = model.layout.site("glass_lake");
        if (gl == null) return;
        double d = Math.hypot(ctx.x - gl.x(), ctx.z - gl.z());
        double edge = gl.radius() * (0.92 + 0.12 * model.varNoise().noise(ctx.x / 30.0, ctx.z / 30.0) / 0.7);
        if (d > edge || ctx.slope > 1) return;
        // west (windward) edge: dunes cover the glass
        if (ctx.x < gl.x() - gl.radius() * 0.55 && model.detailNoise().noise(ctx.x / 14.0, ctx.z / 14.0) > -0.1) return;
        final double cell = 10;
        int gx = (int) Math.floor(ctx.x / cell), gz = (int) Math.floor(ctx.z / cell);
        double b1 = Double.MAX_VALUE, b2 = Double.MAX_VALUE;
        int id = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int cx = gx + i, cz = gz + j;
                double px = (cx + 0.15 + 0.7 * Geo.hash01(cx, cz, 3)) * cell;
                double pz = (cz + 0.15 + 0.7 * Geo.hash01(cx, cz, 4)) * cell;
                double dd = Math.hypot(ctx.x + 0.5 - px, ctx.z + 0.5 - pz);
                if (dd < b1) {
                    b2 = b1;
                    b1 = dd;
                    id = (int) (Geo.hash01(cx, cz, 9) * 1000);
                } else if (dd < b2) b2 = dd;
            }
        }
        ctx.tile = id;
        ctx.seam = b2 - b1 < 1.1;
        ctx.tileR = d / edge;
        // toward the east rim the glass shatters into sand
        if (d > edge * 0.85 && Geo.hash01(ctx.x, ctx.z, 31) < (d / edge - 0.85) * 5) ctx.tile = -1;
    }

    private void frozenSurface(ChunkData data, int dx, int y, int dz, int x, int z) {
        Noise n = model.detailNoise();
        double v = n.noise(x / 7.0 + 100, z / 7.0 - 50) / 0.7;
        Material m = v > 0.55 ? Material.BLUE_ICE : v < -0.6 ? Material.SNOW_BLOCK : Material.ICE;
        data.setBlock(dx, y, dz, blocks.get(m));
        // pressure ridges: lake ice cracks into polygons — straight-ish ridges along jittered Voronoi edges (cells ~38),
        // some edges missing, height broken along the line
        final double cell = 38;
        int gx = (int) Math.floor(x / cell), gz = (int) Math.floor(z / cell);
        double b1 = Double.MAX_VALUE, b2 = Double.MAX_VALUE;
        int i1 = 0, i2 = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                int cx = gx + i, cz = gz + j;
                double px = (cx + 0.1 + 0.8 * Geo.hash01(cx, cz, 13)) * cell, pz = (cz + 0.1 + 0.8 * Geo.hash01(cx, cz, 14)) * cell;
                double dd = Math.hypot(x + 0.5 - px, z + 0.5 - pz);
                int id = cx * 7919 + cz;
                if (dd < b1) { b2 = b1; i2 = i1; b1 = dd; i1 = id; }
                else if (dd < b2) { b2 = dd; i2 = id; }
            }
        }
        double edge = b2 - b1 + 0.6 * n.noise(x / 5.0, z / 5.0) / 0.7;
        boolean keep = Geo.hash01(Math.min(i1, i2), Math.max(i1, i2), 15) < 0.7;
        if (keep && edge < 1.3 && Geo.hash01(x, z, 7) < 0.85) {
            data.setBlock(dx, y + 1, dz, blocks.get(Material.PACKED_ICE));
            double crest = n.noise(x / 9.0 - 70, z / 9.0 + 30) / 0.7;
            if (edge < 0.7 && crest > 0.1) data.setBlock(dx, y + 2, dz, blocks.get(crest > 0.55 ? Material.PACKED_ICE : Material.SNOW_BLOCK));
        } else if (v < -0.6 && Geo.hash01(x, z, 9) < 0.5) {
            data.setBlock(dx, y + 1, dz, blocks.snow(1 + (int) (Geo.hash01(x, z, 10) * 2)));
        }
    }

    private void floes(ChunkData data, int dx, int y, int dz, int x, int z) {
        double v = model.detailNoise().fbm(x + 3000, z, 26, 2);
        if (v > 0.45) data.setBlock(dx, y, dz, blocks.get(v > 0.62 ? Material.PACKED_ICE : Material.ICE));
        if (v > 0.7) data.setBlock(dx, y + 1, dz, blocks.get(Material.SNOW_BLOCK));
    }

    private void skyColumn(ChunkData data, int dx, int dz, TerrainModel.Column c, Surface.Ctx ctx) {
        int top = (int) Math.floor(c.skyTop), bottom = (int) Math.ceil(c.skyBottom);
        if (top < bottom) return;
        int x = ctx.x, z = ctx.z;
        Noise n = model.detailNoise();
        double patch = n.noise(x / 8.0 + 77, z / 8.0 - 31) / 0.7;
        for (int y = bottom; y <= top; y++) {
            int depth = top - y, up = y - bottom;
            Material m;
            if (depth == 0) m = patch > 0.45 ? Material.MOSS_BLOCK : patch < -0.55 ? Material.TUFF : Material.GRASS_BLOCK;
            else if (depth <= 2 && patch > -0.55) m = Material.DIRT;
            else if (up <= 1) m = Geo.hash01(x, y, z, 3) < 0.5 ? Material.DRIPSTONE_BLOCK : Material.TUFF;
            else {
                double yy = y + 2 * n.noise(x / 20.0, z / 20.0) / 0.7;
                int k = Math.floorMod((int) Math.floor(yy / 4), 6);
                m = switch (k) {
                    case 0, 3 -> Material.STONE;
                    case 1 -> Material.TUFF;
                    case 2 -> Material.ANDESITE;
                    case 4 -> Material.DEEPSLATE;
                    default -> Material.CALCITE;
                };
            }
            data.setBlock(dx, y, dz, blocks.get(m));
        }
    }

    private void openSea(ChunkData data, int minY) {
        int floor = model.openSeaFloor();
        data.setRegion(0, minY, 0, 16, minY + 1, 16, blocks.get(Material.BEDROCK));
        data.setRegion(0, minY + 1, 0, 16, Math.min(0, floor), 16, blocks.get(Material.DEEPSLATE));
        data.setRegion(0, Math.min(0, floor), 0, 16, floor - 2, 16, blocks.get(Material.STONE));
        data.setRegion(0, floor - 2, 0, 16, floor + 1, 16, blocks.get(Material.GRAVEL));
        data.setRegion(0, floor + 1, 0, 16, model.sea, 16, blocks.get(Material.WATER));
    }

    // ------------------------------------------------------------------ vanilla hooks

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateBedrock() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return true;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return true;
    }

    @Override
    public boolean shouldGenerateDecorations(WorldInfo info, Random random, int chunkX, int chunkZ) {
        double cx = (chunkX << 4) + 8, cz = (chunkZ << 4) + 8;
        for (double[] d : noDecor) {
            double dx = cx - d[0], dz = cz - d[1];
            if (dx * dx + dz * dz < d[2]) return false;
        }
        return true;
    }

    @Override
    public int getBaseHeight(WorldInfo info, Random random, int x, int z, HeightMap heightMap) {
        TerrainModel.Column c = new TerrainModel.Column();
        model.sample(x, z, c);
        int t = (int) Math.floor(c.h) + 1;
        if (c.water != TerrainModel.NONE && (heightMap == HeightMap.WORLD_SURFACE || heightMap == HeightMap.MOTION_BLOCKING
                || heightMap == HeightMap.WORLD_SURFACE_WG)) t = Math.max(t, c.water);
        if (!Double.isNaN(c.skyTop) && heightMap != HeightMap.OCEAN_FLOOR && heightMap != HeightMap.OCEAN_FLOOR_WG) {
            t = Math.max(t, (int) Math.floor(c.skyTop) + 1);
        }
        return t;
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(flora);
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, TerrainModel.HUB_Y + 1, 8.5);
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return true;
    }

    // ------------------------------------------------------------------ block cache

    /** Material → default BlockData, created lazily (BlockData instances are immutable and shareable across threads). */
    static final class Blocks {
        private final BlockData[] cache = new BlockData[Material.values().length];
        private final BlockData[] snow = new BlockData[9];

        BlockData get(Material m) {
            BlockData b = cache[m.ordinal()];
            if (b == null) {
                b = m.createBlockData();
                cache[m.ordinal()] = b;
            }
            return b;
        }

        BlockData snow(int layers) {
            int l = Math.max(1, Math.min(8, layers));
            BlockData b = snow[l];
            if (b == null) {
                b = Material.SNOW.createBlockData("[layers=" + l + "]");
                snow[l] = b;
            }
            return b;
        }
    }
}
