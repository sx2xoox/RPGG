package gg.resona.zone.terrain;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Snow;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Hand-made flora and small natural features that the vanilla feature set cannot express (docs/WORLD.md §6.1):
 * mossy and frosted boulders, copper outcrops, glass shards, oasis palms, charred trees, stalagmites, snow drifts and
 * the roots and dripstone hanging under the sky islands. Also keeps roads clean of snow. Runs after the vanilla
 * decorations of the chunk; deterministic per chunk (seeded from the layout seed and chunk position), never touches
 * sites, roads, water or the hub.
 */
final class FloraPopulator extends BlockPopulator {

    private final TerrainModel model;
    private final TerrainRaster raster;
    private final long seed;
    private final Set<Long> roadChunks = new HashSet<>();
    private final double[][] keepOut;
    private final ThreadLocal<TerrainModel.Column> col = ThreadLocal.withInitial(TerrainModel.Column::new);

    private final BlockData air = Material.AIR.createBlockData();
    private final BlockData palmLeaves = Material.JUNGLE_LEAVES.createBlockData("[persistent=true]");
    private final BlockData stalagTip = Material.POINTED_DRIPSTONE.createBlockData("[vertical_direction=up,thickness=tip]");
    private final BlockData stalagFrustum = Material.POINTED_DRIPSTONE.createBlockData("[vertical_direction=up,thickness=frustum]");
    private final BlockData hangTip = Material.POINTED_DRIPSTONE.createBlockData("[vertical_direction=down,thickness=tip]");
    private final BlockData hangFrustum = Material.POINTED_DRIPSTONE.createBlockData("[vertical_direction=down,thickness=frustum]");
    private final BlockData hangingRoots = Material.HANGING_ROOTS.createBlockData();
    private final BlockData lichenUp = Material.GLOW_LICHEN.createBlockData("[up=true]");

    FloraPopulator(TerrainModel model, TerrainRaster raster) {
        this.model = model;
        this.raster = raster;
        this.seed = model.layout.seed;
        for (int i = 0; i < model.roadCount(); i++) {
            double len = model.roadLength(i);
            double reach = model.layout.roads.get(i).width() + 4;
            for (double p = 0; p <= len; p += 4) {
                double[] pt = model.roadPoint(i, p);
                for (int ox = -1; ox <= 1; ox++) {
                    for (int oz = -1; oz <= 1; oz++) {
                        int cx = Math.floorDiv((int) Math.floor(pt[0] + ox * reach), 16);
                        int cz = Math.floorDiv((int) Math.floor(pt[1] + oz * reach), 16);
                        roadChunks.add(key(cx, cz));
                    }
                }
            }
        }
        List<double[]> ko = new ArrayList<>();
        ko.add(new double[]{0, 0, Math.pow(TerrainModel.HUB_RADIUS + 12, 2)});
        for (WorldLayout.Site s : model.layout.sites) ko.add(new double[]{s.x(), s.z(), Math.pow(s.radius() + 6, 2)});
        for (WorldLayout.Waystone w : model.layout.waystones) ko.add(new double[]{w.x(), w.z(), 8 * 8});
        keepOut = ko.toArray(new double[0][]);
    }

    private static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xffffffffL);
    }

    @Override
    public void populate(WorldInfo info, Random unused, int cx, int cz, LimitedRegion r) {
        int bx = cx << 4, bz = cz << 4;
        if (!model.inBounds(bx + 8, bz + 8, 0)) return;
        SplittableRandom rnd = new SplittableRandom(seed * 0x9E3779B97F4A7C15L ^ key(cx, cz) * 0xC2B2AE3D27D4EB4FL);
        BiomeKey b = raster.biome(bx + 8, bz + 8);
        boolean roads = roadChunks.contains(key(cx, cz));
        if (b.snowy() || b == BiomeKey.FROSTSAND_STEPPE) snow(r, bx, bz, roads);
        if (raster.sky(bx + 8, bz + 8) || raster.sky(bx, bz) || raster.sky(bx + 15, bz + 15)) skyUndersides(r, bx, bz, rnd);
        switch (b) {
            case WHISPERING_MEADOW, GOLDEN_DOWNS, TOLL_RIDGE, DRY_DOWNS -> {
                // the ridge's boulders lie in scree fields, not two per chunk everywhere (an even grey rash from above)
                int n;
                if (b == BiomeKey.TOLL_RIDGE) {
                    double f = model.varNoise().fbm(bx + 8 - 3100, bz + 8 + 1900, 180, 2);
                    n = f > 0.2 ? 1 + rnd.nextInt(3) : rnd.nextInt(6) == 0 ? 1 : 0;
                } else {
                    n = rnd.nextInt(5) == 0 ? 1 : 0;
                }
                for (int i = 0; i < n; i++) attempt(r, bx, bz, rnd, Kind.MOSSY_BOULDER);
            }
            case RUSTWOOD, COPPERBIRCH_VERGE -> {
                if (rnd.nextInt(4) == 0) attempt(r, bx, bz, rnd, Kind.COPPER);
            }
            case COG_HOLLOW, IRON_CRAGS, RUSTWATER_GORGE -> {
                if (rnd.nextInt(2) == 0) attempt(r, bx, bz, rnd, Kind.COPPER);
            }
            case GLASS_DUNES -> {
                // shard fields where the bell glass fell, open sand between (an even sprinkle read as litter)
                double f = model.varNoise().fbm(bx + 8 + 4100, bz + 8 - 2300, 260, 2);
                if (f > 0.22) {
                    int n = rnd.nextInt(3) == 0 ? 2 : 1;
                    for (int i = 0; i < n; i++) attempt(r, bx, bz, rnd, Kind.SHARD);
                } else if (rnd.nextInt(14) == 0) attempt(r, bx, bz, rnd, Kind.SHARD);
            }
            case MIRROR_FLATS -> {
                if (rnd.nextInt(5) == 0) attempt(r, bx, bz, rnd, Kind.SHARD);
            }
            case PRISM_MESA -> {
                if (rnd.nextInt(4) == 0) attempt(r, bx, bz, rnd, Kind.SHARD);
            }
            case OASIS -> {
                int n = 1 + rnd.nextInt(3);
                for (int i = 0; i < n; i++) attempt(r, bx, bz, rnd, Kind.PALM);
            }
            case GLASS_STRAND, LUMEN_COAST -> {
                if (rnd.nextInt(b == BiomeKey.GLASS_STRAND ? 3 : 9) == 0) attempt(r, bx, bz, rnd, Kind.PALM);
            }
            case HUSHED_TUNDRA, FROSTSAND_STEPPE, RIME_RUST -> {
                if (rnd.nextInt(4) == 0) attempt(r, bx, bz, rnd, Kind.FROST_BOULDER);
            }
            case ASHEN_MIRE, THAW_PEATLAND -> {
                if (rnd.nextInt(2) == 0) attempt(r, bx, bz, rnd, Kind.BURNT_TREE);
            }
            case CHARRED_WOOD, ASH_GORGE -> {
                int n = 1 + rnd.nextInt(b == BiomeKey.CHARRED_WOOD ? 3 : 1);
                for (int i = 0; i < n; i++) attempt(r, bx, bz, rnd, Kind.BURNT_TREE);
            }
            case ABYSS_FLOOR -> {
                // a few per chunk with open floor between (a forest of identical spikes reads as noise)
                int n = rnd.nextInt(4) == 0 ? 2 : rnd.nextInt(2);
                for (int i = 0; i < n; i++) attempt(r, bx, bz, rnd, Kind.STALAGMITE);
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ placement

    private enum Kind { MOSSY_BOULDER, FROST_BOULDER, COPPER, SHARD, PALM, BURNT_TREE, STALAGMITE }

    private void attempt(LimitedRegion r, int bx, int bz, SplittableRandom rnd, Kind k) {
        int x = bx + 2 + rnd.nextInt(12), z = bz + 2 + rnd.nextInt(12);
        for (double[] d : keepOut) {
            double dx = x - d[0], dz = z - d[1];
            if (dx * dx + dz * dz < d[2]) return;
        }
        TerrainModel.Column c = col.get();
        model.sample(x, z, c);
        if (c.roadClass > 0 && c.roadD < c.roadHalf + 4) return;
        boolean wet = c.water != TerrainModel.NONE;
        if (k != Kind.PALM && k != Kind.STALAGMITE && wet) return;
        if (k == Kind.PALM) {
            if (wet) return;
            // palms only near water (lake, river or sea within ~14 blocks)
            if (!(c.lake >= 0 || (c.river >= 0 && c.riverD < c.riverHalf + 14) || (c.coast > 0 && c.coast < 14))) return;
        }
        int y = c.top();
        if (!r.isInRegion(x, y, z)) return;
        Material ground = r.getType(x, y, z);
        if (!ground.isSolid()) return;
        Material above = r.getType(x, y + 1, z);
        if (!(above.isAir() || replaceable(above))) return;
        switch (k) {
            case MOSSY_BOULDER -> boulder(r, x, y, z, rnd, false);
            case FROST_BOULDER -> boulder(r, x, y, z, rnd, true);
            case COPPER -> copper(r, x, y, z, rnd);
            case SHARD -> shards(r, x, y, z, rnd);
            case PALM -> palm(r, x, y, z, rnd);
            case BURNT_TREE -> burnt(r, x, y, z, rnd);
            case STALAGMITE -> stalagmite(r, x, y, z, rnd);
        }
    }

    private static boolean replaceable(Material m) {
        return switch (m) {
            case SHORT_GRASS, TALL_GRASS, FERN, LARGE_FERN, SNOW, DEAD_BUSH, SHORT_DRY_GRASS, TALL_DRY_GRASS, BUSH,
                 LEAF_LITTER, WILDFLOWERS, DANDELION, POPPY, CORNFLOWER, OXEYE_DAISY, AZURE_BLUET, PINK_PETALS,
                 MOSS_CARPET, PALE_MOSS_CARPET, WATER -> true;
            default -> false;
        };
    }

    private void set(LimitedRegion r, int x, int y, int z, BlockData d) {
        if (r.isInRegion(x, y, z)) r.setBlockData(x, y, z, d);
    }

    private void set(LimitedRegion r, int x, int y, int z, Material m) {
        if (r.isInRegion(x, y, z)) r.setType(x, y, z, m);
    }

    private boolean free(LimitedRegion r, int x, int y, int z) {
        if (!r.isInRegion(x, y, z)) return false;
        Material m = r.getType(x, y, z);
        return m.isAir() || replaceable(m) && m != Material.WATER;
    }

    // ------------------------------------------------------------------ features

    /** Half-buried lumpy ellipsoid; frosted ones get packed ice veins and a snow cap. */
    private void boulder(LimitedRegion r, int x, int y, int z, SplittableRandom rnd, boolean frost) {
        double rx = 1.3 + rnd.nextDouble() * 1.5, rz = 1.2 + rnd.nextDouble() * 1.4, ry = 1.0 + rnd.nextDouble() * 1.2;
        double cy = y + ry * 0.35;
        int R = (int) Math.ceil(Math.max(rx, rz)) + 1;
        Noise n = model.detailNoise();
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int topY = Integer.MIN_VALUE;
                for (int dy = -2; dy <= (int) Math.ceil(ry) + 1; dy++) {
                    double e = sq(dx / rx) + sq(dz / rz) + sq((y + dy - cy) / ry);
                    e += 0.35 * n.noise((x + dx) / 2.3, (y + dy) / 2.3 + (z + dz) / 3.1);
                    if (e > 1) continue;
                    int yy = y + dy;
                    double h = Geo.hash01(x + dx, yy, z + dz, 41);
                    Material m;
                    if (frost) m = h < 0.18 ? Material.PACKED_ICE : h < 0.55 ? Material.STONE : h < 0.8 ? Material.ANDESITE : Material.TUFF;
                    else m = h < 0.35 ? Material.MOSSY_COBBLESTONE : h < 0.7 ? Material.ANDESITE : h < 0.9 ? Material.STONE : Material.COBBLESTONE;
                    set(r, x + dx, yy, z + dz, m);
                    topY = Math.max(topY, yy);
                }
                if (topY != Integer.MIN_VALUE && free(r, x + dx, topY + 1, z + dz)) {
                    if (frost) set(r, x + dx, topY + 1, z + dz, snowLayer(1 + (int) (Geo.hash01(x + dx, z + dz, 5) * 2)));
                    else if (Geo.hash01(x + dx, z + dz, 6) < 0.45) set(r, x + dx, topY + 1, z + dz, Material.MOSS_CARPET);
                }
            }
        }
    }

    /** Granite knuckle with veins of raw and weathered copper, as if the rust grew out of the hill. */
    private void copper(LimitedRegion r, int x, int y, int z, SplittableRandom rnd) {
        double rx = 1.5 + rnd.nextDouble() * 2, rz = 1.4 + rnd.nextDouble() * 1.8, ry = 1.4 + rnd.nextDouble() * 1.6;
        double cy = y + ry * 0.2;
        int R = (int) Math.ceil(Math.max(rx, rz)) + 1;
        Noise n = model.rockNoise();
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                for (int dy = -2; dy <= (int) Math.ceil(ry) + 1; dy++) {
                    double e = sq(dx / rx) + sq(dz / rz) + sq((y + dy - cy) / ry);
                    e += 0.3 * n.noise((x + dx) / 2.0 + 50, (z + dz) / 2.0 + (y + dy) / 1.7);
                    if (e > 1) continue;
                    double v = n.noise((x + dx) / 3.0, (y + dy) / 2.0 - (z + dz) / 3.0) / 0.7;
                    Material m = v > 0.5 ? Material.RAW_COPPER_BLOCK : v > 0.25 ? Material.WEATHERED_COPPER
                            : v < -0.55 ? Material.OXIDIZED_COPPER : v < -0.4 ? Material.EXPOSED_COPPER
                            : Geo.hash01(x + dx, y + dy, z + dz, 9) < 0.3 ? Material.TUFF : Material.GRANITE;
                    set(r, x + dx, y + dy, z + dz, m);
                }
            }
        }
    }

    /**
     * A cluster of 1–3 glass shards (the fallen sky glass): thin pane sheets standing on edge, wide at a half-buried
     * glass/calcite foot and tapering to a slanted point. Panes read as thin crystal rather than stacked cubes.
     */
    private void shards(LimitedRegion r, int x, int y, int z, SplittableRandom rnd) {
        int count = 1 + rnd.nextInt(3);
        boolean alongX = rnd.nextBoolean();
        for (int s = 0; s < count; s++) {
            int sx = x + (s == 0 ? 0 : rnd.nextInt(7) - 3), sz = z + (s == 0 ? 0 : rnd.nextInt(7) - 3);
            int sy = y;
            if (s > 0) {
                TerrainModel.Column c = col.get();
                model.sample(sx, sz, c);
                if (c.water != TerrainModel.NONE) continue;
                sy = c.top();
            }
            boolean ax = s == 0 ? alongX : rnd.nextInt(3) == 0 ? !alongX : alongX;
            int h = (s == 0 ? 4 : 3) + rnd.nextInt(s == 0 ? 5 : 3);
            int w = s == 0 ? 2 + rnd.nextInt(2) : 1 + rnd.nextInt(2);
            double lean = (rnd.nextDouble() - 0.5) * 1.4;   // sideways slant within the sheet, blocks per block
            // and a tilt out of the sheet's plane: driven into the sand at an angle, not standing like a wall
            double tilt = (rnd.nextBoolean() ? 1 : -1) * (0.2 + rnd.nextDouble() * 0.25);
            boolean tint = Geo.hash01(sx, sy, sz, 5) < 0.55;
            for (int i = 0; i < h; i++) {
                double f = (double) i / h;
                int rowW = Math.max(1, (int) Math.round(w * (1 - f * f) + (i == h - 1 ? -9 : 0)));
                int off = (int) Math.round(lean * i) - rowW / 2;
                // a solid glass spine (gives the shard its silhouette from afar) with thin pane wings either side and a
                // pane tip: whole rows of solid stained glass read as stacked translucent cubes (dunes client v3)
                boolean tip = f > 0.62;
                Material spine = tint || f < 0.25 ? Material.LIGHT_BLUE_STAINED_GLASS
                        : Geo.hash01(sx, sy + i, sz, 6) < 0.5 ? Material.WHITE_STAINED_GLASS : Material.LIGHT_BLUE_STAINED_GLASS;
                Material wing = tint ? Material.LIGHT_BLUE_STAINED_GLASS_PANE : Material.WHITE_STAINED_GLASS_PANE;
                int po = (int) Math.round(tilt * i);
                for (int k = 0; k < rowW; k++) {
                    Material m = tip ? (f > 0.8 ? Material.WHITE_STAINED_GLASS_PANE : Material.LIGHT_BLUE_STAINED_GLASS_PANE)
                            : k == rowW / 2 ? spine : wing;
                    int px = ax ? sx + off + k : sx + po, pz = ax ? sz + po : sz + off + k;
                    if (!free(r, px, sy + 1 + i, pz)) continue;
                    BlockData d = m.createBlockData();
                    if (d instanceof org.bukkit.block.data.MultipleFacing mf) {
                        // a lone tip pane still spans its sheet (both faces) instead of a thin cross-post
                        boolean lo = k > 0 || rowW == 1, hi = k < rowW - 1 || rowW == 1;
                        if (ax) { mf.setFace(org.bukkit.block.BlockFace.WEST, lo); mf.setFace(org.bukkit.block.BlockFace.EAST, hi); }
                        else { mf.setFace(org.bukkit.block.BlockFace.NORTH, lo); mf.setFace(org.bukkit.block.BlockFace.SOUTH, hi); }
                    }
                    set(r, px, sy + 1 + i, pz, d);
                }
            }
            // half-buried foot: a few solid glass/calcite blocks sunk into the sand under the sheet
            for (int k = -1; k <= 1; k++) {
                int px = ax ? sx + k : sx, pz = ax ? sz : sz + k;
                set(r, px, sy, pz, k == 0 ? Material.CALCITE : tint ? Material.LIGHT_BLUE_STAINED_GLASS : Material.GLASS);
            }
        }
    }

    /** Curved trunk leaning out over the water, drooping fronds. */
    private void palm(LimitedRegion r, int x, int y, int z, SplittableRandom rnd) {
        int h = 5 + rnd.nextInt(4);
        double ang = rnd.nextDouble() * Math.PI * 2;
        double lean = 1.5 + rnd.nextDouble() * 2.5;
        int px = x, pz = z;
        for (int i = 1; i <= h; i++) {
            double f = (double) i / h;
            px = x + (int) Math.round(Math.cos(ang) * lean * f * f);
            pz = z + (int) Math.round(Math.sin(ang) * lean * f * f);
            if (!free(r, px, y + i, pz) && i > 1) return;
            set(r, px, y + i, pz, Material.JUNGLE_LOG);
        }
        int ty = y + h;
        set(r, px, ty + 1, pz, palmLeaves);
        int arms = 6 + rnd.nextInt(3);
        for (int a = 0; a < arms; a++) {
            double fa = a * Math.PI * 2 / arms + rnd.nextDouble() * 0.4;
            int len = 3 + rnd.nextInt(2);
            for (int i = 1; i <= len; i++) {
                int fx = px + (int) Math.round(Math.cos(fa) * i), fz = pz + (int) Math.round(Math.sin(fa) * i);
                int fy = ty + 1 - (i >= len - 1 ? (i - len + 2) : 0);
                if (free(r, fx, fy, fz)) set(r, fx, fy, fz, palmLeaves);
            }
        }
    }

    /** Charred standing snag (or a fallen log) with a few broken branches. */
    private void burnt(LimitedRegion r, int x, int y, int z, SplittableRandom rnd) {
        if (rnd.nextInt(5) == 0) {
            int len = 4 + rnd.nextInt(4);
            boolean alongX = rnd.nextBoolean();
            BlockData log = Material.DARK_OAK_LOG.createBlockData("[axis=" + (alongX ? "x" : "z") + "]");
            for (int i = 0; i < len; i++) {
                int fx = x + (alongX ? i : 0), fz = z + (alongX ? 0 : i);
                if (!free(r, fx, y + 1, fz)) break;
                if (!r.isInRegion(fx, y, fz) || !r.getType(fx, y, fz).isSolid()) break;
                set(r, fx, y + 1, fz, i == len - 1 ? Material.STRIPPED_DARK_OAK_LOG.createBlockData("[axis=" + (alongX ? "x" : "z") + "]") : log);
            }
            return;
        }
        int h = 4 + rnd.nextInt(6);
        int px = x, pz = z;
        double ang = rnd.nextDouble() * Math.PI * 2;
        int lastBranch = -10, lastDir = -1;
        BlockData upLog = Material.DARK_OAK_LOG.createBlockData("[axis=y]");
        for (int i = 1; i <= h; i++) {
            if (i > h / 2 && rnd.nextInt(4) == 0) {
                px += (int) Math.round(Math.cos(ang));
                pz += (int) Math.round(Math.sin(ang));
            }
            if (!free(r, px, y + i, pz)) return;
            set(r, px, y + i, pz, i <= h / 3 ? Material.DARK_OAK_WOOD : i == h ? Material.STRIPPED_DARK_OAK_LOG : Material.DARK_OAK_LOG);
            // snag branches: one at a time (never a pair at one height — that read as a cross), each reaching out a
            // block and then up, like a dead limb, on alternating sides
            if (i > h / 3 && i < h - 1 && i - lastBranch >= 2 && rnd.nextInt(2) == 0) {
                int dir = rnd.nextInt(4);
                if (dir == lastDir) dir = (dir + 1 + rnd.nextInt(3)) % 4;
                int sx = dir == 0 ? 1 : dir == 1 ? -1 : 0, sz = dir == 2 ? 1 : dir == 3 ? -1 : 0;
                BlockData branch = Material.DARK_OAK_LOG.createBlockData("[axis=" + (sx != 0 ? "x" : "z") + "]");
                int bx = px + sx, bz = pz + sz;
                if (free(r, bx, y + i, bz)) {
                    set(r, bx, y + i, bz, branch);
                    int rise = 1 + rnd.nextInt(2);
                    for (int j = 1; j <= rise; j++) {
                        int ox = j == 2 && rnd.nextBoolean() ? sx : 0, oz = ox != 0 ? sz : 0;
                        if (!free(r, bx + ox, y + i + j, bz + oz)) break;
                        set(r, bx + ox, y + i + j, bz + oz, j == rise ? Material.STRIPPED_DARK_OAK_LOG.createBlockData() : upLog);
                        bx += ox;
                        bz += oz;
                    }
                }
                lastBranch = i;
                lastDir = dir;
            }
        }
        // ash ring at the foot
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if ((dx != 0 || dz != 0) && Geo.hash01(x + dx, z + dz, 77) < 0.5 && r.isInRegion(x + dx, y, z + dz)) {
                Material g = r.getType(x + dx, y, z + dz);
                if (g == Material.GRASS_BLOCK || g == Material.PODZOL || g == Material.MUD || g == Material.DIRT || g == Material.COARSE_DIRT)
                    set(r, x + dx, y, z + dz, Geo.hash01(x + dx, z + dz, 78) < 0.5 ? Material.COARSE_DIRT : Material.SOUL_SOIL);
            }
        }
    }

    /** Dripstone column rising from the abyss floor: a 1–2 block thick base tapering into pointed dripstone. */
    private void stalagmite(LimitedRegion r, int x, int y, int z, SplittableRandom rnd) {
        int h = 3 + rnd.nextInt(7);
        int thick = h > 6 ? 2 : 1;
        for (int i = 1; i <= h; i++) {
            double f = (double) i / h;
            if (thick == 2 && f < 0.45) {
                for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++)
                    if (free(r, x + dx, y + i, z + dz) || r.getType(x + dx, y + i, z + dz) == Material.WATER)
                        set(r, x + dx, y + i, z + dz, Geo.hash01(x + dx, y + i, z + dz, 4) < 0.7 ? Material.DRIPSTONE_BLOCK : Material.TUFF);
            } else if (i < h - 1) {
                set(r, x, y + i, z, Material.DRIPSTONE_BLOCK);
            } else if (i == h - 1) {
                set(r, x, y + i, z, stalagFrustum);
            } else {
                set(r, x, y + i, z, stalagTip);
            }
        }
    }

    /** Snow drifts on gentle tundra ground; snow is swept off the roads. */
    private void snow(LimitedRegion r, int bx, int bz, boolean roads) {
        TerrainModel.Column c = roads ? col.get() : null;
        Noise n = model.varNoise();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = bx + dx, z = bz + dz;
                int y = r.getHighestBlockYAt(x, z, HeightMap.WORLD_SURFACE);
                // getHighestBlockYAt returns the highest non-air block
                if (!r.isInRegion(x, y, z)) continue;
                Material m = r.getType(x, y, z);
                if (m != Material.SNOW) continue;
                if (roads) {
                    model.sample(x, z, c);
                    if (c.roadClass > 0 && !c.roadSpan && c.roadD < c.roadHalf + 0.6) {
                        set(r, x, y, z, air);
                        continue;
                    }
                }
                Material below = r.getType(x, y - 1, z);
                if (!below.isOccluding()) continue;
                double v = n.fbm(x + 777, z - 333, 34, 2) * 1.6 + 0.25;
                int layers = (int) Math.floor(1 + Math.max(0, v) * 5.5);
                if (layers > 1) set(r, x, y, z, snowLayer(Math.min(6, layers)));
            }
        }
    }

    /** Hanging roots, dripstone and glow lichen under the sky islands. */
    private void skyUndersides(LimitedRegion r, int bx, int bz, SplittableRandom rnd) {
        TerrainModel.Column c = col.get();
        for (int dz = 0; dz < 16; dz += 1) {
            for (int dx = 0; dx < 16; dx += 1) {
                int x = bx + dx, z = bz + dz;
                double h = Geo.hash01(x, z, 61);
                if (h > 0.16) continue;
                if (!raster.sky(x, z)) continue;
                model.sample(x, z, c);
                if (Double.isNaN(c.skyBottom) || c.skyTop - c.skyBottom < 2) continue;
                int by = (int) Math.ceil(c.skyBottom) - 1;
                if (!free(r, x, by, z) || !r.isInRegion(x, by + 1, z) || !r.getType(x, by + 1, z).isSolid()) continue;
                if (h < 0.05) {
                    int len = 1 + rnd.nextInt(3);
                    for (int i = 0; i < len; i++) set(r, x, by - i, z, i == len - 1 ? hangTip : hangFrustum);
                } else if (h < 0.12) {
                    set(r, x, by, z, hangingRoots);
                } else {
                    set(r, x, by, z, lichenUp);
                }
            }
        }
    }

    private static final BlockData[] SNOW_LAYERS = new BlockData[9];

    private static BlockData snowLayer(int layers) {
        int l = Math.max(1, Math.min(8, layers));
        BlockData d = SNOW_LAYERS[l];
        if (d == null) {
            Snow s = (Snow) Material.SNOW.createBlockData();
            s.setLayers(l);
            SNOW_LAYERS[l] = d = s;
        }
        return d;
    }

    private static double sq(double v) {
        return v * v;
    }
}
