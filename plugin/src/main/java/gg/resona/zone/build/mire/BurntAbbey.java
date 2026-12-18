package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Arches;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Snags;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 불탄 수도원 (burnt abbey) (docs/WORLD.md §3.6): the abbey on the gorge floor that burned the night the mire did. The
 * nave stands roofless, its walls broken to ragged heights and blackened from the window heads up; the west front
 * still holds its tall pointed portal and gable, the east end a ring of lancets round the apse. Charred roof beams lie
 * across the nave or have fallen in, aisle columns lie where they broke, ash drifts in the corners. A stump of the
 * north-west tower, a cloister to the south with two arcades left standing round a dead tree and a dry well, and an
 * ash track from the west door down to the gorge road.
 */
public final class BurntAbbey implements SitePlanner {

    @Override
    public String site() {
        return "burnt_abbey";
    }

    @Override
    public int version() {
        return 2;
    }

    static final int X0 = -596, X1 = -568, Z0 = -608, Z1 = -598;   // nave outer faces
    static final int AX = -563;                                     // apse centre x (on the nave axis)

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xAB;
        int G = ctx.y > 0 ? ctx.y : g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(ctx.cx() + 0.5, ctx.cz() + 0.5, 34, G - 3, G + 30, 4));
        int soot = G + 7;
        int mz = (Z0 + Z1) / 2;
        // floor and foundations over the whole footprint (nave, apse, cloister)
        for (int x = X0 - 6; x <= AX + 6; x++) {
            for (int z = Z0 - 6; z <= Z1 + 18; z++) {
                boolean nave = x >= X0 && x <= X1 && z >= Z0 && z <= Z1 || Math.hypot(x - AX, z - mz) <= 5.5 && x > X1 - 1;
                boolean cloister = x >= -592 && x <= -572 && z >= Z1 + 2 && z <= Z1 + 16;
                if (!nave && !cloister) continue;
                int top = g.top(x, z);
                for (int y = Math.min(top, G) - 1; y < G; y++) plan.set(x, y, z, BlockSpec.of("COBBLED_DEEPSLATE"));
                double q = Rand.patch(salt, x, z, 2.5);
                String m = nave ? ((x + z) % 2 == 0 ? "POLISHED_BLACKSTONE_BRICKS" : "POLISHED_TUFF") : (q > 0.2 ? "COARSE_DIRT" : q > -0.3 ? "PACKED_MUD" : "MOSS_BLOCK");
                if (nave && q < -0.45) m = "CRACKED_POLISHED_BLACKSTONE_BRICKS";
                if (nave && Rand.patch(salt + 1, x, z, 4) > 0.5) m = "GRAVEL";      // ash drifts
                plan.set(x, G, z, BlockSpec.of(m));
                for (int y = G + 1; y <= Math.max(top, G) + 2; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        // nave walls at ragged heights
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                if (x != X0 && x != X1 && z != Z0 && z != Z1) continue;
                if (x == X1 && Math.abs(z - mz) <= 3) continue;      // opens into the apse
                double h = x == X0 ? 15 - Math.abs(z - mz) * 0.6 : 5.5 + 5.5 * Rand.patch(salt + 2, x, z, 5) + 2 * Rand.patch(salt + 3, x, z, 1.6);
                int hy = G + Math.max(2, (int) Math.round(h));
                for (int y = G + 1; y <= hy; y++) plan.set(x, y, z, BlockSpec.of(Gothic.stone(salt + 4, x, y, z, G + 1, soot)));
                // a broken top: stair and slab teeth
                if (Rand.u(salt + 5, x, z) < 0.4) plan.set(x, hy + 1, z, Mat.of("TUFF_BRICKS").slab(false));
            }
        }
        // the west front: gable, portal, rose
        for (int z = Z0; z <= Z1; z++) {
            int gy = G + 15 + (5 - Math.abs(z - mz));
            for (int y = G + 15; y <= gy; y++) plan.set(X0, y, z, BlockSpec.of(Gothic.stone(salt + 6, X0, y, z, G, soot)));
        }
        Arches.opening(plan, X0, G + 1, mz - 2, Dir.SOUTH, 5, 8, Arches.Profile.POINTED, Gothic.HEAD);
        Gothic.rose(plan, X0, G + 13, mz, Dir.SOUTH, 2.6);
        Gothic.buttress(plan, X0, Z0, Dir.WEST, G + 1, 6, G + 12, salt + 7, G + 1, soot);
        Gothic.buttress(plan, X0, Z1, Dir.WEST, G + 1, 6, G + 12, salt + 8, G + 1, soot);
        // lancets and buttresses along the sides (where the wall still stands high enough)
        for (int x = X0 + 3; x < X1 - 1; x += 4) {
            for (int side = 0; side < 2; side++) {
                int z = side == 0 ? Z0 : Z1;
                Dir out = side == 0 ? Dir.NORTH : Dir.SOUTH;
                BlockSpec at = plan.get(x + 2, G + 8, z);
                if (at != null && !at.isAir()) Gothic.lancet(plan, x + 2, G + 3, z, Dir.EAST, 1, 6, 999);
                Gothic.buttress(plan, x, z, out, G + 1, 3, G + 4 + (int) (Rand.u(salt + 9, x, side) * 5), salt + 10, G + 1, soot);
            }
        }
        // the apse: a half ring of wall with tall lancets
        for (int x = X1; x <= AX + 6; x++) {
            for (int z = mz - 6; z <= mz + 6; z++) {
                double d = Math.hypot(x - AX, z - mz);
                if (d < 4.6 || d > 5.6 || x < X1) continue;
                int hy = G + 9 + (int) Math.round(3 * Rand.patch(salt + 11, x, z, 3));
                for (int y = G + 1; y <= hy; y++) plan.set(x, y, z, BlockSpec.of(Gothic.stone(salt + 12, x, y, z, G + 1, soot)));
                double a = Math.atan2(z - mz, x - AX);
                if (Math.abs(Math.sin(a * 2.5)) < 0.3) for (int y = G + 3; y <= G + 8; y++) plan.set(x, y, z, y > G + 7 ? Gothic.HEAD.block() : BlockSpec.AIR);
            }
        }
        // altar
        for (int z = mz - 1; z <= mz + 1; z++) plan.set(AX - 1, G + 1, z, BlockSpec.of("CHISELED_TUFF_BRICKS"));
        plan.set(AX - 1, G + 2, mz, BlockSpec.of("CANDLE", "candles=3,lit=false,waterlogged=false"));
        // aisle columns, a few fallen
        for (int x = X0 + 4; x <= X1 - 3; x += 4) {
            for (int z : new int[]{Z0 + 3, Z1 - 3}) {
                double u = Rand.u(salt + 13, x, z);
                if (u < 0.3) {
                    // lies broken across the aisle
                    Dir fall = Rand.u(salt + 14, x, z) < 0.5 ? Dir.EAST : Dir.WEST;
                    for (int k = 1; k <= 5; k++) plan.set(x + fall.dx * k, G + 1, z, BlockSpec.of(k % 2 == 0 ? "POLISHED_TUFF" : "TUFF_BRICKS"));
                    plan.set(x, G + 1, z, BlockSpec.of("CHISELED_TUFF_BRICKS"));
                } else {
                    int h = u < 0.6 ? 4 + (int) (u * 6) : 10;
                    for (int y = G + 1; y <= G + h; y++) plan.set(x, y, z, BlockSpec.of(y == G + 1 || y == G + h ? "CHISELED_TUFF_BRICKS" : y > soot ? "POLISHED_BLACKSTONE" : "POLISHED_TUFF"));
                }
            }
        }
        // charred beams across, some fallen in at a slant
        for (int x = X0 + 2; x <= X1 - 2; x += 5) {
            double u = Rand.u(salt + 15, x, 0);
            if (u < 0.45) {
                for (int z = Z0; z <= Z1; z++) {
                    BlockSpec w = plan.get(x, G + 10, z);
                    if (z == Z0 || z == Z1 || w == null || w.isAir()) plan.set(x, G + 10, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
                }
            } else if (u < 0.8) {
                for (int z = Z0 + 1; z < Z1; z++) {
                    int y = G + 1 + (z - Z0) * 7 / (Z1 - Z0);
                    plan.set(x, y, z, BlockSpec.of("DARK_OAK_WOOD", "axis=z"));
                }
            }
        }
        // the north-west tower stump
        for (int y = G - 1; y <= G + 19; y++) {
            for (int x = X0 - 4; x <= X0; x++) {
                for (int z = Z0 - 4; z <= Z0; z++) {
                    boolean edge = x == X0 - 4 || x == X0 || z == Z0 - 4 || z == Z0;
                    if (!edge) {
                        plan.set(x, y, z, y <= G ? BlockSpec.of("COBBLED_DEEPSLATE") : BlockSpec.AIR);
                        continue;
                    }
                    double broken = G + 12 + 7 * Rand.patch(salt + 16, x, z, 2) + 3 * Rand.patch(salt + 17, x, y, z, 1.3);
                    if (y > broken) continue;
                    plan.set(x, y, z, BlockSpec.of(Gothic.stone(salt + 18, x, y, z, G + 1, soot + 2)));
                }
            }
        }
        plan.set(X0 - 2, G + 1, Z0, BlockSpec.AIR);
        plan.set(X0 - 2, G + 2, Z0, BlockSpec.AIR);
        cloister(plan, g, G, soot, salt + 30);
        // snags and ash round the ruin, and a track from the west door to the gorge road
        MireKit.snags(plan, g, X0 - 12, Z1 + 10, 4, 6, salt + 40);
        MireKit.snags(plan, g, X1 + 10, Z0 - 10, 3, 5, salt + 41);
        TerrainModel m = ctx.model;
        for (int i = 0; i < m.roadCount(); i++) {
            if (!"gorge_road".equals(m.roadId(i))) continue;
            double best = Double.MAX_VALUE, bs = 0;
            for (double s = 0; s <= m.roadLength(i); s += 2) {
                double[] p = m.roadPoint(i, s);
                double d = Math.hypot(p[0] - (X0 - 4), p[1] - mz);
                if (d < best) { best = d; bs = s; }
            }
            if (best < 120) {
                double[] p = m.roadPoint(i, bs);
                Paths.lay(plan, g, new double[]{X0 - 2, mz + 0.5, X0 - 14, mz + 3, p[0], p[1]}, 2.8, MireKit.ASH, salt + 42);
            }
        }
        MireKit.lamp(plan, g, X0 - 5, mz + 4, salt + 43);
        plan.anchor(new BlockPlan.Anchor("view", X0 - 34.5, G + 12, mz + 22.5, Props.yaw(34, -22), 14));
        plan.anchor(new BlockPlan.Anchor("nave", (X0 + X1) / 2.0 + 0.5, G + 1, mz + 0.5, 90, 0));
        return plan;
    }

    /** The cloister south of the nave: a low wall square, two arcades still standing, a dead tree and a dry well. */
    private void cloister(BlockPlan plan, Ground g, int G, int soot, long salt) {
        int x0 = -592, x1 = -572, z0 = Z1 + 2, z1 = Z1 + 16;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x != x0 && x != x1 && z != z1) continue;
                int h = 1 + (int) Math.round(1.6 + 1.5 * Rand.patch(salt, x, z, 3));
                for (int y = G + 1; y <= G + h; y++) plan.set(x, y, z, BlockSpec.of(Gothic.stone(salt + 1, x, y, z, G + 1, soot)));
            }
        }
        // two arcades: along the east side (facing the court) and along the south
        Mat face = Mat.of("TUFF_BRICKS"), head = Gothic.HEAD;
        Arches.arcade(plan, x1 - 2, G + 1, z0 + 1, Dir.SOUTH, Dir.EAST, 3, 3, 5, 1, 1, Arches.Profile.POINTED, face, head, Mat.of("POLISHED_TUFF"), Mat.of("TUFF_BRICKS"));
        Arches.arcade(plan, x0 + 3, G + 1, z1 - 2, Dir.EAST, Dir.SOUTH, 4, 3, 5, 1, 1, Arches.Profile.POINTED, face, head, Mat.of("POLISHED_TUFF"), Mat.of("TUFF_BRICKS"));
        // the court: the dead tree and the dry well
        int cx = (x0 + x1) / 2 - 2, cz = (z0 + z1) / 2;
        Snags.snag(plan, cx - 4, G, cz - 1, 10, true, salt + 2);
        for (int x = cx + 2; x <= cx + 6; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                double d = Math.hypot(x - cx - 4, z - cz);
                if (d > 2.5) continue;
                if (d > 1.5) {
                    plan.set(x, G + 1, z, BlockSpec.of("MOSSY_STONE_BRICKS"));
                    plan.set(x, G + 2, z, Mat.of("TUFF_BRICKS").slab(false));
                } else {
                    for (int y = G - 5; y <= G + 2; y++) plan.set(x, y, z, y <= G - 5 ? BlockSpec.of("GRAVEL") : BlockSpec.AIR);
                    if (Rand.u(salt + 3, x, z) < 0.5) plan.set(x, G - 2, z, BlockSpec.of("COBWEB"));
                }
            }
        }
        plan.set(cx + 4, G + 3, cz - 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(cx + 4, G + 3, cz + 2, BlockSpec.of("DARK_OAK_FENCE"));
        for (int z = cz - 2; z <= cz + 2; z++) plan.set(cx + 4, G + 4, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
        plan.set(cx + 4, G + 3, cz, BlockSpec.of("IRON_CHAIN", "axis=y"));
    }
}
