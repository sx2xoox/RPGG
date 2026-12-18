package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Glass Dunes building language (docs/WORLD.md §3.4): sandstone and plaster wall ramps that darken toward the damp
 * foot and in sheltered corners, red sandstone and terracotta string courses, gilded Consortium trim, and the small
 * things a caravan town is made of — wind-drifted sand against walls, clustered water jars, rugs hung to air, brass
 * lanterns, cushions, crates. Every choice is a pure function of position and a salt; weathering comes from smooth
 * patches ({@link Rand#patch}), never from per-block coin flips.
 */
public final class Desert {
    private Desert() {
    }

    /**
     * A wall finish: {@code ramp} runs dark/rough (foot) → light/smooth (top), {@code band} is the string course,
     * {@code trim} the dressed edge (sills, lintels, parapet copings), {@code accent} a rare inlay (gold, glazed tile).
     */
    public record Finish(Mat[] ramp, Mat band, Mat trim, Mat accent) {
    }

    /** Caravan sandstone: raw sandstone foot, cut sandstone, smooth sandstone face; red sandstone course; gold inlay. */
    public static final Finish SANDSTONE = new Finish(
            new Mat[]{Mat.of("SANDSTONE"), Mat.of("CUT_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE")},
            Mat.of("CUT_RED_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE"), Mat.of("GOLD_BLOCK", null, null, null));

    /** Lime-washed plaster (calcite) over a sandstone footing: the white houses round the oasis. */
    public static final Finish WHITEWASH = new Finish(
            new Mat[]{Mat.of("SANDSTONE"), Mat.of("CALCITE"), Mat.of("SMOOTH_QUARTZ"), Mat.of("SMOOTH_QUARTZ")},
            Mat.of("SMOOTH_SANDSTONE"), Mat.of("SMOOTH_QUARTZ"), Mat.of("LIGHT_BLUE_GLAZED_TERRACOTTA", null, null, null));

    /** Pink-beige earth plaster (white terracotta) with an orange terracotta course: the bazaar quarter. */
    public static final Finish CLAY = new Finish(
            new Mat[]{Mat.of("SMOOTH_RED_SANDSTONE"), Mat.of("WHITE_TERRACOTTA", null, null, null),
                    Mat.of("WHITE_TERRACOTTA", null, null, null), Mat.of("WHITE_TERRACOTTA", null, null, null)},
            Mat.of("ORANGE_TERRACOTTA", null, null, null), Mat.of("SMOOTH_SANDSTONE"), Mat.of("CYAN_GLAZED_TERRACOTTA", null, null, null));

    /** Mud brick over packed earth: the humble yards and stables. */
    public static final Finish MUD = new Finish(
            new Mat[]{Mat.of("PACKED_MUD", null, null, null), Mat.of("MUD_BRICKS"), Mat.of("MUD_BRICKS"), Mat.of("MUD_BRICKS")},
            Mat.of("SMOOTH_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE"), Mat.of("ORANGE_GLAZED_TERRACOTTA", null, null, null));

    /** Red sandstone of the northern mesa edge. */
    public static final Finish RED = new Finish(
            new Mat[]{Mat.of("RED_SANDSTONE"), Mat.of("CUT_RED_SANDSTONE"), Mat.of("SMOOTH_RED_SANDSTONE"), Mat.of("SMOOTH_RED_SANDSTONE")},
            Mat.of("SMOOTH_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE"), Mat.of("GOLD_BLOCK", null, null, null));

    /**
     * Town street: sandstone flags (rough → smooth) bedded in sand, a ragged sand / sandstone fringe. (Red sand in the
     * fringe read from the air as rows of orange dots along every lane — client v3 — so the fringe stays sand-toned.)
     */
    public static final Paths.Style STREET = new Paths.Style(new Mat[]{Mat.of("SANDSTONE"), Mat.of("CUT_SANDSTONE"),
            Mat.of("SMOOTH_SANDSTONE")}, 0.62, "SAND", new String[]{"SAND", "SAND", "SANDSTONE"}, Mat.of("SMOOTH_SANDSTONE"));

    /** Garden walk through the oasis green: packed mud and sandstone flags in grass, coarse dirt fringe. */
    public static final Paths.Style GARDEN = new Paths.Style(new Mat[]{Mat.of("SMOOTH_SANDSTONE"), Mat.of("CUT_SANDSTONE")},
            0.45, "PACKED_MUD", new String[]{"COARSE_DIRT", "PACKED_MUD", "GRASS_BLOCK"}, Mat.of("SMOOTH_SANDSTONE"));

    /**
     * Wall material at a block: the foot ({@code h} 0..1 above the wall base) is darker, a broad weathering patch
     * shifts the ramp a step up or down, and sheltered blocks ({@code shade} 0..1) darken. Never a checker.
     */
    public static Mat wall(Finish f, int x, int y, int z, double h, double shade, long salt) {
        double p = Rand.patch(salt, x, y * 1.4, z, 3.2) * 0.5 + 0.5 * Rand.patch(salt + 1, x, y, z, 7.5);
        double l = 0.15 + 1.1 * Math.min(1, h) - 0.55 * shade + 0.32 * p;
        int i = (int) Math.floor(Math.max(0, Math.min(0.999, l)) * f.ramp().length);
        return f.ramp()[i];
    }

    /** Ground top at (x, z). */
    static int top(Ground g, int x, int z) {
        return g.top(x, z);
    }

    /**
     * Sand blown against a wall: a wedge of sand along a wall face looking {@code out}, from (x, z) for {@code len}
     * blocks along {@code along}, up to {@code h} high, its profile wandering with a patch so no two drifts match. Only
     * fills empty cells.
     */
    public static void drift(BlockPlan plan, Ground g, int x, int z, Dir out, Dir along, int len, int h, long salt) {
        for (int i = 0; i < len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            double env = Math.sin(Math.PI * (i + 0.5) / len);
            double hh = h * env * (0.65 + 0.35 * (Rand.patch(salt, bx, bz, 3.0) + 1) / 2);
            for (int k = 0; k <= (int) Math.ceil(hh) + 1; k++) {
                int cx = bx + out.dx * k, cz = bz + out.dz * k;
                int G = g.top(cx, cz);
                double col = hh - k * 0.9;
                if (col <= 0.25) break;
                int full = (int) Math.floor(col);
                for (int y = 1; y <= full; y++) plan.setIfAbsent(cx, G + y, cz, BlockSpec.of("SAND"));
                if (col - full > 0.4) plan.setIfAbsent(cx, G + full + 1, cz, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
            }
        }
    }

    /** A cluster of 2–5 water jars and pots on ground top y at (x, z): decorated pots, flower pots, a cauldron. */
    public static void jars(BlockPlan plan, int x, int y, int z, long salt) {
        int n = 2 + (int) (Rand.u(salt, x, z) * 4);
        int[][] off = {{0, 0}, {1, 0}, {0, 1}, {-1, 0}, {1, 1}, {0, -1}};
        Dir[] f = Dir.values();
        for (int i = 0; i < n; i++) {
            int bx = x + off[i][0], bz = z + off[i][1];
            if (plan.get(bx, y + 1, bz) != null) continue;
            double r = Rand.u(salt + 1, bx, bz);
            if (r < 0.55) plan.set(bx, y + 1, bz, BlockSpec.of("DECORATED_POT", "facing=" + f[(int) (Rand.u(salt + 2, bx, bz) * 4)].id()));
            else if (r < 0.8) plan.set(bx, y + 1, bz, BlockSpec.of(Rand.u(salt + 3, bx, bz) < 0.5 ? "POTTED_DEAD_BUSH" : "POTTED_CACTUS"));
            else if (r < 0.9) plan.set(bx, y + 1, bz, BlockSpec.of("CAULDRON"));
            else plan.set(bx, y + 1, bz, BlockSpec.of("FLOWER_POT"));
        }
    }

    /** A small cargo heap: barrels, a crate (planks), a sack (hay or brown wool), perhaps a pot on top. */
    public static void cargo(BlockPlan plan, int x, int y, int z, Dir along, long salt) {
        int n = 2 + (int) (Rand.u(salt, x, z) * 3);
        for (int i = 0; i < n; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            double r = Rand.u(salt + 1, bx, bz);
            if (r < 0.4) plan.set(bx, y + 1, bz, BlockSpec.of("BARREL", "facing=" + (r < 0.2 ? "up" : along.cw(1).id()) + ",open=false"));
            else if (r < 0.65) plan.set(bx, y + 1, bz, BlockSpec.of("JUNGLE_PLANKS"));
            else if (r < 0.85) plan.set(bx, y + 1, bz, BlockSpec.of("BROWN_WOOL"));
            else plan.set(bx, y + 1, bz, BlockSpec.of("HAY_BLOCK", "axis=" + (along.dx != 0 ? "x" : "z")));
            if (i == 0 && Rand.u(salt + 2, bx, bz) < 0.55) {
                plan.set(bx, y + 2, bz, Rand.u(salt + 3, bx, bz) < 0.5 ? BlockSpec.of("DECORATED_POT", "facing=north")
                        : BlockSpec.of(Rand.pick(salt + 4, bx, RUGS) + "_CARPET"));
            }
        }
    }

    /** Rug colours of the caravan trade (orange, red, yellow, cyan, white, brown, light blue). */
    public static final String[] RUGS = {"ORANGE", "RED", "YELLOW", "CYAN", "WHITE", "BROWN", "LIGHT_BLUE", "MAGENTA"};

    /**
     * A rug laid on floor y (carpets one row above the floor block) over x0..x1, z0..z1 with a border colour and a
     * field colour; only into empty or air cells.
     */
    public static void rug(BlockPlan plan, int x0, int z0, int x1, int z1, int y, long salt) {
        String field = Rand.pick(salt, 1, RUGS), border = Rand.pick(salt, 2, RUGS);
        if (border.equals(field)) border = "WHITE";
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                BlockSpec at = plan.get(x, y, z);
                if (at != null && !at.isAir()) continue;
                boolean edge = x == Math.min(x0, x1) || x == Math.max(x0, x1) || z == Math.min(z0, z1) || z == Math.max(z0, z1);
                plan.set(x, y, z, BlockSpec.of((edge ? border : field) + "_CARPET"));
            }
        }
    }

    /** A hanging brass lantern under a ceiling block at (x, y, z): chain then lantern (light 15 at y - 2). */
    public static void hangLantern(BlockPlan plan, int x, int y, int z, int chain) {
        for (int i = 1; i <= chain; i++) plan.set(x, y - i, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(x, y - chain - 1, z, BlockSpec.of("LANTERN", "hanging=true"));
    }

    /**
     * A desert lamp post: a sandstone wall-post shaft on a slab plinth, a cut sandstone head and a lantern under a
     * little canopy of trapdoors on each side (light at y + 3). Height 4.
     */
    public static void lampPost(BlockPlan plan, int x, int y, int z, long salt) {
        plan.set(x, y + 1, z, BlockSpec.of("SANDSTONE_WALL"));
        plan.set(x, y + 2, z, BlockSpec.of("SANDSTONE_WALL"));
        plan.set(x, y + 3, z, BlockSpec.of("LANTERN", "hanging=false"));
        plan.set(x, y + 4, z, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
        for (Dir d : Dir.values()) {
            plan.setIfAbsent(x + d.dx, y + 3, z + d.dz, BlockSpec.of("JUNGLE_TRAPDOOR", "facing=" + d.id() + ",half=top,open=true"));
        }
    }

    /** A cushion seat: a coloured wool pouf on a slab plinth, sometimes a carpet thrown over it. */
    public static void cushion(BlockPlan plan, int x, int y, int z, long salt) {
        String c = Rand.pick(salt, x * 31 + z, RUGS);
        plan.set(x, y + 1, z, Rand.u(salt + 1, x, z) < 0.5 ? BlockSpec.of(c + "_CARPET") : BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
    }

    /** A low trough of water for camels along {@code along} (cauldron-like: a sandstone rim around still water). */
    public static void trough(BlockPlan plan, int x, int y, int z, Dir along, int len) {
        Dir side = along.cw(1);
        for (int i = -1; i <= len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            for (int s = -1; s <= 1; s++) {
                int cx = bx + side.dx * s, cz = bz + side.dz * s;
                boolean rim = i == -1 || i == len || s != 0;
                plan.set(cx, y, cz, BlockSpec.of("SANDSTONE"));
                plan.set(cx, y + 1, cz, rim ? BlockSpec.of("SMOOTH_SANDSTONE") : BlockSpec.of("WATER", "level=0"));
            }
        }
    }
}
