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
 * <p>A grey-white stone wolf sits on a stepped pillar of columnar rock, three ragged tiers, every tier capped with a
 * snow eave and hung with icicles, blue ice in the joints between the columns. The wolf sits with the hind legs folded
 * and the forelegs straight, chest thrown out, a heavy ruff of pointed locks round the throat, head flung back so the
 * open muzzle points 58° up into the sky — dark mouth, white fangs, black nose, ears laid back, blue ice eyes. Snow lies
 * on every up-facing tuft of fur and the fur is streaked in vertical strands. In front of and above the muzzle hang the
 * frozen rings of the howl: three dashed rings of blue ice, larger the farther they are from the mouth, square to the
 * howl, their inner rims of sea lantern so they glow at night and shine by day.
 *
 * <p>v3 (builder critique): the wolf is about 1.7× larger (muzzle tip 39 above the pillar, which is lower: 10) so it
 * reads as a wolf from the pass and across the lake instead of a lumpy stump on a tall drum; tiers have ragged outlines;
 * rings are bigger, closer to the concept's glowing ovals, and lit.
 *
 * <p>Local frame: u forward (the layout facing, 90 = south, toward the abyss), v up, w to the wolf's right; origin on
 * the top of the third tier. Pure function of the terrain model.
 */
public final class WolfStatue implements SitePlanner {

    public static final String SITE = "last_howl";
    /** Bump when the output changes (StructureService rebuilds in place). */
    public static final int VERSION = 4;

    /** Tiers {radius, top above the crag top}. */
    static final double[][] TIERS = {{17.5, 3.5}, {14.5, 7}, {12, 10}};
    static final int PILLAR = 10;
    /** The wolf sits a little forward of the pillar axis so its whole footprint (tail to forepaws) is on the top tier. */
    static final double U0 = 1.0;
    /** Howl direction in the u-v plane (58° up) and its perpendicular pointing up-back (toward the ears). */
    static final double HU = Math.cos(Math.toRadians(58)), HV = Math.sin(Math.toRadians(58));
    static final double PU = -HV, PV = HU;
    static final double[] SKULL = {U0 + 2.0, 30.0, 0};
    static final double MUZZLE = 8.6;
    /** Jaw angle above horizontal: the mouth opens 30°. */
    static final double JAW = Math.toRadians(28);
    /** Rings {distance from the muzzle tip, radius}. */
    static final double[][] RINGS = {{4.5, 4.0}, {10.5, 5.6}, {17.5, 7.2}};

    static final Mat[] FUR = {Mat.of("ANDESITE"), Mat.of("POLISHED_ANDESITE"), Mat.of("DIORITE"), Mat.of("POLISHED_DIORITE"), Mat.of("POLISHED_DIORITE")};
    static final Mat SNOW = Mat.of("SNOW_BLOCK", "SNOW_BRICK_STAIRS", "SNOW_BRICK_SLAB", "SNOW_BRICK_WALL");
    static final Mat[] COLUMN = {Mat.of("DEEPSLATE", null, null, null), Mat.of("COBBLED_DEEPSLATE"), Mat.of("STONE"), Mat.of("ANDESITE")};
    static final Mat PACKED = Mat.of("PACKED_ICE", "PACKED_ICE_BRICK_STAIRS", "PACKED_ICE_BRICK_SLAB", "PACKED_ICE_BRICK_WALL");
    static final Mat BLUE = Mat.of("BLUE_ICE", null, null, null);
    static final Mat GLOW = Mat.of("SEA_LANTERN", null, null, null);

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
        // turned 45° east of the layout facing (south): the lake corridors (east) see the right three-quarter front and
        // the pass (north) the left profile; with the layout facing both saw only the back and the rings edge-on
        double facing = ctx.site.facing() - 45;
        Frame f = new Frame(cx + 0.5, base + 1 + PILLAR, cz + 0.5, facing);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 30, base - 10, base + 90, 4));

        Sculpture s = new Sculpture();
        List<double[]> eaves = new ArrayList<>();
        pillar(s, f, salt, eaves);
        wolf(s, f, salt);
        rings(s, f, salt);
        Skin skin = c -> pick(c, f, salt);
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(2.2, Set.of("ear", "ring", "tooth", "lock"), base - 8));
        dressing(plan, vox, f, salt, eaves);
        details(plan, vox, f);
        anchors(plan, g, f);
        Frost.thaw(plan);
        return plan;
    }

    // ------------------------------------------------------------------ pillar

    /** Tier radius at bearing {@code th}: ragged, so the tiers read as broken rock terraces, not drums. */
    static double tierRadius(long salt, int t, double th) {
        double r = TIERS[t][0];
        return r * (1 + 0.15 * Rand.patch(salt + 5 + t, Math.cos(th) * 9, Math.sin(th) * 9, 4.0));
    }

    /** Three tiers of columnar rock: a bundle of upright prisms per tier, tops staggered, sunk into the crag. */
    private static void pillar(Sculpture s, Frame f, long salt, List<double[]> eaves) {
        double prev = -PILLAR - 6;
        for (int t = 0; t < TIERS.length; t++) {
            double r = TIERS[t][0] * 1.2, top = TIERS[t][1] - PILLAR;
            double step = 2.3;
            int m = (int) Math.ceil(r / step);
            for (int ia = -m; ia <= m; ia++) {
                for (int ib = -m; ib <= m; ib++) {
                    double a = ia * step + (ib % 2 == 0 ? 0 : step / 2), b = ib * step * 0.87;
                    double ju = a + (Rand.u(salt + t, ia * 31 + t, ib) - 0.5) * 0.9, jw = b + (Rand.u(salt + 7 + t, ia * 31 + t, ib) - 0.5) * 0.9;
                    double d = Math.hypot(ju, jw);
                    double rr = tierRadius(salt, t, Math.atan2(jw, ju));
                    if (d > rr - 0.6 + Rand.u(salt + 13, ia * 31 + t, ib) * 0.8) continue;
                    // outer columns of each tier stand lower and more broken: the tier reads as a stepped crown
                    double h = top - (d > rr - 2.5 ? Rand.u(salt + 19 + t, ia * 31 + t, ib) * 2.2 : Rand.u(salt + 23, ia * 31 + t, ib) * 0.6);
                    double hw = 1.05 + Rand.u(salt + 29, ia * 31 + t, ib) * 0.25;
                    double y0 = t == 0 ? prev : TIERS[t - 1][1] - PILLAR - 2;
                    s.add("column", f.wrap(Sdfs.box(ju, (y0 + h) / 2, jw, hw, (h - y0) / 2, hw, 0.35)),
                            f.bounds(ju - 2, y0 - 1, jw - 2, ju + 2, h + 1, jw + 2), 0.5);
                    if (d > rr - 2.6) eaves.add(new double[]{ju, h, jw, t});
                }
            }
        }
    }

    // ------------------------------------------------------------------ wolf

    /** Fur relief: vertical strands (noise stretched along v) over the form, so the stone reads as long shaggy fur. */
    static Sdf fur(Sdf form, long salt, double amp) {
        return (u, v, w) -> {
            double d = form.d(u, v, w);
            if (d > amp + 1.5) return d;
            return d - amp * (0.5 + 0.5 * Rand.patch(salt, u, v * 0.3, w, 1.3));
        };
    }

    private static void wolf(Sculpture s, Frame f, long salt) {
        double o = U0;
        // rump: the round back of the sitting wolf
        add(s, f, "fur", fur(Sdfs.ellipsoid(o - 7.0, 7.5, 0, 5.6, 7.0, 5.4), salt + 1, 0.8), o - 14, -1, -7, o - 0.5, 16, 7, 1.6);
        for (int side = -1; side <= 1; side += 2) {
            double sw = side * 4.4;
            // folded thigh, long axis forward and a little up
            add(s, f, "fur", fur(Forms.ellipsoid(new double[]{o - 4.5, 5.6, sw}, Forms.unit(0.85, 0.5, 0), 7.0,
                    new double[]{0, 1, 0}, 4.6, 3.1), salt + 2 + side, 0.7), o - 13, -1, sw - 4.5, o + 3.5, 12, sw + 4.5, 1.6);
            // hock and the long hind foot lying on the ground
            add(s, f, "fur", Sdfs.capsule(o - 9.5, 2.0, side * 5.0, o + 1.5, 1.4, side * 5.2, 1.7), o - 12, -1, side * 5.1 - 3, o + 4, 5, side * 5.1 + 3, 1.0);
            add(s, f, "paw", Sdfs.box(o + 2.6, 0.9, side * 5.2, 2.0, 0.9, 1.5, 0.5), o, -0.5, side * 5.2 - 2.5, o + 5.5, 2.5, side * 5.2 + 2.5, 0.6);
        }
        // torso rising up and forward from the haunch
        Sdf torso = Forms.ellipsoid(new double[]{o - 1.6, 12.5, 0}, Forms.unit(0.42, 0.91, 0), 10.0, new double[]{1, 0, 0}, 5.6, 5.4);
        add(s, f, "fur", fur(torso, salt + 3, 0.8), o - 10, 1, -7, o + 7, 23, 7, 1.8);
        // the chest thrown out
        add(s, f, "fur", fur(Sdfs.ellipsoid(o + 2.8, 16.8, 0, 4.3, 5.6, 4.6), salt + 4, 0.9), o - 3, 9, -6, o + 8.5, 23, 6, 1.6);
        for (int side = -1; side <= 1; side += 2) {
            double sw = side * 3.4;
            // shoulder blade
            add(s, f, "fur", fur(Forms.ellipsoid(new double[]{o + 1.8, 16.5, side * 3.9}, Forms.unit(0.3, -0.95, 0), 5.0,
                    new double[]{1, 0, 0}, 3.2, 2.5), salt + 5 + side, 0.6), o - 3, 10, side * 3.9 - 4, o + 6, 22, side * 3.9 + 4, 1.3);
            // straight foreleg and paw on the front of the top tier
            add(s, f, "fur", Sdfs.capsule(o + 3.6, 13.5, sw, o + 6.6, 2.4, sw, 1.9), o + 1, 1, sw - 3, o + 9, 16, sw + 3, 1.0);
            add(s, f, "paw", Sdfs.box(o + 7.9, 0.95, sw, 2.3, 0.95, 1.55, 0.5), o + 5, -0.5, sw - 2.5, o + 10.8, 2.5, sw + 2.5, 0.7);
        }
        // neck, thick with the ruff
        add(s, f, "fur", fur(Sdfs.capsule(o + 0.4, 19.5, 0, o + 1.6, 27.0, 0, 3.7), salt + 6, 0.8), o - 5, 14, -5, o + 7, 32, 5, 1.6);
        add(s, f, "fur", Sdfs.lumps(Sdfs.ellipsoid(o + 1.2, 21.6, 0, 5.0, 4.2, 5.0), salt + 7, 1.2, 2.6), o - 6, 16, -7, o + 8, 27, 7, 1.4);
        // pointed locks hanging from the ruff and down the chest (the drawing's dripping white fur)
        for (int k = 0; k < 13; k++) {
            double a = Math.toRadians(-120 + k * 20 + (Rand.u(salt + 8, k) - 0.5) * 8);
            double bu = o + 1.2 + Math.cos(a) * 5.6, bw = Math.sin(a) * 6.0, bv = 19.8 + Rand.u(salt + 9, k) * 1.2;
            double len = 3.6 + Rand.u(salt + 10, k) * 2.0;
            lock(s, f, bu, bv, bw, bu + Math.cos(a) * 0.9, bv - len, bw + Math.sin(a) * 0.9, 1.45);
        }
        for (int k = 0; k < 7; k++) {
            double a = Math.toRadians(-60 + k * 20);
            double bu = o + 3.2 + Math.cos(a) * 4.9, bw = Math.sin(a) * 4.7, bv = 13.0 + (k % 2) * 1.4;
            lock(s, f, bu, bv, bw, bu + Math.cos(a) * 0.6 + 0.4, bv - 3.2 - Rand.u(salt + 11, k) * 1.4, bw + Math.sin(a) * 0.6, 1.3);
        }
        // locks along the bottom of the haunches
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 3; k++) {
                double bu = o - 9.5 + k * 3.0, bw = side * 6.6;
                lock(s, f, bu, 6.0, bw, bu + 0.3, 2.6 + Rand.u(salt + 12, k, side) * 1.2, bw + side * 0.6, 1.25);
            }
        }
        // head, thrown back: skull long along the howl, muzzle, black nose, the dropped lower jaw
        double[] sk = SKULL, dir = {HU, HV, 0}, up = {PU, PV, 0};
        add(s, f, "head", Forms.ellipsoid(sk, dir, 4.4, up, 3.7, 3.8), sk[0] - 5.5, sk[1] - 5.5, -5, sk[0] + 5.5, sk[1] + 5.5, 5, 0.8);
        double[] m0 = {sk[0] + HU * 1.8 + PU * 0.5, sk[1] + HV * 1.8 + PV * 0.5}, m1 = tip();
        add(s, f, "muzzle", Sdfs.cone(m0[0], m0[1], 0, m1[0], m1[1], 0, 2.5, 1.35), sk[0] - 2, sk[1] - 2, -3.5, m1[0] + 2.5, m1[1] + 2.5, 3.5, 0.8);
        add(s, f, "nose", Sdfs.sphere(m1[0] + PU * 0.45, m1[1] + PV * 0.45, 0, 1.2), m1[0] - 2, m1[1] - 2, -2, m1[0] + 2, m1[1] + 2, 2, 0.3);
        double[] j0 = jawRoot(), j1 = {j0[0] + Math.cos(JAW) * 6.6, j0[1] + Math.sin(JAW) * 6.6};
        add(s, f, "jaw", Sdfs.cone(j0[0], j0[1], 0, j1[0], j1[1], 0, 1.9, 1.0), sk[0] - 2, sk[1] - 5, -3, j1[0] + 2, j1[1] + 2, 3, 0.6);
        // cheek ruff behind the jaw hinge
        add(s, f, "fur", Sdfs.lumps(Sdfs.ellipsoid(sk[0] - 1.0, sk[1] - 2.2, 0, 3.0, 3.2, 3.9), salt + 13, 0.9, 2.2), sk[0] - 5, sk[1] - 6, -5, sk[0] + 3, sk[1] + 2, 5, 1.0);
        // fangs: two hang from the muzzle, two stand on the jaw tip
        for (int side = -1; side <= 1; side += 2) {
            double tu = m1[0] - HU * 1.7 - PU * 1.1, tv = m1[1] - HV * 1.7 - PV * 1.1;
            add(s, f, "tooth", Sdfs.capsule(tu, tv, side * 0.85, tu - PU * 1.1, tv - PV * 1.1, side * 0.85, 0.36), tu - 1.5, tv - 1.8, side * 0.85 - 1, tu + 1.5, tv + 1.8, side * 0.85 + 1, 0);
            double bu = j1[0] - Math.cos(JAW) * 0.9, bv = j1[1] - Math.sin(JAW) * 0.9 + 0.7;
            add(s, f, "tooth", Sdfs.capsule(bu, bv, side * 0.7, bu - 0.15, bv + 0.9, side * 0.7, 0.33), bu - 1, bv - 1.2, side * 0.7 - 1, bu + 1, bv + 1.8, side * 0.7 + 1, 0);
        }
        // ears pricked up and a little back (v3.1: laid flat they vanished into the ruff and the head read as a stump)
        for (int side = -1; side <= 1; side += 2) {
            double eu = sk[0] + PU * 2.9 - HU * 0.9, ev = sk[1] + PV * 2.9 - HV * 0.9;
            double tu = eu + PU * 3.6 - HU * 2.2, tv = ev + PV * 3.6 - HV * 2.2;
            add(s, f, "ear", Sdfs.cone(eu, ev, side * 2.3, tu, tv, side * 2.9, 1.9, 0.3), Math.min(eu, tu) - 2.5, Math.min(ev, tv) - 2.5, side * 2.6 - 3,
                    Math.max(eu, tu) + 2.5, Math.max(ev, tv) + 2.5, side * 2.6 + 3, 0.4);
        }
        // brush tail: from the rump round the hind foot on the wolf's left
        add(s, f, "fur", fur(Sdfs.tube(new double[]{o - 11.5, 5.5, -2.5, o - 11.8, 2.2, -6.5, o - 6.0, 1.7, -9.3, o + 0.5, 1.7, -9.1, o + 4.2, 1.6, -7.7},
                new double[]{2.3, 2.7, 2.6, 2.0, 1.1}), salt + 14, 0.7), o - 15, -1, -12.5, o + 6.5, 9, -3, 1.0);
    }

    private static void lock(Sculpture s, Frame f, double u0, double v0, double w0, double u1, double v1, double w1, double r) {
        add(s, f, "lock", Sdfs.cone(u0, v0, w0, u1, v1, w1, r, 0.25), Math.min(u0, u1) - 2, Math.min(v0, v1) - 1, Math.min(w0, w1) - 2,
                Math.max(u0, u1) + 2, Math.max(v0, v1) + 2, Math.max(w0, w1) + 2, 0.9);
    }

    private static void add(Sculpture s, Frame f, String part, Sdf sdf, double u0, double v0, double w0, double u1, double v1, double w1,
                            double blend) {
        s.add(part, f.wrap(sdf), f.bounds(u0, v0, w0, u1, v1, w1), blend);
    }

    static double[] jawRoot() {
        return new double[]{SKULL[0] + HU * 0.8 - PU * 1.7, SKULL[1] + HV * 0.8 - PV * 1.7};
    }

    // ------------------------------------------------------------------ the frozen howl

    static double[] tip() {
        return new double[]{SKULL[0] + HU * MUZZLE + PU * 0.3, SKULL[1] + HV * MUZZLE + PV * 0.3, 0};
    }

    static double[] ringCentre(int i) {
        double[] t = tip();
        return new double[]{t[0] + HU * RINGS[i][0], t[1] + HV * RINGS[i][0], 0};
    }

    /** Three dashed rings square to the howl; about a fifth of every ring is broken away. */
    private static void rings(Sculpture s, Frame f, long salt) {
        double[] ax = {HU, HV, 0}, e1 = {0, 0, 1}, e2 = {HV, -HU, 0};
        for (int i = 0; i < RINGS.length; i++) {
            double[] c = ringCentre(i);
            double R = RINGS[i][1];
            Sdf torus = Forms.torus(c, ax, R, 0.85);
            int segs = 11 + i * 4;
            long rs = salt + 40 + i;
            Sdf dashed = (u, v, w) -> {
                double px = u - c[0], py = v - c[1], pz = w - c[2];
                double a = Math.atan2(px * e2[0] + py * e2[1] + pz * e2[2], px * e1[0] + py * e1[1] + pz * e1[2]);
                int seg = (int) Math.floor((a + Math.PI) / (2 * Math.PI) * segs);
                double d = torus.d(u, v, w);
                return Rand.u(rs, seg) < 0.22 ? Math.max(d, 0.6) : d;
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
                if (c.depth > 0.35) return BLUE;
                // the inner rim (facing the ring's axis) is sea lantern: the rings shine by day and glow at night
                double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
                double[] n = f.local(f.ox + c.nx, f.oy + c.ny, f.oz + c.nz);
                int best = 0;
                double bd = Double.MAX_VALUE;
                for (int i = 0; i < RINGS.length; i++) {
                    double[] rc = ringCentre(i);
                    double d = Math.hypot(Math.hypot(l[0] - rc[0], l[1] - rc[1]), l[2] - rc[2]);
                    if (d < bd) {
                        bd = d;
                        best = i;
                    }
                }
                double[] rc = ringCentre(best);
                double px = l[0] - rc[0], py = l[1] - rc[1], pz = l[2] - rc[2];
                double h = px * HU + py * HV;
                double qx = px - HU * h, qy = py - HV * h, qz = pz;
                double ql = Math.sqrt(qx * qx + qy * qy + qz * qz) + 1e-9;
                double inward = -(n[0] * qx + n[1] * qy + n[2] * qz) / ql;
                if (inward > 0.3) return GLOW;
                return c.ny > 0.6 ? PACKED : BLUE;
            }
            case "tooth" -> {
                return Mat.of("CALCITE");
            }
            case "nose" -> {
                return Mat.of("POLISHED_BLACKSTONE");
            }
            case "column" -> {
                if (c.ny > 0.6 && c.enclosure < 0.5) return SNOW;
                // vertical grain: material by the column's (x, z) only; blue ice in a few joints
                double grain = Rand.patch(salt + 61, c.x, 0, c.z, 1.6);
                if (Math.abs(grain) < 0.05 && c.enclosure > 0.15) return Rand.u(salt + 62, c.x, c.z) < 0.5 ? BLUE : PACKED;
                double l = 0.5 + 0.3 * grain + 0.25 * (light - 0.5);
                return COLUMN[Math.max(0, Math.min(COLUMN.length - 1, (int) (l * COLUMN.length)))];
            }
            case "muzzle", "jaw", "head" -> {
                double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
                // inside the open mouth: the wedge between the jaw (28°) and the muzzle (58°) seen from the hinge
                double[] h = jawRoot();
                double qa = Math.toDegrees(Math.atan2(l[1] - h[1], l[0] - h[0])), qd = Math.hypot(l[0] - h[0], l[1] - h[1]);
                if (!c.part.equals("head") && qa > 31 && qa < 55 && qd > 1.2 && qd < MUZZLE + 0.5 && Math.abs(l[2]) < 1.8) return Mat.of("DEEPSLATE_TILES");
                if (c.ny > 0.62 && c.enclosure < 0.4) return SNOW;
                return fur(light + 0.28 + strand(c, salt));
            }
            default -> {
                if (c.ny > 0.5 && c.enclosure < 0.45) return SNOW;
                return fur(light + 0.28 + strand(c, salt));
            }
        }
    }

    /** Vertical strand shading: the same stretched noise as the fur relief, so grooves read darker. */
    static double strand(Skin.Cell c, long salt) {
        return 0.14 * Rand.patch(salt + 63, c.x, c.y * 0.3, c.z, 1.2);
    }

    /** Grey-white stone fur: polished diorite on the lit tufts, andesite in the middle, tuff in the creases. */
    static Mat fur(double light) {
        int i = (int) Math.floor(light * FUR.length);
        return FUR[Math.max(0, Math.min(FUR.length - 1, i))];
    }

    // ------------------------------------------------------------------ snow eaves, icicles, eyes, lights

    private static void dressing(BlockPlan plan, Voxelizer.Result vox, Frame f, long salt, List<double[]> eaves) {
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
                    if (plan.get(x, y - 1, z) != null) continue;
                    double[] l = f.local(x + 0.5, y + 0.5, z + 0.5);
                    if (l[1] < 1.5 || l[1] > 30 || Math.hypot(l[0], l[2]) > 16) continue;
                    if (Rand.u(salt + 72, x, y, z) < 0.22) Frost.icicle(plan, x, y - 1, z, 1 + (int) (Rand.u(salt + 73, x, z) * 2));
                }
            }
        }
    }

    private static void details(BlockPlan plan, Voxelizer.Result vox, Frame f) {
        // blue ice eyes: the first skull block met coming in from the side, just above the muzzle root
        for (int side = -1; side <= 1; side += 2) {
            double eu = SKULL[0] + HU * 1.6 + PU * 1.3, ev = SKULL[1] + HV * 1.6 + PV * 1.3;
            for (double w = side * 6; Math.abs(w) > 0.5; w -= side * 0.5) {
                double[] p = f.world(eu, ev, w);
                int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
                if (vox.solid(x, y, z)) {
                    plan.set(x, y, z, BlockSpec.of("BLUE_ICE"));
                    break;
                }
            }
        }
        // the rings are lit from the air round them (bright blue ice at night), plus a light in each hollow
        for (int i = 0; i < RINGS.length; i++) {
            double[] c = ringCentre(i);
            double R = RINGS[i][1];
            put(plan, vox, f, c[0], c[1], c[2], 12);
            int k = 6 + 2 * i;
            for (int j = 0; j < k; j++) {
                double a = j * 2 * Math.PI / k;
                double rr = R + 2.0;
                put(plan, vox, f, c[0] + HV * Math.sin(a) * rr, c[1] - HU * Math.sin(a) * rr, Math.cos(a) * rr, 12);
            }
        }
        // soft light on the wolf's chest and face from the front, so the statue is a pale shape at night, not a hole
        put(plan, vox, f, U0 + 14, 14, 0, 9);
        put(plan, vox, f, U0 + 12, 26, 6, 8);
        put(plan, vox, f, U0 + 12, 26, -6, 8);
        // light behind the ice joints of the pillar
        for (int k = 0; k < 4; k++) {
            double a = Math.toRadians(30 + 90 * k);
            put(plan, vox, f, Math.cos(a) * 17.5, -8.5, Math.sin(a) * 17.5, 8);
        }
        // the knights' iron mark driven into the front of the first tier: the first open cell out from the axis
        for (int dv = 0; dv < 3; dv++) {
            for (double u = 8; u < 24; u += 0.5) {
                double[] p = f.world(u, -PILLAR + 1 + dv, 0);
                int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
                if (vox.solid(x, y, z)) continue;
                plan.set(x, y, z, BlockSpec.of(dv == 1 ? "IRON_BARS" : "IRON_CHAIN", dv == 1 ? "" : "axis=y"));
                break;
            }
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
        return f.world(U0, 22, 0);
    }

    private static void anchors(BlockPlan plan, Ground g, Frame f) {
        double[] t = target(f);
        corridor(plan, g, "view1", -420, -2010, t);
        // v3: the lake corridors moved onto the sight lines that clear the valley floor (checked against the terrain
        // model: pillar top to muzzle visible). The old (-330, -2060) / (-270, -2090) saw only the head over a ridge.
        corridor(plan, g, "view2", -329, -2105, t);
        corridor(plan, g, "view2_ice", -308, -2097, t);
        corridor(plan, g, "view3", -279, -2097, t);
        // the profile from the north-east shoulder: head flung back, open jaws, the rings on the diagonal
        look(plan, "profile", new double[]{-384.5, 166, -2144.5}, t);
        orbit(plan, g, "drawing", f, 70, -10, 75, f.world(U0, 24, 0));
        double[] r = ringCentre(1);
        look(plan, "close_rings", f.world(r[0] + 3, r[1] - 3, 22), f.world(r[0], r[1], 0));
        double[] sk = SKULL;
        look(plan, "close_face", f.world(sk[0] + 15, sk[1] - 3, 13), f.world(sk[0] + 3, sk[1] + 2, 0));
        look(plan, "close_snow", f.world(19, -1, 14), f.world(9, -4, 4));
        look(plan, "close_base", f.world(28, -9, 5), f.world(14, -8, 0));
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
