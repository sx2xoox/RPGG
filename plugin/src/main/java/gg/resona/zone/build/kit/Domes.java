package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * Domes as signed distance shells voxelized at half-block resolution (docs/WORLD.md §7.1), so their curve steps in
 * stairs and slabs instead of a block staircase: hemispherical, pointed (ogival) and onion profiles over a round base,
 * an optional cylindrical drum with windows, a finial, and skins for plaster, glazed ribs and the Consortium's banded
 * glass. A dome is a hollow shell {@code thick} blocks thick, so its inside reads as a vault from below.
 */
public final class Domes {
    private Domes() {
    }

    public enum Profile { HEMI, POINTED, ONION, SAUCER }

    /** Radius of the profile at height fraction t (0 base .. 1 apex), relative to the base radius. */
    static double radius(Profile p, double t) {
        t = Math.max(0, Math.min(1, t));
        return switch (p) {
            case HEMI, SAUCER -> Math.sqrt(Math.max(0, 1 - t * t));
            case POINTED -> Math.pow(Math.max(0, 1 - Math.pow(t, 1.35)), 0.72);
            case ONION -> (1 + 0.2 * Math.sin(Math.PI * Math.min(1, t / 0.62))) * Math.pow(Math.max(0, 1 - t), 0.62)
                    * (t < 0.62 ? 1 : 1) ;
        };
    }

    /** Solid dome field (base at y0, radius r, height h). */
    public static Sdf solid(double cx, double y0, double cz, double r, double h, Profile p) {
        return (x, y, z) -> {
            double q = Math.hypot(x - cx, z - cz);
            double t = (y - y0) / h;
            if (t < 0) return Math.max(y0 - y, q - r);
            if (t > 1) return Math.hypot(q, y - (y0 + h));
            double R = r * radius(p, t);
            double dt = 0.02;
            double dR = r * (radius(p, Math.min(1, t + dt)) - radius(p, Math.max(0, t - dt))) / (2 * dt * h);
            return (q - R) / Math.sqrt(1 + dR * dR);
        };
    }

    /** Hollow shell of a dome: {@code thick} blocks of masonry, open (not floored) at the base. */
    public static Sdf shell(double cx, double y0, double cz, double r, double h, Profile p, double thick) {
        Sdf outer = solid(cx, y0, cz, r, h, p);
        Sdf inner = solid(cx, y0 - 0.01, cz, Math.max(0.5, r - thick), Math.max(0.5, h - thick), p);
        return (x, y, z) -> Math.max(outer.d(x, y, z), -inner.d(x, y, z));
    }

    /**
     * Builds a dome on base y0 (the first block row of the dome) centred on (cx, cz) — use a .5 centre for odd widths —
     * with the given skin. Returns the voxel result.
     */
    public static Voxelizer.Result build(BlockPlan plan, double cx, double y0, double cz, double r, double h, Profile p,
                                         double thick, Skin skin) {
        Sculpture s = new Sculpture();
        s.add("dome", shell(cx, y0, cz, r, h, p, thick), new double[]{cx - r - 1, y0 - 0.5, cz - r - 1, cx + r + 1, y0 + h + 1, cz + r + 1}, 0);
        return Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(thick + 1.5, Set.of(), (int) Math.floor(y0)));
    }

    /**
     * A cylindrical drum under a dome: a ring of wall {@code h} high from y0 at radius r (blocks whose centre lies in
     * the ring r-1.2..r), with {@code windows} arched slits evenly round it in {@code glass}.
     */
    public static void drum(BlockPlan plan, double cx, int y0, double cz, double r, int h, int windows, Mat wall, Mat band,
                            BlockSpec glass) {
        int R = (int) Math.ceil(r) + 1;
        for (int x = (int) Math.floor(cx - R); x <= (int) Math.ceil(cx + R); x++) {
            for (int z = (int) Math.floor(cz - R); z <= (int) Math.ceil(cz + R); z++) {
                double q = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                if (q > r || q < r - 1.25) continue;
                double a = Math.atan2(z + 0.5 - cz, x + 0.5 - cx);
                double slot = windows <= 0 ? 1 : Math.abs(Math.sin(a * windows / 2.0));
                for (int y = y0; y < y0 + h; y++) {
                    boolean win = windows > 0 && slot < 0.22 && y > y0 && y < y0 + h - 1;
                    plan.set(x, y, z, win ? glass : (y == y0 + h - 1 ? band.block() : wall.block()));
                }
            }
        }
    }

    /** A finial on the apex at (x, y, z): gold knop and a spike (a lightning rod, which never ticks). */
    public static void finial(BlockPlan plan, int x, int y, int z, boolean crescent) {
        plan.set(x, y, z, BlockSpec.of("GOLD_BLOCK"));
        plan.set(x, y + 1, z, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false"));
        if (crescent) plan.set(x, y + 2, z, BlockSpec.of("END_ROD", "facing=up"));
    }

    // ------------------------------------------------------------------ skins

    /**
     * Plaster dome: the finish ramp by lighting (sun-facing crown light, shaded underside of the curve darker), a
     * broad weathering patch; optional ribs ({@code ribs} > 0) in {@code rib} running from base to apex.
     */
    public static Skin plaster(double cx, double cz, Mat[] ramp, int ribs, Mat rib, long salt) {
        return c -> {
            if (ribs > 0) {
                double a = Math.atan2(c.z + 0.5 - cz, c.x + 0.5 - cx);
                double s = Math.abs(Math.sin(a * ribs / 2.0)) * Math.hypot(c.x + 0.5 - cx, c.z + 0.5 - cz);
                if (s < 0.55) return rib;
            }
            double l = Skin.light(c, Rand.patch(salt, c.x, c.y, c.z, 3.5));
            return Skin.ramp(ramp, l);
        };
    }

    /**
     * The Consortium's banded glass: horizontal bands of white, light-blue and cyan stained glass by height, with
     * sandstone ribs (cut sandstone) every 360/ribs degrees and a solid crown cap.
     */
    public static Skin glass(double cx, double y0, double cz, double h, int ribs) {
        Mat white = Mat.of("WHITE_STAINED_GLASS", null, null, null), sky = Mat.of("LIGHT_BLUE_STAINED_GLASS", null, null, null),
                cyan = Mat.of("CYAN_STAINED_GLASS", null, null, null), clear = Mat.of("GLASS", null, null, null),
                rib = Mat.of("CUT_SANDSTONE"), gold = Mat.of("GOLD_BLOCK", null, null, null);
        return c -> {
            double t = (c.y + 0.5 - y0) / h;
            if (t > 0.86) return Mat.of("SMOOTH_SANDSTONE");
            double a = Math.atan2(c.z + 0.5 - cz, c.x + 0.5 - cx);
            double s = Math.abs(Math.sin(a * ribs / 2.0)) * Math.hypot(c.x + 0.5 - cx, c.z + 0.5 - cz);
            if (s < 0.6) return rib;
            int band = (int) Math.floor(t * 7);
            if (t < 0.08) return gold;
            return switch (band) {
                case 0, 1 -> cyan;
                case 2 -> sky;
                case 3 -> white;
                case 4 -> sky;
                case 5 -> clear;
                default -> white;
            };
        };
    }
}
