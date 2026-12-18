package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Pitched roofs over rectangular footprints (docs/WORLD.md §2.4): gables with overhanging eaves and verges, thick
 * thatch eaves, ridge caps, gable infill, and dormers. Pitch is one block per block (stairs), the classic readable
 * Minecraft roof; the eave row drops one below the wall plate so the roof sits on the house instead of perching on it.
 */
public final class Roofs {
    private Roofs() {
    }

    /**
     * Roof covering: {@code slope} stair/slab family, {@code ridge} cap block (full) and {@code eave} edge block (null =
     * slope stairs), {@code gable} infill for the triangles, {@code thatch} = thick hay eaves and ridge.
     */
    public record Cover(Mat slope, BlockSpec ridge, BlockSpec eave, Mat gable, boolean thatch) {
    }

    public static Cover thatch(Mat gable) {
        return new Cover(Mat.of("BAMBOO_MOSAIC"), BlockSpec.of("HAY_BLOCK", "axis=y"), BlockSpec.of("HAY_BLOCK", "axis=y"), gable, true);
    }

    public static Cover shingle(String wood, Mat gable) {
        return new Cover(Mat.of(wood + "_PLANKS"), BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=y"), null, gable, false);
    }

    public static Cover tile(Mat tile, Mat gable) {
        return new Cover(tile, tile.block(), null, gable, false);
    }

    /** What a gable roof produced: the ridge height and the height at each across-index. */
    public record Result(int ridgeY, int eaveY) {
    }

    /**
     * Gable roof over the wall box x0..x1, z0..z1 (inclusive, outer wall faces) whose wall plate is at {@code plateY}.
     * The ridge runs along x when {@code alongX}. Eaves overhang {@code over} blocks; verges overhang 1.
     */
    public static Result gable(BlockPlan plan, int x0, int z0, int x1, int z1, int plateY, boolean alongX, int over,
                               Cover c, long salt) {
        // across axis: z when the ridge runs along x
        int a0 = alongX ? x0 : z0, a1 = alongX ? x1 : z1;    // along
        int c0 = (alongX ? z0 : x0) - over, c1 = (alongX ? z1 : x1) + over;   // across, with eaves
        int span = c1 - c0 + 1;
        int eaveY = plateY - over + 1;
        int ridgeY = eaveY;
        for (int a = a0 - 1; a <= a1 + 1; a++) {
            boolean verge = a == a0 - 1 || a == a1 + 1;
            for (int i = 0; i < span; i++) {
                int e = Math.min(i, span - 1 - i);
                int y = eaveY + e;
                ridgeY = Math.max(ridgeY, y);
                int cross = c0 + i;
                int x = alongX ? a : cross, z = alongX ? cross : a;
                boolean center = span % 2 == 1 && e == span / 2;
                Dir up = alongX ? (i < span / 2 ? Dir.SOUTH : Dir.NORTH) : (i < span / 2 ? Dir.EAST : Dir.WEST);
                if (center) {
                    plan.set(x, y, z, c.ridge());
                    if (c.thatch()) plan.set(x, y + 1, z, c.slope().slab(false));
                } else if (e == 0 && c.eave() != null) {
                    plan.set(x, y, z, c.eave());
                    plan.set(x, y + 1, z, c.slope().stairs(up, false));
                } else {
                    plan.set(x, y, z, c.slope().stairs(up, false));
                    if (c.thatch() && e > 0) {
                        // thatch thickness: a second course under the surface reads as a thick, soft roof edge
                        plan.setIfAbsent(x, y - 1, z, verge ? c.slope().stairs(up.opposite(), true) : BlockSpec.of("HAY_BLOCK", "axis=y"));
                    }
                    if (!c.thatch() && verge && e > 0) plan.setIfAbsent(x, y - 1, z, c.slope().stairs(up.opposite(), true));
                }
                // even spans: a cap over the two ridge stairs
                if (span % 2 == 0 && e == span / 2 - 1) {
                    plan.set(x, y + 1, z, c.thatch() ? c.slope().slab(false) : c.slope().slab(false));
                    ridgeY = Math.max(ridgeY, y + 1);
                }
                // gable triangles (inside the wall line, on the end walls)
                if ((a == a0 || a == a1) && cross > c0 + over - 1 && cross < c1 - over + 1) {
                    for (int yy = plateY + 1; yy < y; yy++) plan.setIfAbsent(x, yy, z, c.gable().block());
                }
            }
        }
        return new Result(ridgeY, eaveY);
    }

    /**
     * A dormer on a gable roof's slope: a small window wall facing {@code out}, cheeks, and a little gable roof. (x, z)
     * is the dormer's centre on the wall line below it, {@code y} the dormer sill height.
     */
    public static void dormer(BlockPlan plan, int x, int y, int z, Dir out, Cover c, Mat wall, String frameLog) {
        Dir side = out.cw(1);
        // face: posts at the sides, a window in the middle, two high
        for (int h = 0; h < 2; h++) {
            plan.set(x + side.dx, y + h, z + side.dz, BlockSpec.of(frameLog, "axis=y"));
            plan.set(x - side.dx, y + h, z - side.dz, BlockSpec.of(frameLog, "axis=y"));
            plan.set(x, y + h, z, BlockSpec.of("GLASS_PANE"));
        }
        // cheeks back into the roof
        for (int d = 1; d <= 3; d++) {
            for (int h = 0; h < 3; h++) {
                int bx = x - out.dx * d, bz = z - out.dz * d;
                plan.set(bx + side.dx, y + h, bz + side.dz, wall.block());
                plan.set(bx - side.dx, y + h, bz - side.dz, wall.block());
                plan.set(bx, y + h, bz, BlockSpec.AIR);
                plan.set(bx, y + h + 1, bz, BlockSpec.AIR);
            }
            plan.set(x - out.dx * d, y - 1, z - out.dz * d, BlockSpec.of("SPRUCE_PLANKS"));
        }
        plan.set(x, y - 1, z, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + out.id() + ",half=top,open=false"));
        // little gable: stairs on both sides meeting over the window
        for (int d = -1; d <= 3; d++) {
            int bx = x - out.dx * d, bz = z - out.dz * d;
            plan.set(bx + side.dx * 2, y + 2, bz + side.dz * 2, c.slope().stairs(side.opposite(), false));
            plan.set(bx - side.dx * 2, y + 2, bz - side.dz * 2, c.slope().stairs(side, false));
            plan.set(bx + side.dx, y + 3, bz + side.dz, c.slope().stairs(side.opposite(), false));
            plan.set(bx - side.dx, y + 3, bz - side.dz, c.slope().stairs(side, false));
            plan.set(bx, y + 4, bz, c.thatch() ? c.slope().slab(false) : c.slope().slab(false));
            plan.set(bx, y + 3, bz, d == -1 ? c.slope().stairs(out.opposite(), true) : (d == 0 ? wall.block() : c.slope().block()));
            if (d >= 0) plan.set(bx, y + 2, bz, d == 0 ? BlockSpec.of(frameLog, "axis=" + (side.dx != 0 ? "x" : "z")) : BlockSpec.AIR);
        }
    }

    /**
     * A stone chimney from {@code y0} up to {@code y1}: mossy rubble at the damp foot, cobble in the stack, a dressed brick
     * crown. About half the chimneys smoke (a lit campfire, a ticking block entity: docs/WORLD.md keeps these per region
     * under 20), the rest wear a brick cap.
     */
    public static void chimney(BlockPlan plan, int x, int z, int y0, int y1, long salt) {
        int h = Math.max(1, y1 - y0);
        for (int y = y0; y <= y1; y++) {
            double t = (y - y0) / (double) h + 0.18 * Rand.patch(salt, x, y, z, 1.6);
            plan.set(x, y, z, BlockSpec.of(t < 0.22 ? "MOSSY_COBBLESTONE" : t < 0.84 ? "COBBLESTONE" : "STONE_BRICKS"));
        }
        if (Rand.u(salt + 1, x, z) < 0.5) {
            plan.set(x, y1 + 1, z, BlockSpec.of("CAMPFIRE", "lit=true,signal_fire=false,facing=north"));
        } else {
            plan.set(x, y1 + 1, z, BlockSpec.of("STONE_BRICK_SLAB", "type=bottom"));
        }
        plan.set(x, y1 + 2, z, BlockSpec.AIR);
    }
}
