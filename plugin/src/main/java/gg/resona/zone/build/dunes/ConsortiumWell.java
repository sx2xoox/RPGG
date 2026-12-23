package gg.resona.zone.build.dunes;

import gg.resona.zone.build.kit.Waysides;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Canopy;
import gg.resona.zone.build.kit.Desert;
import gg.resona.zone.build.kit.Palms;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 콘소시엄 우물 (Consortium Well), the Consortium's old dry stepwell south of the oasis (docs/WORLD.md §3.4): a square
 * pit of terraces stepping down to a dry floor of cracked mud and blown sand where the ledger is said to lie buried,
 * stairs on all four axes, a parapet round the rim, the old pulley arch on the north side, four corner kiosks with
 * shade, jars, cargo and two palms.
 */
public final class ConsortiumWell implements SitePlanner {

    @Override
    public String site() {
        return "consortium_well";
    }

    @Override
    public int version() {
        return 6;
    }

    @Override
    public int priority() {
        return 30;
    }

    static final Mat CUT = Mat.of("CUT_SANDSTONE"), SMOOTH = Mat.of("SMOOTH_SANDSTONE"), SAND = Mat.of("SANDSTONE"),
            BAND = Mat.of("CUT_RED_SANDSTONE"), GOLD = Mat.of("GOLD_BLOCK", null, null, null);
    static final int RINGS = 8, POOL = 2;

    static int tread(int G, int c) {
        return c <= POOL ? G - (RINGS - POOL) : G - (RINGS - c);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        int G = ctx.y > 0 ? ctx.y : g.top(cx, cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 16, G - 10, G + 12, 4));
        // ---- the pit: ring c (Chebyshev distance) has its tread at G - (RINGS - c); c <= 1 is the pool
        for (int dx = -RINGS - 6; dx <= RINGS + 6; dx++) {
            for (int dz = -RINGS - 6; dz <= RINGS + 6; dz++) {
                int x = cx + dx, z = cz + dz;
                int c = Math.max(Math.abs(dx), Math.abs(dz));
                int top = g.top(x, z);
                if (c <= RINGS) {
                    int tread = tread(G, c);
                    for (int y = tread + 1; y <= Math.max(top, G) + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                    for (int y = tread - 3; y < tread; y++) plan.set(x, y, z, SAND.block());
                    if (c <= POOL) {
                        // the well ran dry: cracked mud and blown sand where the pool was
                        double p = Rand.patch(salt + 3, x, z, 1.6);
                        plan.set(x, tread, z, BlockSpec.of(p > 0.25 ? "SAND" : p > -0.3 ? "PACKED_MUD" : "COARSE_DIRT"));
                        plan.set(x, tread - 1, z, BlockSpec.of("MUD_BRICKS"));
                        if (p > 0.55) plan.set(x, tread + 1, z, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
                        else if (Rand.u(salt + 4, x, z) < 0.12) plan.set(x, tread + 1, z, BlockSpec.of("DEAD_BUSH"));
                    } else {
                        // treads: smooth sandstone, a cut sandstone edge on the riser line; chiseled panels on the risers
                        boolean edge = Math.abs(dx) == c && Math.abs(dz) == c;
                        plan.set(x, tread, z, edge ? CUT.block() : ((dx + dz) & 1) == 0 ? SMOOTH.block() : CUT.block());
                        plan.set(x, tread - 1, z, (Math.abs(dx) + Math.abs(dz)) % 4 == 0 ? BlockSpec.of("CHISELED_SANDSTONE") : CUT.block());
                    }
                } else {
                    // the apron round the rim: flags in sand, fading out
                    double d = Math.hypot(dx, dz);
                    int y = G;
                    for (int yy = Math.min(top + 1, G - 2); yy < G; yy++) plan.set(x, yy, z, SAND.block());
                    for (int yy = G + 1; yy <= top + 1; yy++) plan.set(x, yy, z, BlockSpec.AIR);
                    double p = Rand.patch(salt + 1, x, z, 2.5);
                    if (c <= RINGS + 3 || p > (d - 9) / 4) plan.set(x, y, z, BlockSpec.of(p > 0.3 ? "SMOOTH_SANDSTONE" : p > -0.2 ? "CUT_SANDSTONE" : "SANDSTONE"));
                    else plan.set(x, y, z, BlockSpec.of("SAND"));
                }
            }
        }
        // ---- stairs on the four axes, three wide: a stair on each tread climbing outward
        for (Dir d : Dir.values()) {
            Dir s = d.cw(1);
            for (int c = POOL; c < RINGS; c++) {
                int tread = tread(G, c);
                for (int o = -1; o <= 1; o++) {
                    int x = cx + d.dx * c + s.dx * o, z = cz + d.dz * c + s.dz * o;
                    if (c == POOL) plan.set(x, tread, z, CUT.block());   // a landing at the water's edge
                    plan.set(x, tread + 1, z, SMOOTH.stairs(d, false));
                }
            }
        }
        // ---- parapet on the rim with gaps at the stair heads; corner kiosks
        int R = RINGS + 1;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != R) continue;
                if (Math.min(Math.abs(dx), Math.abs(dz)) <= 1) continue;
                int x = cx + dx, z = cz + dz;
                plan.set(x, G, z, BAND.block());
                plan.set(x, G + 1, z, BlockSpec.of("SANDSTONE_WALL"));
            }
        }
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int kx = cx + sx * (R + 2), kz = cz + sz * (R + 2);
                kiosk(plan, kx, G, kz, salt + sx * 3 + sz);
            }
        }
        // ---- the pulley arch on the north rim: two piers, a beam over the pool edge, a chain and a bucket (cauldron)
        int px0 = cx - 2, px1 = cx + 2, pz = cz - R;
        for (int x : new int[]{px0, px1}) {
            for (int y = G + 1; y <= G + 6; y++) plan.set(x, y, pz, y == G + 4 ? BAND.block() : CUT.block());
            plan.set(x, G + 7, pz, SMOOTH.slab(false));
        }
        for (int x = px0; x <= px1; x++) {
            plan.set(x, G + 6, pz, CUT.block());
            if (x > px0 && x < px1) plan.set(x, G + 5, pz, x == cx ? BlockSpec.of("CHISELED_SANDSTONE") : CUT.stairs(x < cx ? Dir.WEST : Dir.EAST, true));
        }
        plan.set(cx, G + 7, pz, GOLD.block());
        int hz = cz - POOL - 1;
        for (int z = pz; z <= hz; z++) plan.set(cx, G + 6, z, BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=z"));
        int water = tread(G, 0);
        for (int y = water + 2; y <= G + 5; y++) plan.set(cx, y, hz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(cx, water + 1, hz, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(cx + 1, G + 1, pz - 1, BlockSpec.of("CAULDRON"));
        plan.set(cx - 1, G + 1, pz - 1, BlockSpec.of("BARREL", "facing=up,open=false"));
        // ---- troughs, jars, cargo and palms round the apron
        // the ledger the Consortium is said to have buried: a chest half in the sand at the bottom, a broken jar
        int lb = tread(G, 0);
        plan.set(cx + 1, lb, cz - 1, BlockSpec.of("CHEST", "facing=south,type=single,waterlogged=false"));
        plan.set(cx - 1, lb + 1, cz + 1, BlockSpec.of("DECORATED_POT", "facing=north"));
        plan.set(cx + 3, G + 1, cz + R + 3, BlockSpec.of("CAULDRON"));
        plan.set(cx + 4, G + 1, cz + R + 3, BlockSpec.of("BARREL", "facing=east,open=false"));
        Desert.jars(plan, cx - 4, G, cz + R + 2, salt + 10);
        Desert.jars(plan, cx + R + 2, G, cz - 3, salt + 11);
        Desert.cargo(plan, cx - R - 2, G, cz + 2, Dir.SOUTH, salt + 12);
        Palms.palm(plan, cx - R - 3, G, cz - 4, 10, 200, 2.2, salt + 13);
        Palms.palm(plan, cx + R + 3, G, cz + 5, 8, 20, 1.6, salt + 14);
        Palms.young(plan, cx + 5, G, cz + R + 4, salt + 15);
        Canopy.sail(plan, cx - R - 2, cz - R - 2, cx + R + 2, cz - R - 2, G + 5, 3, Canopy.stripes(salt, 1));
        // lamps at the stair heads
        for (Dir d : Dir.values()) {
            if (d == Dir.NORTH) continue;
            Dir s = d.cw(1);
            int x = cx + d.dx * (R + 1) + s.dx * 3, z = cz + d.dz * (R + 1) + s.dz * 3;
            Desert.lampPost(plan, x, G, z, salt + 20 + d.ordinal());
        }
        plan.anchor(new BlockPlan.Anchor("well_keeper", cx + 0.5, G + 1, pz - 1.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("view", cx + 0.5, G + 2, cz + R + 9.5, 180, -18));
        Waysides.build(plan, ctx, Waysides.DUNES, salt + 7000);
        return plan;
    }

    /** A 3×3 corner kiosk: wall-post columns, a slab canopy with a stepped cap, a cushion seat and a lantern. */
    private static void kiosk(BlockPlan plan, int x, int G, int z, long salt) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean post = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                for (int y = G + 1; y <= G + 3; y++) plan.set(x + dx, y, z + dz, post ? BlockSpec.of("SANDSTONE_WALL") : BlockSpec.AIR);
                plan.set(x + dx, G + 4, z + dz, post ? SMOOTH.slab(false) : CUT.block());
            }
        }
        for (Dir d : Dir.values()) plan.set(x + d.dx * 2, G + 4, z + d.dz * 2, CUT.stairs(d.opposite(), true));
        // a stepped cap: smooth stairs rising to a centre block, slab corners, a chiselled knop and a gold finial
        for (Dir d : Dir.values()) plan.set(x + d.dx, G + 5, z + d.dz, SMOOTH.stairs(d.opposite(), false));
        for (int[] c : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) plan.set(x + c[0], G + 5, z + c[1], SMOOTH.slab(false));
        plan.set(x, G + 5, z, SMOOTH.block());
        plan.set(x, G + 6, z, BlockSpec.of("CHISELED_SANDSTONE"));
        plan.set(x, G + 7, z, BlockSpec.of("GOLD_BLOCK"));
        for (int[] c : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) plan.set(x + c[0], G + 1, z + c[1], BlockSpec.of("CHISELED_SANDSTONE"));
        Desert.hangLantern(plan, x, G + 4, z, 0);
        Desert.cushion(plan, x, G, z + 1, salt);
    }
}
