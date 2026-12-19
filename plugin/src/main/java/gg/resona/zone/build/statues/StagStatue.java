package gg.resona.zone.build.statues;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 톱니심장 사슴 (The Gearheart Stag), the Rustwood mascot on Stag Rock (docs/WORLD.md §3.3), built from the user's
 * concept drawing ({@code docs/world/statues/concept_3_stag.png}, plan §3.3 of {@code docs/world/statues/PLAN.md}).
 *
 * <p>A rusted copper-plate stag stands on a mossy dark rock, the right foreleg lifted with the knee thrown forward and
 * the head held high and turned toward the road. Its body is a dark iron frame dressed in riveted copper plates whose
 * seams show the iron between them; the gear heart turns on an axle through the chest, its spoked wheel glowing orange
 * on both flanks with a small gear beside it on the right. The antlers branch like an oak crown, hung with chains,
 * small gears, lanterns and crimson rust drips, every tine ending in a copper lightning rod. Chains hang from the
 * belly; the planted hooves stand on dressed stone blocks set into the rock; red and orange poplar leaves, moss and
 * flowers grow over the base.
 *
 * <p>The body is built square to the world axes (facing east, toward the gorge, so every view corridor sees the front
 * three-quarters and the first corridor reproduces the drawing's camera): plates, gear teeth and seams then land on
 * whole blocks the way the drawing's voxel art does. The head turns {@link #HEAD_YAW} degrees to the stag's right,
 * toward the north road and Cogvale (the layout facing). Pure function of the terrain model.
 */
public final class StagStatue implements SitePlanner {

    public static final String SITE = "stag_rock";
    /** Bump when the output changes (StructureService rebuilds in place). */
    public static final int VERSION = 4;

    /** Body heading (WORLD.md degrees, 0 = east). */
    static final double BODY_YAW = 0;
    /** Head turn to the stag's right (+w, south) in degrees. */
    static final double HEAD_YAW = 32;
    /** Hoof sole height above the frame origin (top of the rock). */
    static final double HOOF = 5;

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

    // ------------------------------------------------------------------ palette

    /** Rusted copper plate, dark to lit. */
    static final Mat[] COPPER = {Mat.of("WAXED_EXPOSED_CUT_COPPER"), Mat.of("WAXED_EXPOSED_COPPER"),
            Mat.of("WAXED_CUT_COPPER"), Mat.of("WAXED_COPPER_BLOCK")};
    static final Mat RUST = Mat.of("RAW_COPPER_BLOCK", null, null, null);
    static final Mat RUST_DEEP = Mat.of("ORANGE_TERRACOTTA", null, null, null);
    /** Dark iron frame and inset panels (the drawing's blue-grey "iron / dark metal"). */
    static final Mat[] IRON = {Mat.of("DEEPSLATE_TILES"), Mat.of("DEEPSLATE_BRICKS"), Mat.of("POLISHED_DEEPSLATE"),
            Mat.of("POLISHED_DEEPSLATE")};
    static final Mat[] JOINT = {Mat.of("DEEPSLATE_TILES"), Mat.of("POLISHED_DEEPSLATE"), Mat.of("POLISHED_DEEPSLATE"),
            Mat.of("POLISHED_BASALT", null, null, null)};
    static final Mat HOOF_MAT = Mat.of("POLISHED_BLACKSTONE");
    /** Muzzle plates: lighter than the frame so the face reads against the dark neck seams. */
    static final Mat[] FACE = {Mat.of("POLISHED_DEEPSLATE"), Mat.of("POLISHED_BASALT", null, null, null),
            Mat.of("POLISHED_TUFF"), Mat.of("POLISHED_TUFF")};
    static final Mat VERDIGRIS = Mat.of("WAXED_WEATHERED_CUT_COPPER");
    static final Mat[] PLINTH = {Mat.of("STONE_BRICKS"), Mat.of("POLISHED_ANDESITE"), Mat.of("STONE_BRICKS"),
            Mat.of("POLISHED_ANDESITE")};
    static final Rocks.Palette ROCK = new Rocks.Palette(
            new Mat[]{Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE", null, null, null), Mat.of("TUFF"), Mat.of("STONE")},
            Mat.of("MOSS_BLOCK"), Mat.of("MOSSY_COBBLESTONE"), null, Mat.of("COBBLED_DEEPSLATE"));

    // ------------------------------------------------------------------ geometry (local u east, v up, w south)

    /** Leg chains {u, v, w ...} from body to fetlock; the hoof follows the last point. */
    static final double[][] LEGS = {
            // right fore (lifted): shoulder, knee thrown forward, cannon hanging back, fetlock
            {7.0, 21.0, 1.8, 12.6, 15.8, 1.8, 11.4, 11.4, 1.8},
            // left fore (planted)
            {6.4, 21.0, -1.8, 7.0, 13.2, -1.8, 7.5, 7.4, -1.8},
            // right hind: hip, stifle, hock, fetlock
            {-8.0, 22.0, 1.8, -5.4, 16.6, 1.8, -9.8, 12.2, 1.8, -8.8, 7.2, 1.8},
            // left hind (striding back)
            {-8.6, 22.0, -1.8, -6.8, 16.8, -1.8, -12.0, 12.4, -1.8, -12.8, 7.2, -1.8},
    };
    /** Hoof centres {u, v, w}. */
    static final double[][] HOOVES = {{11.9, 10.5, 1.8}, {7.8, HOOF + 0.6, -1.8}, {-8.6, HOOF + 0.6, 1.8}, {-12.9, HOOF + 0.6, -1.8}};
    /** Heart centre on the chest (block centres) and the small gear on the right barrel. */
    static final double HEART_U = 6, HEART_V = 23.5, GEAR_U = -2, GEAR_V = 25.5;
    /** Skull centre. */
    static final double SKULL_U = 11.2, SKULL_V = 35.4, SKULL_W = 0.3;
    /** Body lift over the first draft (legs lengthened to the drawing's proportion). */
    static final double LIFT = 3;
    /** Extra crag height under the statue (the frame origin sits this far above the spur). */
    static final int CRAG = 2;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        int cx = ctx.cx(), cz = ctx.cz();
        int base = g.top(cx, cz);
        long salt = ctx.seed;
        // origin on block centres in u/w (so integer u, w are block centres) and on the block floor in v
        Frame f = new Frame(cx + 0.5, base + 1 + CRAG, cz + 0.5, BODY_YAW);

        Sculpture s = new Sculpture();
        List<Branch> antlers = new ArrayList<>();
        sculpt(s, f, salt, antlers);

        Skin stag = c -> skin(c, f, salt);
        Skin skin = Rocks.skin(ROCK, -10_000, salt + 50, stag, "rock");
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan,
                new Voxelizer.Options(2.2, Set.of("antler", "ear", "tine"), base - 6));

        skirt(plan, vox, g, f, base);
        plates(plan, vox, f, salt);
        heart(plan, vox, f, 1, 0);
        heart(plan, vox, f, -1, Math.PI / 8);
        smallGear(plan, vox, f);
        eyes(plan, vox, f);
        tips(plan, vox, f, antlers);
        hangers(plan, vox, f, antlers, salt);
        bellyChains(plan, vox, f, salt);
        flora(plan, vox, s, g, salt);
        dressSpur(plan, vox, g, cx, cz, salt);
        lights(plan, vox, f, g);

        anchors(plan, f, g, cx, cz);
        return plan;
    }

    // ------------------------------------------------------------------ sculpture

    private static void sculpt(Sculpture s, Frame f, long salt, List<Branch> antlers) {
        // rock: a long mossy dark mound, higher under the fore hooves, mostly sunk into the spur
        // a crag of upright blocks: two columns carry the hooves, boulders shoulder them
        Rocks.addColumn(s, "rock", f.world(-2.5, 0, -0.5)[0], f.world(-2.5, 0, -0.5)[2], f.oy - CRAG - 4, f.oy + HOOF - 0.4,
                9.5, 7.6, salt + 7, 0.8);
        Rocks.addColumn(s, "rock", f.world(9.0, 0, 1.5)[0], f.world(9.0, 0, 1.5)[2], f.oy - CRAG - 4, f.oy + HOOF - 1.6,
                6.0, 4.8, salt + 8, 0.8);
        rock(s, f, -1.5, -1.6, 0.0, 15.5, 5.6, 8.6, salt + 1);
        rock(s, f, 10.5, -1.4, 4.0, 6.4, 4.4, 5.8, salt + 2);
        rock(s, f, -12.0, -2.0, -3.0, 6.4, 5.4, 6.4, salt + 3);
        rock(s, f, 15.0, -3.6, -3.5, 3.8, 3.0, 3.6, salt + 4);
        rock(s, f, -16.0, -4.0, 4.0, 4.2, 3.0, 3.8, salt + 5);
        rock(s, f, 2.0, -2.8, 8.0, 4.8, 3.4, 3.2, salt + 6);
        // dressed stone blocks set into the rock under the planted hooves, a lower step under the lifted one
        box(s, f, "plinth", 7.5, HOOF - 1.5, -2.0, 2.5, 1.5, 2.5, 0.2, 0);
        box(s, f, "plinth", -8.5, HOOF - 1.5, 2.0, 2.0, 1.5, 2.0, 0.2, 0);
        box(s, f, "plinth", -12.5, HOOF - 1.5, -2.0, 2.0, 1.5, 2.5, 0.2, 0);
        box(s, f, "plinth", 12.0, HOOF - 2.5, 2.5, 2.0, 1.0, 2.0, 0.2, 0);

        // body on the dark iron frame (plates are laid on afterwards), shaped like a stag rather than a crate: a deep
        // chest, raised withers where the neck springs, the belly tucked up behind the ribs and a round rump, so the
        // back line falls from shoulder to croup and the underline rises from brisket to flank
        box(s, f, "frame", 6.0, 20.9 + LIFT, 0, 4.6, 6.0, 2.6, 1.9, 0);
        box(s, f, "frame", 4.2, 27.3 + LIFT, 0, 3.0, 1.3, 2.0, 1.0, 1.2);
        box(s, f, "frame", -1.5, 22.4 + LIFT, 0, 3.8, 3.5, 2.7, 1.6, 1.0);
        box(s, f, "frame", -8.2, 22.0 + LIFT, 0, 3.8, 4.4, 2.6, 2.8, 1.0);
        // short upturned tail plate
        s.add("plate", f.wrap(bar(new double[]{-11.0, 27.6, 0}, new double[]{-12.6, 29.0, 0}, 0.9, 0.6, 1.0, 0.8, 0.3)),
                f.bounds(-14, 25.5, -2, -10, 30.5, 2), 0.6);

        // neck: a thick plated column rising forward from the chest
        s.add("neck", f.wrap(bar(new double[]{7.4, 26.0, 0}, new double[]{10.4, 33.6, SKULL_W * 0.6}, 2.9, 2.2, 2.3, 2.0, 0.6)),
                f.bounds(3.5, 23, -4, 14.5, 37, 4), 1.2);

        // head: a long wedge turned to the right, muzzle dipped
        double[] back = head(-2.0, 0.5, 0), tip = head(6.6, -1.2, 0);
        s.add("head", f.wrap(bar(back, tip, 2.3, 1.15, 2.1, 1.15, 0.5)), f.bounds(6, 30, -6, 20, 40, 9), 0.9);
        // brow ridge over the eyes
        s.add("head", f.wrap(bar(head(-0.6, 1.9, 0), head(2.6, 1.5, 0), 0.8, 0.7, 1.9, 1.6, 0.3)), f.bounds(7, 33, -5, 16, 40, 7), 0.6);
        for (int side = -1; side <= 1; side += 2) {
            s.add("ear", f.wrap(bar(head(-0.9, 1.4, side * 1.8), head(-2.0, 2.8, side * 4.9), 0.5, 0.4, 1.15, 0.8, 0.2)),
                    f.bounds(5, 32, -10, 17, 41, 10), 0.4);
        }

        // legs: upper segment, joints, cannons, hooves
        for (double[] leg : LEGS) legPiece(s, f, leg);
        for (double[] h : HOOVES) box(s, f, "hoof", h[0] + 0.2, h[1], h[2], 1.3, 0.6, 1.0, 0.3, 0.3);

        // antlers: two branching crowns from the skull
        for (int side = -1; side <= 1; side += 2) antler(s, f, side, salt, antlers);
    }

    /** Head-local (forward along the turned head, up, out to the right) → statue-local {u, v, w}. */
    static double[] head(double fw, double up, double side) {
        double h = Math.toRadians(HEAD_YAW);
        return new double[]{SKULL_U + fw * Math.cos(h) - side * Math.sin(h), SKULL_V + up,
                SKULL_W + fw * Math.sin(h) + side * Math.cos(h)};
    }

    private static void legPiece(Sculpture s, Frame f, double[] p) {
        int n = p.length / 3;
        for (int i = 0; i + 1 < n; i++) {
            double[] a = {p[i * 3], p[i * 3 + 1], p[i * 3 + 2]}, b = {p[i * 3 + 3], p[i * 3 + 4], p[i * 3 + 5]};
            boolean upper = i == 0;
            double ha = upper ? 1.7 : 1.05, hb = upper ? 1.25 : 0.9;
            double sa = upper ? 1.15 : 0.95, sb = upper ? 1.0 : 0.9;
            s.add("leg", f.wrap(bar(a, b, ha, hb, sa, sb, 0.35)), f.bounds(Math.min(a[0], b[0]) - 3, Math.min(a[1], b[1]) - 3,
                    Math.min(a[2], b[2]) - 3, Math.max(a[0], b[0]) + 3, Math.max(a[1], b[1]) + 3, Math.max(a[2], b[2]) + 3), 0.5);
            if (i > 0) {
                double r = i == 1 ? 1.2 : 1.0;
                box(s, f, "joint", a[0], a[1], a[2], r, r, r * 0.92, 0.35, 0.4);
            }
        }
        // fetlock joint above the hoof
        double[] last = {p[(n - 1) * 3], p[(n - 1) * 3 + 1], p[(n - 1) * 3 + 2]};
        box(s, f, "joint", last[0], last[1], last[2], 1.0, 0.9, 0.95, 0.3, 0.4);
    }

    /** One antler as a fixed branch list (head-local, mirrored per side with small differences: never a mirror copy). */
    private static void antler(Sculpture s, Frame f, int side, long salt, List<Branch> out) {
        double k = side > 0 ? 1.0 : 0.93;      // the left crown a little narrower, its tines placed differently
        double j = side > 0 ? 0.0 : 0.8;
        // main beam: out and well back from the skull, rising, its end curling up
        double[][] beam = {{0, 1.0, 1.0}, {-1.8, 3.2, 3.6 * k}, {-4.0, 5.0, 6.6 * k}, {-6.4, 6.6, 9.2 * k},
                {-8.2, 8.6, 11.2 * k}, {-8.8, 11.4, 12.4 * k}};
        branch(s, f, side, beam, new double[]{1.25, 1.05, 0.92, 0.8, 0.7, 0.6}, "antler", out, true);
        // brow tine, forward and up over the face
        branch(s, f, side, new double[][]{{0.0, 1.6, 1.6}, {2.4, 3.0, 2.6}, {3.6, 5.2, 3.6 - j}}, new double[]{0.8, 0.66, 0.58},
                "tine", out, true);
        // first tine: up and a little forward
        branch(s, f, side, new double[][]{{-1.8, 3.2, 3.6 * k}, {-0.6, 7.2, 5.0}, {0.6 + j, 10.6, 6.6}},
                new double[]{0.8, 0.66, 0.58}, "tine", out, true);
        // second tine, the tallest, a twig forward at mid height
        branch(s, f, side, new double[][]{{-4.0, 5.0, 6.6 * k}, {-4.4, 9.2, 8.2}, {-4.2, 12.8, 9.6}, {-3.6 + j, 15.0, 10.2}},
                new double[]{0.8, 0.68, 0.6, 0.56}, "tine", out, true);
        branch(s, f, side, new double[][]{{-4.4, 9.2, 8.2}, {-2.0, 11.0, 7.6}}, new double[]{0.6, 0.56}, "tine", out, true);
        // third tine from the beam's knee
        branch(s, f, side, new double[][]{{-6.4, 6.6, 9.2 * k}, {-7.4, 9.6, 11.6}, {-7.2 - j, 12.0, 13.6}},
                new double[]{0.72, 0.62, 0.56}, "tine", out, true);
        // a long back tine reaching over the shoulders, rising at its end
        branch(s, f, side, new double[][]{{-4.0, 5.0, 6.6 * k}, {-7.4, 5.8, 6.4}, {-10.8, 7.2, 6.6}, {-12.6, 10.0, 7.6 + j}},
                new double[]{0.78, 0.68, 0.6, 0.56}, "tine", out, true);
    }

    /** A branch (head-local polyline; side mirrors the out axis). */
    record Branch(double[] pts, boolean tip) {
        double[] end() {
            int n = pts.length / 3;
            return new double[]{pts[(n - 1) * 3], pts[(n - 1) * 3 + 1], pts[(n - 1) * 3 + 2]};
        }

        double[] at(double t) {
            int n = pts.length / 3;
            double x = t * (n - 1);
            int i = Math.min(n - 2, (int) Math.floor(x));
            double a = x - i;
            return new double[]{pts[i * 3] + (pts[i * 3 + 3] - pts[i * 3]) * a, pts[i * 3 + 1] + (pts[i * 3 + 4] - pts[i * 3 + 1]) * a,
                    pts[i * 3 + 2] + (pts[i * 3 + 5] - pts[i * 3 + 2]) * a};
        }
    }

    private static void branch(Sculpture s, Frame f, int side, double[][] hp, double[] r, String tag, List<Branch> out, boolean tip) {
        double[] pts = new double[hp.length * 3];
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i < hp.length; i++) {
            double[] p = head(hp[i][0], hp[i][1] + 1.0, side * hp[i][2]);
            System.arraycopy(p, 0, pts, i * 3, 3);
            for (int a = 0; a < 3; a++) {
                b[a] = Math.min(b[a], p[a] - 2);
                b[a + 3] = Math.max(b[a + 3], p[a] + 2);
            }
        }
        s.add(tag, f.wrap(Sdfs.tube(pts, r)), f.bounds(b[0], b[1], b[2], b[3], b[4], b[5]), 0.35);
        out.add(new Branch(pts, tip));
    }

    private static void rock(Sculpture s, Frame f, double u, double v, double w, double ru, double rv, double rw, long salt) {
        double pad = Math.min(ru, Math.min(rv, rw)) * 0.5 + 0.6;
        s.add("rock", f.wrap(Rocks.boulder(u, v, w, ru, rv, rw, salt)),
                f.bounds(u - ru - pad, v - rv - pad, w - rw - pad, u + ru + pad, v + rv + pad, w + rw + pad), 0.8);
    }

    private static void box(Sculpture s, Frame f, String tag, double u, double v, double w, double hu, double hv, double hw,
                            double r, double blend) {
        s.add(tag, f.wrap(Sdfs.box(u, v, w, hu, hv, hw, r)), f.bounds(u - hu - 1, v - hv - 1, w - hw - 1, u + hu + 1, v + hv + 1, w + hw + 1),
                blend);
    }

    /**
     * Square-sectioned bar from a to b: half extent {@code ha → hb} across the bar in its vertical plane and {@code sa → sb}
     * sideways (along w, turned with the bar's heading), corners rounded by r. Bounds field, exact enough for voxelizing.
     */
    static Sdf bar(double[] a, double[] b, double ha, double hb, double sa, double sb, double r) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double[] e = {dx / len, dy / len, dz / len};
        // side axis: horizontal, perpendicular to the bar's heading (w when the bar runs in the u-v plane)
        double[] sAx;
        double hl = Math.hypot(e[0], e[2]);
        if (hl < 1e-6) sAx = new double[]{0, 0, 1};
        else sAx = new double[]{-e[2] / hl, 0, e[0] / hl};
        double[] n = {e[1] * sAx[2] - e[2] * sAx[1], e[2] * sAx[0] - e[0] * sAx[2], e[0] * sAx[1] - e[1] * sAx[0]};
        return (x, y, z) -> {
            double px = x - a[0], py = y - a[1], pz = z - a[2];
            double t = px * e[0] + py * e[1] + pz * e[2];
            double ps = px * sAx[0] + py * sAx[1] + pz * sAx[2];
            double pn = px * n[0] + py * n[1] + pz * n[2];
            double tt = Math.max(0, Math.min(1, t / len));
            double hs = sa + (sb - sa) * tt, hn = ha + (hb - ha) * tt;
            double qx = Math.abs(t - len / 2) - len / 2 - Math.min(hn, hs) * 0.6 + r;
            double qy = Math.abs(ps) - hs + r, qz = Math.abs(pn) - hn + r;
            double ox = Math.max(qx, 0), oy = Math.max(qy, 0), oz = Math.max(qz, 0);
            return Math.sqrt(ox * ox + oy * oy + oz * oz) + Math.min(Math.max(qx, Math.max(qy, qz)), 0) - r;
        };
    }

    // ------------------------------------------------------------------ skin

    private static Mat skin(Skin.Cell c, Frame f, long salt) {
        double patch = Rand.patch(salt + 20, c.x, c.y, c.z, 3.0);
        double light = Skin.light(c, patch);
        double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
        switch (c.part) {
            case "frame": {
                if (c.ny > 0.55) return rustCopper(c, light, salt);          // the back is plated over
                return Skin.ramp(IRON, light);
            }
            case "plate":
                return rustCopper(c, light, salt);
            case "neck": {
                // gorget bands: copper plates with an iron seam row every third block
                int row = (int) Math.floor(l[1]);
                if (Math.floorMod(row - 27, 3) == 2 && c.ny < 0.5) return Skin.ramp(IRON, light);
                return rustCopper(c, light, salt);
            }
            case "head": {
                double[] hd = headLocal(l);
                if (hd[0] > 6.0) return HOOF_MAT;                             // nose
                if (hd[0] > 2.6 && hd[1] < -0.1) return Skin.ramp(FACE, light);       // blue-grey muzzle and jaw
                if (c.ny < -0.4) return Skin.ramp(IRON, light);
                return rustCopper(c, light + 0.08, salt);
            }
            case "ear":
                return c.ny < -0.2 ? Skin.ramp(IRON, light) : rustCopper(c, light, salt);
            case "leg": {
                if (c.ny < -0.6) return Skin.ramp(IRON, light);
                if (c.enclosure > 0.62 && Rand.patch(salt + 23, c.x, c.y * 0.3, c.z, 2.0) > 0.25) return VERDIGRIS;
                return rustCopper(c, light, salt);
            }
            case "joint":
                return Skin.ramp(JOINT, light);
            case "hoof":
                return HOOF_MAT;
            case "antler":
            case "tine":
                return rustCopper(c, light + 0.1, salt + 5);
            case "plinth": {
                if (c.ny > 0.6 && Rand.patch(salt + 24, c.x, 0, c.z, 1.6) > 0.35) return Mat.of("CHISELED_STONE_BRICKS", null, null, null);
                return Skin.ramp(PLINTH, light);
            }
            default:
                return Skin.ramp(IRON, light);
        }
    }

    /** Rusted copper: lit ramp, with broad rust blooms (raw copper, deep rust) where the patch noise is high. */
    private static Mat rustCopper(Skin.Cell c, double light, long salt) {
        double rust = Rand.patch(salt + 21, c.x * 0.8, c.y * 0.5, c.z * 0.8, 2.4);
        if (c.depth < 0.6 && rust > 0.42) return rust > 0.62 ? RUST_DEEP : RUST;
        return Skin.ramp(COPPER, light);
    }

    /** Statue-local → head-local {forward, up, side}. */
    static double[] headLocal(double[] l) {
        double h = Math.toRadians(HEAD_YAW);
        double du = l[0] - SKULL_U, dw = l[2] - SKULL_W;
        return new double[]{du * Math.cos(h) + dw * Math.sin(h), l[1] - SKULL_V, -du * Math.sin(h) + dw * Math.cos(h)};
    }

    // ------------------------------------------------------------------ helpers on the placed blocks

    private static int[] cell(Frame f, double u, double v, double w) {
        double[] p = f.world(u, v, w);
        return new int[]{(int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2])};
    }

    /**
     * The spur the terrain raises under the rock is bare stone on every flank (the plateau marks the whole ramp as
     * rock), which read in the client as a grey stepped cone round the statue. Soil it over: turf, moss, coarse dirt and
     * podzol in drifts on the gentle steps, moss and mossy cobble on the steeper ones, with stone left showing as
     * outcrops (steep steps and one patch in four), then grass, ferns, moss carpet and leaf litter on top.
     */
    static void dressSpur(BlockPlan plan, Voxelizer.Result vox, Ground g, int cx, int cz, long salt) {
        int r = 31;   // the site keeps its cells inside radius 32 (StagStatueTest)
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d > r) continue;
                Ground.Col c = g.col(x, z);
                if (c.rock() < 0.5 || c.onRoad() || c.wet()) continue;
                int top = c.top();
                if (plan.get(x, top, z) != null || !free(plan, vox, x, top + 1, z)) continue;
                int slope = 0;
                for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) slope = Math.max(slope, Math.abs(top - g.top(x + n[0], z + n[1])));
                double crop = Rand.patch(salt + 300, x, z, 5.0);
                if (slope >= 3 || crop > 0.42 || d > r - 3 && Rand.u(salt + 305, x, z) < (d - r + 3) / 3) continue;   // outcrop
                double kind = Rand.patch(salt + 301, x, z, 3.5), u = Rand.u(salt + 302, x, z);
                String soil;
                if (slope == 2) soil = kind > 0.1 ? "MOSSY_COBBLESTONE" : "MOSS_BLOCK";
                else if (kind < -0.25) soil = u < 0.6 ? "COARSE_DIRT" : "PODZOL";
                else if (kind < 0.25) soil = u < 0.12 ? "ROOTED_DIRT" : "GRASS_BLOCK";
                else soil = u < 0.75 ? "MOSS_BLOCK" : "GRASS_BLOCK";
                plan.set(x, top, z, BlockSpec.of(soil));
                double p = Rand.u(salt + 303, x, top, z);
                String plant = null;
                if (soil.equals("GRASS_BLOCK")) plant = p < 0.22 ? "SHORT_GRASS" : p < 0.29 ? "FERN" : p < 0.32 ? "POPPY" : null;
                else if (soil.equals("MOSS_BLOCK")) plant = p < 0.2 ? "MOSS_CARPET" : p < 0.26 ? "FERN" : null;
                else if (soil.equals("PODZOL") || soil.equals("COARSE_DIRT")) plant = p < 0.12 ? "FERN" : null;
                if (plant != null) plan.set(x, top + 1, z, BlockSpec.of(plant));
                else if (p > 0.9 && !soil.equals("MOSSY_COBBLESTONE")) {
                    plan.set(x, top + 1, z, BlockSpec.of("LEAF_LITTER", "facing=" + (p > 0.95 ? "east" : "north") + ",segment_amount=" + (1 + (int) (p * 40) % 4)));
                }
            }
        }
    }

    private static boolean free(BlockPlan plan, Voxelizer.Result vox, int x, int y, int z) {
        BlockSpec at = plan.get(x, y, z);
        return !vox.solid(x, y, z) && (at == null || at.isAir());
    }

    private static void put(BlockPlan plan, Frame f, double u, double v, double w, BlockSpec b) {
        int[] c = cell(f, u, v, w);
        plan.set(c[0], c[1], c[2], b);
    }

    /** Fills from the lowest rock block of each column down to the ground so the mound never floats on the slope. */
    private static void skirt(BlockPlan plan, Voxelizer.Result vox, Ground g, Frame f, int base) {
        for (int x = vox.x0; x < vox.x0 + vox.nx; x++) {
            for (int z = vox.z0; z < vox.z0 + vox.nz; z++) {
                int low = Integer.MAX_VALUE;
                for (int y = vox.y0; y < vox.y0 + vox.ny && y < base + 6 + CRAG; y++) {
                    if (vox.solid(x, y, z)) {
                        low = y;
                        break;
                    }
                }
                if (low == Integer.MAX_VALUE) continue;
                int top = g.top(x, z);
                for (int y = low - 1; y > top; y--) {
                    plan.set(x, y, z, BlockSpec.of(y > top + 2 ? "COBBLED_DEEPSLATE" : "DEEPSLATE"));
                }
            }
        }
    }

    /**
     * Copper plates laid one block proud of the iron frame on both flanks: each plate is a rim (one block wide) round a
     * recessed iron panel, rivets (chiseled copper) on the rim corners; the seams between plates show the frame.
     * The left barrel panel is open ribs (iron bars) instead, so the flanks differ.
     */
    private static void plates(BlockPlan plan, Voxelizer.Result vox, Frame f, long salt) {
        // {u0, u1, v0, v1} block-centre ranges (inclusive)
        int[][] right = {{-10, -5, 20, 28}, {-4, 0, 21, 28}};
        int[][] left = {{-10, -5, 20, 28}, {-4, 0, 21, 28}};
        for (int side = -1; side <= 1; side += 2) {
            int[][] list = side > 0 ? right : left;
            for (int pi = 0; pi < list.length; pi++) {
                int[] p = list[pi];
                for (int u = p[0]; u <= p[1]; u++) {
                    for (int v = p[2]; v <= p[3]; v++) {
                        boolean rim = u == p[0] || u == p[1] || v == p[2] || v == p[3];
                        boolean corner = (u == p[0] || u == p[1]) && (v == p[2] || v == p[3]);
                        // the frame block this plate cell sits on
                        int[] core = cell(f, u, v + 0.5, side * 2);
                        if (!vox.solid(core[0], core[1], core[2])) continue;
                        int[] at = cell(f, u, v + 0.5, side * 3);
                        if (corner && (pi < 2) && (v == p[3])) {
                            // rounded top corners: leave the iron showing
                            continue;
                        }
                        if (rim) {
                            Mat m = v >= p[3] - 0 ? COPPER[3] : (v <= p[2] ? COPPER[0] : COPPER[2]);
                            double rust = Rand.patch(salt + 30, u, v, side, 2.2);
                            BlockSpec b = rust > 0.45 ? RUST.block() : m.block();
                            if (corner || (rim && (u - p[0]) % 3 == 0 && (v == p[2]))) b = BlockSpec.of("WAXED_CHISELED_COPPER");
                            plan.set(at[0], at[1], at[2], b);
                        } else if (side < 0 && pi == 1) {
                            plan.set(at[0], at[1], at[2], BlockSpec.of("IRON_BARS"));
                        }
                    }
                }
            }
        }
    }

    /**
     * The gear heart on one flank (side +1 right, -1 left) in the chest's vertical plane: a hub of ochre light with a
     * lit copper bulb cap, eight spokes over a glowing orange disc, a copper rim and eight teeth over dark iron.
     */
    private static void heart(BlockPlan plan, Voxelizer.Result vox, Frame f, int side, double phase) {
        for (int du = -5; du <= 5; du++) {
            for (int dv = -5; dv <= 5; dv++) {
                double rho = Math.hypot(du, dv);
                if (rho > 5.05) continue;
                double u = HEART_U + du, v = HEART_V + dv;
                double th = Math.atan2(dv, du) + phase;
                boolean spoke = du == 0 || dv == 0 || Math.abs(du) == Math.abs(dv);
                int[] back = cell(f, u, v, side * 2), front = cell(f, u, v, side * 3);
                if (rho < 3.5) {
                    plan.set(back[0], back[1], back[2], BlockSpec.of(rho < 0.5 ? "OCHRE_FROGLIGHT" : "SHROOMLIGHT"));
                }
                if (rho < 0.5) {
                    plan.set(front[0], front[1], front[2], BlockSpec.of("OCHRE_FROGLIGHT", "axis=z"));
                    int[] cap = cell(f, u, v, side * 4);
                    plan.set(cap[0], cap[1], cap[2], BlockSpec.of("WAXED_COPPER_BULB", "lit=true,powered=false"));
                } else if (rho < 3.5) {
                    // eight copper spokes from the hub to the toothed rim, the windows between them glowing orange
                    plan.set(front[0], front[1], front[2], spoke ? BlockSpec.of("WAXED_CUT_COPPER") : BlockSpec.of("SHROOMLIGHT"));
                } else {
                    // teeth ring over dark iron
                    if (vox.solid(back[0], back[1], back[2]) || plan.get(back[0], back[1], back[2]) != null) {
                        plan.set(back[0], back[1], back[2], BlockSpec.of("DEEPSLATE_TILES"));
                    }
                    boolean tooth = Math.cos(8 * th) > -0.05;
                    if (tooth) plan.set(front[0], front[1], front[2], BlockSpec.of(rho > 4.6 ? "WAXED_CUT_COPPER" : "WAXED_COPPER_BLOCK"));
                    else if (rho < 4.6) plan.set(front[0], front[1], front[2], BlockSpec.of("POLISHED_BLACKSTONE"));
                    else plan.remove(front[0], front[1], front[2]);
                }
            }
        }
    }

    /** The small gear beside the heart on the right barrel: iron hub, copper ring, six teeth, one block proud. */
    private static void smallGear(BlockPlan plan, Voxelizer.Result vox, Frame f) {
        for (int du = -3; du <= 3; du++) {
            for (int dv = -3; dv <= 3; dv++) {
                double rho = Math.hypot(du, dv);
                if (rho > 3.0) continue;
                double th = Math.atan2(dv, du);
                int[] at = cell(f, GEAR_U + du, GEAR_V + dv, 3);
                int[] top = cell(f, GEAR_U + du, GEAR_V + dv, 4);
                if (rho < 0.5) {
                    plan.set(at[0], at[1], at[2], BlockSpec.of("IRON_BLOCK"));
                    plan.set(top[0], top[1], top[2], BlockSpec.of("POLISHED_BLACKSTONE_BUTTON", "face=wall,facing=south"));
                } else if (rho < 1.5) {
                    plan.set(at[0], at[1], at[2], BlockSpec.of("DEEPSLATE_TILES"));
                } else if (rho < 2.3) {
                    plan.set(at[0], at[1], at[2], BlockSpec.of("WAXED_COPPER_BLOCK"));
                } else if (Math.cos(6 * th) > 0.1) {
                    plan.set(at[0], at[1], at[2], BlockSpec.of("WAXED_CUT_COPPER"));
                }
            }
        }
    }

    /** Dark eyes set in the copper cheeks under the brow. */
    private static void eyes(BlockPlan plan, Voxelizer.Result vox, Frame f) {
        for (int side = -1; side <= 1; side += 2) {
            int[] last = null;
            for (double o = 0; o <= 3.5; o += 0.25) {
                double[] p = head(1.5, 0.9, side * o);
                int[] c = cell(f, p[0], p[1], p[2]);
                if (vox.solid(c[0], c[1], c[2]) && plan.get(c[0], c[1], c[2]) != null) last = c;
            }
            if (last != null) plan.set(last[0], last[1], last[2], BlockSpec.of("POLISHED_BLACKSTONE"));
        }
    }

    /** A copper lightning rod on the end of every tine (the fine antler tips of the drawing). */
    private static void tips(BlockPlan plan, Voxelizer.Result vox, Frame f, List<Branch> antlers) {
        int k = 0;
        for (Branch b : antlers) {
            if (!b.tip()) continue;
            double[] e = b.end();
            int[] c = cell(f, e[0], e[1], e[2]);
            int y = c[1];
            for (int i = 0; i < 3 && vox.solid(c[0], y, c[2]); i++) y++;
            if (!vox.solid(c[0], y - 1, c[2]) || !free(plan, vox, c[0], y, c[2])) continue;
            plan.set(c[0], y, c[2], BlockSpec.of(k++ % 3 == 0 ? "WAXED_LIGHTNING_ROD" : "WAXED_EXPOSED_LIGHTNING_ROD", "facing=up"));
        }
    }

    /** Chains, small gears, lanterns and rust drips hanging from the antler branches. */
    private static void hangers(BlockPlan plan, Voxelizer.Result vox, Frame f, List<Branch> antlers, long salt) {
        double[] ts = {0.3, 0.5, 0.7, 0.9};
        int k = 0;
        for (int bi = 0; bi < antlers.size(); bi++) {
            Branch b = antlers.get(bi);
            for (double t : ts) {
                if (Rand.u(salt + 60, bi, (int) (t * 100)) > 0.5) continue;
                double[] p = b.at(t);
                int[] c = cell(f, p[0], p[1], p[2]);
                int y = c[1];
                while (y > c[1] - 4 && vox.solid(c[0], y, c[2])) y--;
                if (!vox.solid(c[0], y + 1, c[2]) || !free(plan, vox, c[0], y, c[2])) continue;
                int kind = k++ % 5;
                int drop = kind == 4 ? 1 : 3 + (int) (Rand.u(salt + 61, bi, k) * 4);
                boolean ok = true;
                for (int i = 0; i <= drop + 1; i++) if (!free(plan, vox, c[0], y - i, c[2])) ok = false;
                if (!ok) continue;
                if (kind == 4) {
                    // crimson rust drip straight under the branch
                    plan.set(c[0], y, c[2], BlockSpec.of("WEEPING_VINES_PLANT"));
                    plan.set(c[0], y - 1, c[2], BlockSpec.of("WEEPING_VINES", "age=25"));
                    continue;
                }
                String chain = kind % 2 == 0 ? "IRON_CHAIN" : "WAXED_COPPER_CHAIN";
                for (int i = 0; i < drop; i++) plan.set(c[0], y - i, c[2], BlockSpec.of(chain, "axis=y"));
                int ey = y - drop;
                switch (kind) {
                    case 0 -> plan.set(c[0], ey, c[2], BlockSpec.of("WAXED_COPPER_GRATE"));
                    case 1 -> plan.set(c[0], ey, c[2], BlockSpec.of("WAXED_COPPER_LANTERN", "hanging=true"));
                    case 2 -> plan.set(c[0], ey, c[2], BlockSpec.of("WAXED_EXPOSED_CHISELED_COPPER"));
                    default -> plan.set(c[0], ey, c[2], BlockSpec.of("WAXED_EXPOSED_COPPER_GRATE"));
                }
            }
        }
    }

    /** Chains hanging from the belly seams, a few ending in small weights. */
    private static void bellyChains(BlockPlan plan, Voxelizer.Result vox, Frame f, long salt) {
        double[][] spots = {{-10, -2}, {-6, 2}, {-4, -1}, {-1, 2}, {1, -2}, {3, 1}, {-8, 0}, {5, -1}};
        int i = 0;
        for (double[] sp : spots) {
            int[] c = cell(f, sp[0], 20, sp[1]);
            int y = c[1];
            while (y > c[1] - 4 && vox.solid(c[0], y, c[2])) y--;
            while (y < c[1] + 3 && !vox.solid(c[0], y + 1, c[2])) y++;
            if (!vox.solid(c[0], y + 1, c[2])) continue;
            int drop = 2 + (int) (Rand.u(salt + 70, i) * 4);
            boolean ok = true;
            for (int k = 0; k <= drop; k++) if (!free(plan, vox, c[0], y - k, c[2])) ok = false;
            if (!ok) continue;
            for (int k = 0; k < drop; k++) plan.set(c[0], y - k, c[2], BlockSpec.of(i % 3 == 1 ? "WAXED_COPPER_CHAIN" : "IRON_CHAIN", "axis=y"));
            if (i % 3 == 0) plan.set(c[0], y - drop, c[2], BlockSpec.of("WAXED_EXPOSED_COPPER_GRATE"));
            i++;
        }
    }

    /** Moss, red and orange poplar leaves, flowers and leaf litter over the rock; vines down its sides. */
    private static void flora(BlockPlan plan, Voxelizer.Result vox, Sculpture s, Ground g, long salt) {
        List<int[]> tops = new ArrayList<>(), sides = new ArrayList<>();
        for (var e : plan.cells().entrySet()) {
            String m = e.getValue().material();
            long key = e.getKey();
            int x = BlockPlan.keyX(key), y = BlockPlan.keyY(key), z = BlockPlan.keyZ(key);
            if (m.equals("MOSS_BLOCK") || m.equals("MOSSY_COBBLESTONE")) {
                if (free(plan, vox, x, y + 1, z) && s.d(x + 0.5, y + 1.5, z + 0.5) > 0.2) tops.add(new int[]{x, y + 1, z});
            }
            if (m.equals("COBBLED_DEEPSLATE") || m.equals("DEEPSLATE") || m.equals("TUFF") || m.equals("STONE")
                    || m.equals("MOSSY_COBBLESTONE")) {
                sides.add(new int[]{x, y, z});
            }
        }
        tops.sort((a, b) -> a[0] != b[0] ? a[0] - b[0] : a[1] != b[1] ? a[1] - b[1] : a[2] - b[2]);
        String[] flowers = {"POPPY", "RED_TULIP", "ORANGE_TULIP", "SHORT_GRASS", "FERN", "SHORT_GRASS", "DANDELION"};
        for (int[] p : tops) {
            double bush = Rand.patch(salt + 80, p[0], p[2], 4.5);
            double r = Rand.u(salt + 81, p[0], p[1], p[2]);
            double drift = Rand.patch(salt + 84, p[0], p[2], 2.2);
            if (bush > 0.2) {
                String leaf = Rand.patch(salt + 82, p[0], p[2], 2.0) > 0 ? "RED_POPLAR_LEAVES" : "ORANGE_POPLAR_LEAVES";
                plan.set(p[0], p[1], p[2], BlockSpec.of(leaf, "persistent=true"));
                if (bush > 0.5 && r < 0.4 && free(plan, vox, p[0], p[1] + 1, p[2])) {
                    plan.set(p[0], p[1] + 1, p[2], BlockSpec.of(leaf, "persistent=true"));
                }
            } else if (drift > 0.3 && r < 0.6) {
                // a drift of one kind of flower
                int kind = (int) ((Rand.patch(salt + 83, p[0], p[2], 6.0) + 1) * 0.5 * 3.999);
                plan.set(p[0], p[1], p[2], BlockSpec.of(flowers[Math.max(0, Math.min(3, kind)) == 3 ? 2 : Math.max(0, Math.min(3, kind))]));
            } else if (r < 0.32) {
                plan.set(p[0], p[1], p[2], BlockSpec.of(r < 0.08 ? "FERN" : "SHORT_GRASS"));
            } else if (r < 0.5) {
                plan.set(p[0], p[1], p[2], BlockSpec.of("MOSS_CARPET"));
            } else if (r < 0.6) {
                plan.set(p[0], p[1], p[2], BlockSpec.of("LEAF_LITTER", "facing=north,segment_amount=" + (2 + (int) (r * 6) % 3)));
            }
        }
        // vines down the rock faces where a soft patch says so
        int[][] dirs = {{0, 0, -1, 0}, {0, 0, 1, 1}, {1, 0, 0, 2}, {-1, 0, 0, 3}};
        String[] face = {"south", "north", "west", "east"};   // the vine block's side that touches the rock
        for (int[] p : sides) {
            if (Rand.patch(salt + 85, p[0], p[1] * 0.3, p[2], 2.5) < 0.5) continue;
            for (int[] d : dirs) {
                int x = p[0] + d[0], z = p[2] + d[2];
                if (!free(plan, vox, x, p[1], z) || p[1] <= g.top(x, z)) continue;
                plan.set(x, p[1], z, BlockSpec.of("VINE", face[d[3]] + "=true"));
                break;
            }
        }
    }

    /** Hidden light (level 10) tucked in air under the belly and in rock hollows: the statue never sinks into black. */
    private static void lights(BlockPlan plan, Voxelizer.Result vox, Frame f, Ground g) {
        double[][] spots = {{-1, 17, 0}, {-8, 14, 0}, {6, 14, 0}, {15, 8, 4}, {-2, 8, 7}, {-15, 7, -6}};
        for (double[] sp : spots) {
            int[] c = cell(f, sp[0], sp[1], sp[2]);
            if (c[1] <= g.top(c[0], c[2]) + 1) c[1] = g.top(c[0], c[2]) + 2;
            if (!free(plan, vox, c[0], c[1], c[2])) continue;
            plan.set(c[0], c[1], c[2], BlockSpec.of("LIGHT", "level=10"));
        }
    }

    // ------------------------------------------------------------------ anchors

    /** The statue's look-at point (chest height, centre of the body). */
    static double[] target(Frame f) {
        return f.world(0, 27, 0);
    }

    private static void anchors(BlockPlan plan, Frame f, Ground g, int cx, int cz) {
        double[] t = target(f);
        // view corridors (WORLD.md §3.3; view1 moved per PLAN.md §4: the old point is behind a ridge)
        corridor(plan, g, "view1", -925, -957, t);
        look(plan, "view1_old", new double[]{-904.5, g.top(-905, -955) + 1, -954.5}, t);   // behind a ridge: no lane
        corridor(plan, g, "view2", -870, -1080, t);
        corridor(plan, g, "view3", -840, -1125, t);
        // the drawing's camera: right front three-quarter, slightly from below
        orbit(plan, g, "drawing", f, 64, -4, 64, f.world(0, 26, 0));
        // close-ups of the four callouts
        look(plan, "close_a", f.world(HEART_U + 2.5, HEART_V + 1.0, 10.5), f.world(HEART_U, HEART_V, 3));
        double[] ant = head(-3.4, 9.6, 7.0);
        look(plan, "close_b", f.world(ant[0] + 12, ant[1] + 1, ant[2] + 9), f.world(ant[0], ant[1], ant[2]));
        look(plan, "close_c", f.world(-5.5, 25.0, 10.5), f.world(-6.0, 24.0, 3));
        look(plan, "close_d", f.world(21.0, 12.5, 11.0), f.world(10.5, 13.0, 1.8));
        // a standing spot beside the planted fore hoof for the scale shot, and the camera that frames it
        double[] stand = f.world(10.5, HOOF, -4.5);
        plan.anchor(new BlockPlan.Anchor("stand", stand[0], stand[1], stand[2], 180, 0));
        orbit(plan, g, "scale", f, -40, 4, 36, f.world(3, 20, 0));
    }

    private static void corridor(BlockPlan plan, Ground g, String name, double x, double z, double[] t) {
        double y = g.top((int) Math.floor(x), (int) Math.floor(z)) + 1;
        look(plan, name, new double[]{x + 0.5, y, z + 0.5}, t);
        clearSight(plan, g, x + 0.5, y + 1.62, z + 0.5, t);
    }

    /**
     * Opens the sight line from a viewpoint to the statue through the forest: a small glade round the standing spot
     * and a narrow lane of felled trees along the line (only where the line runs low enough for a crown to cut it),
     * stopping at the rock's own clearing. The rust forest otherwise closes every corridor within a few years of
     * growth: the first client pass stood view1 under an autumn oak with the stag showing only its legs.
     */
    static void clearSight(BlockPlan plan, Ground g, double ex, double ey, double ez, double[] t) {
        double dx = t[0] - ex, dz = t[2] - ez, len = Math.hypot(dx, dz);
        for (double d = 0; d < len - 22; d += 3) {
            double px = ex + dx * d / len, pz = ez + dz * d / len, ly = ey + (t[1] - ey) * d / len;
            int gy = g.top((int) Math.floor(px), (int) Math.floor(pz));
            if (ly - gy > 30) continue;   // the line clears any crown here
            plan.sweep(BlockPlan.SweepOp.circle(px, pz, d < 1 ? 7 : 3.5, gy + 1, (int) Math.ceil(ly) + 4, 6));
        }
    }

    private static void orbit(BlockPlan plan, Ground g, String name, Frame f, double bearing, double pitch, double dist, double[] at) {
        double b = Math.toRadians(BODY_YAW + bearing), p = Math.toRadians(pitch);
        double x = at[0] + Math.cos(b) * Math.cos(p) * dist, z = at[2] + Math.sin(b) * Math.cos(p) * dist;
        double y = at[1] + Math.sin(p) * dist - 1.62;
        y = Math.max(y, g.top((int) Math.floor(x), (int) Math.floor(z)) + 1.5);
        look(plan, name, new double[]{x, y, z}, at);
        clearSight(plan, g, x, y + 1.62, z, at);
    }

    /** Anchor with feet at {@code eye - 1.62} looking at {@code at} (Minecraft yaw/pitch). */
    private static void look(BlockPlan plan, String name, double[] feet, double[] at) {
        double ex = feet[0], ey = feet[1] + 1.62, ez = feet[2];
        double dx = at[0] - ex, dy = at[1] - ey, dz = at[2] - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        plan.anchor(new BlockPlan.Anchor(name, feet[0], feet[1], feet[2], yaw, pitch));
    }
}
