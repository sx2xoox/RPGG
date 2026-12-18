package gg.resona.zone.build.statues;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 종지기 왜가리 (The Bellringer Heron), the Ashen Mire mascot in the Ember lagoon (docs/WORLD.md §3.6), built from the
 * user's concept drawing ({@code docs/world/statues/concept_6_heron.png}, PLAN.md §3.6).
 *
 * <p>A grey stone heron stands on one leg on the crown of a huge verdigris bronze bell sunk half into the lagoon. The
 * other leg is drawn up under the belly with the toes hanging; the neck is an S; three thin crest plumes stream back
 * from the head; the golden beak points forward and holds a chain with a small bell at its end. The folded wings are
 * laid in rows of overlapping feathers whose long tips hang below the body, darker towards the ends. The bell is
 * banded and riveted, cracked from the lip, and the cracks glow like embers; broken dark-stone walls and two cross-
 * topped pillars stand in the water round it, and the soul sand under the lagoon sends bubbles up beside it ("the bell
 * still breathes").
 *
 * <p>Local frame: u forward (the layout facing, 216 = toward the drowned chapel), v up, w to the heron's right; origin
 * at the lagoon surface (the first air above the water) over the site centre. The heron itself is authored relative
 * to the bell's crown. Pure function of the terrain model.
 */
public final class HeronStatue implements SitePlanner {

    public static final String SITE = "bellringer_heron";
    /** Bump when the output changes (StructureService rebuilds in place). */
    public static final int VERSION = 1;

    /** Bell: height from the lagoon bed, lip and shoulder radii, tilt of its axis (local u, w components). */
    static final double BELL_H = 20, LIP = 8.4, SHOULDER = 6.3, CROWN = 3.8;
    static final double[] AXIS = unit(-0.12, 1, 0.09);
    /** Ring bands as fractions of the bell height. */
    static final double[] BANDS = {0.4, 0.6, 0.79};
    /** Crack angles round the bell (radians from local u). */
    static final double[] CRACKS = {-1.15, -0.25, 0.9, 2.1, 3.0};

    static final Mat[] FEATHER = {Mat.of("SMOOTH_BASALT"), Mat.of("TUFF"), Mat.of("STONE"), Mat.of("ANDESITE"), Mat.of("POLISHED_ANDESITE")};
    static final Mat[] RUIN = {Mat.of("DEEPSLATE_BRICKS"), Mat.of("POLISHED_BASALT", null, null, null), Mat.of("BASALT", null, null, null), Mat.of("COBBLED_DEEPSLATE")};
    static final Mat VERDIGRIS = Mat.of("WAXED_OXIDIZED_COPPER");
    static final Mat WEATHERED = Mat.of("WAXED_WEATHERED_COPPER");
    static final Mat BAND = Mat.of("WAXED_WEATHERED_CUT_COPPER");
    static final Mat RIVET = Mat.of("WAXED_OXIDIZED_CHISELED_COPPER", null, null, null);
    static final Mat EMBER = Mat.of("MAGMA_BLOCK", null, null, null);
    static final Mat GLOW = Mat.of("SHROOMLIGHT", null, null, null);
    static final Mat BEAK = Mat.of("WAXED_EXPOSED_COPPER");
    static final Mat GOLD = Mat.of("GOLD_BLOCK", null, null, null);
    static final Mat ASH = Mat.of("SMOOTH_STONE", null, "SMOOTH_STONE_SLAB", null);
    static final Mat LEG = Mat.of("TUFF");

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
        long salt = ctx.seed ^ 0x6E70;
        int w0 = g.water(cx, cz);
        int surface = w0 == TerrainModel.NONE ? g.top(cx, cz) + 1 : w0;
        int bed = g.top(cx, cz);
        Frame f = new Frame(cx + 0.5, surface, cz + 0.5, ctx.site.facing());
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 28, bed - 2, surface + 50, 4));

        double h0 = bed - surface + 0.5;                // the bell's lip stands on the lagoon bed
        double[] crown = {AXIS[0] * BELL_H, h0 + AXIS[1] * BELL_H, AXIS[2] * BELL_H};
        Sculpture s = new Sculpture();
        bell(s, f, h0);
        ruins(s, f, h0, salt);
        heron(s, f, crown, salt);
        Skin skin = c -> pick(c, f, h0, crown, salt);
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(2.2, Set.of("leg", "plume", "beak", "toe"), bed + 1, true));
        details(plan, g, vox, f, h0, crown, salt);
        anchors(plan, g, f, crown);
        return plan;
    }

    // ------------------------------------------------------------------ the bell

    static double radius(double h) {
        double t = h / BELL_H;
        if (t < 0.76) {
            // a near-straight cone from the lip to the shoulder, the lip flaring out a little
            double k = Math.max(0, Math.min(1, (t - 0.05) / 0.71));
            return LIP - (LIP - SHOULDER) * Math.pow(k, 1.3) + (t < 0.45 ? 0.35 * (0.45 - t) / 0.45 : 0);
        }
        double q = (t - 0.76) / 0.24;
        return SHOULDER * Math.sqrt(Math.max(0, 1 - q * q * (1 - CROWN * CROWN / (SHOULDER * SHOULDER))));
    }

    /** {height along the axis, radial distance, angle round it from local u} of a local point. */
    static double[] bellPolar(double u, double v, double w, double h0) {
        double pu = u, pv = v - h0, pw = w;
        double h = pu * AXIS[0] + pv * AXIS[1] + pw * AXIS[2];
        double ru = pu - AXIS[0] * h, rv = pv - AXIS[1] * h, rw = pw - AXIS[2] * h;
        return new double[]{h, Math.sqrt(ru * ru + rv * rv + rw * rw), Math.atan2(rw, ru)};
    }

    private static void bell(Sculpture s, Frame f, double h0) {
        Sdf body = (u, v, w) -> {
            double[] p = bellPolar(u, v, w, h0);
            return Math.max(Math.max(p[1] - radius(p[0]), -p[0]), p[0] - BELL_H) * 0.8;
        };
        double m = LIP + 2;
        add(s, f, "bell", body, -m, h0 - 1, -m, m, h0 + BELL_H + 1, m, 0);
        // bands: rings standing a block proud of the body
        for (double b : BANDS) {
            double h = b * BELL_H;
            double[] c = {AXIS[0] * h, h0 + AXIS[1] * h, AXIS[2] * h};
            add(s, f, "band", Forms.torus(c, AXIS, radius(h) + 0.45, 0.9), c[0] - m, c[1] - 2, c[2] - m, c[0] + m, c[1] + 2, c[2] + m, 0.4);
        }
        // the hanging loop on the crown, half hidden under the heron's toes
        double[] top = {AXIS[0] * BELL_H, h0 + AXIS[1] * BELL_H, AXIS[2] * BELL_H};
        double[] across = {0, 0, 1};
        add(s, f, "band", Forms.torus(new double[]{top[0] - 1.6, top[1] + 0.6, top[2]}, across, 1.7, 0.6),
                top[0] - 4, top[1] - 1, top[2] - 2, top[0] + 1, top[1] + 3, top[2] + 2, 0);
    }

    // ------------------------------------------------------------------ the ruins

    /** Broken walls (one with an arch) and two cross-topped pillars in the water round the bell. */
    private static void ruins(Sculpture s, Frame f, double h0, long salt) {
        // {angle from u (deg), radius, length, top above the surface}
        double[][] walls = {{150, 13.0, 7, 9.0}, {212, 12.5, 6, 5.5}, {268, 13.0, 4, 3.5}, {95, 13.5, 3.5, 3.0}};
        for (int i = 0; i < walls.length; i++) {
            double a = Math.toRadians(walls[i][0]), r = walls[i][1], len = walls[i][2], top = walls[i][3];
            double cu = Math.cos(a) * r, cw = Math.sin(a) * r;
            double tu = -Math.sin(a), tw = Math.cos(a);               // along the wall (tangent to the ring)
            int segs = (int) Math.ceil(len / 1.5);
            for (int k = 0; k < segs; k++) {
                double t = (k + 0.5) / segs - 0.5;
                double su = cu + tu * t * len, sw = cw + tw * t * len;
                double h = top - Math.abs(t) * 3.5 - Rand.u(salt + 11 + i, k) * 2.2;
                if (h < 0.8) h = 0.8;
                Sdf seg = rotY(Sdfs.box(0, (h0 + h) / 2, 0, 0.75, (h - h0) / 2, 0.9, 0.2), su, sw, a);
                add(s, f, "ruin", seg, su - 2.5, h0 - 1, sw - 2.5, su + 2.5, h + 1, sw + 2.5, 0.3);
            }
            if (i == 0) {
                // the arch: a round-headed opening through the tallest wall
                Sdf hole = Sdfs.union(Sdfs.capsule(cu, 1.0, cw, cu, 3.6, cw, 1.5), Sdfs.box(cu, -2, cw, 1.5, 3, 1.5, 0));
                s.carve(f.wrap(hole), f.bounds(cu - 3, h0 - 1, cw - 3, cu + 3, 6, cw + 3), 0.2);
            }
        }
        // pillars with a cross on top
        double[][] pillars = {{118, 14.0, 10.0}, {238, 14.0, 7.5}};
        for (double[] p : pillars) {
            double a = Math.toRadians(p[0]), r = p[1], h = p[2];
            double pu = Math.cos(a) * r, pw = Math.sin(a) * r;
            add(s, f, "ruin", Sdfs.box(pu, (h0 + h) / 2, pw, 0.8, (h - h0) / 2, 0.8, 0.2), pu - 2, h0 - 1, pw - 2, pu + 2, h + 1, pw + 2, 0);
            add(s, f, "ruin", Sdfs.box(pu, h + 1.6, pw, 0.5, 1.8, 0.5, 0.1), pu - 1, h - 1, pw - 1, pu + 1, h + 4, pw + 1, 0);
            add(s, f, "ruin", Sdfs.box(pu, h + 2.2, pw, 0.5, 0.5, 1.6, 0.1), pu - 1, h + 1, pw - 2.5, pu + 1, h + 3.5, pw + 2.5, 0);
        }
        // a few fallen blocks in the shallows
        for (int k = 0; k < 5; k++) {
            double a = Rand.u(salt + 31, k) * Math.PI * 2, r = 10 + Rand.u(salt + 32, k) * 4.5;
            double pu = Math.cos(a) * r, pw = Math.sin(a) * r;
            add(s, f, "ruin", Sdfs.lumps(Sdfs.box(pu, h0 + 1.5, pw, 1.2, 1.6 + Rand.u(salt + 33, k) * 2.5, 1.0, 0.4), salt + 34 + k, 0.4, 1.5),
                    pu - 3, h0 - 1, pw - 3, pu + 3, 5, pw + 3, 0);
        }
    }

    /** A field authored round the origin (x radial, z along the ring), turned by {@code a} and moved to (cu, cw). */
    private static Sdf rotY(Sdf sdf, double cu, double cw, double a) {
        double c = Math.cos(a), sn = Math.sin(a);
        return (u, v, w) -> {
            double du = u - cu, dw = w - cw;
            return sdf.d(du * c + dw * sn, v, -du * sn + dw * c);
        };
    }

    // ------------------------------------------------------------------ the heron

    private static void heron(Sculpture s, Frame f, double[] o, long salt) {
        // standing leg on the crown: toes gripping, shin, thigh into the belly
        double[] foot = p(o, 1.0, 0.6, -0.8), knee = p(o, 0.4, 5.0, -0.7), hip = p(o, -0.6, 8.8, -0.5);
        cap(s, f, "toe", foot, p(o, 3.6, 0.5, -1.5), 0.42);
        cap(s, f, "toe", foot, p(o, 3.4, 0.5, 0.3), 0.42);
        cap(s, f, "toe", foot, p(o, 2.8, 0.5, -2.8), 0.42);
        cap(s, f, "toe", foot, p(o, -1.4, 0.5, -0.7), 0.42);
        cap(s, f, "leg", foot, knee, 0.72);
        cap(s, f, "leg", knee, hip, 0.85);
        // the drawn-up leg, toes hanging
        double[] hip2 = p(o, -0.2, 9.4, 1.0), knee2 = p(o, 2.4, 7.2, 1.4), foot2 = p(o, 1.2, 5.0, 1.6);
        cap(s, f, "leg", hip2, knee2, 0.7);
        cap(s, f, "leg", knee2, foot2, 0.6);
        cap(s, f, "toe", foot2, p(o, 2.4, 3.6, 1.6), 0.36);
        cap(s, f, "toe", foot2, p(o, 1.1, 3.3, 2.3), 0.36);
        cap(s, f, "toe", foot2, p(o, 0.5, 3.6, 1.1), 0.36);

        // body: a long tilted egg, tail back and down, breast forward and up
        double[] along = unit(-0.88, -0.47, 0);
        double[] bc = p(o, -0.8, 11.8, 0);
        add(s, f, "body", Sdfs.lumps(Forms.ellipsoid(bc, along, 6.6, new double[]{0, 1, 0}, 3.6, 3.2), salt + 1, 0.35, 2.2),
                bc[0] - 7, bc[1] - 5, -4.5, bc[0] + 7, bc[1] + 5, 4.5, 0.8);
        // folded wings over the flanks and back
        for (int side = -1; side <= 1; side += 2) {
            double[] wc = p(o, -1.7, 12.2, side * 1.55);
            add(s, f, "wing", Forms.ellipsoid(wc, along, 7.2, new double[]{0, 1, side * 0.25}, 3.2, 2.0),
                    wc[0] - 8, wc[1] - 5, wc[2] - 3, wc[0] + 8, wc[1] + 5, wc[2] + 3, 0.6);
        }
        // long drooping feather tips under the wings and at the tail: the drawing's curtain of hanging plumes
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 8; i++) {
                double t = i / 7.0;
                double[] base = add3(p(o, -1.7, 12.2, side * 2.6), along, -2.5 + t * 8.0);
                base[1] -= 2.0 + t * 0.6;
                double len = 2.5 + t * 4.5 + Rand.u(salt + 20 + side, i) * 1.8;
                double[] tip = {base[0] - 0.6 - t * 1.2, base[1] - len, base[2] + side * 0.4};
                cap(s, f, "plume", base, tip, 0.42);
            }
        }
        double[] tail = add3(bc, along, 6.0);
        for (int k = -2; k <= 2; k++) {
            double len = 3.0 + (2 - Math.abs(k)) * 0.8 + Rand.u(salt + 25, k + 2) * 0.8;
            cap(s, f, "plume", tail, new double[]{tail[0] - 2.4 - Math.abs(k) * 0.3, tail[1] - len, tail[2] + k * 1.1}, 0.42);
        }

        // S neck: forward from the breast, back over itself, forward again to the head
        double[] n = {o[0] + 3.2, o[1] + 13.6, o[2], o[0] + 4.7, o[1] + 16.3, o[2], o[0] + 3.7, o[1] + 19.0, o[2],
                o[0] + 2.7, o[1] + 21.5, o[2], o[0] + 3.7, o[1] + 23.9, o[2], o[0] + 5.3, o[1] + 25.1, o[2]};
        add(s, f, "neck", Sdfs.tube(n, new double[]{1.9, 1.6, 1.35, 1.2, 1.1, 1.0}), o[0], o[1] + 11, -3, o[0] + 8, o[1] + 27, 3, 0.9);
        // ruff of plumes hanging from the front of the neck
        for (int k = 0; k < 3; k++) {
            double[] a = p(o, 4.9 - k * 0.2, 17.4 + k * 0.6, (k - 1) * 0.5);
            cap(s, f, "plume", a, new double[]{a[0] + 0.9, a[1] - 3.2 - k * 0.5, a[2]}, 0.38);
        }
        // head, beak, crest
        double[] hc = p(o, 5.9, 25.4, 0);
        add(s, f, "head", Sdfs.ellipsoid(hc[0], hc[1], hc[2], 2.1, 1.4, 1.25), hc[0] - 3, hc[1] - 2.5, -2.5, hc[0] + 3, hc[1] + 2.5, 2.5, 0.5);
        double[] b0 = p(o, 7.5, 25.2, 0), b1 = beakTip(o);
        add(s, f, "beak", Sdfs.cone(b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], 0.8, 0.22), b0[0] - 1, b0[1] - 1.5, -1.5, b1[0] + 1, b0[1] + 1.5, 1.5, 0.3);
        double[][] crest = {
                {4.6, 26.3, 0.3, 1.8, 27.2, 0.5, -1.3, 26.6, 0.8, -3.8, 25.0, 1.1, -5.4, 23.1, 1.2},
                {4.4, 26.0, -0.3, 1.6, 26.4, -0.6, -1.0, 25.2, -1.0, -3.0, 23.4, -1.3},
                {4.3, 26.5, 0.0, 2.2, 28.0, 0.0, -0.6, 28.2, 0.2, -3.2, 27.0, 0.3, -5.6, 25.6, 0.4, -7.2, 24.0, 0.4}};
        for (double[] c : crest) {
            double[] q = c.clone();
            double[] radii = new double[q.length / 3];
            for (int i = 0; i < q.length; i += 3) {
                q[i] += o[0];
                q[i + 1] += o[1];
                q[i + 2] += o[2];
                radii[i / 3] = 0.78 - 0.33 * i / (double) q.length;
            }
            add(s, f, "plume", Sdfs.tube(q, radii), o[0] - 9, o[1] + 21, -3, o[0] + 6, o[1] + 30, 3, 0.2);
        }
    }

    static double[] beakTip(double[] o) {
        return p(o, 13.2, 24.6, 0);
    }

    static double[] p(double[] o, double u, double v, double w) {
        return new double[]{o[0] + u, o[1] + v, o[2] + w};
    }

    private static double[] add3(double[] a, double[] d, double k) {
        return new double[]{a[0] + d[0] * k, a[1] + d[1] * k, a[2] + d[2] * k};
    }

    private static void cap(Sculpture s, Frame f, String part, double[] a, double[] b, double r) {
        add(s, f, part, Sdfs.capsule(a[0], a[1], a[2], b[0], b[1], b[2], r),
                Math.min(a[0], b[0]) - r - 1, Math.min(a[1], b[1]) - r - 1, Math.min(a[2], b[2]) - r - 1,
                Math.max(a[0], b[0]) + r + 1, Math.max(a[1], b[1]) + r + 1, Math.max(a[2], b[2]) + r + 1, 0.3);
    }

    private static void add(Sculpture s, Frame f, String part, Sdf sdf, double u0, double v0, double w0, double u1, double v1, double w1,
                            double blend) {
        s.add(part, f.wrap(sdf), f.bounds(u0, v0, w0, u1, v1, w1), blend);
    }

    static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }

    // ------------------------------------------------------------------ materials

    private static Mat pick(Skin.Cell c, Frame f, double h0, double[] crown, long salt) {
        double patch = Rand.patch(salt + 60, c.x, c.y, c.z, 3.0);
        double light = Skin.light(c, patch);
        double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
        switch (c.part) {
            case "bell", "band" -> {
                double[] bp = bellPolar(l[0], l[1], l[2], h0);
                double t = bp[0] / BELL_H;
                // ember cracks: zigzag seams up from the lip on the bell body
                if (c.part.equals("bell") && t > 0.2 && t < 0.76) {
                    for (int i = 0; i < CRACKS.length; i++) {
                        double reach = 0.5 + 0.24 * Rand.u(salt + 70, i);
                        if (t > reach) continue;
                        double a = CRACKS[i] + 0.07 * Math.sin(bp[0] * 1.4 + i) + 0.04 * Math.signum(Math.sin(bp[0] * 2.3 + i * 2));
                        double off = Math.abs(Math.IEEEremainder(bp[2] - a, Math.PI * 2)) * bp[1];
                        if (off < 0.6) return c.depth < 0.9 ? EMBER : GLOW;
                    }
                }
                if (c.part.equals("band")) {
                    // rivets: every 30° on the bands
                    double a = bp[2] / (Math.PI * 2) * 12;
                    if (Math.abs(a - Math.rint(a)) * (Math.PI * 2 / 12) * bp[1] < 0.5) return RIVET;
                    return BAND;
                }
                if (c.ny > 0.7 && t > 0.9) return light > 0.6 ? WEATHERED : VERDIGRIS;
                return Rand.patch(salt + 61, c.x, c.y, c.z, 5.0) + 0.6 * (light - 0.5) > 0.45 ? WEATHERED : VERDIGRIS;
            }
            case "ruin" -> {
                if (l[1] < 1.3 && l[1] > -0.5 && c.enclosure < 0.6) return Rand.u(salt + 62, c.x, c.y, c.z) < 0.5 ? Mat.of("MUD_BRICKS") : RUIN[0];
                if (c.ny > 0.7 && l[1] < 4) return Mat.of("MOSS_BLOCK");
                double grain = Rand.patch(salt + 63, c.x, c.y, c.z, 2.0);
                return Skin.ramp(RUIN, 0.5 + 0.35 * grain + 0.2 * (light - 0.5));
            }
            case "beak" -> {
                return l[0] - crown[0] > 11.4 ? GOLD : BEAK;
            }
            case "leg", "toe" -> {
                return LEG;
            }
            case "plume" -> {
                // the hanging feather tips darken towards their ends; crest plumes stay pale
                double hv = l[1] - crown[1];
                if (hv > 20) return Skin.ramp(FEATHER, 0.55 + 0.4 * light);
                if (hv < 6.5) return FEATHER[0];
                if (hv < 8.5) return FEATHER[1];
                return Skin.ramp(FEATHER, 0.25 + 0.5 * light);
            }
            case "wing" -> {
                // overlapping feather rows: bands running along the wing, each row's lower edge in shadow
                double along = -(l[0] - crown[0]) * 0.88 - (l[1] - crown[1]) * 0.47;
                double across = (l[1] - crown[1]) - 0.35 * along;
                double row = across / 1.6;
                double frac = row - Math.floor(row);
                double lit = light + (Math.floorMod((int) Math.floor(row), 2) == 0 ? 0.08 : -0.06) - (frac < 0.3 ? 0.22 : 0);
                if (c.ny > 0.78 && c.enclosure < 0.3) return ASH;
                return Skin.ramp(FEATHER, lit);
            }
            default -> {
                if (c.ny > 0.78 && c.enclosure < 0.3 && (c.part.equals("head") || c.part.equals("neck") || c.part.equals("body"))) return ASH;
                return Skin.ramp(FEATHER, light + 0.1);
            }
        }
    }

    // ------------------------------------------------------------------ eyes, the hand bell, lights, the lagoon

    private static void details(BlockPlan plan, Ground g, Voxelizer.Result vox, Frame f, double h0, double[] crown, long salt) {
        // ember eyes either side of the head
        for (int side = -1; side <= 1; side += 2) {
            double[] e = f.world(crown[0] + 6.6, crown[1] + 25.7, side * 1.15);
            plan.set((int) Math.floor(e[0]), (int) Math.floor(e[1]), (int) Math.floor(e[2]), BlockSpec.of("OCHRE_FROGLIGHT"));
        }
        // the small bell on a chain from the beak, near its tip
        double[] t = beakTip(crown);
        double[] hang = f.world(t[0] - 1.4, t[1] - 0.5, t[2]);
        int hx = (int) Math.floor(hang[0]), hy = (int) Math.floor(hang[1]), hz = (int) Math.floor(hang[2]);
        if (!vox.solid(hx, hy, hz)) plan.set(hx, hy, hz, GOLD.block());
        for (int k = 1; k <= 4; k++) plan.set(hx, hy - k, hz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(hx, hy - 5, hz, BlockSpec.of("BELL", "attachment=ceiling,facing=north"));
        // hidden light: inside the crown (the belly glows red from below), and in two ruin walls
        put(plan, vox, f, crown[0] - AXIS[0] * 2.5, crown[1] - AXIS[1] * 2.5, crown[2] - AXIS[2] * 2.5, 9);
        put(plan, vox, f, Math.cos(Math.toRadians(105)) * 12.5, 3, Math.sin(Math.toRadians(105)) * 12.5, 8);
        put(plan, vox, f, Math.cos(Math.toRadians(150)) * 11.5, 5, Math.sin(Math.toRadians(150)) * 11.5, 8);
        // the bell still breathes: soul sand on the bed beside it sends bubble columns up through the lagoon
        for (int k = 0; k < 4; k++) {
            double a = Math.toRadians(20 + 90 * k) + Rand.u(salt + 80, k) * 0.6;
            double[] q = f.world(Math.cos(a) * (LIP + 1.6), 0, Math.sin(a) * (LIP + 1.6));
            int x = (int) Math.floor(q[0]), z = (int) Math.floor(q[2]);
            if (vox.solid(x, g.top(x, z) + 1, z) || !g.col(x, z).wet()) continue;
            int top = g.top(x, z), w = g.water(x, z);
            plan.set(x, top, z, BlockSpec.of("SOUL_SAND"));
            for (int y = top + 1; y < w; y++) plan.set(x, y, z, BlockSpec.of("BUBBLE_COLUMN", "drag=false"));
        }
        // lily pads on the open water round the ruins
        int cx = (int) Math.floor(f.ox), cz = (int) Math.floor(f.oz);
        for (int x = cx - 16; x <= cx + 16; x++) {
            for (int z = cz - 16; z <= cz + 16; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d < LIP + 2.5 || d > 16) continue;
                Ground.Col c = g.col(x, z);
                if (!c.wet() || plan.get(x, c.water(), z) != null || plan.get(x, c.water() - 1, z) != null) continue;
                if (Rand.patch(salt + 90, x, z, 3.5) > 0.35 && Rand.u(salt + 91, x, z) < 0.45) plan.set(x, c.water(), z, BlockSpec.of("LILY_PAD"));
            }
        }
    }

    private static void put(BlockPlan plan, Voxelizer.Result vox, Frame f, double u, double v, double w, int level) {
        double[] p = f.world(u, v, w);
        int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
        if (vox.solid(x, y, z) && !vox.core(x, y, z)) return;
        BlockSpec at = plan.get(x, y, z);
        if (at != null && !at.isAir() && !vox.core(x, y, z)) return;
        if (!vox.solid(x, y, z) && !vox.solid(x, y + 1, z)) return;     // only tucked under or inside stone
        plan.set(x, y, z, BlockSpec.of("LIGHT", "level=" + level));
    }

    // ------------------------------------------------------------------ anchors

    static double[] target(Frame f, double[] crown) {
        return f.world(crown[0] + 2, crown[1] + 12, 0);
    }

    private static void anchors(BlockPlan plan, Ground g, Frame f, double[] crown) {
        double[] t = target(f, crown);
        look(plan, "view1", new double[]{-1040.5, 68, -214.5}, t);      // the Ember Ferry jetty end: the side profile
        corridor(plan, g, "view2", -1004, -344, t);
        corridor(plan, g, "view3", -1160, -250, t);
        orbit(plan, g, "drawing", f, 80, -5, 50, f.world(crown[0] + 2, crown[1] + 10, 0));
        look(plan, "close_a", f.world(crown[0] - 4, crown[1] + 27, 9), f.world(crown[0] + 1, crown[1] + 26, 0));     // crest plumes
        look(plan, "close_b", f.world(crown[0] + 12, crown[1] + 22, 8), f.world(crown[0] + 11.5, crown[1] + 22, 0)); // beak and bell
        look(plan, "close_c", f.world(crown[0] - 4, crown[1] + 11, -9), f.world(crown[0] - 2, crown[1] + 10, 0));    // feathers
        look(plan, "close_d", f.world(-15, 2, -11), f.world(0, 3, 0));                                               // the bell
    }

    private static void corridor(BlockPlan plan, Ground g, String name, double x, double z, double[] t) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z), w = g.water(bx, bz);
        double y = (w == TerrainModel.NONE ? g.top(bx, bz) + 1 : Math.max(g.top(bx, bz) + 1, w));
        look(plan, name, new double[]{x + 0.5, y, z + 0.5}, t);
    }

    private static void orbit(BlockPlan plan, Ground g, String name, Frame f, double bearing, double pitch, double dist, double[] at) {
        double[] hd = f.heading();
        double fac = Math.atan2(hd[1], hd[0]);
        double b = fac + Math.toRadians(bearing), p = Math.toRadians(pitch);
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
