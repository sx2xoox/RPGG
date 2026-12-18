package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Hipped and pyramid roofs over rectangular footprints (docs/WORLD.md §2.3): every side slopes, the corners get outer
 * corner stairs so the hip lines read as clean diagonals, and a square footprint closes to a point (spires, watchtower
 * caps, keep roofs). {@code rise} 2 makes a steep spire: each course is a stair over a full block of the slope family.
 * Uses {@link Roofs.Cover} so ramps (snow, copper weathering) work the same as on gables.
 */
public final class Hips {
    private Hips() {
    }

    /** What a hip roof produced: eave and top heights. */
    public record Result(int eaveY, int topY) {
    }

    /**
     * Hip roof over the wall box x0..x1, z0..z1 (inclusive, outer wall faces) whose wall plate is at {@code plateY};
     * eaves overhang {@code over} blocks on every side. The eave course sits {@code over - 1} below the plate.
     */
    public static Result roof(BlockPlan plan, int x0, int z0, int x1, int z1, int plateY, int over, int rise, Roofs.Cover c) {
        int X0 = x0 - over, X1 = x1 + over, Z0 = z0 - over, Z1 = z1 + over;
        int eaveY = plateY - (over - 1) * rise;
        int w = X1 - X0 + 1, d = Z1 - Z0 + 1;
        int emax = (Math.min(w, d) - 1) / 2;
        boolean even = Math.min(w, d) % 2 == 0;
        int top = eaveY;
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                int dw = x - X0, de = X1 - x, dn = z - Z0, ds = Z1 - z;
                int e = Math.min(Math.min(dw, de), Math.min(dn, ds));
                int y = eaveY + e * rise + (rise - 1);
                top = Math.max(top, y);
                Mat sl = c.slopeAt(x, y, z, e, emax);
                // the ridge (odd span) or the cap over the two top courses (even span)
                if (e == emax && !even) {
                    plan.set(x, y, z, c.ridge());
                    for (int k = 1; k < rise; k++) plan.set(x, y - k, z, c.ridge());
                    continue;
                }
                // uphill directions: away from every edge at the minimum distance
                Dir a = null, b = null;
                if (dw == e) a = Dir.EAST;
                if (de == e) a = pick(a, Dir.WEST);
                if (dn == e) { if (a == null) a = Dir.SOUTH; else b = Dir.SOUTH; }
                if (ds == e) { if (a == null) a = Dir.NORTH; else if (b == null) b = Dir.NORTH; }
                String shape = "straight";
                if (b != null && a != b.opposite()) shape = b == a.cw(1) ? "outer_right" : "outer_left";
                plan.set(x, y, z, sl.stairs(a, false, shape));
                for (int k = 1; k < rise; k++) plan.set(x, y - k, z, sl.block());
                if (e == 0) plan.setIfAbsent(x, y - rise, z, BlockSpec.AIR);
                if (even && e == emax) {
                    Mat capM = c.ramp() != null ? c.ramp()[c.ramp().length - 1] : c.slope();
                    plan.set(x, y + 1, z, capM.slab(false));
                    top = Math.max(top, y + 1);
                }
            }
        }
        return new Result(eaveY, top);
    }

    private static Dir pick(Dir a, Dir b) {
        return a == null ? b : a;
    }

    /** Fills the roof void above the plate with {@code fill} so a hip roof seen from inside has a ceiling. */
    public static void ceiling(BlockPlan plan, int x0, int z0, int x1, int z1, int y, BlockSpec fill) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) plan.setIfAbsent(x, y, z, fill);
    }
}
