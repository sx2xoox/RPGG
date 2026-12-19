package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 울부짖는 숫양 (The Bellowing Ram), the Whispering Fields mascot on Ram Knoll (docs/WORLD.md §3.2).
 *
 * <p>A great ram rears onto a split boulder, hind hooves on the lower rock, fore hooves planted on the higher one, chest
 * thrown out and head raised 30° with the mouth open mid-bellow toward the pilgrim road. Its fleece is a living hedge
 * (flowering azalea on the sunlit curls, azalea in the shade, moss deep in the creases), face, chest and legs are
 * weathered stone, and the two great horns coil one and a half turns in waxed verdigris copper, hung with copper wind
 * chimes: three bells and three lanterns under each horn, the statue's night lights. Offerings of pots, flowers and
 * ribbon banners lie at its feet, and a pilgrim stair spirals once round the knoll so visitors see it from every side
 * before they arrive in front of it.
 *
 * <p>Sculpted as a signed distance field in a local frame (u = facing, v = up, w = the ram's right) and voxelized at
 * half-block resolution; a pure function of the terrain model.
 */
public final class BellowingRam implements SitePlanner {

    public static final String SITE = "ram_knoll";

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return 6;
    }

    @Override
    public int priority() {
        return 20;
    }

    // ------------------------------------------------------------------ palette

    static final Rocks.Palette FIELD_ROCK = new Rocks.Palette(
            new Mat[]{Mat.of("MOSSY_COBBLESTONE"), Mat.of("COBBLESTONE"), Mat.of("ANDESITE"), Mat.of("STONE")},
            Mat.of("MOSS_BLOCK"), Mat.of("MOSSY_COBBLESTONE"), null, Mat.of("MOSSY_COBBLESTONE"));

    private static final Mat MOSS = Mat.of("MOSS_BLOCK", null, null, null);
    private static final Mat AZALEA_BLOOM = Mat.of("FLOWERING_AZALEA_LEAVES", null, null, null);
    private static final Mat AZALEA = Mat.of("AZALEA_LEAVES", null, null, null);
    private static final Mat CHERRY = Mat.of("CHERRY_LEAVES", null, null, null);
    /** Pale limestone fleece, dark to lit: reads as a white ram on the green knoll from across the fields. */
    private static final Mat[] FLEECE = {Mat.of("TUFF"), Mat.of("DIORITE"), Mat.of("CALCITE"), Mat.of("CALCITE")};
    /**
     * Bare pale stone face and legs (the user's concept drawing: a white stone face with black eyes). The fleece is
     * the same limestone under a blanket of flowers and vines, so the face and legs read as the bare, smooth stone.
     */
    private static final Mat[] FACE = {Mat.of("ANDESITE"), Mat.of("POLISHED_ANDESITE"), Mat.of("POLISHED_DIORITE"),
            Mat.of("POLISHED_DIORITE"), Mat.of("CALCITE")};
    private static final Set<String> FACE_BLOCKS = Set.of("ANDESITE", "POLISHED_ANDESITE", "POLISHED_DIORITE", "CALCITE");
    private static final Mat EYE = Mat.of("BLACKSTONE", null, null, null);
    /** Gilded growth bands on the verdigris horns (the drawing's gold rings). */
    private static final Mat HORN_BAND = Mat.of("RAW_GOLD_BLOCK", null, null, null);
    private static final Mat HOOF = Mat.of("POLISHED_BLACKSTONE");
    private static final Mat MOUTH = Mat.of("BLACKSTONE");
    private static final Mat HORN = Mat.of("WAXED_OXIDIZED_COPPER");
    private static final Mat HORN_RIDGE = Mat.of("WAXED_OXIDIZED_CUT_COPPER");
    private static final Mat HORN_BASE = Mat.of("WAXED_WEATHERED_CUT_COPPER");
    private static final Mat HORN_TIP = Mat.of("WAXED_WEATHERED_COPPER");

    // horn coil (local u, v): centre beside the ear, start angle on the crown, sweep, radii
    private static final double HCU = 8.2, HCV = 18.6, PHI0 = 62, SWEEP = 560, R0 = 4.7, R1 = 1.6;
    private static final int HSEG = 64;
    private static final double SCALE = 1.3;
    private static final double TURN = Math.toRadians(38);
    private static final double YAW = 40;   // statue turned off the site facing (degrees)

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        int cx = ctx.cx(), cz = ctx.cz();
        double facing = ctx.site.facing();
        int base = g.top(cx, cz);
        // authored about 19 units tall, built at 1.3 (the crown of the horns ~25 above the knoll); set back three
        // blocks so the offering plaza in front of the muzzle stays on the knoll top
        // the site faces the village; the ram itself is turned YAW off that line so from the village road (and the
        // pilgrim stair's last turn) it reads three-quarter, horns and body both, instead of a dark face on a column
        double yaw = facing + YAW;
        double hx = Math.cos(Math.toRadians(yaw)), hz = Math.sin(Math.toRadians(yaw));
        Frame f = new Frame(cx + 0.5 - 3 * hx, base + 1, cz + 0.5 - 3 * hz, yaw, 0, SCALE);
        long salt = ctx.seed;

        Sculpture s = new Sculpture();
        List<double[]> hornL = new ArrayList<>(), hornR = new ArrayList<>();
        sculpt(s, f, salt, hornL, hornR);

        Skin ram = c -> skin(c, f, hornL, hornR, salt);
        Skin skin = Rocks.skin(FIELD_ROCK, -10_000, salt + 50, ram, "rock");
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(2.2, Set.of("leg", "ear"), base - 3));

        dropLoose(plan, vox);
        eyes(plan, vox, f);
        chimes(plan, vox, f, hornL, 1, salt);
        chimes(plan, vox, f, hornR, -1, salt + 9);
        hiddenLight(plan, vox, f, g);
        crevices(plan, vox, s, salt);
        vines(plan, vox, g, salt + 33);

        // pilgrim stair: once round the knoll clockwise, arriving at the ram's face
        double[] spiral = Paths.spiral(cx + 0.5, cz + 0.5, 37, 19, facing + 330, -330 / 360.0, 70);
        Paths.lay(plan, g, spiral, 3.2, Paths.STEPS, salt + 70);
        double[] pl = f.world(17.8, 0, 0);
        Paths.lay(plan, g, new double[]{pl[0] - 0.01, pl[2], pl[0] + 0.01, pl[2]}, 7.5, Paths.STEPS, salt + 71);
        offerings(plan, vox, f, g, salt);
        cairnLanterns(plan, g, spiral, salt);

        mossRocks(plan, g, cx, cz, 58, salt + 95);
        double[] mc = f.world(0, 0, 0);
        meadow(plan, g, mc[0], mc[2], 25, salt + 97);
        Cover.paint(plan, g, ctx.layout, cx + 0.5, cz + 0.5, 60, Cover.KNOLL, salt + 90, null);

        double[] v = f.world(23, 0, 0);
        plan.anchor(new BlockPlan.Anchor("view", v[0], g.top((int) Math.floor(v[0]), (int) Math.floor(v[2])) + 1, v[2],
                yawToward(v[0], v[2], cx + 0.5, cz + 0.5), -18));
        return plan;
    }

    // ------------------------------------------------------------------ sculpture

    private static void sculpt(Sculpture s, Frame f, long salt, List<double[]> hornL, List<double[]> hornR) {
        // a low two-step ledge, mostly sunk into the knoll: the ram, not the rock, makes the silhouette
        rock(s, f, -6.0, -0.6, 0.2, 8.4, 3.0, 6.4, salt + 1);
        rock(s, f, 6.8, 0.2, -0.3, 5.6, 4.4, 5.2, salt + 2);
        rock(s, f, 11.6, -0.9, -4.2, 2.6, 1.8, 2.4, salt + 3);
        s.carve(f.wrap(Sdfs.box(0.9, 3.0, 0, 0.35, 4, 8, 0)), f.bounds(-1, -2, -9, 3, 7, 9), 0.6);

        // fleece: rump, barrel and a deep chest, the neck hidden in a ruff, all swollen into curls
        Sdf body = Sdfs.smooth(2.6,
                Sdfs.capsule(-6.4, 9.4, 0, 3.6, 12.8, 0, 4.3),
                Sdfs.sphere(-7.4, 9.7, 0, 4.4),
                Sdfs.sphere(3.6, 13.3, 0, 4.6),
                Sdfs.ellipsoid(6.5, 16.4, 0, 3.2, 3.9, 3.5),
                Sdfs.ellipsoid(-11.6, 10.8, 0, 1.4, 1.9, 1.3));
        Sdf fleece = Sdfs.lumps(Sdfs.displace(body, salt + 10, 0.4, 5), salt + 11, 0.95, 2.1);
        s.add("fleece", f.wrap(fleece), f.bounds(-14, 3.5, -7, 10.5, 21, 7), 0);

        // neck, skull, Roman-nosed muzzle thrown up 30 degrees, open jaw, drooping ears
        s.add("fleece", f.wrap(Sdfs.lumps(Sdfs.cone(6.2, 15.6, 0, 8.9, 19.2, 0, 2.9, 2.1), salt + 12, 0.7, 1.7)),
                f.bounds(2.5, 11.5, -4.5, 12, 22.5, 4.5), 1.2);
        s.add("face", f.wrap(Sdfs.ellipsoid(9.9, 20.8, 0, 2.5, 2.3, 2.1)), f.bounds(7, 17.5, -3, 13, 23.8, 3), 1.0);
        s.add("face", f.wrap(Sdfs.cone(10.6, 21.1, 0, 14.2, 23.6, 0, 1.85, 1.15)), f.bounds(8.5, 18.5, -2.5, 15.8, 25.5, 2.5), 0.9);
        s.add("face", f.wrap(Sdfs.cone(10.4, 19.6, 0, 13.6, 20.2, 0, 1.35, 0.8)), f.bounds(8.5, 17.5, -2, 14.8, 21.8, 2), 0.6);
        s.add("mouth", f.wrap(Sdfs.sphere(12.4, 20.9, 0, 0.95)), f.bounds(11, 19.4, -1.3, 14, 22.4, 1.3), 0.3);
        for (int side = -1; side <= 1; side += 2) {
            s.add("ear", f.wrap(Sdfs.capsule(9.0, 20.4, side * 2.0, 9.6, 19.4, side * 3.4, 0.55)),
                    f.bounds(8, 18, side > 0 ? 1.2 : -4.4, 10.6, 21.6, side > 0 ? 4.4 : -1.2), 0.4);
        }

        // legs: fore hooves planted on the high step (the right one pawing higher), hind hooves on the low ledge
        for (int side = -1; side <= 1; side += 2) {
            double w = 2.3 * side;
            boolean paw = side > 0;
            double[] fore = paw
                    ? new double[]{4.8, 10.8, w, 7.8, 9.0, w * 1.1, 9.2, 6.8, w * 1.1}
                    : new double[]{4.8, 10.8, w, 6.4, 7.8, w * 1.06, 6.9, 5.2, w * 1.06};
            leg(s, f, fore, new double[]{1.35, 0.95, 0.8});
            double[] hind = {-7.6, 8.4, w, -9.0, 5.6, w * 1.05, -8.4, 3.0, w * 1.05};
            leg(s, f, hind, new double[]{1.6, 1.0, 0.85});
            hoof(s, f, fore[6], fore[7] - 0.2, fore[8]);
            hoof(s, f, hind[6], hind[7] - 0.2, hind[8]);
        }

        // horns: from the crown back, down past the cheek and forward again, one and a half turns, spreading outward
        for (int side = -1; side <= 1; side += 2) {
            List<double[]> pts = side > 0 ? hornR : hornL;
            double[] p = new double[(HSEG + 1) * 3];
            double[] r = new double[HSEG + 1];
            for (int i = 0; i <= HSEG; i++) {
                double t = i / (double) HSEG;
                double phi = Math.toRadians(PHI0 + SWEEP * t);
                double rad = R0 + (R1 - R0) * Math.pow(t, 0.85);
                double du = rad * Math.cos(phi), v = HCV + rad * Math.sin(phi);
                // the coil plane is turned TURN degrees about the vertical: its front half swings outward, so the
                // spiral shows as an open ellipse beside the face from the front and stays round in profile
                double u = HCU + du * Math.cos(TURN);
                double w = side * (1.9 + 5.0 * Math.sqrt(t) + du * Math.sin(TURN));
                p[i * 3] = u;
                p[i * 3 + 1] = v;
                p[i * 3 + 2] = w;
                r[i] = (2.05 * (1 - t) + 0.45 * t) * (1 + 0.08 * Math.cos(i * 2.1));
                pts.add(new double[]{u, v, w, t, r[i]});
            }
            s.add(side > 0 ? "horn_r" : "horn_l", f.wrap(Sdfs.tube(p, r)),
                    f.bounds(HCU - R0 - 2.5, HCV - R0 - 2.5, side > 0 ? 0 : -13, HCU + R0 + 2.5, HCV + R0 + 2.5, side > 0 ? 13 : 0), 0.6);
        }
    }

    private static void rock(Sculpture s, Frame f, double u, double v, double w, double ru, double rv, double rw, long salt) {
        double pad = Math.min(ru, Math.min(rv, rw)) * 0.5 + 0.6;
        s.add("rock", f.wrap(Rocks.boulder(u, v, w, ru, rv, rw, salt)),
                f.bounds(u - ru - pad, v - rv - pad, w - rw - pad, u + ru + pad, v + rv + pad, w + rw + pad), 0);
    }

    private static void leg(Sculpture s, Frame f, double[] p, double[] r) {
        double u0 = Math.min(p[0], Math.min(p[3], p[6])) - 2, u1 = Math.max(p[0], Math.max(p[3], p[6])) + 2;
        double v0 = Math.min(p[1], Math.min(p[4], p[7])) - 2, v1 = Math.max(p[1], Math.max(p[4], p[7])) + 2;
        double w0 = Math.min(p[2], Math.min(p[5], p[8])) - 2, w1 = Math.max(p[2], Math.max(p[5], p[8])) + 2;
        s.add("leg", f.wrap(Sdfs.tube(p, r)), f.bounds(u0, v0, w0, u1, v1, w1), 1.0);
    }

    private static void hoof(Sculpture s, Frame f, double u, double v, double w) {
        s.add("hoof", f.wrap(Sdfs.ellipsoid(u + 0.25, v, w, 1.05, 0.65, 0.9)), f.bounds(u - 1.5, v - 1.2, w - 1.5, u + 2, v + 1.2, w + 1.5), 0.4);
    }

    // ------------------------------------------------------------------ skin

    private static Mat skin(Skin.Cell c, Frame f, List<double[]> hl, List<double[]> hr, long salt) {
        double patch = Rand.patch(salt + 20, c.x, c.y, c.z, 3.2);
        double light = Skin.light(c, patch);
        switch (c.part) {
            case "fleece": {
                if (c.enclosure > 0.8) return MOSS;                                // deep creases between curls
                // the pilgrims grow a blanket of flowers on the ram's back (the drawing): big soft patches of blossom
                // over the sunlit back, crown and shoulders that thin out down the flanks, pale stone showing between
                double grow = Rand.patch(salt + 21, c.x, c.y, c.z, 3.4) + 0.55 * c.ny;
                double tint = Rand.patch(salt + 22, c.x, c.y, c.z, 2.2);
                if (grow > 0.30) {
                    if (c.ny > 0.55 && tint > 0.35) return MOSS;                      // beds for petals and lilac
                    if (tint < 0.05) return CHERRY;                                  // pink blossom
                    return tint > 0.45 && grow < 0.6 ? AZALEA : AZALEA_BLOOM;
                }
                if (c.ny < -0.3 && grow > 0.05) return AZALEA;                        // shaded belly gone green
                return Skin.ramp(FLEECE, light + 0.08);
            }
            case "hoof":
                return HOOF;
            case "mouth":
                return MOUTH;
            case "horn_l":
            case "horn_r": {
                double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
                List<double[]> pts = c.part.equals("horn_l") ? hl : hr;
                double best = Double.MAX_VALUE, t = 0;
                int bi = 0;
                for (int i = 0; i < pts.size(); i++) {
                    double[] p = pts.get(i);
                    double d = sq(l[0] - p[0]) + sq(l[1] - p[1]) + sq(l[2] - p[2]);
                    if (d < best) {
                        best = d;
                        t = p[3];
                        bi = i;
                    }
                }
                if (t > 0.86) return HORN_TIP;
                if (t < 0.08) return HORN_BASE;
                int ring = bi % 6;
                if (ring == 0) return HORN_BAND;                                       // gilded growth band
                return ring == 3 ? HORN_RIDGE : HORN;
            }
            default:
                return Skin.ramp(FACE, light + (c.part.equals("leg") ? -0.04 : 0.04));
        }
    }

    // ------------------------------------------------------------------ details

    private static void eyes(BlockPlan plan, Voxelizer.Result vox, Frame f) {
        for (int side = -1; side <= 1; side += 2) {
            for (double w = 4.5; w >= 0; w -= 0.25) {
                double[] p = f.world(10.9, 21.6, side * w);
                int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
                BlockSpec at = plan.get(x, y, z);
                if (vox.solid(x, y, z) && at != null && FACE_BLOCKS.contains(at.material())) {
                    plan.set(x, y, z, EYE.block());
                    break;
                }
            }
        }
    }

    /** Voxelizer leftovers touching nothing on any face (a stair hanging in the air beside the knoll rock). */
    private static void dropLoose(BlockPlan plan, Voxelizer.Result vox) {
        List<long[]> loose = new ArrayList<>();
        for (var e : plan.cells().entrySet()) {
            if (e.getValue().isAir()) continue;
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            boolean touch = vox.solid(x + 1, y, z) || vox.solid(x - 1, y, z) || vox.solid(x, y + 1, z) || vox.solid(x, y - 1, z)
                    || vox.solid(x, y, z + 1) || vox.solid(x, y, z - 1);
            if (!touch) loose.add(new long[]{x, y, z});
        }
        for (long[] p : loose) plan.remove((int) p[0], (int) p[1], (int) p[2]);
    }

    /** Copper chimes under a horn: chain drops ending alternately in a bell and a copper lantern. */
    private static void chimes(BlockPlan plan, Voxelizer.Result vox, Frame f, List<double[]> horn, int side, long salt) {
        double[] ts = {0.30, 0.37, 0.44, 0.51, 0.58, 0.66};
        int k = 0;
        for (double t : ts) {
            double[] p = horn.get((int) Math.round(t * HSEG));
            double[] wp = f.world(p[0], p[1], p[2]);
            int x = (int) Math.floor(wp[0]), z = (int) Math.floor(wp[2]);
            int y = (int) Math.floor(wp[1]);
            // first air block under the horn's underside
            int yy = y;
            while (yy > y - 5 && vox.solid(x, yy, z)) yy--;
            if (vox.solid(x, yy, z) || plan.get(x, yy, z) != null) continue;
            int drop = 1 + (int) (Rand.u(salt, k) * 2.5);
            boolean ok = true;
            for (int i = 0; i <= drop + 1; i++) if (vox.solid(x, yy - i, z)) ok = false;
            if (!ok) continue;
            for (int i = 0; i < drop; i++) plan.set(x, yy - i, z, BlockSpec.of("WAXED_WEATHERED_COPPER_CHAIN", "axis=y"));
            int ey = yy - drop;
            if (k % 2 == 0) {
                plan.set(x, ey, z, BlockSpec.of("WAXED_WEATHERED_COPPER_LANTERN", "hanging=true"));
            } else {
                plan.set(x, ey, z, BlockSpec.of("BELL", "attachment=ceiling,facing=" + Dir.of(f.heading()[0], f.heading()[1]).id()));
            }
            k++;
        }
    }

    /** Invisible light (level 9) in the air round the ram's chest and flanks so it never sinks into black at night. */
    private static void hiddenLight(BlockPlan plan, Voxelizer.Result vox, Frame f, Ground g) {
        double[][] spots = {{17, 7, 0}, {11, 4, -8}, {11, 4, 8}, {-4, 6, -10}, {-4, 6, 10}, {-17, 6, 0}, {14, 13, 0}, {15, 22, 0}, {4, 18, -9}, {4, 18, 9}};
        for (double[] sp : spots) {
            double[] p = f.world(sp[0], sp[1], sp[2]);
            int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
            int top = g.top(x, z);
            if (y <= top + 1) y = top + 2;
            if (vox.solid(x, y, z) || plan.get(x, y, z) != null) continue;
            plan.set(x, y, z, BlockSpec.of("LIGHT", "level=11"));
        }
    }

    /** Flowers in the moss of the rock tops and the fleece creases (only where the block above is open). */
    private static void crevices(BlockPlan plan, Voxelizer.Result vox, Sculpture s, long salt) {
        List<long[]> spots = new ArrayList<>();
        for (var e : plan.cells().entrySet()) {
            if (!e.getValue().material().equals("MOSS_BLOCK")) continue;
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (vox.solid(x, y + 1, z) || plan.get(x, y + 1, z) != null) continue;
            if (s.d(x + 0.5, y + 1.5, z + 0.5) < 0.2) continue;
            spots.add(new long[]{x, y + 1, z});
        }
        // the drawing's pink and violet blossom: petals, alliums and lilac over the fleece beds and the rock tops
        String[] fl = {"PINK_PETALS", "PINK_PETALS", "PINK_PETALS", "ALLIUM", "ALLIUM", "LILAC", "OXEYE_DAISY", "CORNFLOWER",
                "AZURE_BLUET", "SHORT_GRASS", "MOSS_CARPET"};
        for (long[] p : spots) {
            int x = (int) p[0], y = (int) p[1], z = (int) p[2];
            double r = Rand.u(salt + 30, x, y, z);
            if (r > 0.62) continue;
            String m = fl[(int) (Rand.u(salt + 31, x, z) * fl.length)];
            if (m.equals("LILAC")) {
                if (vox.solid(x, y + 1, z) || plan.get(x, y + 1, z) != null) continue;
                plan.set(x, y, z, BlockSpec.of("LILAC", "half=lower"));
                plan.set(x, y + 1, z, BlockSpec.of("LILAC", "half=upper"));
            } else if (m.equals("PINK_PETALS")) {
                String[] fd = {"north", "east", "south", "west"};
                plan.set(x, y, z, BlockSpec.of(m, "facing=" + fd[(int) (Rand.u(salt + 32, x, z) * 4)] + ",flower_amount="
                        + (2 + (int) (Rand.u(salt + 34, x, z) * 3))));
            } else {
                plan.set(x, y, z, BlockSpec.of(m));
            }
        }
    }

    /**
     * Vines spilling from the flower blanket down the flanks and chest (the drawing's trailing green): short hanging
     * strands from leaf cells on the sides, never touching the ground or another strand's cells.
     */
    private static void vines(BlockPlan plan, Voxelizer.Result vox, Ground g, long salt) {
        int[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        String[] face = {"south", "west", "north", "east"};   // the vine at (x+dx, z+dz) hangs on the leaf behind it
        List<long[]> leaves = new ArrayList<>();
        for (var e : plan.cells().entrySet()) {
            String m = e.getValue().material();
            if (!m.equals("FLOWERING_AZALEA_LEAVES") && !m.equals("AZALEA_LEAVES") && !m.equals("CHERRY_LEAVES")) continue;
            long k = e.getKey();
            leaves.add(new long[]{BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k)});
        }
        leaves.sort((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : a[1] != b[1] ? Long.compare(a[1], b[1]) : Long.compare(a[2], b[2]));
        for (long[] l : leaves) {
            int x = (int) l[0], y = (int) l[1], z = (int) l[2];
            for (int d = 0; d < 4; d++) {
                int vx = x + dirs[d][0], vz = z + dirs[d][1];
                if (Rand.u(salt, vx, y, vz) > 0.16) continue;
                if (occupied(plan, vox, vx, y, vz) || occupied(plan, vox, vx, y + 1, vz)) continue;
                int len = 1 + (int) (Rand.u(salt + 1, vx, y, vz) * 4.5);
                int floor = g.top(vx, vz) + 2;
                int n = 0;
                for (int yy = y; yy > y - len && yy > floor; yy--) {
                    if (occupied(plan, vox, vx, yy, vz) || occupied(plan, vox, vx, yy - 1, vz)) break;
                    plan.set(vx, yy, vz, BlockSpec.of("VINE", face[d] + "=true"));
                    n++;
                }
                if (n > 0) break;
            }
        }
    }

    private static boolean occupied(BlockPlan plan, Voxelizer.Result vox, int x, int y, int z) {
        BlockSpec b = plan.get(x, y, z);
        return vox.solid(x, y, z) || b != null && !b.isAir();
    }

    /** The flower meadow at the knoll top round the ram's feet (the drawing): drifts of pink, violet and white. */
    private static void meadow(BlockPlan plan, Ground g, double cx, double cz, double r, long salt) {
        String[] sp = {"PINK_PETALS", "PINK_PETALS", "ALLIUM", "LILAC", "PEONY", "OXEYE_DAISY", "PINK_PETALS", "AZURE_BLUET"};
        String[] fd = {"north", "east", "south", "west"};
        for (int x = (int) Math.floor(cx - r); x <= (int) Math.ceil(cx + r); x++) {
            for (int z = (int) Math.floor(cz - r); z <= (int) Math.ceil(cz + r); z++) {
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                if (d > r) continue;
                Ground.Col c = g.col(x, z);
                if (c.wet() || c.onRoad() || c.rock() > 0.55) continue;
                int y = c.top();
                if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null || plan.get(x, y + 2, z) != null) continue;
                // dense at the plinth, fading out down the knoll
                double dens = 0.85 - d / r * 0.75 + 0.35 * Rand.patch(salt, x, z, 4.0);
                if (Rand.u(salt + 1, x, z) > dens) continue;
                int cell = (int) Math.floor(x / 5.0) * 37 + (int) Math.floor(z / 5.0);
                String m = sp[(int) (Rand.u(salt + 2, cell) * sp.length)];
                if (Rand.u(salt + 3, x, z) < 0.3) m = sp[(int) (Rand.u(salt + 4, x, z) * sp.length)];
                switch (m) {
                    case "LILAC", "PEONY" -> {
                        plan.set(x, y + 1, z, BlockSpec.of(m, "half=lower"));
                        plan.set(x, y + 2, z, BlockSpec.of(m, "half=upper"));
                    }
                    case "PINK_PETALS" -> plan.set(x, y + 1, z, BlockSpec.of(m, "facing=" + fd[(int) (Rand.u(salt + 5, x, z) * 4)]
                            + ",flower_amount=" + (1 + (int) (Rand.u(salt + 6, x, z) * 4))));
                    default -> plan.set(x, y + 1, z, BlockSpec.of(m));
                }
            }
        }
    }

    /** Pots, potted flowers, candles and ribbon banners on the plaza in front of the ram and on the step stone. */
    private static void offerings(BlockPlan plan, Voxelizer.Result vox, Frame f, Ground g, long salt) {
        String[] pots = {"POTTED_CORNFLOWER", "POTTED_DANDELION", "POTTED_OXEYE_DAISY", "POTTED_AZURE_BLUET", "POTTED_POPPY"};
        double[][] spots = {{15.2, -3.0}, {15.6, 2.6}, {16.4, -1.2}, {14.6, 4.4}, {16.8, 0.9}, {14.2, -5.2}, {13.8, 6.4},
                {16.0, -4.4}, {17.2, 3.4}};
        int i = 0;
        for (double[] sp : spots) {
            double[] p = f.world(sp[0], 0, sp[1]);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[2]);
            int y = surfaceAbove(plan, vox, g, x, z);
            if (y < 0) continue;
            BlockSpec b;
            switch (i % 4) {
                case 0 -> b = BlockSpec.of("DECORATED_POT", "facing=" + Dir.of(-f.heading()[0], -f.heading()[1]).id());
                case 1 -> b = BlockSpec.of(pots[(int) (Rand.u(salt + 40, i) * pots.length)]);
                case 2 -> b = BlockSpec.of(Rand.u(salt + 41, i) < 0.5 ? "YELLOW_CANDLE" : "WHITE_CANDLE",
                        "candles=" + (2 + (int) (Rand.u(salt + 42, i) * 3)) + ",lit=true");
                default -> b = BlockSpec.of(pots[(int) (Rand.u(salt + 43, i) * pots.length)]);
            }
            plan.set(x, y, z, b);
            i++;
        }
        // ribbon banners on posts flanking the plaza, facing the visitor
        String[] colors = {"YELLOW", "LIGHT_BLUE", "WHITE", "LIME"};
        double[][] posts = {{18.6, -5.0}, {18.6, 5.0}, {15.4, -7.2}, {15.4, 7.2}};
        int rot = Props.bannerRotation(f.heading()[0], f.heading()[1]);
        for (int k = 0; k < posts.length; k++) {
            double[] p = f.world(posts[k][0], 0, posts[k][1]);
            int x = (int) Math.floor(p[0]), z = (int) Math.floor(p[2]);
            int y = surfaceAbove(plan, vox, g, x, z);
            if (y < 0) continue;
            plan.set(x, y, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            plan.set(x, y + 1, z, BlockSpec.of("SPRUCE_FENCE"));
            plan.set(x, y + 2, z, BlockSpec.of(colors[k] + "_BANNER", "rotation=" + rot));
        }
        // the pilgrim bench, facing the ram across the plaza
        double[] b0 = f.world(20.2, 0, -1.2);
        Dir toward = Dir.of(-f.heading()[0], -f.heading()[1]);
        Dir along = toward.cw(1);
        int bx = (int) Math.floor(b0[0]), bz = (int) Math.floor(b0[2]);
        int by = g.top(bx, bz) + 1;
        Props.bench(plan, bx, by, bz, toward.opposite(), along, 3, "SPRUCE");
    }

    /**
     * The knoll's bare rock shoulders read as grey speckle from the road: clothe most of the exposed rock tops in moss
     * and mossy rubble by soft patches, leaving bold grey faces where the rock is steepest.
     */
    private static void mossRocks(BlockPlan plan, Ground g, int cx, int cz, int r, long salt) {
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                if (Math.hypot(x - cx, z - cz) > r) continue;
                Ground.Col c = g.col(x, z);
                if (c.rock() < 0.45 || c.wet() || c.onRoad()) continue;
                int y = c.top();
                if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) continue;
                int steep = Math.max(Math.max(Math.abs(g.top(x + 1, z) - y), Math.abs(g.top(x - 1, z) - y)),
                        Math.max(Math.abs(g.top(x, z + 1) - y), Math.abs(g.top(x, z - 1) - y)));
                double p = Rand.patch(salt, x, z, 3.5) - steep * 0.22;
                if (p > 0.05) plan.set(x, y, z, BlockSpec.of("MOSS_BLOCK"));
                else if (p > -0.3) plan.set(x, y, z, BlockSpec.of("MOSSY_COBBLESTONE"));
                if (p > 0.25 && Rand.u(salt + 1, x, z) < 0.35) plan.set(x, y + 1, z, BlockSpec.of("MOSS_CARPET"));
            }
        }
    }

    private static int surfaceAbove(BlockPlan plan, Voxelizer.Result vox, Ground g, int x, int z) {
        int y = g.top(x, z) + 1;
        for (int i = 0; i < 4; i++) {
            BlockSpec at = plan.get(x, y, z);
            if (!vox.solid(x, y, z) && (at == null || at.isAir())) return y;
            y++;
        }
        return -1;
    }

    /** Low stone lanterns along the pilgrim stair (block light 8+ on the steps at night). */
    private static void cairnLanterns(BlockPlan plan, Ground g, double[] spiral, long salt) {
        int n = spiral.length / 2;
        for (int i = 4; i < n - 3; i += 7) {
            double ax = spiral[i * 2], az = spiral[i * 2 + 1];
            double bx = spiral[(i + 1) * 2], bz = spiral[(i + 1) * 2 + 1];
            double dx = bx - ax, dz = bz - az, len = Math.hypot(dx, dz);
            // outside edge of the path
            double side = (i / 7) % 2 == 0 ? 1 : -1;
            double px = ax - dz / len * 2.6 * side, pz = az + dx / len * 2.6 * side;
            int x = (int) Math.floor(px), z = (int) Math.floor(pz);
            int y = g.top(x, z) + 1;
            if (plan.get(x, y - 1, z) != null && !plan.get(x, y - 1, z).material().equals("GRASS_BLOCK")) continue;
            Props.stoneLantern(plan, x, y, z, salt + i);
        }
    }

    static double sq(double v) {
        return v * v;
    }

    static float yawToward(double fx, double fz, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - fx), tz - fz));
    }
}
