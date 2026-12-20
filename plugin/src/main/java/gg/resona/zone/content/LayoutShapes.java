package gg.resona.zone.content;

import gg.resona.zone.model.LayoutShape;
import gg.resona.zone.model.Shape;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.TerrainRaster;
import gg.resona.zone.terrain.WorldBootstrap;
import gg.resona.zone.terrain.WorldLayout;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds {@link LayoutShape}s for {@code {type: layout, region: <id>}} zone shapes (docs/WORLD.md §11.1).
 * Ground regions read the terrain raster's region layer — the same classification the chunk generator and biome
 * provider use — and the sky region (Fallen Belfry) is its islands plus the corridors between linked islands.
 * The raster is shared with the loaded RPG world when there is one; otherwise it is built once from the bundled
 * layout and cached, so content reloads and unit tests pay for it a single time.
 */
final class LayoutShapes {

    private LayoutShapes() {
    }

    private record Terrain(TerrainModel model, TerrainRaster raster, Map<String, Object> rawRegions) {
    }

    private static volatile Terrain cached;

    private static Terrain terrain() {
        Terrain t = cached;
        if (t != null) return t;
        synchronized (LayoutShapes.class) {
            if (cached != null) return cached;
            var service = WorldBootstrap.service();
            TerrainModel model = service != null ? service.model() : new TerrainModel(WorldLayout.bundled());
            TerrainRaster raster = service != null ? service.raster() : new TerrainRaster(model);
            cached = new Terrain(model, raster, rawRegions());
            return cached;
        }
    }

    /** The {@code regions} section of the bundled layout, for the level gradients WorldLayout does not expose. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> rawRegions() {
        try (InputStream in = LayoutShapes.class.getResourceAsStream("/world/layout.yml")) {
            if (in == null) return Map.of();
            Map<String, Object> root = new Yaml().load(in);
            Object regions = root == null ? null : root.get("regions");
            return regions instanceof Map ? (Map<String, Object>) regions : Map.of();
        } catch (RuntimeException | java.io.IOException e) {
            return Map.of();
        }
    }

    /**
     * The shape of layout region {@code region}, or null when the layout has no such region.
     *
     * @param levelMin the zone's level range, used to normalize a {@code level.path} gradient (0 when unset)
     */
    static LayoutShape create(String region, double minY, double maxY, int levelMin, int levelMax) {
        Terrain t = terrain();
        if (region.equals("uncharted")) return uncharted(t, minY, maxY);
        WorldLayout.Region def = t.model().layout.region(region);
        if (def == null) return null;
        LayoutShape.Progress progress = progress(t, region, levelMin, levelMax);
        return def.sky() ? sky(t, region, minY, maxY, progress) : ground(t, def, minY, maxY, progress);
    }

    /**
     * The uncharted sea (docs/WORLD.md §11.1): every column the raster gives no region — the sea more than
     * 200 blocks off the coast and everything outside the layout bounds. It is the complement of the ground
     * regions, so its bounds are infinite and its area is too; zone content gives it priority -1 so any real
     * region (the sky islands above the sea included) wins where they overlap.
     */
    private static LayoutShape uncharted(Terrain t, double minY, double maxY) {
        TerrainRaster raster = t.raster();
        int cell = TerrainRaster.CELL;
        List<Long> samples = new ArrayList<>();
        for (int bz = raster.z0; bz < raster.z0 + raster.h * cell; bz += cell) {
            for (int bx = raster.x0; bx < raster.x0 + raster.w * cell; bx += cell) {
                if (raster.region(bx + cell / 2, bz + cell / 2) == -1) samples.add(pack(bx, bz));
            }
        }
        if (samples.isEmpty()) return null;
        long[] sampleArr = samples.stream().mapToLong(Long::longValue).toArray();
        // Centre on a sample in the south sea off the hub, where a player first meets the fog wall.
        double[] center = {0, 320};
        return new LayoutShape("uncharted",
                (x, z) -> raster.region((int) Math.floor(x), (int) Math.floor(z)) == -1,
                (x, z) -> 0.5, Shape.Bounds.INFINITE, Double.POSITIVE_INFINITY,
                minY, maxY, sampleArr, center[0], center[1]);
    }

    // ------------------------------------------------------------------ ground regions

    private static LayoutShape ground(Terrain t, WorldLayout.Region def, double minY, double maxY,
                                      LayoutShape.Progress progress) {
        TerrainRaster raster = t.raster();
        int index = def.index();
        int cell = TerrainRaster.CELL;
        List<Long> samples = new ArrayList<>();
        long cells = 0;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int bz = raster.z0; bz < raster.z0 + raster.h * cell; bz += cell) {
            for (int bx = raster.x0; bx < raster.x0 + raster.w * cell; bx += cell) {
                if (raster.region(bx + cell / 2, bz + cell / 2) != index) continue;
                cells++;
                minX = Math.min(minX, bx);
                minZ = Math.min(minZ, bz);
                maxX = Math.max(maxX, bx + cell);
                maxZ = Math.max(maxZ, bz + cell);
                // Spawn samples: dry cells off the crater walls and out from under the sky islands
                // (docs/WORLD.md §11.3 — the full exclusion list is still mob-module work).
                if (!raster.wet(bx, bz) && !raster.sky(bx, bz) && gentle(raster, bx, bz)) {
                    samples.add(pack(bx, bz));
                }
            }
        }
        if (cells == 0) return null;
        if (samples.isEmpty()) samples.add(pack((minX + maxX) / 2, (minZ + maxZ) / 2));
        long[] sampleArr = samples.stream().mapToLong(Long::longValue).toArray();
        double[] center = centroid(sampleArr);
        return new LayoutShape(def.id(),
                (x, z) -> raster.region((int) Math.floor(x), (int) Math.floor(z)) == index,
                progress, new Shape.Bounds(minX, minZ, maxX, maxZ), cells * (double) cell * cell,
                minY, maxY, sampleArr, center[0], center[1]);
    }

    /** Whether the ground height barely changes across the neighbouring raster cells (not a cliff or wall). */
    private static boolean gentle(TerrainRaster raster, int bx, int bz) {
        int g = raster.ground(bx, bz);
        if (g == Integer.MIN_VALUE) return false;
        int cell = TerrainRaster.CELL;
        for (int[] d : new int[][]{{cell, 0}, {-cell, 0}, {0, cell}, {0, -cell}}) {
            int n = raster.ground(bx + d[0], bz + d[1]);
            if (n != Integer.MIN_VALUE && Math.abs(n - g) > 10) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ sky region

    private static LayoutShape sky(Terrain t, String region, double minY, double maxY,
                                   LayoutShape.Progress progress) {
        TerrainModel model = t.model();
        List<double[]> discs = new ArrayList<>();       // {x, z, radius} islands and debris islets
        List<double[]> corridors = new ArrayList<>();   // {x0, z0, x1, z1, halfWidth} link bridges
        List<Long> samples = new ArrayList<>();
        double area = 0;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i < model.skyIslandCount(); i++) {
            double[] s = model.skyIslandShape(i);
            double r = s[2] * 1.15;   // the generated rim wanders ±20% around the nominal radius
            discs.add(new double[]{s[0], s[1], r});
            area += Math.PI * r * r;
            minX = Math.min(minX, (int) Math.floor(s[0] - r));
            minZ = Math.min(minZ, (int) Math.floor(s[1] - r));
            maxX = Math.max(maxX, (int) Math.ceil(s[0] + r));
            maxZ = Math.max(maxZ, (int) Math.ceil(s[1] + r));
            // Spawn samples on the island tops, kept off the rim; debris islets contribute their centre only.
            double sampleR = model.skyIslandIsDebris(i) ? 0 : s[2] * 0.7;
            for (int bx = (int) Math.floor(s[0] - sampleR); bx <= s[0] + sampleR; bx += TerrainRaster.CELL) {
                for (int bz = (int) Math.floor(s[1] - sampleR); bz <= s[1] + sampleR; bz += TerrainRaster.CELL) {
                    if (Math.hypot(bx + 2 - s[0], bz + 2 - s[1]) <= sampleR) samples.add(pack(bx, bz));
                }
            }
        }
        for (WorldLayout.Link link : model.layout.links) {
            WorldLayout.SkyIsland a = model.layout.island(link.a()), b = model.layout.island(link.b());
            if (a == null || b == null) continue;
            corridors.add(new double[]{a.x(), a.z(), b.x(), b.z(), 6});
            area += Math.hypot(b.x() - a.x(), b.z() - a.z()) * 12;
        }
        if (samples.isEmpty()) return null;
        long[] sampleArr = samples.stream().mapToLong(Long::longValue).toArray();
        // Centre on the first island (the arrival landing), not the centroid of the whole chain.
        double[] first = discs.getFirst();
        return new LayoutShape(region, (x, z) -> {
            for (double[] d : discs) {
                double dx = x - d[0], dz = z - d[1];
                if (dx * dx + dz * dz <= d[2] * d[2]) return true;
            }
            for (double[] c : corridors) {
                if (segmentDist(x, z, c[0], c[1], c[2], c[3]) <= c[4]) return true;
            }
            return false;
        }, progress, new Shape.Bounds(minX, minZ, maxX, maxZ), area, minY, maxY, sampleArr, first[0], first[1]);
    }

    // ------------------------------------------------------------------ level gradient

    @SuppressWarnings("unchecked")
    private static LayoutShape.Progress progress(Terrain t, String region, int levelMin, int levelMax) {
        Object raw = t.rawRegions().get(region);
        if (!(raw instanceof Map)) return (x, z) -> 0.5;
        Object level = ((Map<String, Object>) raw).get("level");
        if (!(level instanceof Map)) return (x, z) -> 0.5;
        Map<String, Object> lv = (Map<String, Object>) level;
        if (lv.get("path") instanceof List<?> path && path.size() >= 2) {
            double[][] pts = new double[path.size()][3];
            for (int i = 0; i < path.size(); i++) {
                List<?> p = (List<?>) path.get(i);
                pts[i] = new double[]{num(p.get(0)), num(p.get(1)), num(p.get(2))};
            }
            double lo = levelMin > 0 ? levelMin : pts[0][2];
            double hi = levelMax > lo ? levelMax : pts[pts.length - 1][2];
            return (x, z) -> {
                double best = Double.MAX_VALUE, at = pts[0][2];
                for (int i = 0; i + 1 < pts.length; i++) {
                    double[] a = pts[i], b = pts[i + 1];
                    double dx = b[0] - a[0], dz = b[1] - a[1];
                    double len2 = dx * dx + dz * dz;
                    double f = len2 == 0 ? 0 : Math.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / len2, 0, 1);
                    double d = Math.hypot(x - (a[0] + dx * f), z - (a[1] + dz * f));
                    if (d < best) {
                        best = d;
                        at = a[2] + (b[2] - a[2]) * f;
                    }
                }
                return hi > lo ? (at - lo) / (hi - lo) : 0.5;
            };
        }
        if (Boolean.TRUE.equals(lv.get("radial"))) {
            double from = num(lv.get("from")), to = num(lv.get("to"));
            double cx = t.model().layout.crater.cx(), cz = t.model().layout.crater.cz();
            return (x, z) -> from == to ? 0.5 : (from - Math.hypot(x - cx, z - cz)) / (from - to);
        }
        if (lv.get("from") instanceof List<?> from && lv.get("to") instanceof List<?> to) {
            double x0 = num(from.get(0)), z0 = num(from.get(1)), x1 = num(to.get(0)), z1 = num(to.get(1));
            double dx = x1 - x0, dz = z1 - z0, len2 = dx * dx + dz * dz;
            return (x, z) -> len2 == 0 ? 0.5 : ((x - x0) * dx + (z - z0) * dz) / len2;
        }
        return (x, z) -> 0.5;
    }

    // ------------------------------------------------------------------ helpers

    private static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    /** The sample cell nearest the samples' centroid, as a point inside the region. */
    private static double[] centroid(long[] samples) {
        double cx = 0, cz = 0;
        for (long k : samples) {
            cx += (int) (k >> 32);
            cz += (int) k;
        }
        cx /= samples.length;
        cz /= samples.length;
        long best = samples[0];
        double bestD = Double.MAX_VALUE;
        for (long k : samples) {
            double d = Math.hypot((int) (k >> 32) - cx, (int) k - cz);
            if (d < bestD) {
                bestD = d;
                best = k;
            }
        }
        return new double[]{(int) (best >> 32) + 2, (int) best + 2};
    }

    private static double segmentDist(double x, double z, double x0, double z0, double x1, double z1) {
        double dx = x1 - x0, dz = z1 - z0;
        double len2 = dx * dx + dz * dz;
        double f = len2 == 0 ? 0 : Math.clamp(((x - x0) * dx + (z - z0) * dz) / len2, 0, 1);
        return Math.hypot(x - (x0 + dx * f), z - (z0 + dz * f));
    }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0;
    }
}
