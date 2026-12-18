package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.CliffStair;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Scaffold;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Hollow Deep building language (docs/WORLD.md §3.7): deepslate masonry that is wet and broken at the foot and dressed
 * toward the top, tuff for the lighter courses, weathered dark timber and spruce for the miners' works, iron chain,
 * and cold light only — soul lanterns, sea lanterns and verdant froglights (teal = resonance, the moths' light);
 * amethyst and crying obsidian (violet = discord) only where the enemy's mark is. Plus the crater's polar frame:
 * positions are written as (bearing, radius) round the crater centre, because every work here hangs on its wall.
 */
final class DeepKit {
    private DeepKit() {
    }

    static final String SOUL_LANTERN = "SOUL_LANTERN";
    static final Mat DEEP_BRICK = Mat.of("DEEPSLATE_BRICKS");
    static final Mat DEEP_TILE = Mat.of("DEEPSLATE_TILES");
    static final Mat POLISHED = Mat.of("POLISHED_DEEPSLATE");
    static final Mat COBBLED = Mat.of("COBBLED_DEEPSLATE");
    static final Mat TUFF_BRICK = Mat.of("TUFF_BRICKS");
    static final Mat POLISHED_TUFF = Mat.of("POLISHED_TUFF");
    static final Mat BLACKSTONE_BRICK = Mat.of("POLISHED_BLACKSTONE_BRICKS");

    static final Scaffold.Style TIMBER = Scaffold.DARK;
    static final Scaffold.Style PINE = Scaffold.SPRUCE;

    /** Stair treads: tiles and bricks, polished slabs of it worn smooth in the middle. */
    static final CliffStair.Style STAIR = new CliffStair.Style(
            new Mat[]{COBBLED, DEEP_TILE, DEEP_BRICK, POLISHED},
            DEEP_BRICK,
            new String[]{"COBBLED_DEEPSLATE", "COBBLED_DEEPSLATE", "DEEPSLATE", "DEEPSLATE_BRICKS", "DEEPSLATE_BRICKS"},
            new String[]{"DEEPSLATE_BRICKS", "CRACKED_DEEPSLATE_BRICKS", "DEEPSLATE_TILES", "POLISHED_DEEPSLATE", "TUFF_BRICKS"},
            "CHISELED_DEEPSLATE",
            Mat.of("COBBLED_DEEPSLATE"),
            SOUL_LANTERN);

    /** The grand head stair from the notch: lighter tuff courses (the priests' work, older and paler). */
    static final CliffStair.Style HEAD_STAIR = new CliffStair.Style(
            new Mat[]{TUFF_BRICK, POLISHED_TUFF, DEEP_TILE, Mat.of("TUFF")},
            TUFF_BRICK,
            new String[]{"COBBLED_DEEPSLATE", "DEEPSLATE", "TUFF", "TUFF_BRICKS", "TUFF_BRICKS"},
            new String[]{"TUFF_BRICKS", "POLISHED_TUFF", "TUFF", "DEEPSLATE_BRICKS", "CHISELED_TUFF"},
            "CHISELED_TUFF_BRICKS",
            Mat.of("TUFF_BRICKS"),
            SOUL_LANTERN);

    /** Floor trail: chipped deepslate flags over cobbled deepslate, tuff at the ragged edge. */
    static final Paths.Style FLOOR_TRAIL = new Paths.Style(new Mat[]{COBBLED, DEEP_TILE, POLISHED, Mat.of("CRACKED_DEEPSLATE_TILES", null, null, null)},
            0.55, "COBBLED_DEEPSLATE", new String[]{"TUFF", "COBBLED_DEEPSLATE", "GRAVEL"}, COBBLED);

    /** Village lanes on the ledge: tiles and cobble, gravel and tuff at the edge. */
    static final Paths.Style LANE = new Paths.Style(new Mat[]{DEEP_TILE, COBBLED, POLISHED},
            0.45, "TUFF", new String[]{"GRAVEL", "TUFF", "COBBLED_DEEPSLATE"}, COBBLED);

    /** Miners' houses: deepslate plinth, dark oak joinery, soul lanterns, warped roots and mushrooms in the boxes. */
    static final gg.resona.zone.build.kit.House.Trim TRIM = new gg.resona.zone.build.kit.House.Trim("DARK_OAK",
            new String[]{"COBBLED_DEEPSLATE", "DEEPSLATE_BRICKS", "COBBLED_DEEPSLATE", "TUFF", "DEEPSLATE_TILES"}, "COBBLED_DEEPSLATE",
            SOUL_LANTERN, new String[]{"COBBLED_DEEPSLATE", "DEEPSLATE_BRICKS", "POLISHED_DEEPSLATE"},
            new String[]{"POTTED_WARPED_ROOTS", "POTTED_BROWN_MUSHROOM", "POTTED_WARPED_FUNGUS", "POTTED_FERN", "POTTED_RED_MUSHROOM"});

    /** Slate roof: cobbled deepslate at the wet eaves, tiles over the slope, polished at the ridge. */
    static gg.resona.zone.build.kit.Roofs.Cover slate(Mat gable, long salt) {
        Mat[] ramp = {COBBLED, DEEP_TILE, DEEP_TILE, POLISHED};
        return new gg.resona.zone.build.kit.Roofs.Cover(DEEP_TILE, BlockSpec.of("POLISHED_DEEPSLATE"), null, gable, false, ramp, salt);
    }

    /** Board roof: dark oak boards patched with spruce toward the eaves, a stripped log ridge. */
    static gg.resona.zone.build.kit.Roofs.Cover boards(Mat gable, long salt) {
        Mat[] ramp = {Mat.of("SPRUCE_PLANKS"), Mat.of("DARK_OAK_PLANKS"), Mat.of("DARK_OAK_PLANKS"), Mat.of("DARK_OAK_PLANKS")};
        return new gg.resona.zone.build.kit.Roofs.Cover(Mat.of("DARK_OAK_PLANKS"), BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"), null,
                gable, false, ramp, salt);
    }

    // ------------------------------------------------------------------ crater frame

    static double cx(WorldLayout layout) {
        return layout.crater.cx();
    }

    static double cz(WorldLayout layout) {
        return layout.crater.cz();
    }

    /** World point {x, z} at bearing (degrees, 0 = east, 90 = south) and radius from the crater centre. */
    static double[] polar(WorldLayout layout, double angDeg, double r) {
        double a = Math.toRadians(angDeg);
        return new double[]{layout.crater.cx() + r * Math.cos(a), layout.crater.cz() + r * Math.sin(a)};
    }

    static double bearing(WorldLayout layout, double x, double z) {
        return (Math.toDegrees(Math.atan2(z - layout.crater.cz(), x - layout.crater.cx())) + 360) % 360;
    }

    static double radius(WorldLayout layout, double x, double z) {
        return Math.hypot(x - layout.crater.cx(), z - layout.crater.cz());
    }

    // ------------------------------------------------------------------ materials

    /** Masonry: wet, broken cobble at the foot ({@code y <= wetY}), bricks and tiles above, a lighter tuff course near the top. */
    static String masonry(long salt, int x, int y, int z, int wetY, int topY) {
        double p = Rand.patch(salt, x, y, z, 2.4) + 0.3 * Rand.patch(salt + 1, x, y, z, 1.0);
        if (y <= wetY + (int) Math.round(Rand.patch(salt + 2, x, 0, z, 3) * 1.4)) {
            return p > 0.2 ? "COBBLED_DEEPSLATE" : p > -0.4 ? "CRACKED_DEEPSLATE_BRICKS" : "DEEPSLATE";
        }
        if (y >= topY - 1 && p > -0.1) return "TUFF_BRICKS";
        if (p > 0.55) return "DEEPSLATE_TILES";
        if (p < -0.55) return "CRACKED_DEEPSLATE_BRICKS";
        if (p < -0.25) return "POLISHED_DEEPSLATE";
        return "DEEPSLATE_BRICKS";
    }

    /** Rough rubble and natural rock for heaps and spoil: tuff, cobbled deepslate, gravel, a dark basalt fleck. */
    static String rubble(long salt, int x, int y, int z) {
        double p = Rand.patch(salt, x, y, z, 1.8);
        if (p > 0.45) return "TUFF";
        if (p > 0.05) return "COBBLED_DEEPSLATE";
        if (p > -0.4) return "DEEPSLATE";
        return p > -0.7 ? "SMOOTH_BASALT" : "GRAVEL";
    }

    // ------------------------------------------------------------------ small pieces

    /** A soul lantern on a short post: a deepslate wall post {@code h} high on a cobble foot. */
    static void lampPost(BlockPlan plan, int x, int y, int z, int h) {
        plan.set(x, y, z, BlockSpec.of("POLISHED_DEEPSLATE"));
        for (int i = 1; i <= h; i++) plan.set(x, y + i, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
        plan.set(x, y + h + 1, z, BlockSpec.of(SOUL_LANTERN));
    }

    /** A timber lamp pole with an arm and a hanging soul lantern (miners' lights). */
    static void minerLamp(BlockPlan plan, int x, int y, int z, int h, Dir arm) {
        for (int i = 0; i < h; i++) plan.set(x, y + i, z, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x, y + h, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
        plan.set(x + arm.dx, y + h, z + arm.dz, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x + arm.dx, y + h - 1, z + arm.dz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(x + arm.dx, y + h - 2, z + arm.dz, BlockSpec.of(SOUL_LANTERN, "hanging=true"));
    }

    /**
     * The priests' hush mark cut into a face (docs/WORLD.md §3.7 "쉿 표식"): a hooded head over a raised finger — a
     * chiseled deepslate block (head), a polished deepslate wall (the finger) under it, flanked by two candles in the
     * niche below. {@code out} is the direction the face looks.
     */
    static void hushMark(BlockPlan plan, int x, int y, int z, Dir out) {
        plan.set(x, y + 2, z, BlockSpec.of("CHISELED_DEEPSLATE"));
        plan.set(x, y + 1, z, BlockSpec.of("POLISHED_DEEPSLATE"));
        plan.set(x + out.dx, y + 1, z + out.dz, BlockSpec.of("POLISHED_BLACKSTONE_BUTTON", "face=wall,facing=" + out.id()));
        plan.set(x, y, z, BlockSpec.of("CHISELED_POLISHED_BLACKSTONE"));
        Dir side = out.cw(1);
        int nx = x + out.dx, nz = z + out.dz;
        plan.setIfAbsent(nx + side.dx, y, nz + side.dz, BlockSpec.of("CYAN_CANDLE", "candles=2,lit=true"));
        plan.setIfAbsent(nx - side.dx, y, nz - side.dz, BlockSpec.of("WHITE_CANDLE", "candles=1,lit=true"));
    }

    /**
     * A small carved moth over a doorway or on a pillar (the miners' "safe here" mark): body of chiseled deepslate,
     * wings of polished tuff stairs either side, two sea-lantern eye spots — 5 wide, 3 high, set into the face plane
     * running {@code along}, looking {@code out}.
     */
    static void mothMark(BlockPlan plan, int x, int y, int z, Dir along, Dir out) {
        plan.set(x, y, z, BlockSpec.of("CHISELED_DEEPSLATE"));
        plan.set(x, y + 1, z, BlockSpec.of("POLISHED_DEEPSLATE"));
        plan.set(x, y - 1, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
        for (int s = -1; s <= 1; s += 2) {
            Dir d = s < 0 ? along.opposite() : along;
            int wx = x + d.dx, wz = z + d.dz;
            plan.set(wx, y + 1, wz, POLISHED_TUFF.stairs(d.opposite(), false));
            plan.set(wx, y, wz, BlockSpec.of("SEA_LANTERN"));
            plan.set(wx + d.dx, y + 1, wz + d.dz, POLISHED_TUFF.stairs(d.opposite(), true));
            plan.set(wx + d.dx, y, wz + d.dz, POLISHED_TUFF.slab(true));
            plan.set(wx, y - 1, wz, POLISHED_TUFF.stairs(d.opposite(), true));
        }
    }

    /** A cut niche lamp: a soul lantern standing in a one-block recess of a face (cell is the recess). */
    static void niche(BlockPlan plan, int x, int y, int z) {
        plan.set(x, y, z, BlockSpec.of(SOUL_LANTERN));
        plan.set(x, y + 1, z, BlockSpec.of("POLISHED_DEEPSLATE_SLAB", "type=top"));
    }

    /** Ground top at a column (convenience). */
    /** Shared kits hang warm lanterns (camp tents): the deep keeps to cold light, so every one becomes a soul lantern. */
    static void coldLights(BlockPlan plan) {
        List<Map.Entry<Long, BlockSpec>> warm = new ArrayList<>();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) if (e.getValue().material().equals("LANTERN")) warm.add(e);
        for (Map.Entry<Long, BlockSpec> e : warm) {
            long k = e.getKey();
            plan.set(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k), BlockSpec.of(SOUL_LANTERN, e.getValue().state()));
        }
    }

    static int top(Ground g, double x, double z) {
        return g.top((int) Math.floor(x), (int) Math.floor(z));
    }

    /** Glow lichen on the open faces of a block (decoration for damp rock; only into empty cells). */
    static void lichen(BlockPlan plan, int x, int y, int z, Dir face) {
        String f = switch (face) {
            case NORTH -> "north";
            case SOUTH -> "south";
            case EAST -> "east";
            case WEST -> "west";
        };
        plan.setIfAbsent(x + face.dx, y, z + face.dz, BlockSpec.of("GLOW_LICHEN", opposite(f) + "=true"));
    }

    private static String opposite(String f) {
        return switch (f) {
            case "north" -> "south";
            case "south" -> "north";
            case "east" -> "west";
            default -> "east";
        };
    }
}
