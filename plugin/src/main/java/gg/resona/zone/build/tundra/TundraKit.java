package gg.resona.zone.build.tundra;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Keeps;
import gg.resona.zone.build.kit.Megaliths;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.List;
import java.util.Set;

/**
 * Hushed Tundra palettes and small shared pieces (docs/WORLD.md §3.5): the Bellwarden knights' masonry (dark tuff
 * footings, frost-pale calcite brick walls, tuff string courses, dark spruce galleries and spires, blue-and-white
 * heraldry), spruce joinery for houses, the snow lane, waymarker cairns with the old warning post (§1.4) and the
 * common dressing pass (snow on every exposed top, light rule respected).
 */
final class TundraKit {
    private TundraKit() {
    }

    static final String WOOD = "SPRUCE";
    /** Bellwarden heraldry: deep blue field, white bell. */
    static final String BANNER = "BLUE";

    static final Mat[] FOOTING = {Mat.of("COBBLED_DEEPSLATE"), Mat.of("TUFF"), Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF")};
    static final Mat[] WALL = {Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_CALCITE_BRICKS"), Mat.of("POLISHED_CALCITE_BRICKS"),
            Mat.of("POLISHED_CALCITE_BRICKS"), Mat.of("SNOW_BRICKS")};

    /** Dark spruce spire: planks on the slopes, a stripped log ridge (steep, so the snow slides off and the form reads). */
    static final Roofs.Cover SPIRE = new Roofs.Cover(Mat.of("SPRUCE_PLANKS"), BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"), null,
            Mat.of("SPRUCE_PLANKS"), false, new Mat[]{Mat.of("DARK_OAK_PLANKS"), Mat.of("SPRUCE_PLANKS"), Mat.of("SPRUCE_PLANKS")}, 77);

    static final Keeps.Style KEEP = new Keeps.Style(FOOTING, WALL, Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF"), WOOD, SPIRE,
            "GLASS_PANE", BANNER);

    static final House.Trim TRIM = new House.Trim(WOOD,
            new String[]{"COBBLED_DEEPSLATE", "COBBLESTONE", "TUFF", "ANDESITE", "TUFF_BRICKS"}, "COBBLED_DEEPSLATE", "LANTERN",
            new String[]{"COBBLED_DEEPSLATE", "TUFF_BRICKS", "POLISHED_TUFF"},
            new String[]{"POTTED_SPRUCE_SAPLING", "POTTED_FERN", "POTTED_DEAD_BUSH", "POTTED_SPRUCE_SAPLING"});

    /** Paved yard / square: tuff and andesite setts, polished andesite flags, gravel joints, snow at the rim. */
    static final Paths.Style SETTS = new Paths.Style(new Mat[]{Mat.of("TUFF"), Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_ANDESITE"),
            Mat.of("ANDESITE")}, 0.62, "GRAVEL", new String[]{"SNOW_BLOCK", "GRAVEL", "SNOW_BLOCK"}, Mat.of("TUFF_BRICKS"));

    /** Median ground top over a box (a footprint's floor level). */
    static int median(Ground g, int x0, int z0, int x1, int z1) {
        int n = 0;
        int[] v = new int[(x1 - x0 + 1) * (z1 - z0 + 1)];
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) v[n++] = g.top(x, z);
        java.util.Arrays.sort(v, 0, n);
        return v[n / 2];
    }

    /**
     * A waymarker: a dry-stone cairn of tundra rock (snow-capped) beside a weathered warning post — a stripped spruce
     * post with a crossbar and a blue rag (banner) on the side that faces danger, a hanging lantern so it reads at
     * night. Ground at (x, z) from the terrain model.
     */
    static void cairn(BlockPlan plan, Ground g, int x, int z, double h, Dir danger, boolean post, long salt) {
        int gy = g.top(x, z);
        Sculpture s = new Sculpture();
        Megaliths.cairn(s, "rock", x + 0.5, gy + 0.6, z + 0.5, h, 1.5, salt);
        Voxelizer.voxelize(s, Rocks.skin(Frost.ROCK, -999, salt + 1, null, "rock"), plan, new Voxelizer.Options(1.4, Set.of(), gy + 1));
        if (!post) return;
        Dir side = danger.cw(1);
        int px = x + side.dx * 2, pz = z + side.dz * 2;
        int py = g.top(px, pz);
        plan.set(px, py + 1, pz, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
        for (int y = py + 2; y <= py + 4; y++) plan.set(px, y, pz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        plan.set(px + danger.dx, py + 4, pz + danger.dz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(px + danger.dx, py + 3, pz + danger.dz, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(px - danger.dx, py + 4, pz - danger.dz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + danger.opposite().id() + ",half=top,open=true"));
        plan.set(px + side.dx, py + 4, pz + side.dz, BlockSpec.of(BANNER + "_WALL_BANNER", "facing=" + side.id()));
        plan.set(px, py + 5, pz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
    }

    /**
     * Rock outcrop skin for tundra sculptures: calcite on sunlit faces, stone and andesite, tuff in the creases, and
     * snow on every up-facing face that is open to the sky.
     */
    static Skin rock(long salt, Skin other, String... parts) {
        return Rocks.skin(Frost.ROCK, -999, salt, other, parts);
    }

    /** Lays packed snow layers on the yard cells listed (x, z) at their ground (a trodden, uneven surface). */
    static void trodden(BlockPlan plan, Ground g, List<int[]> cells, long salt) {
        for (int[] c : cells) {
            int y = g.top(c[0], c[1]);
            if (plan.get(c[0], y + 1, c[1]) != null) continue;
            double p = Rand.patch(salt, c[0], c[1], 2.2);
            if (p > 0.25) plan.set(c[0], y + 1, c[1], BlockSpec.of("SNOW", "layers=" + (p > 0.6 ? 2 : 1)));
        }
    }

    /**
     * Graded trails and levelled floors cut the snow cap away and leave what lay under it (dirt, gravel) on the new
     * top and on the bank they open. Dress both in snow block: every column whose natural top the plan turned to air
     * gets a snow top where the cut stops, and the faces of neighbouring higher columns that the cut bared (the upper
     * three blocks, where the soil is) are snowed over too. Planned blocks are never replaced. Returns cells set.
     */
    static int dressCuts(BlockPlan plan, Ground g) {
        java.util.Map<Long, Integer> cut = new java.util.HashMap<>();
        for (java.util.Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            if (!e.getValue().isAir()) continue;
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (y != g.top(x, z) || g.wet(x, z)) continue;
            int t = y;
            while (t > y - 24 && plan.get(x, t, z) != null && plan.get(x, t, z).isAir()) t--;
            cut.put(((long) x << 32) | (z & 0xffffffffL), t);
        }
        int n = 0;
        BlockSpec snow = BlockSpec.of("SNOW_BLOCK");
        for (java.util.Map.Entry<Long, Integer> e : cut.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue(), t = e.getValue();
            if (plan.get(x, t, z) == null) {
                plan.set(x, t, z, snow);
                n++;
            }
            for (Dir d : Dir.values()) {
                int nx = x + d.dx, nz = z + d.dz;
                Integer nt = cut.get(((long) nx << 32) | (nz & 0xffffffffL));
                int top = nt != null ? nt : g.top(nx, nz);
                if (g.wet(nx, nz)) continue;
                for (int y = Math.max(t + 1, top - 2); y <= top; y++) {
                    if (plan.get(nx, y, nz) != null) continue;
                    plan.set(nx, y, nz, snow);
                    n++;
                }
            }
        }
        return n;
    }
}
