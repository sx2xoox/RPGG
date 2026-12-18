package gg.resona.zone.build.fields;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * Reedpipe's tower windmill (docs/WORLD.md §3.2): a round, tapering stone tower (mossy cobble at the foot grading to
 * stone bricks), a boat-shaped timber cap, and four lattice sails with white cloth, 22 blocks to the top sail tip. The
 * tower is sculpted and voxelized so its taper steps at half-block resolution and its hollow core stays empty inside.
 */
final class Windmill {
    private Windmill() {
    }

    static final int TOWER = 14;

    /** Builds the mill on ground top {@code G} at (x, z) with its sails facing {@code face}. Returns the door cell. */
    static int[] build(BlockPlan plan, int x, int z, int G, Dir face, long salt) {
        double cx = x + 0.5, cz = z + 0.5;
        double y0 = G + 0.5, y1 = G + 1 + TOWER;
        Sculpture s = new Sculpture();
        Sdf tower = (px, py, pz) -> {
            double t = Math.max(0, Math.min(1, (py - y0) / (y1 - y0)));
            double r = 5.3 - 1.5 * t + 0.25 * Math.sin(t * Math.PI);
            double side = Math.hypot(px - cx, pz - cz) - r;
            return Math.max(side, Math.max(y0 - 1.5 - py, py - y1));
        };
        s.add("tower", tower, new double[]{cx - 6, y0 - 2, cz - 6, cx + 6, y1 + 1, cz + 6}, 0);
        // string courses: slight rings at a third and two thirds
        for (double ry : new double[]{G + 5.2, G + 10.2}) {
            double t = (ry - y0) / (y1 - y0);
            double r = 5.3 - 1.5 * t + 0.25 * Math.sin(t * Math.PI) + 0.45;
            s.add("course", (px, py, pz) -> Math.max(Math.hypot(px - cx, pz - cz) - r, Math.abs(py - ry) - 0.5),
                    new double[]{cx - 6, ry - 1, cz - 6, cx + 6, ry + 1, cz + 6}, 0);
        }
        // cap: a rounded timber hood, longer toward the sails
        double hx = face.dx, hz = face.dz;
        Sdf cap = Sdfs.ellipsoid(cx + hx * 0.8, y1 + 0.6, cz + hz * 0.8, Math.abs(hx) > 0 ? 5.0 : 4.3, 3.7, Math.abs(hz) > 0 ? 5.0 : 4.3);
        Sdf capCut = (px, py, pz) -> Math.max(cap.d(px, py, pz), y1 - 0.4 - py);
        s.add("cap", capCut, new double[]{cx - 6.5, y1 - 1, cz - 6.5, cx + 6.5, y1 + 5, cz + 6.5}, 0);
        Mat[] low = {Mat.of("MOSSY_COBBLESTONE"), Mat.of("COBBLESTONE"), Mat.of("MOSSY_COBBLESTONE"), Mat.of("COBBLESTONE")};
        Mat[] mid = {Mat.of("COBBLESTONE"), Mat.of("STONE_BRICKS"), Mat.of("MOSSY_STONE_BRICKS"), Mat.of("STONE_BRICKS")};
        Mat[] high = {Mat.of("MOSSY_STONE_BRICKS"), Mat.of("STONE_BRICKS"), Mat.of("STONE_BRICKS"), Mat.of("CRACKED_STONE_BRICKS", null, null, null)};
        Mat capMat = Mat.of("SPRUCE_PLANKS"), capDark = Mat.of("DARK_OAK_PLANKS");
        Skin skin = c -> {
            if (c.part.equals("cap")) return c.ny < 0.3 ? capDark : (Rand.patch(salt, c.x, c.y, c.z, 2) > 0.3 ? capDark : capMat);
            if (c.part.equals("course")) return Mat.of("POLISHED_ANDESITE");
            double h = (c.y - G) / (double) TOWER + 0.18 * Rand.patch(salt + 1, c.x, c.y, c.z, 2.5);
            Mat[] r = h < 0.33 ? low : h < 0.66 ? mid : high;
            return r[(int) Math.min(3, Math.max(0, (Rand.patch(salt + 2, c.x, c.y * 0.4, c.z, 1.6) * 0.5 + 0.5) * 4))];
        };
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), G - 1));
        // hollow inside: clear the core and lay a floor
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int y = G + 1; y <= G + TOWER - 1; y++) {
                    double t = (y + 0.5 - y0) / (y1 - y0);
                    double r = 5.3 - 1.5 * t + 0.25 * Math.sin(t * Math.PI) - 1.6;
                    if (Math.hypot(dx, dz) < r) plan.set(x + dx, y, z + dz, BlockSpec.AIR);
                }
                if (Math.hypot(dx, dz) < 4.2) plan.set(x + dx, G, z + dz, BlockSpec.of("SPRUCE_PLANKS"));
            }
        }
        // a mezzanine floor and ladder
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (Math.hypot(dx, dz) < 3.0) plan.set(x + dx, G + 7, z + dz, BlockSpec.of("SPRUCE_SLAB", "type=top"));
        Dir back = face.opposite();
        int lx = x + back.dx * 2, lz = z + back.dz * 2;
        for (int y = G + 1; y <= G + 8; y++) plan.set(lx, y, lz, BlockSpec.of("LADDER", "facing=" + face.id()));
        plan.set(lx + back.dx, G + 1, lz + back.dz, BlockSpec.of("STONE_BRICKS"));
        plan.set(x, G + 6, z, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(x + 1, G + 1, z, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(x - 1, G + 1, z + 1, BlockSpec.of("HAY_BLOCK", "axis=y"));
        // door on the side away from the sails (sideways to the road), windows up the tower
        Dir doorSide = face.cw(1);
        int dX = x, dZ = z;
        for (int i = 0; i < 7; i++) {
            if (!vox.solid(dX + doorSide.dx, G + 1, dZ + doorSide.dz) && i > 2) break;
            dX += doorSide.dx;
            dZ += doorSide.dz;
        }
        plan.set(dX, G + 1, dZ, BlockSpec.of("SPRUCE_DOOR", "facing=" + doorSide.opposite().id() + ",half=lower,hinge=left,open=false"));
        plan.set(dX, G + 2, dZ, BlockSpec.of("SPRUCE_DOOR", "facing=" + doorSide.opposite().id() + ",half=upper,hinge=left,open=false"));
        plan.set(dX, G + 3, dZ, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=" + (doorSide.dx != 0 ? "z" : "x")));
        plan.set(dX - doorSide.dx, G + 1, dZ - doorSide.dz, BlockSpec.AIR);
        plan.set(dX - doorSide.dx, G + 2, dZ - doorSide.dz, BlockSpec.AIR);
        plan.set(dX + doorSide.dx, G + 1, dZ + doorSide.dz, BlockSpec.AIR);
        plan.set(dX + doorSide.dx, G + 2, dZ + doorSide.dz, BlockSpec.AIR);
        plan.set(dX + doorSide.dx, G + 4, dZ + doorSide.dz, BlockSpec.of("SPRUCE_SLAB", "type=top"));
        gg.resona.zone.build.kit.Props.wallLantern(plan, dX + doorSide.cw(1).dx, G + 3, dZ + doorSide.cw(1).dz, doorSide, "SPRUCE");
        for (int[] wv : new int[][]{{G + 4, 0}, {G + 9, 2}, {G + 12, 1}}) {
            Dir wd = Dir.values()[(face.ordinal() + wv[1] + 1) % 4];
            int wx = x, wz = z;
            for (int i = 0; i < 7; i++) {
                wx += wd.dx;
                wz += wd.dz;
                if (vox.solid(wx, wv[0], wz) && !vox.solid(wx + wd.dx, wv[0], wz + wd.dz)) break;
            }
            plan.set(wx, wv[0], wz, BlockSpec.of("GLASS_PANE"));
            plan.set(wx, wv[0] + 1, wz, BlockSpec.of("STONE_BRICK_STAIRS", "facing=" + wd.opposite().id() + ",half=top,shape=straight"));
        }
        // axle and sails: hub 3 out in front of the cap at the sail height
        int hubY = (int) Math.floor(y1) + 1;
        Dir side = face.cw(1);
        int ax = x, az = z;
        for (int i = 1; i <= 5; i++) {
            ax = x + face.dx * i;
            az = z + face.dz * i;
            plan.set(ax, hubY, az, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=" + (face.dx != 0 ? "x" : "z")));
        }
        int hx0 = ax + face.dx, hz0 = az + face.dz;
        plan.set(hx0, hubY, hz0, BlockSpec.of("SPRUCE_LOG", "axis=" + (face.dx != 0 ? "x" : "z")));
        int[][] dirs = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};   // (side, up) unit steps: up, right, down, left
        for (int k = 0; k < 4; k++) {
            int sdx = dirs[k][0], sdy = dirs[k][1];
            // trailing side: rotate the sail direction 90° (cloth always on the same rotational side)
            int tdx = -sdy, tdy = sdx;
            for (int d = 1; d <= 10; d++) {
                int bx = hx0 + side.dx * sdx * d, bz = hz0 + side.dz * sdx * d, by = hubY + sdy * d;
                String axis = sdy != 0 ? "y" : (side.dx != 0 ? "x" : "z");
                plan.set(bx, by, bz, BlockSpec.of(d == 10 ? "SPRUCE_FENCE" : "STRIPPED_SPRUCE_LOG", d == 10 ? "" : "axis=" + axis));
                if (d < 3) continue;
                for (int o = 1; o <= 3; o++) {
                    int cbx = bx + side.dx * tdx * o, cbz = bz + side.dz * tdx * o, cby = by + tdy * o;
                    BlockSpec cloth;
                    if (o == 3) cloth = BlockSpec.of("SPRUCE_FENCE");
                    else if (d % 3 == 0) cloth = BlockSpec.of("SPRUCE_PLANKS");
                    else cloth = BlockSpec.of("WHITE_WOOL");
                    plan.set(cbx, cby, cbz, cloth);
                }
            }
        }
        return new int[]{dX + doorSide.dx, dZ + doorSide.dz};
    }
}
