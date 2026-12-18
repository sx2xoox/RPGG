package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.CliffStair;
import gg.resona.zone.build.kit.Trails;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.List;

/**
 * 사제의 계단 (The Priests' Stair), the way into the Hollow Deep (docs/WORLD.md §3.7): the old Silent Order cut it into
 * the crater wall where the Ash Gorge meets the rim (the south-west notch).
 *
 * <ul>
 *   <li><b>The head</b>: where the gorge trail tops the notch crest the stair begins between two leaning deepslate
 *   pylons joined by a chained lintel with soul lanterns, a hush-mark stele and an overlook parapet — the first sight
 *   of the abyss. A broad tuff stair then runs down the inner rim face, behind the rim waystone, to the Hanging
 *   Village ledge (Y 74).</li>
 *   <li><b>The descent</b>: from the village's south-east end three flights hewn into the three risers of the
 *   terraced wall, alternating direction (switchbacks), each landing on the next ledge (Y 40, Y 6) and crossing it to
 *   the lip, to the abyss floor. Cut faces lined in dressed deepslate, chained parapet posts with soul lanterns,
 *   hush marks and candle niches at the landings — every landing looks across to the Lantern Moth.</li>
 *   <li><b>Ledge 6</b>: a walk along the lowest ledge from the foot of the village cage-lift tower to the last flight.</li>
 *   <li><b>The floor</b>: the trail from the foot of the stair to the floor waystone and on to the edge of the moth's
 *   ground (the statue plans its own last 32 blocks).</li>
 * </ul>
 *
 * Every position is found on the generated terrain (contours in the terrain model), so the plan is a pure function of
 * layout + generator version.
 */
public final class PriestsStair implements SitePlanner {

    public static final String SITE = "priests_stair";
    public static final int VERSION = 1;

    /** Head stair: bearings along the rim face (from the notch top to the village). */
    static final double HEAD_A0 = 137.6, HEAD_A1 = 130.2;
    /** Descent: R1 village → ledge 40, R2 ledge 40 → ledge 6, R3 ledge 6 → floor. */
    static final double R1_A0 = 141.5, R1_A1 = 150.5, R2_A1 = 142.5, R3_A1 = 153.5;
    /** Lift foot on ledge 6 (the village plan builds the tower there). */
    static final double LIFT_A = 132.0;

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return VERSION;
    }

    @Override
    public int priority() {
        return 15;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        WorldLayout L = ctx.layout;
        long salt = ctx.seed ^ 0x51A1;
        double cx = DeepKit.cx(L), cz = DeepKit.cz(L);

        // ---------------------------------------------------------------- head stair (crest → village)
        CliffStair.Builder head = new CliffStair.Builder(g, cx, cz);
        double[] hTop = DeepKit.polar(L, HEAD_A0, CliffStair.contour(g, cx, cz, HEAD_A0, 96, 380, 430));
        int crestY = DeepKit.top(g, hTop[0], hTop[1]);
        double[] hEnd = head.flight(HEAD_A0, HEAD_A1, crestY, 75, 1.2, 5, 360, 430, 8);
        head.build(plan, DeepKit.HEAD_STAIR, salt + 1, 2);
        headGate(plan, g, L, hTop, crestY, salt);

        // ---------------------------------------------------------------- descent (village → floor)
        CliffStair.Builder d = new CliffStair.Builder(g, cx, cz);
        double[] r1 = d.flight(R1_A0, R1_A1, 74, ledgeTop(g, L, R1_A1, 40), 1.0, 3, 300, 390, 9);
        double[] r2 = d.flight(R1_A1, R2_A1, ledgeTop(g, L, R1_A1, 40), ledgeTop(g, L, R2_A1, 6), 1.0, 3, 280, 360, 9);
        double floorY = DeepKit.top(g, DeepKit.polar(L, R3_A1, 262)[0], DeepKit.polar(L, R3_A1, 262)[1]);
        double[] r3 = d.flight(R2_A1, R3_A1, ledgeTop(g, L, R2_A1, 6), floorY + 1, 1.0, 3, 250, 320, 9);
        // ledge 6 walk from the lift foot to the head of R3
        double[] prev = ledgeMid(g, L, LIFT_A, 6);
        for (double a = LIFT_A + 1.5; a <= R2_A1 + 0.01; a += 1.5) {
            double[] p = ledgeMid(g, L, Math.min(a, R2_A1), 6);
            d.walk(prev[0], prev[1], prev[2], p[0], p[1], p[2], 3);
            prev = p;
        }
        d.build(plan, DeepKit.STAIR, salt + 2, 1);
        shrines(plan, g, L, d, salt);

        // ---------------------------------------------------------------- floor trail to the moth's ground
        int[] ws = ctx.waystone("deep_descent");
        double wx = ws[0] + 0.5, wz = ws[1] + 0.5;
        WorldLayout.Site moth = ctx.other("lantern_moth");
        double mx = moth.x(), mz = moth.z();
        // stop 11 short of the waystone (its clearing) and 34 short of the moth
        double[] toW = toward(wx, wz, r3[0], r3[1], 11);
        double[] fromW = toward(wx, wz, mx, mz, 11);
        double[] toM = toward(mx, mz, wx, wz, 34);
        Trails.Graded t1 = Trails.lay(plan, g, new double[]{r3[0], r3[1], (r3[0] + toW[0]) / 2 + 3, (r3[1] + toW[1]) / 2 - 2, toW[0], toW[1]},
                3, 0.5, DeepKit.FLOOR_TRAIL, "COBBLED_DEEPSLATE", salt + 3);
        Trails.Graded t2 = Trails.lay(plan, g, new double[]{fromW[0], fromW[1], toM[0], toM[1]}, 3, 0.5, DeepKit.FLOOR_TRAIL,
                "COBBLED_DEEPSLATE", salt + 4);
        int k = 0;
        for (Trails.Graded t : List.of(t1, t2)) {
            for (int[] m : Trails.marks(t, 18, 6)) {
                Dir side = (k++ % 2 == 0) ? Dir.NORTH : Dir.SOUTH;
                int lx = m[0] + side.dx * 3, lz = m[1] + side.dz * 3;
                if (t.contains(lx, lz)) continue;
                DeepKit.lampPost(plan, lx, g.top(lx, lz), lz, 2);
            }
        }

        anchors(plan, g, L, hTop, crestY, hEnd, r1, r2, r3, moth);
        return plan;
    }

    /** Height of a ledge (its median top across the ledge) at a bearing; {@code nominal} is the layout ledge Y. */
    static int ledgeTop(Ground g, WorldLayout L, double a, int nominal) {
        double[] m = ledgeMid(g, L, a, nominal);
        return (int) m[2];
    }

    /** Middle of a ledge at a bearing {x, z, top}: between the riser foot above and the lip below. */
    static double[] ledgeMid(Ground g, WorldLayout L, double a, int nominal) {
        double cx = DeepKit.cx(L), cz = DeepKit.cz(L);
        double foot = CliffStair.contour(g, cx, cz, a, nominal + 2.5, 230, 420);
        double lip = CliffStair.contour(g, cx, cz, a, nominal - 2.5, 230, foot);
        double r = (foot + lip) / 2;
        double[] p = DeepKit.polar(L, a, r);
        return new double[]{p[0], p[1], DeepKit.top(g, p[0], p[1])};
    }

    static double[] toward(double fx, double fz, double tx, double tz, double d) {
        double dx = tx - fx, dz = tz - fz, l = Math.hypot(dx, dz);
        return new double[]{fx + dx / l * d, fz + dz / l * d};
    }

    // ------------------------------------------------------------------ the head gate

    /**
     * Two leaning pylons either side of the stair top (bearing ± across the stair), a lintel of polished deepslate
     * with two chained soul lanterns, a hush stele on the abyss side, and a short parapet terrace either side.
     */
    private static void headGate(BlockPlan plan, Ground g, WorldLayout L, double[] top, int y, long salt) {
        double a = Math.toRadians(HEAD_A0);
        // tangent (direction of descent along the face: decreasing bearing) and outward radial
        double tx = Math.sin(a), tz = -Math.cos(a);
        double ox = Math.cos(a), oz = Math.sin(a);
        double gx = top[0] - tx * 2.5, gz = top[1] - tz * 2.5;   // gate just before the first step, on the crest
        for (int s = -1; s <= 1; s += 2) {
            double px = gx + ox * s * 4.2, pz = gz + oz * s * 4.2;
            pylon(plan, g, (int) Math.floor(px), (int) Math.floor(pz), y, 11 + (s > 0 ? 1 : 0), salt + s);
        }
        // lintel across the top of the pylons
        int ly = y + 10;
        for (double s = -4.2; s <= 4.21; s += 0.5) {
            int x = (int) Math.floor(gx + ox * s), z = (int) Math.floor(gz + oz * s);
            plan.set(x, ly, z, BlockSpec.of(Math.abs(s) < 0.6 ? "CHISELED_DEEPSLATE" : "POLISHED_DEEPSLATE"));
            if (Math.abs(Math.abs(s) - 2) < 0.26) {
                for (int i = 1; i <= 3; i++) plan.set(x, ly - i, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
                plan.set(x, ly - 4, z, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
            }
        }
        for (double s = -3.2; s <= 3.21; s += 0.5) {
            int x = (int) Math.floor(gx + ox * s), z = (int) Math.floor(gz + oz * s);
            plan.setIfAbsent(x, ly + 1, z, DeepKit.POLISHED.slab(false));
        }
        // overlook parapet on the abyss side of the crest (looking down the stair and over the crater)
        for (double s = -9; s <= 9; s += 0.5) {
            if (Math.abs(s) < 3.2) continue;
            double px = gx + ox * s - tx * 3.5, pz = gz + oz * s - tz * 3.5;
            int x = (int) Math.floor(px), z = (int) Math.floor(pz);
            int gy = g.top(x, z);
            if (gy > y + 1 || gy < y - 4) continue;
            for (int yy = gy + 1; yy <= y; yy++) plan.setIfAbsent(x, yy, z, BlockSpec.of(DeepKit.masonry(salt, x, yy, z, y - 3, y)));
            plan.setIfAbsent(x, y + 1, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
        }
        // the hush stele: a thin slab of deepslate on the drop side of the gate, carved mark facing the comer
        double sx = gx - tx * 1.5 + ox * 6.5, sz = gz - tz * 1.5 + oz * 6.5;
        int bx = (int) Math.floor(sx), bz = (int) Math.floor(sz), by = g.top(bx, bz) + 1;
        for (int i = 0; i < 5; i++) plan.set(bx, by + i, bz, BlockSpec.of(i == 4 ? "POLISHED_DEEPSLATE" : "DEEPSLATE_TILES"));
        DeepKit.hushMark(plan, bx, by + 1, bz, Dir.of(gx - sx, gz - sz));
    }

    /** A tapering, slightly leaning pylon of deepslate courses with a tuff band and a carved cap. */
    private static void pylon(BlockPlan plan, Ground g, int x, int z, int y, int h, long salt) {
        int gy = Math.min(g.top(x, z), y);
        for (int yy = gy - 2; yy <= y + h; yy++) {
            int r = yy < y + 3 ? 1 : 0;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (r == 1 && Math.abs(dx) + Math.abs(dz) == 2 && yy > y) continue;
                    int bx = x + dx, bz = z + dz;
                    String m = (yy - y) == 6 ? "TUFF_BRICKS" : DeepKit.masonry(salt, bx, yy, bz, y, y + h);
                    plan.set(bx, yy, bz, BlockSpec.of(m));
                }
            }
            if (yy == y + 2) {
                for (Dir d : Dir.values()) plan.set(x + d.dx * 2, yy - 2, z + d.dz * 2, DeepKit.DEEP_BRICK.stairs(d.opposite(), false));
            }
        }
        plan.set(x, y + h + 1, z, BlockSpec.of("CHISELED_DEEPSLATE"));
        plan.set(x, y + h + 2, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
        plan.set(x, y + h + 3, z, BlockSpec.of("LIGHTNING_ROD"));
    }

    // ------------------------------------------------------------------ landings

    /** Hush marks and candle niches in the cut face at the descent's landing spots (every other spot). */
    private static void shrines(BlockPlan plan, Ground g, WorldLayout L, CliffStair.Builder d, long salt) {
        int i = 0;
        for (double[] q : d.landings) {
            if (i++ % 2 != 1) continue;
            // the face is on the wall side: step outward from the centre line until the plan holds lining
            for (int s = 2; s <= 5; s++) {
                int x = (int) Math.floor(q[0] + q[3] * s), z = (int) Math.floor(q[1] + q[4] * s);
                int y = (int) q[2] + 1;
                BlockSpec b = plan.get(x, y, z);
                if (b == null || b.isAir()) continue;
                Dir out = Dir.of(-q[3], -q[4]);
                if (i % 4 == 1) DeepKit.hushMark(plan, x, y, z, out);
                else {
                    plan.set(x, y, z, BlockSpec.AIR);
                    DeepKit.niche(plan, x, y, z);
                }
                break;
            }
        }
    }

    // ------------------------------------------------------------------ anchors

    private static void anchors(BlockPlan plan, Ground g, WorldLayout L, double[] hTop, int crestY, double[] hEnd,
                                double[] r1, double[] r2, double[] r3, WorldLayout.Site moth) {
        double[] mothAt = {moth.x() + 0.5, -10, moth.z() + 0.5};
        look(plan, "head", hTop[0], crestY + 1, hTop[1], mothAt);
        look(plan, "head_down", hTop[0] - 6, crestY + 1, hTop[1] - 4, new double[]{hEnd[0], hEnd[2], hEnd[1]});
        look(plan, "village_foot", hEnd[0], hEnd[2] + 1, hEnd[1], new double[]{hTop[0], crestY + 6, hTop[1]});
        look(plan, "ledge40", r1[0], r1[2] + 1, r1[1], mothAt);
        look(plan, "ledge6", r2[0], r2[2] + 1, r2[1], mothAt);
        look(plan, "foot", r3[0], r3[2] + 1, r3[1], new double[]{r2[0], r2[2], r2[1]});
        look(plan, "view", r3[0] - 30, DeepKit.top(g, r3[0] - 30, r3[1] + 20) + 14, r3[1] + 20, new double[]{r1[0], r1[2] - 10, r1[1]});
    }

    static void look(BlockPlan plan, String name, double x, double feetY, double z, double[] at) {
        double ey = feetY + 1.62;
        double dx = at[0] - x, dy = at[1] - ey, dz = at[2] - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        plan.anchor(new BlockPlan.Anchor(name, x, feetY, z, yaw, pitch));
    }
}
