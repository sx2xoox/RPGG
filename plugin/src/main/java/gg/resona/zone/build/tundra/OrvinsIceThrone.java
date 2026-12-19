package gg.resona.zone.build.tundra;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Trails;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 오르빈의 빙좌 (Orvin's Ice Throne), arena of the Silent King Orvin (docs/WORLD.md §3.5): on the high plateau south
 * of the lake, a roofless hall of ice. The floor is the glacier itself, polished — packed ice with blue ice veins,
 * a ring of packed-ice brick and a chiselled border. Twelve columns of packed-ice brick stand round it, three of them
 * broken, their drums lying where they fell; frozen banners of the old court hang stiff from the inner faces and
 * soul lanterns burn cold on the capitals. At the north end, up three steps, the throne: a seat of ice brick under a
 * fan of blue ice crystals that rises far above the columns — the silhouette that tells you whose hall this is.
 * Outside the ring, ice spires lean out of the snow like frozen spears. A trail climbs from the tundra crossing round
 * the shoulder of the hill to the open south side, marked by cairns.
 */
public final class OrvinsIceThrone implements SitePlanner {

    static final int FLOOR_R = 23;
    static final int COL_R = 19;

    /** Walkable route from the crossing road (A* on the model, slope-limited), road end first. */
    static final double[] TRAIL = {140, -1987, 116, -1990, 92, -1990, 88, -2012, 86, -2036, 90, -2060, 96, -2084, 120, -2106,
            124, -2130, 126, -2154, 121, -2172};

    @Override
    public String site() {
        return "orvins_ice_throne";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 40;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0x0E71;
        int cx = ctx.cx(), cz = ctx.cz();
        int F = ctx.y > 0 ? ctx.y : g.top(cx, cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 36, F - 6, F + 40, 4));
        floor(plan, g, cx, cz, F, salt);
        columns(plan, cx, cz, F, salt + 100);
        dais(plan, cx, cz, F, salt + 200);
        spires(plan, g, cx, cz, F, salt + 300);
        // the trail from the crossing road, graded and marked
        Trails.Graded t = Trails.lay(plan, g, TRAIL, 3.2, 0.5, Frost.LANE, "SNOW_BLOCK", salt + 400);
        for (int[] m : Trails.marks(t, 38, 20)) {
            if (Math.hypot(m[0] - cx, m[1] - cz) < 40) continue;
            TundraKit.cairn(plan, g, m[0] + 3, m[1], 2.2, Dir.NORTH, false, salt + m[0] * 31L + m[1]);
        }
        TundraKit.cairn(plan, g, 144, -1995, 2.8, Dir.NORTH, true, salt + 401);
        Frost.dust(plan, g, salt + 500, 0.75, (x, z) -> Math.hypot(x - cx, z - cz) < FLOOR_R + 0.5 || t.contains(x, z));
        plan.anchor(new BlockPlan.Anchor("boss", cx + 0.5, F + 1, cz - 9.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("entry", cx + 0.5, F + 1, cz + FLOOR_R - 2.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("view", cx + 30.5, g.top(cx + 30, cz + 48) + 3, cz + 48.5, Props.yaw(-30, -48), 12));
        TundraKit.dressCuts(plan, ctx.ground);
        Frost.thaw(plan);
        return plan;
    }

    /** Glacier floor: packed ice, blue ice veins along broken lines, a brick ring and a chiselled border. */
    private static void floor(BlockPlan plan, Ground g, int cx, int cz, int F, long salt) {
        for (int x = cx - FLOOR_R - 4; x <= cx + FLOOR_R + 4; x++) {
            for (int z = cz - FLOOR_R - 4; z <= cz + FLOOR_R + 4; z++) {
                double d = Math.hypot(x - cx, z - cz);
                int top = g.top(x, z);
                if (d <= FLOOR_R + 0.5) {
                    String m;
                    double vein = Math.abs(Rand.patch(salt, x, z, 7) + 0.4 * Rand.patch(salt + 1, x, z, 2.5));
                    if (d > FLOOR_R - 1.2) m = "CHISELED_PACKED_ICE";
                    else if (d > FLOOR_R - 2.4) m = "PACKED_ICE_BRICKS";
                    else if (Math.abs(d - 9.5) < 0.6) m = "PACKED_ICE_BRICKS";
                    else if (vein < 0.06) m = "BLUE_ICE";
                    else m = Rand.patch(salt + 2, x, z, 3) > 0.45 ? "BLUE_ICE" : "PACKED_ICE";
                    plan.set(x, F, z, BlockSpec.of(m));
                    for (int y = Math.min(top, F - 1); y < F; y++) plan.set(x, y, z, BlockSpec.of(y < F - 2 ? "TUFF" : "PACKED_ICE"));
                    for (int y = F + 1; y <= Math.max(top, F) + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                } else if (d <= FLOOR_R + 4) {
                    // apron: the floor's foot eased into the snow on a slope of one block per block
                    int want = F - (int) Math.floor(d - FLOOR_R);
                    for (int y = top + 1; y <= want; y++) plan.set(x, y, z, BlockSpec.of("SNOW_BLOCK"));
                    for (int y = Math.max(want, F) + 1; y <= top + 2 && top > F; y++) plan.set(x, y, z, BlockSpec.AIR);
                    if (top > F && want <= F) plan.set(x, F, z, BlockSpec.of("SNOW_BLOCK"));
                }
            }
        }
    }

    /** Twelve columns at the ring, the south bay left open for the entry; three broken. */
    private static void columns(BlockPlan plan, int cx, int cz, int F, long salt) {
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(15 + 30 * i);
            int x = cx + (int) Math.round(Math.cos(a) * COL_R), z = cz + (int) Math.round(Math.sin(a) * COL_R);
            boolean broken = i == 1 || i == 6 || i == 10;
            int h = broken ? 4 + (int) (Rand.u(salt, i) * 4) : 12;
            // plinth: stairs round a 3x3 base
            for (Dir d : Dir.values()) {
                for (int k = -1; k <= 1; k++) {
                    Dir s = d.cw(1);
                    plan.set(x + d.dx * 2 + s.dx * k, F + 1, z + d.dz * 2 + s.dz * k,
                            BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + d.opposite().id() + ",half=bottom"));
                }
            }
            for (int y = F + 1; y <= F + h; y++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean corner = dx != 0 && dz != 0;
                        if (broken && y > F + h - 2 && Rand.u(salt + 1, x + dx, y, z + dz) < 0.5) continue;
                        String m = corner ? (y == F + 1 ? "PACKED_ICE_BRICKS" : "PACKED_ICE_BRICK_WALL")
                                : (dx == 0 && dz == 0 ? "BLUE_ICE" : (y % 4 == 0 ? "CHISELED_PACKED_ICE" : "PACKED_ICE_BRICKS"));
                        plan.set(x + dx, y, z + dz, BlockSpec.of(m));
                    }
                }
            }
            double ix = cx - x, iz = cz - z;
            Dir in = Math.abs(ix) > Math.abs(iz) ? (ix > 0 ? Dir.EAST : Dir.WEST) : (iz > 0 ? Dir.SOUTH : Dir.NORTH);
            if (broken) {
                // the fallen drums, rolled away outward-ish, half buried in frost
                double fa = a + (Rand.u(salt + 2, i) - 0.5) * 1.2;
                for (int k = 0; k < 3; k++) {
                    int fx = x + (int) Math.round(Math.cos(fa) * (3 + k * 2)), fz = z + (int) Math.round(Math.sin(fa) * (3 + k * 2));
                    if (Math.hypot(fx - cx, fz - cz) > FLOOR_R - 3) continue;
                    plan.set(fx, F + 1, fz, BlockSpec.of(k == 1 ? "CHISELED_PACKED_ICE" : "PACKED_ICE_BRICKS"));
                    plan.set(fx + (k % 2), F + 1, fz + (1 - k % 2), BlockSpec.of("PACKED_ICE_BRICK_SLAB", "type=bottom"));
                }
                Frost.icicle(plan, x - in.dx * 2, F + h - 1, z - in.dz * 2, 1);
                continue;
            }
            // capital: corbelled out one block, upside-down stairs under a chiselled abacus
            int y = F + h + 1;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        Dir o = Math.abs(dx) == 2 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                        plan.set(x + dx, y, z + dz, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + o.opposite().id() + ",half=top"));
                        if (Rand.u(salt + 3, x + dx, z + dz) < 0.55) Frost.icicle(plan, x + dx, y - 1, z + dz, 1 + (int) (Rand.u(salt + 4, x + dx, z + dz) * 3));
                    } else {
                        plan.set(x + dx, y, z + dz, BlockSpec.of("PACKED_ICE_BRICKS"));
                    }
                }
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) plan.set(x + dx, y + 1, z + dz, BlockSpec.of("CHISELED_PACKED_ICE"));
            plan.set(x, y + 2, z, BlockSpec.of("SOUL_LANTERN"));
            // frozen banner of the old court on the inner face, stiff with rime
            if (i % 2 == 0) {
                plan.set(x + in.dx * 2, F + 9, z + in.dz * 2, BlockSpec.of(i % 4 == 0 ? "LIGHT_BLUE_WALL_BANNER" : "WHITE_WALL_BANNER", "facing=" + in.id()));
                Frost.icicle(plan, x + in.dx * 2, F + 7, z + in.dz * 2, 2);
            }
        }
    }

    /** The north dais (three steps) and the throne under its fan of crystals. */
    private static void dais(BlockPlan plan, int cx, int cz, int F, long salt) {
        int tz = cz - 16;   // throne seat
        int[][] steps = {{8, 5}, {6, 4}, {4, 3}};
        for (int s = 0; s < 3; s++) {
            int rx = steps[s][0], rz = steps[s][1];
            int y = F + 1 + s;
            for (int x = cx - rx; x <= cx + rx; x++) {
                for (int z = tz - 3; z <= tz + rz; z++) {
                    double e = Math.pow((x - cx) / (rx + 0.5), 2) + Math.pow(Math.max(0, z - tz) / (rz + 0.5), 2);
                    if (e > 1) continue;
                    double e2 = Math.pow((x - cx) / (rx - 0.5), 2) + Math.pow(Math.max(0, z - tz) / (rz - 0.5), 2);
                    if (e2 > 1 && z > tz - 1) {
                        Dir o = Math.abs(x - cx) > rx - 1.5 && z - tz < rz - 1 ? (x > cx ? Dir.EAST : Dir.WEST) : Dir.SOUTH;
                        plan.set(x, y, z, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=" + o.opposite().id() + ",half=bottom"));
                    } else {
                        plan.set(x, y, z, BlockSpec.of(s == 2 ? "POLISHED_CALCITE_BRICKS" : "PACKED_ICE_BRICKS"));
                    }
                }
            }
        }
        int sy = F + 4;
        // seat, arms and the high back
        plan.set(cx, sy, tz, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=north,half=bottom"));
        plan.set(cx - 1, sy, tz, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=north,half=bottom"));
        plan.set(cx + 1, sy, tz, BlockSpec.of("PACKED_ICE_BRICK_STAIRS", "facing=north,half=bottom"));
        plan.set(cx - 2, sy, tz, BlockSpec.of("PACKED_ICE_BRICKS"));
        plan.set(cx + 2, sy, tz, BlockSpec.of("PACKED_ICE_BRICKS"));
        plan.set(cx - 2, sy + 1, tz, BlockSpec.of("PACKED_ICE_BRICK_WALL"));
        plan.set(cx + 2, sy + 1, tz, BlockSpec.of("PACKED_ICE_BRICK_WALL"));
        for (int y = sy; y <= sy + 4; y++) for (int x = cx - 2; x <= cx + 2; x++) plan.set(x, y, tz - 1, BlockSpec.of(Math.abs(x - cx) == 2 ? "PACKED_ICE_BRICKS" : "BLUE_ICE"));
        plan.set(cx, sy + 5, tz - 1, BlockSpec.of("CHISELED_PACKED_ICE"));
        // fan of crystals behind the throne: tallest in the middle, splaying outward and back
        Sculpture s = new Sculpture();
        double[][] fan = {{0, 17, 0.0, 1.5}, {-2.6, 13, -0.45, 1.25}, {2.6, 13, 0.45, 1.25}, {-4.8, 9.5, -0.8, 1.05},
                {4.8, 9.5, 0.8, 1.05}, {-1.3, 8, -0.25, 0.9}, {1.4, 8.5, 0.3, 0.9}, {-6.4, 6, -1.1, 0.85}, {6.4, 6, 1.1, 0.85}};
        for (int i = 0; i < fan.length; i++) {
            double[] f = fan[i];
            double bx = cx + 0.5 + f[0] * 0.55, by = sy + 1, bz = tz - 2.2 - Math.abs(f[0]) * 0.1;
            double[] a = {bx, by, bz};
            double[] b = {bx + f[2] * f[1] * 0.42, by + f[1], bz - f[1] * 0.18};
            double r = f[3];
            s.add("crystal", gg.resona.zone.build.sculpt.Forms.crystal(a, b, r, 0.62, i * 0.7),
                    new double[]{Math.min(a[0], b[0]) - r - 1, by - r - 1, Math.min(a[2], b[2]) - r - 1,
                            Math.max(a[0], b[0]) + r + 1, b[1] + r + 1, Math.max(a[2], b[2]) + r + 1}, 0);
        }
        Voxelizer.voxelize(s, crystalSkin(salt), plan, new Voxelizer.Options(1.5, Set.of(), sy));
        plan.set(cx, sy + 7, tz - 3, BlockSpec.of("LIGHT", "level=9"));
        plan.set(cx, sy + 12, tz - 4, BlockSpec.of("LIGHT", "level=9"));
        // braziers of cold fire at the foot of the dais
        for (int sx : new int[]{-6, 6}) {
            plan.set(cx + sx, F + 1, tz + 6, BlockSpec.of("PACKED_ICE_BRICK_WALL"));
            plan.set(cx + sx, F + 2, tz + 6, BlockSpec.of("CHISELED_PACKED_ICE"));
            plan.set(cx + sx, F + 3, tz + 6, BlockSpec.of("SOUL_LANTERN"));
        }
    }

    /** Ice spires outside the ring, leaning outward; none in the south bay where the trail arrives. */
    private static void spires(BlockPlan plan, Ground g, int cx, int cz, int F, long salt) {
        Sculpture s = new Sculpture();
        int n = 11;
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(120 + i * (300.0 / (n - 1))) + (Rand.u(salt, i) - 0.5) * 0.2;
            double r = 27 + Rand.u(salt + 1, i) * 5;
            double x = cx + 0.5 + Math.cos(a) * r, z = cz + 0.5 + Math.sin(a) * r;
            int top = g.top((int) Math.floor(x), (int) Math.floor(z));
            if (Math.abs(top - F) > 10) continue;
            double h = 8 + Rand.u(salt + 2, i) * 9;
            double lean = 0.25 + Rand.u(salt + 3, i) * 0.25;
            double[] p0 = {x, top - 1.5, z};
            double[] p1 = {x + Math.cos(a) * h * lean, top + h, z + Math.sin(a) * h * lean};
            double rr = 1.0 + h * 0.07;
            s.add("crystal", gg.resona.zone.build.sculpt.Forms.crystal(p0, p1, rr, 0.6, Rand.u(salt + 4, i) * 3),
                    new double[]{Math.min(p0[0], p1[0]) - rr - 1, p0[1] - 1, Math.min(p0[2], p1[2]) - rr - 1,
                            Math.max(p0[0], p1[0]) + rr + 1, p1[1] + 1, Math.max(p0[2], p1[2]) + rr + 1}, 0);
            // a small companion shard at the foot
            double[] q0 = {x + Math.sin(a) * 1.8, top - 1, z - Math.cos(a) * 1.8};
            double[] q1 = {q0[0] + Math.cos(a) * 1.5, top + h * 0.4, q0[2] + Math.sin(a) * 1.5};
            s.add("crystal", gg.resona.zone.build.sculpt.Forms.crystal(q0, q1, 0.8, 0.55, i),
                    new double[]{Math.min(q0[0], q1[0]) - 2, q0[1] - 1, Math.min(q0[2], q1[2]) - 2,
                            Math.max(q0[0], q1[0]) + 2, q1[1] + 1, Math.max(q0[2], q1[2]) + 2}, 0);
            if (i % 3 == 0) plan.set((int) Math.floor(x), top + 3, (int) Math.floor(z), BlockSpec.of("LIGHT", "level=8"));
        }
        Voxelizer.voxelize(s, crystalSkin(salt + 9), plan, new Voxelizer.Options(1.5, Set.of(), F - 12));
    }

    /** Ice crystal skin: blue ice heart, packed ice faces, a frost rime of white (calcite-pale snow bricks) on top faces. */
    static Skin crystalSkin(long salt) {
        return c -> {
            double q = Rand.patch(salt, c.x, c.y, c.z, 1.8);
            if (c.depth > 1.2) return Mat.of("BLUE_ICE", null, null, null);
            if (c.ny > 0.75 && q > 0.2) return Mat.of("SNOW_BLOCK", null, null, null);
            return Mat.of(q > 0.15 ? "PACKED_ICE" : q > -0.35 ? "BLUE_ICE" : "PACKED_ICE", null, null, null);
        };
    }

}
