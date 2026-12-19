package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Gears;
import gg.resona.zone.build.kit.IronTrees;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 고철 거인의 무덤 (Colossus Grave, docs/WORLD.md §3.3): a riveted giant forty blocks long that fell on its back
 * long ago and sank a third of the way into the forest floor. One arm is flung out above the helmet, the other lies
 * across the belly; one knee is still drawn up, an arch players can walk under, and the other shin broke off and lies
 * apart. The chest plate has burst: iron ribs stand open over a dead gear heart, and an iron tree has grown up out of it.
 * Plates run from fresh copper on the sunlit tops to verdigris in every seam; moss, leaf litter and shelf mushrooms have
 * taken the low parts.
 */
public final class ColossusGrave implements SitePlanner {

    @Override
    public String site() {
        return "colossus_grave";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 30;
    }

    private static final String PLATE = "plate", FRAME = "frame", JOINT = "joint";

    /** Local body frame: u from head toward feet, v to the giant's left, y up. */
    private double ox, oz, ux, uz, vx, vz, G;

    /** Scale of the body (1 = the 40-block design) and how far it rides above the ground plane. */
    private static final double K = 1.12, LIFT = 1.6;

    private double[] P(double u, double v, double y) {
        u *= K; v *= K;
        return new double[]{ox + ux * u + vx * v, G + y * K + LIFT, oz + uz * u + vz * v};
    }

    private void cap(Sculpture s, String part, double[] a, double[] b, double r, double blend) {
        r *= K;
        double pad = r + 1;
        s.add(part, Sdfs.capsule(a[0], a[1], a[2], b[0], b[1], b[2], r), new double[]{Math.min(a[0], b[0]) - pad, Math.min(a[1], b[1]) - pad,
                Math.min(a[2], b[2]) - pad, Math.max(a[0], b[0]) + pad, Math.max(a[1], b[1]) + pad, Math.max(a[2], b[2]) + pad}, blend);
    }

    private void cone(Sculpture s, String part, double[] a, double[] b, double ra, double rb, double blend) {
        ra *= K; rb *= K;
        double pad = Math.max(ra, rb) + 1;
        s.add(part, Sdfs.cone(a[0], a[1], a[2], b[0], b[1], b[2], ra, rb), new double[]{Math.min(a[0], b[0]) - pad, Math.min(a[1], b[1]) - pad,
                Math.min(a[2], b[2]) - pad, Math.max(a[0], b[0]) + pad, Math.max(a[1], b[1]) + pad, Math.max(a[2], b[2]) + pad}, blend);
    }

    private void blob(Sculpture s, String part, double[] c, double ru, double rv, double ry, double blend) {
        // ellipsoid aligned with the body frame
        double cu = ux, cv = uz;
        double fu = ru * K, fv = rv * K, fy = ry * K;
        ru = fu; rv = fv; ry = fy;
        final double RU = fu, RV = fv, RY = fy;
        Sdf f = (x, y, z) -> {
            double dx = x - c[0], dz = z - c[2];
            double lu = dx * cu + dz * cv, lv = dx * vx + dz * vz;
            double k0 = Math.sqrt((lu / RU) * (lu / RU) + (lv / RV) * (lv / RV) + ((y - c[1]) / RY) * ((y - c[1]) / RY));
            return (k0 - 1) * Math.min(RU, Math.min(RV, RY));
        };
        double r = Math.max(ru, Math.max(rv, ry)) + 1;
        s.add(part, f, new double[]{c[0] - r, c[1] - r, c[2] - r, c[0] + r, c[1] + r, c[2] + r}, blend);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        G = g.top(cx, cz) + 0.5;
        double ang = Math.toRadians(208);   // head to the north-east, feet south-west
        ux = Math.cos(ang); uz = Math.sin(ang);
        vx = -uz; vz = ux;
        ox = cx + 0.5 - ux * 18 * K; oz = cz + 0.5 - uz * 18 * K;
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 30, (int) G - 4, (int) G + 30, 8));

        Sculpture s = new Sculpture();
        // helmet and face
        blob(s, PLATE, P(0, 0, 1.2), 3.8, 3.6, 3.4, 0);
        blob(s, PLATE, P(-0.6, 0, 3.6), 3.0, 3.2, 1.4, 1.0);            // the brow crest
        s.carve(Sdfs.box(P(-3.0, 0, 2.4)[0], P(-3.0, 0, 2.4)[1], P(-3.0, 0, 2.4)[2], 1.4, 0.45, 1.4, 0.2), box(P(-3.0, 0, 2.4), 3), 0);
        cap(s, JOINT, P(3.4, 0, 0.6), P(5.4, 0, 0.8), 1.7, 0.8);           // neck
        // chest (burst open on top), belly, pelvis
        blob(s, PLATE, P(9.5, 0, 1.4), 5.2, 6.6, 3.8, 1.2);
        blob(s, PLATE, P(15.5, 0, 0.6), 3.8, 5.2, 3.0, 1.4);
        blob(s, PLATE, P(19.5, 0, 0.4), 3.4, 5.8, 3.0, 1.2);
        s.carve(Sdfs.sphere(P(9.0, 0.4, 5.6)[0], P(9.0, 0.4, 5.6)[1], P(9.0, 0.4, 5.6)[2], 4.2), box(P(9, 0.4, 5.6), 5), 0.8);
        // pauldrons
        blob(s, PLATE, P(6.8, 6.6, 1.6), 2.8, 2.6, 2.6, 0.8);
        blob(s, PLATE, P(6.8, -6.6, 1.6), 2.8, 2.6, 2.6, 0.8);
        // right arm flung out above the head: upper arm, elbow, forearm, hand with curled fingers
        cone(s, PLATE, P(6.8, -7.4, 1.2), P(-1.5, -11.5, 0.2), 2.3, 1.9, 0.8);
        cap(s, JOINT, P(-1.5, -11.5, 0.2), P(-1.5, -11.5, 0.2), 1.8, 0.6);
        cone(s, PLATE, P(-1.5, -11.5, 0.2), P(-9.5, -9.5, -0.2), 1.9, 1.6, 0.8);
        blob(s, PLATE, P(-11.5, -9.2, 0.3), 1.9, 2.3, 1.2, 0.6);
        for (int f = 0; f < 4; f++) {
            double fv = -10.8 + f * 0.95;
            cap(s, JOINT, P(-13.0, fv, 0.4), P(-14.6, fv + 0.2, 1.4), 0.55, 0.2);
            cap(s, JOINT, P(-14.6, fv + 0.2, 1.4), P(-14.4, fv + 0.3, 2.8), 0.5, 0.2);
        }
        // left arm across the belly
        cone(s, PLATE, P(6.8, 7.4, 1.4), P(13.0, 8.4, 1.0), 2.2, 1.9, 0.8);
        cone(s, PLATE, P(13.0, 8.4, 1.0), P(15.0, 2.0, 3.6), 1.9, 1.6, 0.8);
        blob(s, PLATE, P(15.4, 0.8, 4.0), 1.8, 2.0, 1.1, 0.6);
        // right leg drawn up: thigh rising to the knee, shin down to the buried foot (the arch)
        cone(s, PLATE, P(21.0, -3.2, 0.6), P(27.5, -3.6, 8.2), 2.8, 2.3, 1.0);
        cap(s, JOINT, P(27.5, -3.6, 8.2), P(27.5, -3.6, 8.2), 2.2, 0.6);
        cone(s, PLATE, P(27.5, -3.6, 8.2), P(34.5, -3.8, -0.4), 2.2, 2.0, 1.0);
        blob(s, PLATE, P(36.5, -3.8, -0.4), 2.8, 2.0, 1.6, 0.8);
        // left leg straight, snapped below the knee; the shin lies apart, rolled
        cone(s, PLATE, P(21.0, 3.4, 0.4), P(29.0, 4.0, 0.0), 2.8, 2.4, 1.0);
        cap(s, JOINT, P(29.0, 4.0, 0.0), P(30.0, 4.1, 0.0), 2.0, 0.5);
        cone(s, PLATE, P(32.5, 8.5, -0.2), P(39.0, 11.5, -0.4), 2.1, 1.8, 0);
        blob(s, PLATE, P(40.2, 12.4, -0.2), 2.4, 1.8, 1.6, 0.6);
        double floor = G - 1.6;
        Skin skin = c -> {
            if (c.y < floor) return null;
            if (c.part.equals(JOINT)) {
                return Mat.of(c.ny > 0.5 ? "IRON_BLOCK" : Rand.patch(salt + 1, c.x, c.y, c.z, 1.6) > 0.2 ? "WAXED_OXIDIZED_COPPER_GRATE" : "IRON_BLOCK",
                        null, null, null);
            }
            if (c.ny > 0.62 && Rand.patch(salt + 2, c.x, 0, c.z, 2.6) > 0.35 && c.y < G + 6.5) return Mat.of("MOSS_BLOCK", null, null, null);
            // rivet seams: a band every 4 blocks along the body reads as plate joints
            double along = (c.x - ox) * ux + (c.z - oz) * uz;
            boolean seam = Math.abs(along / 4.0 - Math.round(along / 4.0)) < 0.09;
            int age = Patina.age(c, salt + 3, 1.05, (int) G);
            if (seam) return Patina.CUT[Math.min(3, age + 1)];
            return age >= 3 && c.ny < 0 ? Patina.BLOCK[3] : Patina.CUT[age];
        };
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(2.0, Set.of(), (int) Math.floor(floor)));
        // ribs over the burst chest, the dead heart, the iron tree that grew out of it
        double[] heart = P(9.5, 0.2, 1.6);
        for (int k = -2; k <= 2; k++) {
            for (int side : new int[]{-1, 1}) {
                for (double t = 0; t <= 1.0; t += 0.08) {
                    double[] p = P(9.5 + k * 1.4, side * (6.0 - 1.5 * t), 2.0 + 3.4 * Math.sin(t * 1.4));
                    int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
                    if (!vox.solid(x, y, z)) plan.set(x, y, z, BlockSpec.of(t > 0.85 ? "IRON_CHAIN" : "IRON_BARS", t > 0.85 ? "axis=y" : ""));
                }
            }
        }
        int hx = (int) Math.floor(heart[0]), hy = (int) Math.floor(heart[1]), hz = (int) Math.floor(heart[2]);
        Gears.flat(plan, hx, hy + 1, hz, new int[]{(int) Math.round(vx), 0, (int) Math.round(vz)}, new int[]{0, 1, 0}, 2.0, 8, 4,
                new Mat[]{Patina.CUT[3], Patina.CUT[3], Patina.CUT[2]}, Patina.CHISELED[3], salt + 4);
        plan.set(hx, hy + 1, hz, BlockSpec.of("WAXED_OXIDIZED_COPPER_BULB", "lit=false,powered=false"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (!vox.solid(hx + dx, hy, hz + dz)) plan.set(hx + dx, hy, hz + dz, BlockSpec.of(Rand.u(salt + 5, dx, dz) < 0.5 ? "ROOTED_DIRT" : "MOSS_BLOCK"));
        }
        double[] tp = P(11.2, -2.0, 0);
        IronTrees.grow(plan, (int) Math.floor(tp[0]), hy, (int) Math.floor(tp[2]),
                new IronTrees.Spec(12, 0.85, 0.5, 3, 5, IronTrees.EMBER, 0.6, 0.3, 0.45, 0.5, salt + 6));
        // the eye: a dead bulb behind the visor
        double[] eye = P(-2.4, 0, 2.4);
        plan.set((int) Math.floor(eye[0]), (int) Math.floor(eye[1]), (int) Math.floor(eye[2]), BlockSpec.of("WAXED_OXIDIZED_COPPER_BULB", "lit=false,powered=false"));
        // a heave of earth round the sunk body, debris plates, mushrooms in its shadow
        for (int x = cx - 30; x <= cx + 30; x++) {
            for (int z = cz - 30; z <= cz + 30; z++) {
                int top = g.top(x, z);
                if (vox.solid(x, top + 1, z) || plan.get(x, top + 1, z) != null) continue;
                boolean near = vox.solid(x + 1, top + 1, z) || vox.solid(x - 1, top + 1, z) || vox.solid(x, top + 1, z + 1) || vox.solid(x, top + 1, z - 1);
                if (!near) continue;
                double u = Rand.u(salt + 7, x, z);
                plan.set(x, top, z, BlockSpec.of(u < 0.4 ? "COARSE_DIRT" : u < 0.7 ? "ROOTED_DIRT" : "PODZOL"));
                if (u < 0.12) plan.set(x, top + 1, z, BlockSpec.of("BROWN_MUSHROOM"));
                else if (u < 0.2) plan.set(x, top + 1, z, BlockSpec.of("FERN"));
                else if (u < 0.26) plan.set(x, top + 1, z, BlockSpec.of("RED_SHRUB"));
            }
        }
        for (int i = 0; i < 9; i++) {
            double a = Rand.u(salt + 8, i) * Math.PI * 2, r = 10 + Rand.u(salt + 9, i) * 14;
            int x = (int) Math.floor(cx + Math.cos(a) * r), z = (int) Math.floor(cz + Math.sin(a) * r);
            int top = g.top(x, z);
            if (vox.solid(x, top + 1, z)) continue;
            plan.set(x, top + 1, z, i % 3 == 0 ? Patina.CUT[3].slab(false) : i % 3 == 1 ? BlockSpec.of("IRON_BARS") : Patina.CUT[2].stairs(gg.resona.zone.worldgen.Dir.values()[i & 3], false));
        }
        int[][] trees = {{cx - 24, cz + 16, 14}, {cx + 24, cz - 14, 16}};
        for (int i = 0; i < trees.length; i++) IronTrees.grow(plan, trees[i][0], g.top(trees[i][0], trees[i][1]), trees[i][1],
                IronTrees.Spec.forest(trees[i][2], salt + 20 + i));
        Cover.paint(plan, g, ctx.layout, cx + 0.5, cz + 0.5, 30, Cover.RUST, salt + 30, (x, z) -> true);
        double[] v = P(14, 26, 0);
        plan.anchor(new BlockPlan.Anchor("view", v[0], g.top((int) Math.floor(v[0]), (int) Math.floor(v[2])) + 3, v[2],
                Props.yaw(cx - v[0], cz - v[2]), -14));
        double[] kn = P(27.5, -3.6, 0);
        plan.anchor(new BlockPlan.Anchor("knee", kn[0], g.top((int) Math.floor(kn[0]), (int) Math.floor(kn[2])) + 1, kn[2], 0, 0));
        return plan;
    }

    private static double[] box(double[] c, double r) {
        return new double[]{c[0] - r, c[1] - r, c[2] - r, c[0] + r, c[1] + r, c[2] + r};
    }
}
