package gg.resona.zone.build.statues;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 마지막 울음 (The Last Howl), the Hushed Tundra mascot on the crag west of the Soundless Lake (docs/WORLD.md §3.5),
 * built from the user's concept drawing ({@code docs/world/statues/concept_5_wolf.png}, PLAN.md §3.5).
 *
 * <p>A grey-white stone wolf sits on a stepped pillar of columnar rock, three tiers, every tier capped with a snow
 * eave and hung with icicles, blue ice in the joints between the columns. The wolf sits with the hind legs folded and
 * the forelegs straight, chest thrown out, head flung back so the open muzzle points 60° up into the sky — dark mouth,
 * white teeth, ears laid back, blue ice eyes. Snow lies on every up-facing tuft of fur. In front of and above the
 * muzzle hang the frozen rings of the howl: three broken (dashed) rings of ice, larger the farther they are from the
 * mouth, tilted square to the howl, glowing faintly blue at night.
 *
 * <p>Local frame: u forward (the layout facing, 90 = south, toward the abyss), v up, w to the wolf's right; origin on
 * the top of the third tier. Pure function of the terrain model.
 */
public final class WolfStatue implements SitePlanner {

    public static final String SITE = "last_howl";
    /** Bump when the output changes (StructureService rebuilds in place). */
    public static final int VERSION = 2;

    /** Tiers {radius, top above the crag top}. */
    static final double[][] TIERS = {{12, 5}, {9, 9}, {7, 12}};
    static final int PILLAR = 12;
    /** Howl direction in the u-v plane (60° up). */
    static final double HU = Math.cos(Math.toRadians(60)), HV = Math.sin(Math.toRadians(60));
    static final double[] SKULL = {3.4, 19.6, 0};
    static final double MUZZLE = 6.2;
    /** Rings {distance from the muzzle tip, radius}. */
    static final double[][] RINGS = {{3.0, 3.0}, {7.0, 4.5}, {12.0, 6.0}};

    static final Mat[] FUR = {Mat.of("TUFF"), Mat.of("ANDESITE"), Mat.of("POLISHED_ANDESITE"), Mat.of("DIORITE"), Mat.of("POLISHED_DIORITE")};
    static final Mat SNOW = Mat.of("SNOW_BLOCK", "SNOW_BRICK_STAIRS", "SNOW_BRICK_SLAB", "SNOW_BRICK_WALL");
    static final Mat[] COLUMN = {Mat.of("DEEPSLATE", null, null, null), Mat.of("COBBLED_DEEPSLATE"), Mat.of("STONE"), Mat.of("ANDESITE")};
    static final Mat PACKED = Mat.of("PACKED_ICE", "PACKED_ICE_BRICK_STAIRS", "PACKED_ICE_BRICK_SLAB", "PACKED_ICE_BRICK_WALL");
    static final Mat BLUE = Mat.of("BLUE_ICE", null, null, null);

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
        return 20;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        int cx = ctx.cx(), cz = ctx.cz();
        long salt = ctx.seed ^ 0x3011;
        int[] tops = new int[81];
        int n = 0;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) tops[n++] = g.top(cx + dx, cz + dz);
        java.util.Arrays.sort(tops);
        int base = tops[n / 2];
        double facing = ctx.site.facing();
        Frame f = new Frame(cx + 0.5, base + 1 + PILLAR, cz + 0.5, facing);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 30, base - 10, base + 60, 4));

        Sculpture s = new Sculpture();
        List<double[]> eaves = new ArrayList<>();
        pillar(s, f, base, salt, eaves);
        wolf(s, f, salt);
        rings(s, f, salt);
        Skin skin = c -> pick(c, f, salt);
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(2.2, Set.of("ear", "ring", "tooth"), base - 8));
        dressing(plan, vox, f, base, salt, eaves);
        details(plan, vox, f);
        anchors(plan, g, f);
        Frost.thaw(plan);
        return plan;
    }

    // ------------------------------------------------------------------ pillar

    /** Three tiers of columnar rock: a bundle of upright prisms per tier, tops staggered, sunk into the crag. */
    private static void pillar(Sculpture s, Frame f, int base, long salt, List<double[]> eaves) {
        double prev = -PILLAR - 6;
        for (int t = 0; t < TIERS.length; t++) {
            double r = TIERS[t][0], top = TIERS[t][1] - PILLAR;
            double step = 2.3;
            int m = (int) Math.ceil(r / step);
            for (int ia = -m; ia <= m; ia++) {
                for (int ib = -m; ib <= m; ib++) {
                    double a = ia * step + (ib % 2 == 0 ? 0 : step / 2), b = ib * step * 0.87;
                    double ju = a + (Rand.u(salt + t, ia * 31 + t, ib) - 0.5) * 0.9, jw = b + (Rand.u(salt + 7 + t, ia * 31 + t, ib) - 0.5) * 0.9;
                    double d = Math.hypot(ju, jw);
                    if (d > r - 0.6 + Rand.u(salt + 13, ia * 31 + t, ib) * 0.8) continue;
                    // outer columns of each tier stand a little lower: the tier reads as a stepped crown, not a drum
                    double h = top - (d > r - 2.5 ? Rand.u(salt + 19 + t, ia * 31 + t, ib) * 1.6 : Rand.u(salt + 23, ia * 31 + t, ib) * 0.6);
                    double hw = 1.05 + Rand.u(salt + 29, ia * 31 + t, ib) * 0.25;
                    double y0 = t == 0 ? prev : TIERS[t - 1][1] - PILLAR - 2;
                    s.add("column", f.wrap(Sdfs.box(ju, (y0 + h) / 2, jw, hw, (h - y0) / 2, hw, 0.35)),
                            f.bounds(ju - 2, y0 - 1, jw - 2, ju + 2, h + 1, jw + 2), 0.5);
                    if (d > r - 2.6) eaves.add(new double[]{ju, h, jw, t});
                }
            }
        }
    }

    // ------------------------------------------------------------------ wolf

    private static void wolf(Sculpture s, Frame f, long salt) {
        // haunch and the folded hind legs
        add(s, f, "fur", Sdfs.lumps(Sdfs.ellipsoid(-3.6, 4.6, 0, 5.2, 4.6, 5.6), salt + 1, 0.8, 3), -10, -1, -7, 3, 10.5, 7, 1.0);
        for (int side = -1; side <= 1; side += 2) {
            add(s, f, "fur", Sdfs.ellipsoid(-2.4, 2.9, side * 4.4, 5.0, 3.0, 2.2), -8, -1, side * 4.4 - 3, 3.5, 7, side * 4.4 + 3, 1.2);
            add(s, f, "paw", Sdfs.box(2.6, 0.8, side * 4.6, 1.8, 0.8, 1.2, 0.4), 0, -0.5, side * 4.6 - 2, 5, 2.5, side * 4.6 + 2, 0.6);
        }
        // torso rising forward and up, chest thrown out
        Sdf torso = Forms.ellipsoid(new double[]{1.0, 9.6, 0}, new double[]{0.34, 0.94, 0}, 7.2, new double[]{1, 0, 0}, 4.4, 4.7);
        add(s, f, "fur", Sdfs.lumps(torso, salt + 2, 1.0, 3), -6, 1, -6, 8, 17.5, 6, 1.4);
        add(s, f, "fur", Sdfs.lumps(Sdfs.sphere(3.8, 9.6, 0, 4.1), salt + 3, 0.9, 2.6), -1, 5, -5, 8.5, 14.5, 5, 1.3);
        // forelegs, straight, paws on the front edge of the top tier
        for (int side = -1; side <= 1; side += 2) {
            add(s, f, "fur", Sdfs.capsule(3.9, 9.5, side * 2.5, 5.6, 1.6, side * 2.6, 1.55), 1.5, 0, side * 2.6 - 2.5, 8, 12, side * 2.6 + 2.5, 0.8);
            add(s, f, "paw", Sdfs.box(6.4, 0.75, side * 2.6, 1.7, 0.75, 1.3, 0.4), 4, -0.5, side * 2.6 - 2, 9, 2.5, side * 2.6 + 2, 0.6);
        }
        // neck and mane: a thick ruff of tufts round the throat
        add(s, f, "fur", Sdfs.lumps(Sdfs.capsule(1.8, 14.0, 0, 3.0, 18.4, 0, 3.5), salt + 4, 1.2, 2.8), -3, 9.5, -5.5, 8, 23, 5.5, 1.3);
        // head: skull, the muzzle pointing up the howl, the lower jaw dropped open
        double[] sk = SKULL;
        add(s, f, "head", Sdfs.ellipsoid(sk[0], sk[1], sk[2], 3.0, 2.7, 2.6), sk[0] - 4, sk[1] - 4, -4, sk[0] + 4, sk[1] + 4, 4, 0.8);
        double[] m0 = {sk[0] + HU * 1.2, sk[1] + HV * 1.2 + 0.2, 0}, m1 = {sk[0] + HU * MUZZLE, sk[1] + HV * MUZZLE, 0};
        add(s, f, "muzzle", Sdfs.cone(m0[0], m0[1], 0, m1[0], m1[1], 0, 1.9, 1.05), sk[0] - 2, sk[1] - 2, -3, m1[0] + 2, m1[1] + 2, 3, 0.7);
        double ja = Math.toRadians(30);
        double[] j0 = {sk[0] + 0.9, sk[1] - 1.1, 0}, j1 = {j0[0] + Math.cos(ja) * 5.0, j0[1] + Math.sin(ja) * 5.0, 0};
        add(s, f, "jaw", Sdfs.cone(j0[0], j0[1], 0, j1[0], j1[1], 0, 1.45, 0.75), sk[0] - 1, sk[1] - 4, -2.5, j1[0] + 2, j1[1] + 2, 2.5, 0.5);
        // teeth: two fangs on each jaw at the front of the mouth
        for (int side = -1; side <= 1; side += 2) {
            double tu = m1[0] - HU * 1.2 - 0.25, tv = m1[1] - HV * 1.2 - 0.9;
            add(s, f, "tooth", Sdfs.capsule(tu, tv + 0.4, side * 0.7, tu + 0.25, tv - 0.5, side * 0.7, 0.32), tu - 1, tv - 1.5, side * 0.7 - 1, tu + 1, tv + 1.5, side * 0.7 + 1, 0);
            double bu = j1[0] - 1.0, bv = j1[1] + 0.2;
            add(s, f, "tooth", Sdfs.capsule(bu, bv - 0.3, side * 0.6, bu, bv + 0.6, side * 0.6, 0.3), bu - 1, bv - 1.5, side * 0.6 - 1, bu + 1, bv + 1.5, side * 0.6 + 1, 0);
        }
        // ears laid back
        for (int side = -1; side <= 1; side += 2) {
            add(s, f, "ear", Sdfs.cone(sk[0] - 0.8, sk[1] + 1.9, side * 1.6, sk[0] - 2.9, sk[1] + 4.2, side * 2.1, 1.1, 0.2),
                    sk[0] - 5, sk[1], side * 1.9 - 2.5, sk[0] + 1, sk[1] + 6, side * 1.9 + 2.5, 0.4);
        }
        // tail: from the haunch curling forward round the hind paw
        add(s, f, "fur", Sdfs.tube(new double[]{-7.8, 2.6, -2.4, -6.6, 1.2, -6.0, -2.4, 0.9, -7.2, 2.4, 0.9, -6.4},
                new double[]{1.7, 1.5, 1.3, 0.9}), -11, -1, -10, 5, 5, -3, 0.8);
    }

    private static void add(Sculpture s, Frame f, String part, Sdf sdf, double u0, double v0, double w0, double u1, double v1, double w1,
                            double blend) {
        s.add(part, f.wrap(sdf), f.bounds(u0, v0, w0, u1, v1, w1), blend);
    }

    // ------------------------------------------------------------------ the frozen howl

    static double[] tip() {
        return new double[]{SKULL[0] + HU * MUZZLE, SKULL[1] + HV * MUZZLE, 0};
    }

    static double[] ringCentre(int i) {
        double[] t = tip();
        return new double[]{t[0] + HU * RINGS[i][0], t[1] + HV * RINGS[i][0], 0};
    }

    /** Three dashed rings square to the howl; about a third of every ring is broken away. */
    private static void rings(Sculpture s, Frame f, long salt) {
        double[] ax = {HU, HV, 0}, e1 = {0, 0, 1}, e2 = {HV, -HU, 0};
        for (int i = 0; i < RINGS.length; i++) {
            double[] c = ringCentre(i);
            double R = RINGS[i][1];
            Sdf torus = Forms.torus(c, ax, R, 0.75);
            int segs = 10 + i * 4;
            long rs = salt + 40 + i;
            Sdf dashed = (u, v, w) -> {
                double px = u - c[0], py = v - c[1], pz = w - c[2];
                double a = Math.atan2(px * e2[0] + py * e2[1] + pz * e2[2], px * e1[0] + py * e1[1] + pz * e1[2]);
                int seg = (int) Math.floor((a + Math.PI) / (2 * Math.PI) * segs);
                double d = torus.d(u, v, w);
                return Rand.u(rs, seg) < 0.3 ? Math.max(d, 0.6) : d;
            };
            double m = R + 1.5;
            add(s, f, "ring", dashed, c[0] - m, c[1] - m, -m, c[0] + m, c[1] + m, m, 0);
        }
    }

    // ------------------------------------------------------------------ materials

    private static Mat pick(Skin.Cell c, Frame f, long salt) {
        double patch = Rand.patch(salt + 60, c.x, c.y, c.z, 3.0);
        double light = Skin.light(c, patch);
        switch (c.part) {
            case "ring" -> {
                return c.depth > 0.35 ? BLUE : PACKED;
            }
            case "tooth" -> {
                return Mat.of("CALCITE");
            }
            case "column" -> {
                if (c.ny > 0.6 && c.enclosure < 0.5) return SNOW;
                // vertical grain: material by the column's (x, z) only; blue ice in a few joints
                double grain = Rand.patch(salt + 61, c.x, 0, c.z, 1.6);
                if (Math.abs(grain) < 0.05 && c.enclosure > 0.15) return Rand.u(salt + 62, c.x, c.z) < 0.5 ? BLUE : PACKED;
                double l = 0.5 + 0.3 * grain + 0.25 * (light - 0.5);
                return COLUMN[Math.max(0, Math.min(COLUMN.length - 1, (int) (l * COLUMN.length)))];
            }
            case "muzzle", "jaw" -> {
                double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
                // the inside of the open mouth: cells whose normal faces into the gap between muzzle and jaw
                double[] t = tip();
                double mouthU = (t[0] + SKULL[0]) / 2 + 1.2, mouthV = (t[1] + SKULL[1]) / 2 - 1.4;
                if (Math.hypot(l[0] - mouthU, l[1] - mouthV) < 2.3 && c.enclosure > 0.25) return Mat.of("DEEPSLATE_TILES");
                if (c.ny > 0.6 && c.enclosure < 0.4 && c.part.equals("muzzle")) return SNOW;
                return fur(light);
            }
            default -> {
                if (c.ny > 0.58 && c.enclosure < 0.42) return SNOW;
                return fur(light);
            }
        }
    }

    /** Grey-white stone fur: polished diorite on the lit tufts, andesite in the middle, tuff in the creases. */
    static Mat fur(double light) {
        int i = (int) Math.floor(light * FUR.length);
        return FUR[Math.max(0, Math.min(FUR.length - 1, i))];
    }

    // ------------------------------------------------------------------ snow eaves, icicles, eyes, lights

    private static void dressing(BlockPlan plan, Voxelizer.Result vox, Frame f, int base, long salt, List<double[]> eaves) {
        // snow eaves on the rim columns: a snow-brick slab pushed one block out over the edge, icicles under it
        for (double[] e : eaves) {
            double d = Math.hypot(e[0], e[2]);
            double ou = e[0] / d, ow = e[2] / d;
            double[] p = f.world(e[0] + ou * 1.6, e[1] + 0.2, e[2] + ow * 1.6);
            int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
            if (vox.solid(x, y, z) || plan.get(x, y, z) != null) continue;
            boolean any = false;
            for (int dx = -1; dx <= 1 && !any; dx++) for (int dz = -1; dz <= 1 && !any; dz++) any = vox.solid(x + dx, y - 1, z + dz);
            if (!any) continue;
            plan.set(x, y, z, BlockSpec.of("SNOW_BRICK_SLAB", "type=bottom"));
            if (Rand.u(salt + 70, x, z) < 0.7 && !vox.solid(x, y - 1, z)) Frost.icicle(plan, x, y - 1, z, 1 + (int) (Rand.u(salt + 71, x, y, z) * 4));
        }
        // icicles under the fur: wherever a tuft overhangs open air
        for (int x = vox.x0; x < vox.x0 + vox.nx; x++) {
            for (int z = vox.z0; z < vox.z0 + vox.nz; z++) {
                for (int y = vox.y0 + 2; y < vox.y0 + vox.ny; y++) {
                    if (!vox.solid(x, y, z) || vox.solid(x, y - 1, z) || vox.solid(x, y - 2, z)) continue;
                    double[] l = f.local(x + 0.5, y + 0.5, z + 0.5);
                    if (l[1] < 1.5 || l[1] > 18 || Math.hypot(l[0], l[2]) > 12) continue;
                    if (Rand.u(salt + 72, x, y, z) < 0.22) Frost.icicle(plan, x, y - 1, z, 1 + (int) (Rand.u(salt + 73, x, z) * 2));
                }
            }
        }
    }

    private static void details(BlockPlan plan, Voxelizer.Result vox, Frame f) {
        // blue ice eyes on the skull surface, either side of the brow
        for (int side = -1; side <= 1; side += 2) {
            double[] p = f.world(SKULL[0] + 2.0, SKULL[1] + 1.0, side * 1.9);
            plan.set((int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2]), BlockSpec.of("BLUE_ICE"));
        }
        // hidden light in each ring's hollow (centre and a few points round it), and behind the ice joints of the pillar
        for (int i = 0; i < RINGS.length; i++) {
            double[] c = ringCentre(i);
            double R = RINGS[i][1];
            put(plan, vox, f, c[0], c[1], c[2], 9);
            for (int k = 0; k < 3; k++) {
                double a = k * 2 * Math.PI / 3 + i;
                put(plan, vox, f, c[0] + HV * Math.sin(a) * (R - 1.4), c[1] - HU * Math.sin(a) * (R - 1.4), Math.cos(a) * (R - 1.4), 9);
            }
        }
        for (int k = 0; k < 4; k++) {
            double a = Math.toRadians(30 + 90 * k);
            put(plan, vox, f, Math.cos(a) * 13.5, -9.5, Math.sin(a) * 13.5, 8);
        }
        // the knights' iron mark driven into the front of the first tier
        for (int dv = 0; dv < 3; dv++) {
            double[] p = f.world(12.6, -PILLAR + 2 + dv, 0);
            int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
            if (!vox.solid(x, y, z)) plan.set(x, y, z, BlockSpec.of(dv == 1 ? "IRON_BARS" : "IRON_CHAIN", dv == 1 ? "" : "axis=y"));
        }
    }

    private static void put(BlockPlan plan, Voxelizer.Result vox, Frame f, double u, double v, double w, int level) {
        double[] p = f.world(u, v, w);
        int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
        if (vox.solid(x, y, z) && !vox.core(x, y, z)) return;
        if (plan.get(x, y, z) != null && !plan.get(x, y, z).isAir() && !vox.core(x, y, z)) return;
        plan.set(x, y, z, BlockSpec.of("LIGHT", "level=" + level));
    }

    // ------------------------------------------------------------------ anchors

    static double[] target(Frame f) {
        return f.world(2, 14, 0);
    }

    private static void anchors(BlockPlan plan, Ground g, Frame f) {
        double[] t = target(f);
        corridor(plan, g, "view1", -420, -2010, t);
        corridor(plan, g, "view2", -330, -2060, t);
        corridor(plan, g, "view2_ice", -290, -2060, t);
        corridor(plan, g, "view3", -270, -2090, t);
        orbit(plan, g, "drawing", f, 70, -10, 60, f.world(2, 16, 0));
        double[] r = ringCentre(1);
        look(plan, "close_rings", f.world(r[0] + 2, r[1] - 2, 16), f.world(r[0], r[1], 0));
        double[] sk = SKULL;
        look(plan, "close_face", f.world(sk[0] + 9, sk[1] + 3, 9), f.world(sk[0] + 1.5, sk[1] + 2, 0));
        look(plan, "close_snow", f.world(15, -2, 11), f.world(8, -6, 3));
        look(plan, "close_base", f.world(22, -10, 4), f.world(11, -9, 0));
    }

    private static void corridor(BlockPlan plan, Ground g, String name, double x, double z, double[] t) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), w = g.water(bx, bz);
        // NONE is Integer.MIN_VALUE: never subtract from it (view1 once came out at y = MIN_VALUE)
        double y = (w == TerrainModel.NONE ? g.top(bx, bz) : Math.max(g.top(bx, bz), w - 1)) + 1;
        look(plan, name, new double[]{x + 0.5, y, z + 0.5}, t);
    }

    private static void orbit(BlockPlan plan, Ground g, String name, Frame f, double bearing, double pitch, double dist, double[] at) {
        double b = Math.toRadians(90 + bearing), p = Math.toRadians(pitch);
        double x = at[0] + Math.cos(b) * Math.cos(p) * dist, z = at[2] + Math.sin(b) * Math.cos(p) * dist;
        double y = at[1] - Math.sin(p) * dist - 1.62;
        y = Math.max(y, g.top((int) Math.floor(x), (int) Math.floor(z)) + 1.5);
        look(plan, name, new double[]{x, y, z}, at);
    }

    private static void look(BlockPlan plan, String name, double[] feet, double[] at) {
        double ex = feet[0], ey = feet[1] + 1.62, ez = feet[2];
        double dx = at[0] - ex, dy = at[1] - ey, dz = at[2] - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        plan.anchor(new BlockPlan.Anchor(name, feet[0], feet[1], feet[2], yaw, pitch));
    }
}
