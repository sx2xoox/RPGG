package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Snow and ice dressing for the Hushed Tundra (docs/WORLD.md §3.5, §2.2): snow-capped rock, snowy roof covers, snow
 * lying on every exposed top of a finished plan, icicle fringes under eaves and ledges, ice crystals, snow drifts and
 * frozen-ground paving. Light rule: no snow layer or plain ice within reach of a block light above 11 (the dusting
 * pass keeps clear of lanterns, campfires and froglights it finds in the plan).
 */
public final class Frost {
    private Frost() {
    }

    /** Tundra rock: tuff in the creases, andesite and stone, calcite on lit faces; snow on every sheltered top. */
    public static final Rocks.Palette ROCK = new Rocks.Palette(
            new Mat[]{Mat.of("TUFF"), Mat.of("ANDESITE"), Mat.of("STONE"), Mat.of("CALCITE")},
            Mat.of("SNOW_BLOCK", null, null, null), Mat.of("TUFF"), null, Mat.of("STONE"));

    /** Darker crag rock (pillars, cliffs): deepslate and tuff with stone highlights, snow tops. */
    public static final Rocks.Palette CRAG = new Rocks.Palette(
            new Mat[]{Mat.of("COBBLED_DEEPSLATE"), Mat.of("TUFF"), Mat.of("DEEPSLATE", null, null, null), Mat.of("STONE"),
                    Mat.of("ANDESITE")},
            Mat.of("SNOW_BLOCK", null, null, null), Mat.of("COBBLED_DEEPSLATE"), null, Mat.of("DEEPSLATE", null, null, null));

    /** Frozen-ground street: gravel bed, andesite and tuff flags, snow-dusted fringe (WORLD.md §2.5). */
    public static final Paths.Style STREET = new Paths.Style(new Mat[]{Mat.of("TUFF"), Mat.of("ANDESITE"), Mat.of("POLISHED_ANDESITE"),
            Mat.of("STONE")}, 0.42, "GRAVEL", new String[]{"SNOW_BLOCK", "COARSE_DIRT", "GRAVEL", "SNOW_BLOCK"}, Mat.of("ANDESITE"));

    /** Trodden snow lane: packed snow, gravel spots, snow fringe. */
    public static final Paths.Style LANE = new Paths.Style(new Mat[]{Mat.of("GRAVEL", null, null, null), Mat.of("ANDESITE")}, 0.18,
            "SNOW_BLOCK", new String[]{"SNOW_BLOCK", "SNOW_BLOCK", "GRAVEL"}, Mat.of("ANDESITE"));

    /** Mountain steps: andesite and tuff brick flags, snow between, andesite stairs. */
    public static final Paths.Style STEPS = new Paths.Style(new Mat[]{Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF"), Mat.of("POLISHED_ANDESITE"),
            Mat.of("ANDESITE")}, 0.7, "GRAVEL", new String[]{"SNOW_BLOCK", "SNOW_BLOCK", "GRAVEL"}, Mat.of("POLISHED_ANDESITE"));

    /**
     * Snow-laden roof: dark wood at the drip edge and in patches where the snow slid off, calcite (rough, frost-white)
     * over the slopes, a snow-block ridge. Picked by course height and broad patches, never a per-block mix.
     */
    public static Roofs.Cover snowRoof(String wood, Mat gable, long salt) {
        Mat w = Mat.of(wood + "_PLANKS");
        Mat[] ramp = {w, Mat.of("CALCITE"), Mat.of("CALCITE"), Mat.of("CALCITE"), Mat.of("CALCITE")};
        return new Roofs.Cover(w, BlockSpec.of("SNOW_BLOCK"), null, gable, false, ramp, salt);
    }

    /** Bare wood roof (spire tops, small canopies where snow would hide the form). */
    public static Roofs.Cover woodRoof(String wood, Mat gable) {
        return new Roofs.Cover(Mat.of(wood + "_PLANKS"), BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=y"), null, gable, false);
    }

    // ------------------------------------------------------------------ ice

    /** One icicle hanging below (x, y + 1, z): {@code len} 1–4 blocks from y downward, thick root to tip. */
    public static void icicle(BlockPlan plan, int x, int y, int z, int len) {
        String[] seq = switch (len) {
            case 1 -> new String[]{"tip"};
            case 2 -> new String[]{"frustum", "tip"};
            case 3 -> new String[]{"base", "frustum", "tip"};
            default -> new String[]{"base", "middle", "frustum", "tip"};
        };
        for (int i = 0; i < seq.length; i++) {
            if (plan.get(x, y - i, z) != null && !plan.get(x, y - i, z).isAir()) return;
            plan.set(x, y - i, z, BlockSpec.of("ICICLE", "attached=" + (i == 0 && seq.length >= 3) + ",thickness=" + seq[i]
                    + ",vertical_direction=down,waterlogged=false"));
        }
    }

    /** An ice crystal growing out of a face ({@code facing} = the way it points). */
    public static void crystal(BlockPlan plan, int x, int y, int z, String facing) {
        plan.set(x, y, z, BlockSpec.of("ICE_CRYSTAL", "facing=" + facing + ",waterlogged=false"));
    }

    /**
     * An icicle fringe under the line (x0, z0) → (x1, z1) at height {@code y} (the underside cells, i.e. one below the
     * eave blocks): lengths 0–{@code max} by a slow wave plus hash, so the fringe has clusters and gaps, never a comb.
     */
    public static void fringe(BlockPlan plan, int x0, int z0, int x1, int z1, int y, int max, long salt) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
        for (int i = 0; i <= n; i++) {
            int x = n == 0 ? x0 : x0 + Math.round((x1 - x0) * i / (float) n);
            int z = n == 0 ? z0 : z0 + Math.round((z1 - z0) * i / (float) n);
            double wave = 0.5 + 0.5 * Rand.patch(salt, x, z, 3.0);
            double h = Rand.u(salt + 1, x, y, z);
            int len = (int) Math.floor(wave * (max + 0.99) * (0.45 + 0.55 * h));
            if (wave < 0.3 || h < 0.25) continue;
            if (len > 0) icicle(plan, x, y, z, Math.min(max, len));
        }
    }

    // ------------------------------------------------------------------ snow

    /** Columns to keep bare of snow (roads, shrine floors). */
    @FunctionalInterface
    public interface Mask {
        boolean bare(int x, int z);
    }

    /**
     * Lays snow on every exposed top of the plan above the ground (full blocks, top slabs, upside-down stairs, leaves,
     * fence/wall posts are skipped): one layer, two in drifts on the {@code windward} side of patches. Cells within
     * reach of a strong light (>= 14 at distance <= 3, 12–13 at <= 1) keep bare. Call after the plan is complete.
     */
    public static int dust(BlockPlan plan, Ground g, long salt, double cover, Mask mask) {
        List<int[]> lights = new ArrayList<>();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            int l = light(e.getValue());
            if (l >= 12) {
                long k = e.getKey();
                lights.add(new int[]{BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k), l});
            }
        }
        // a coarse light grid so each candidate checks only nearby sources
        Map<Long, List<int[]>> grid = new java.util.HashMap<>();
        for (int[] l : lights) grid.computeIfAbsent(cell(l[0] >> 3, l[2] >> 3), k -> new ArrayList<>()).add(l);
        List<long[]> add = new ArrayList<>();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            BlockSpec b = e.getValue();
            if (!topSurface(b)) continue;
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            BlockSpec above = plan.get(x, y + 1, z);
            if (above != null && !above.isAir()) continue;
            if (y < g.top(x, z)) continue;
            if (mask != null && mask.bare(x, z)) continue;
            if (Rand.patch(salt, x, y, z, 3.0) * 0.5 + 0.5 > cover) continue;
            if (nearLight(grid, x, y + 1, z)) continue;
            int layers = Rand.patch(salt + 1, x, y, z, 4.0) > 0.35 ? 2 : 1;
            add.add(new long[]{x, y + 1, z, layers});
        }
        for (long[] a : add) plan.set((int) a[0], (int) a[1], (int) a[2], BlockSpec.of("SNOW", "layers=" + a[3]));
        return add.size();
    }

    private static long cell(int a, int b) {
        return ((long) a << 32) ^ (b & 0xffffffffL);
    }

    private static boolean nearLight(Map<Long, List<int[]>> grid, int x, int y, int z) {
        for (int gx = (x >> 3) - 1; gx <= (x >> 3) + 1; gx++) {
            for (int gz = (z >> 3) - 1; gz <= (z >> 3) + 1; gz++) {
                List<int[]> ls = grid.get(cell(gx, gz));
                if (ls == null) continue;
                for (int[] l : ls) {
                    int d = Math.abs(l[0] - x) + Math.abs(l[1] - y) + Math.abs(l[2] - z);
                    if (l[3] - d > 11) return true;
                }
            }
        }
        return false;
    }

    /** Whether snow can lie on top of this block. */
    static boolean topSurface(BlockSpec b) {
        String m = b.material();
        if (m.endsWith("_LEAVES")) return true;
        if (m.contains("ICE") || m.contains("GLASS") || m.equals("SNOW") || m.contains("LANTERN") || m.contains("FROGLIGHT")
                || m.contains("GLOWSTONE") || m.contains("CAMPFIRE") || m.equals("HAY_BLOCK") || m.contains("BARREL")
                || m.contains("CHEST") || m.contains("CRAFTING") || m.contains("FURNACE") || m.contains("WOOL") || m.endsWith("_LOG")
                || m.endsWith("_WOOD")) {
            return m.endsWith("_LOG") || m.endsWith("_WOOD") || m.contains("WOOL") || m.contains("BARREL") || m.equals("HAY_BLOCK");
        }
        if (m.endsWith("_SLAB")) return "top".equals(b.prop("type")) || "double".equals(b.prop("type"));
        if (m.endsWith("_STAIRS")) return "top".equals(b.prop("half"));
        return b.isFullSolid();
    }

    /**
     * Final pass for a frozen plan: every snow layer or plain ice cell that a light in the plan would melt (block
     * light above 11 there) becomes air (snow) or packed ice (ice). Call last, after drifts and trodden snow.
     */
    public static int thaw(BlockPlan plan) {
        List<int[]> lights = new ArrayList<>();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            int l = light(e.getValue());
            if (l > 11) lights.add(new int[]{BlockPlan.keyX(e.getKey()), BlockPlan.keyY(e.getKey()), BlockPlan.keyZ(e.getKey()), l});
        }
        if (lights.isEmpty()) return 0;
        Map<Long, List<int[]>> grid = new HashMap<>();
        for (int[] l : lights) grid.computeIfAbsent(cell(l[0] >> 3, l[2] >> 3), k -> new ArrayList<>()).add(l);
        List<long[]> hits = new ArrayList<>();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            String m = e.getValue().material();
            if (!m.equals("SNOW") && !m.equals("ICE")) continue;
            int x = BlockPlan.keyX(e.getKey()), y = BlockPlan.keyY(e.getKey()), z = BlockPlan.keyZ(e.getKey());
            boolean melt = false;
            for (int gx = (x >> 3) - 1; gx <= (x >> 3) + 1 && !melt; gx++) {
                for (int gz = (z >> 3) - 1; gz <= (z >> 3) + 1 && !melt; gz++) {
                    for (int[] l : grid.getOrDefault(cell(gx, gz), List.of())) {
                        if (l[3] - (Math.abs(l[0] - x) + Math.abs(l[1] - y) + Math.abs(l[2] - z)) > 11) {
                            melt = true;
                            break;
                        }
                    }
                }
            }
            if (melt) hits.add(new long[]{x, y, z, m.equals("ICE") ? 1 : 0});
        }
        for (long[] h : hits) plan.set((int) h[0], (int) h[1], (int) h[2], h[3] == 1 ? BlockSpec.of("PACKED_ICE") : BlockSpec.AIR);
        return hits.size();
    }

    /** Block light emitted by a spec (0 when none), for the light rule. */
    public static int light(BlockSpec b) {
        String m = b.material();
        if (m.equals("SOUL_LANTERN") || m.equals("SOUL_CAMPFIRE") || m.equals("SOUL_TORCH") || m.equals("SOUL_WALL_TORCH")) return 10;
        if (m.endsWith("LANTERN") || m.endsWith("FROGLIGHT") || m.equals("GLOWSTONE") || m.equals("SHROOMLIGHT")
                || m.equals("CAMPFIRE") || m.equals("BEACON") || m.equals("JACK_O_LANTERN") || m.endsWith("COPPER_BULB")) return 15;
        if (m.equals("TORCH") || m.equals("WALL_TORCH")) return 14;
        if (m.equals("LIGHT")) {
            String lv = b.prop("level");
            return lv == null ? 15 : Integer.parseInt(lv);
        }
        return 0;
    }

    /**
     * A wind-built snow drift against something at (x, z) running {@code len} blocks along {@code along} out of the
     * lee: layers rise to {@code h} (1–8) near the obstacle and taper off, edges ragged.
     */
    public static void drift(BlockPlan plan, Ground g, int x, int z, Dir out, Dir along, int len, int h, long salt) {
        for (int i = 0; i < len; i++) {
            for (int j = -2; j <= 2; j++) {
                int cx = x + out.dx * i + along.dx * j, cz = z + out.dz * i + along.dz * j;
                double t = 1 - i / (double) len;
                double side = 1 - Math.abs(j) / 3.0;
                int layers = (int) Math.round(h * t * side + Rand.patch(salt, cx, cz, 2.0));
                if (layers <= 0) continue;
                int y = g.top(cx, cz) + 1;
                if (plan.get(cx, y, cz) != null || plan.get(cx, y - 1, cz) != null && !topSurface(plan.get(cx, y - 1, cz))) continue;
                plan.set(cx, y, cz, layers >= 8 ? BlockSpec.of("SNOW_BLOCK") : BlockSpec.of("SNOW", "layers=" + layers));
            }
        }
    }
}
