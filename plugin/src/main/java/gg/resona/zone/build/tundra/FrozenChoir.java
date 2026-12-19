package gg.resona.zone.build.tundra;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Figures;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Trails;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 얼어붙은 성가대 (The Frozen Choir) (docs/WORLD.md §3.5): on the terrace above the western valley eleven singers
 * stand in a half circle, frozen mid-hymn — hooded, books open, heads lifted, and over each mouth the last note they
 * sang hangs as a slim crystal of ice. Their choirmaster stands before them with his arm still raised for the next
 * beat. Behind them the apse of the chapel they sang in: a curve of calcite columns, most broken, one arch still
 * standing in the middle with icicles along it. Steps climb to the terrace from the valley floor and the
 * {@code tundra_frozen_choir} waystone below.
 */
public final class FrozenChoir implements SitePlanner {

    /** Focus of the half circle (where the choirmaster stands, at the terrace edge). */
    static final int FX = -818, FZ = -2041;
    static final double FRONT_R = 12.5, BACK_R = 17, APSE_R = 21.5;
    static final double[] STEPS = {-791, -1984, -794, -2004, -795, -2022, -799, -2036, -808, -2038};

    @Override
    public String site() {
        return "frozen_choir";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 30;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xC401;
        int F = ctx.y > 0 ? ctx.y : g.top(FX, FZ - 6);
        plan.sweep(BlockPlan.SweepOp.circle(FX + 0.5, FZ - 8.5, 30, F - 3, F + 24, 4));
        // the chapel floor: worn calcite and andesite flags under the snow, a half circle behind the edge
        for (int x = FX - 24; x <= FX + 24; x++) {
            for (int z = FZ - 24; z <= FZ + 2; z++) {
                double d = Math.hypot(x - FX, z - FZ);
                if (d > APSE_R + 2.5 || z > FZ + 1) continue;
                int top = g.top(x, z);
                if (top > F + 1 || top < F - 1) continue;
                for (int y = top + 1; y < F; y++) plan.set(x, y, z, BlockSpec.of("COBBLESTONE"));
                for (int y = F + 1; y <= top; y++) plan.set(x, y, z, BlockSpec.AIR);
                double p = Rand.patch(salt, x, z, 2.5);
                String m = d > APSE_R + 1 ? (p > 0 ? "SNOW_BLOCK" : "ANDESITE")
                        : Math.abs(d - FRONT_R) < 1.6 ? (p > -0.2 ? "POLISHED_CALCITE_BRICKS" : "CALCITE")
                        : p > 0.3 ? "SNOW_BLOCK" : p > -0.2 ? "POLISHED_ANDESITE" : "CALCITE";
                plan.set(x, F, z, BlockSpec.of(m));
                // the back row's riser: one step of calcite brick, its front edge in stairs
                if (d > BACK_R - 1.6 && d < BACK_R + 1.8 && z < FZ - 1) {
                    plan.set(x, F + 1, z, d < BACK_R - 0.7 ? BlockSpec.of("POLISHED_CALCITE_BRICK_STAIRS",
                            "facing=" + Dir.of(x - FX, z - FZ).id() + ",half=bottom") : BlockSpec.of("POLISHED_CALCITE_BRICKS"));
                }
            }
        }
        // the singers in two rows on the curve, facing the choirmaster: six in front (children at the ends), five on the
        // riser behind, set in the gaps. Hand-carved figures (Figures.carved) — an SDF figure this small is a lump.
        Figures.Carve[] front = {Figures.Carve.CHILD, Figures.Carve.BOOK, Figures.Carve.CLASPED, Figures.Carve.BOOK,
                Figures.Carve.CLASPED, Figures.Carve.CHILD};
        for (int i = 0; i < 6; i++) singer(plan, Math.toRadians(200 + i * 28.0), FRONT_R, F + 1, front[i], false, salt + 10 + i);
        for (int i = 0; i < 5; i++) singer(plan, Math.toRadians(214 + i * 28.0), BACK_R, F + 2, i % 2 == 0 ? Figures.Carve.BOOK
                : Figures.Carve.CLASPED, true, salt + 20 + i);
        // the choirmaster before them, arm raised, back to the valley
        Figures.carved(plan, FX, F + 1, FZ, Dir.NORTH, Figures.Carve.CONDUCTOR, true, false, false, salt + 30);
        // candles the scouts leave at his feet and before the front row: the only warm light up here at night
        int[][] candles = {{FX - 1, FZ + 2, 3}, {FX + 2, FZ + 1, 2}, {FX - 6, FZ - 6, 1}, {FX + 7, FZ - 5, 2}, {FX + 1, FZ - 9, 3}};
        for (int[] c : candles) {
            int cy = F + 1;
            if (plan.get(c[0], cy, c[1]) != null && !plan.get(c[0], cy, c[1]).isAir()) continue;
            plan.set(c[0], cy, c[1], BlockSpec.of("WHITE_CANDLE", "candles=" + c[2] + ",lit=true,waterlogged=false"));
        }
        apse(plan, F, salt + 50);
        // steps up from the valley and the waystone
        Trails.Graded t = Trails.lay(plan, g, STEPS, 3.0, 0.55, Frost.STEPS, "STONE", salt + 60);
        for (int[] m : Trails.marks(t, 22, 6)) Props.stoneLantern(plan, m[0] + 2, m[2] + 1, m[1], salt + m[1]);
        Frost.dust(plan, g, salt + 70, 0.7, (x, z) -> t.contains(x, z));
        plan.anchor(new BlockPlan.Anchor("view", FX + 0.5, F + 2, FZ + 14.5, 180, -6));
        plan.anchor(new BlockPlan.Anchor("choirmaster", FX + 0.5, F + 1, FZ + 2.5, 180, 0));
        TundraKit.dressCuts(plan, ctx.ground);
        Frost.thaw(plan);
        return plan;
    }

    /** One singer at bearing {@code a} on the curve of radius {@code r}, turned to face the choirmaster. */
    private static void singer(BlockPlan plan, double a, double r, int y, Figures.Carve pose, boolean back, long salt) {
        int x = (int) Math.floor(FX + 0.5 + Math.cos(a) * r), z = (int) Math.floor(FZ + 0.5 + Math.sin(a) * r);
        Dir face = Dir.of(FX - x, FZ - z);
        boolean coat = Rand.u(salt, 1) < 0.35;
        Figures.carved(plan, x, y, z, face, pose, back && Rand.u(salt, 2) < 0.6, coat, Rand.u(salt, 3) < 0.7, salt);
        if (Rand.u(salt, 4) < 0.5) plan.setIfAbsent(x + face.dx * 2, y + 1, z + face.dz * 2, BlockSpec.of("LIGHT", "level=6"));
    }

    /** The ruined apse: calcite columns on a curve, one arch still up in the middle. */
    private static void apse(BlockPlan plan, int F, long salt) {
        int n = 9;
        int[][] tops = new int[n][];
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(194 + i * (152.0 / (n - 1)));
            int x = FX + (int) Math.round(Math.cos(a) * APSE_R), z = FZ + (int) Math.round(Math.sin(a) * APSE_R);
            boolean keep = i == 3 || i == 5;
            int h = keep ? 11 : 3 + (int) (Rand.u(salt, i) * 6) + (i == 0 || i == n - 1 ? 0 : 1);
            if (i == 1 || i == 7) h = 9;
            // base
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) plan.set(x + dx, F + 1, z + dz, BlockSpec.of("POLISHED_CALCITE_BRICKS"));
            for (int y = F + 2; y <= F + h; y++) {
                plan.set(x, y, z, BlockSpec.of("CALCITE_PILLAR", "axis=y"));
                for (Dir d : Dir.values()) {
                    if (y > F + h - 1 && !keep && Rand.u(salt + 1, x + d.dx, y, z + d.dz) < 0.6) continue;
                    plan.set(x + d.dx, y, z + d.dz, BlockSpec.of(y == F + 2 ? "POLISHED_CALCITE_BRICK_STAIRS" : "POLISHED_CALCITE_BRICK_WALL",
                            y == F + 2 ? "facing=" + d.opposite().id() + ",half=bottom" : ""));
                }
            }
            if (h >= 9) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) plan.set(x + dx, F + h + 1, z + dz, BlockSpec.of("POLISHED_CALCITE_BRICKS"));
                for (Dir d : Dir.values()) Frost.icicle(plan, x + d.dx * 2, F + h, z + d.dz * 2, 1 + (int) (Rand.u(salt + 2, i, d.ordinal()) * 2));
                plan.set(x + 2, F + h + 1, z, BlockSpec.of("POLISHED_CALCITE_BRICK_STAIRS", "facing=west,half=top"));
                plan.set(x - 2, F + h + 1, z, BlockSpec.of("POLISHED_CALCITE_BRICK_STAIRS", "facing=east,half=top"));
                if (!keep) plan.set(x, F + h + 2, z, BlockSpec.of("SOUL_LANTERN", "hanging=false,waterlogged=false"));
            } else {
                // the fallen drums of the broken column, scattered outward
                double a2 = a + (Rand.u(salt + 3, i) - 0.5);
                for (int k = 1; k <= 2; k++) {
                    int fx = x + (int) Math.round(Math.cos(a2) * (2 + k * 2)), fz = z + (int) Math.round(Math.sin(a2) * (2 + k * 2));
                    plan.set(fx, F + 1, fz, BlockSpec.of("CALCITE_PILLAR", Rand.u(salt + 4, i, k) < 0.5 ? "axis=x" : "axis=z"));
                }
            }
            tops[i] = new int[]{x, z, F + h};
        }
        // the arch between the two kept columns (i = 3 and 5) springing over column 4's stump
        int[] a = tops[3], b = tops[5];
        double mx = (a[0] + b[0]) / 2.0, mz = (a[1] + b[1]) / 2.0, half = Math.hypot(b[0] - a[0], b[1] - a[1]) / 2;
        double ux = (b[0] - a[0]) / (2 * half), uz = (b[1] - a[1]) / (2 * half);
        int spring = F + 12;
        double rise = half * 0.75;
        for (int k = 0; k <= 80; k++) {
            double t = Math.PI * k / 80.0;
            for (double th = 0; th <= 1.1; th += 0.5) {
                double rr = half + th - 0.5;
                int x = (int) Math.floor(mx + 0.5 - Math.cos(t) * rr * ux), z = (int) Math.floor(mz + 0.5 - Math.cos(t) * rr * uz);
                int y = spring + (int) Math.round(Math.sin(t) * (rise + th - 0.5));
                plan.set(x, y, z, BlockSpec.of(k % 10 == 0 ? "POLISHED_CALCITE" : "POLISHED_CALCITE_BRICKS"));
            }
        }
        for (int k = 8; k <= 72; k += 6) {
            double t = Math.PI * k / 80.0;
            int x = (int) Math.floor(mx + 0.5 - Math.cos(t) * (half - 1) * ux), z = (int) Math.floor(mz + 0.5 - Math.cos(t) * (half - 1) * uz);
            int y = spring + (int) Math.round(Math.sin(t) * (rise - 1));
            Frost.icicle(plan, x, y - 1, z, 1 + (int) (Rand.u(salt + 5, k) * 3));
        }
        // a soul lantern on a chain from the keystone: the arch is the one shape you can find from the valley at night
        int ax = (int) Math.floor(mx + 0.5), az = (int) Math.floor(mz + 0.5), ay = spring + (int) Math.round(rise - 0.5);
        for (int k = 1; k <= 2; k++) plan.set(ax, ay - k, az, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(ax, ay - 3, az, BlockSpec.of("SOUL_LANTERN", "hanging=true,waterlogged=false"));
    }
}
