package gg.resona.zone.build.hub;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Arrays;
import java.util.Set;

/**
 * 귀 기울인 순례자 (The Listening Pilgrim), Lumen Harbor's mascot statue on the Lantern Stack (docs/WORLD.md §3.1).
 *
 * <p>A hooded pilgrim kneels on the sea stack facing the open sea, the right ear — and the right hand cupped behind
 * it — turned to the cracked First Toll bell across the harbour: one listens with the ear, not the face. Right knee
 * down with the shin trailing back along the rock, left knee raised, torso leaning into the sea wind; the left arm
 * lifts a glowing resonance shard high above the hood, and the mantle streams back toward the harbour in the wind,
 * its hem trimmed in the bell's verdigris. From the quay the figure reads in profile: kneeling triangle, hand at the
 * ear, shard at the top of the silhouette. It is a thin white vertical figure where the bell is a round bronze mass.
 *
 * <p>The layout site's {@code facing} is the listening direction (toward the bell); the body faces 90° to its left.
 * Sculpted as a signed distance field in a local frame (u forward, v up, w to the pilgrim's right = toward the bell)
 * and voxelized at half-block resolution. Pure function of the terrain model and the site.
 */
public final class ListeningPilgrim {

    /** Bump when the statue plan changes (structure rebuild signature). */
    public static final int VERSION = 3;

    // white marble cloth, dark → light; bricks are kept for masonry, never cloth
    private static final Mat TUFF = Mat.of("TUFF");
    private static final Mat SHADE = Mat.of("POLISHED_DIORITE");
    private static final Mat MID = Mat.of("CALCITE");
    private static final Mat LIT = Mat.of("POLISHED_CALCITE");
    private static final Mat QUARTZ = Mat.of("SMOOTH_QUARTZ");
    private static final Mat COPPER = Mat.of("WAXED_OXIDIZED_COPPER");
    private static final Mat COPPER_LIT = Mat.of("WAXED_WEATHERED_COPPER");
    private static final Mat COPPER_CUT = Mat.of("WAXED_OXIDIZED_CUT_COPPER");
    private static final Mat GLASS = Mat.of("LIGHT_BLUE_STAINED_GLASS", null, null, null);
    private static final Mat CYAN_GLASS = Mat.of("CYAN_STAINED_GLASS", null, null, null);
    private static final Mat LANTERN = Mat.of("SEA_LANTERN", null, null, null);
    private static final Mat PRISMARINE = Mat.of("PRISMARINE_BRICKS");

    private final int sea;
    private final Frame f;
    private final long salt;
    private final Sculpture s = new Sculpture();
    private final BlockPlan plan = new BlockPlan();
    private final double baseY;
    private final Ground ground;
    private Forms.Drape mantle, skirt;

    // key points (local u, v, w)
    private static final double[] HEAD = {3.3, 23.9, 1.3};
    private static final double HEAD_R = 2.35;
    private static final double[] FACE = Forms.unit(0.93, -0.33, -0.12);
    private static final double[] SHARD_A = {10.4, 27.6, -4.45}, SHARD_B = {13.7, 34.4, -4.2};
    private static final double[] OPEN = {HEAD[0] + FACE[0] * 2.75, HEAD[1] + FACE[1] * 2.75 - 0.3, HEAD[2] + FACE[2] * 2.75};
    private static final double OPEN_R = 2.35;

    /**
     * @param ground terrain sampler
     * @param x      site centre x (the stack)
     * @param z      site centre z
     * @param listen docs/WORLD.md degrees (0 = east, 90 = south): toward the First Toll bell
     * @param sea    sea level (first air block above sea water)
     */
    private ListeningPilgrim(Ground ground, double x, double z, double listen, int sea) {
        this.ground = ground;
        this.sea = sea;
        this.salt = Rand.seed("listening_pilgrim");
        int[] tops = new int[0];
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dz * dz > 25) continue;
                tops = Arrays.copyOf(tops, tops.length + 1);
                tops[tops.length - 1] = ground.top((int) Math.floor(x) + dx, (int) Math.floor(z) + dz);
            }
        }
        Arrays.sort(tops);
        int median = tops[tops.length / 2];
        // the plinth rises out of the stack's broken crown; the figure kneels on it
        this.baseY = Math.max(sea + 6, median) + 2;
        // the right side faces the bell: body facing = listening direction − 90°
        this.f = new Frame(x + 0.5, baseY, z + 0.5, listen - 90);
    }

    public static BlockPlan plan(Ground ground, double x, double z, double listen, int sea) {
        ListeningPilgrim p = new ListeningPilgrim(ground, x, z, listen, sea);
        p.sculpt();
        p.plinth();
        Voxelizer.Result r = Voxelizer.voxelize(p.s, p.skin(), p.plan,
                new Voxelizer.Options(2.2, Set.of("finger"), sea - 3, true));
        p.details(r);
        p.causeway();
        return p.plan;
    }

    // ------------------------------------------------------------------ figure

    private void sculpt() {
        // --- legs under the robe: right knee down, the shin trailing back under the mantle; left knee raised forward
        tube("robe", 1.3, new double[]{-0.4, 10.0, 2.3, 1.2, 1.6, 2.5}, new double[]{2.15, 1.75});            // right thigh
        tube("robe", 0.9, new double[]{1.2, 1.5, 2.5, -4.0, 1.25, 2.65, -7.4, 1.15, 2.7}, new double[]{1.65, 1.35, 1.0});  // right shin
        tube("skin", 0.5, new double[]{-7.5, 1.3, 2.9, -9.4, 0.75, 3.0}, new double[]{0.85, 0.7});              // right foot, toes down
        tube("robe", 1.3, new double[]{-0.4, 10.0, -2.3, 8.7, 10.6, -2.6}, new double[]{2.2, 1.9});           // left thigh
        tube("robe", 0.9, new double[]{8.7, 10.3, -2.6, 9.1, 1.6, -2.85}, new double[]{1.8, 1.2});              // left shin
        tube("skin", 0.5, new double[]{9.3, 0.9, -2.9, 12.1, 0.65, -3.0}, new double[]{0.95, 0.75});            // left foot flat
        // robe: hips, and the skirt falling in folds from the raised knee to the rock (flaring where it pools)
        ell("robe", 1.5, new double[]{-0.3, 10.4, 0}, Forms.unit(0, 1, 0), 2.5, new double[]{1, 0, 0}, 2.9, 3.7);
        skirt = Forms.drape(new double[]{9.9, 11.6, 10.4, 6.0, 11.2, 0.6},
                new double[]{2.2, 2.9, 3.6}, new double[]{-2.4, -2.1, -1.8}, new double[]{0.6, 1.1, 1.6},
                new double[]{0.15, 0.45, 0.75}, 2.8, 1.6, 0.0);
        s.add("skirt", f.wrap(skirt), f.bounds(6, 0, -6.5, 13.5, 12.5, 2.5), 1.4);
        // the robe stretched from the raised knee down to the kneeling knee and the rock: one draped mass, no window
        double[] lHip = {-0.4, 9.2, -2.0}, lKnee = {8.0, 9.2, -2.5}, rKnee = {1.4, 1.4, 2.2}, lAnkle = {8.8, 1.2, -2.7};
        s.add("robe", f.wrap(Forms.triangle(lKnee, rKnee, lHip, 1.5)), f.bounds(-2, 0, -4, 10, 11.5, 4), 1.6);
        s.add("robe", f.wrap(Forms.triangle(lKnee, lAnkle, rKnee, 1.5)), f.bounds(0, 0, -4, 10.5, 11.5, 4), 1.6);
        // the knee pushing up through the cloth: a rounded cap, so the lap reads as cloth over a leg, not a table top
        s.add("robe", f.wrap(Sdfs.sphere(8.9, 10.9, -2.6, 2.05)), box(8.9, 10.9, -2.6, 2.6), 0.9);
        // --- torso leaning forward into the wind and a little toward the bell
        double[] spine = Forms.unit(0.26, 1, 0.08);
        ell("robe", 1.6, new double[]{1.4, 16.6, 0.45}, spine, 3.8, new double[]{0, 0, 1}, 3.75, 2.55);           // chest
        ell("robe", 1.6, new double[]{0.3, 12.8, 0.15}, spine, 2.6, new double[]{0, 0, 1}, 3.0, 2.25);            // waist
        s.add("sash", f.wrap(Forms.torus(new double[]{0.2, 12.2, 0.1}, spine, 2.95, 0.5)), box(0.2, 12.2, 0.1, 3.8), 0.3);
        tube("sash", 0.3, new double[]{-0.6, 11.9, 2.9, -1.0, 9.6, 3.3, -1.7, 7.4, 3.2}, new double[]{0.5, 0.45, 0.35});  // tail
        // shoulders
        ell("robe", 1.2, new double[]{1.8, 19.6, 3.9}, spine, 1.7, new double[]{1, 0, 0}, 1.8, 1.7);
        ell("robe", 1.2, new double[]{2.1, 19.5, -3.3}, spine, 1.7, new double[]{1, 0, 0}, 1.8, 1.7);
        // --- neck and head (the face looks toward the shore, a little down)
        tube("skin", 0.7, new double[]{2.2, 20.4, 0.95, 3.1, 22.3, 1.2}, new double[]{1.05, 1.0});
        s.add("skin", f.wrap(Sdfs.sphere(HEAD[0], HEAD[1], HEAD[2], HEAD_R)), box(HEAD[0], HEAD[1], HEAD[2], HEAD_R + 0.5), 0.4);
        double[] n0 = add(HEAD, FACE, HEAD_R * 0.78), n1 = add(HEAD, FACE, HEAD_R * 1.12);
        tube("skin", 0.3, new double[]{n0[0], n0[1] + 0.35, n0[2], n1[0], n1[1], n1[2]}, new double[]{0.5, 0.42});
        // hood: a deep cowl with a soft point falling back into the mantle, opened in front of the face
        double[] hc = {HEAD[0] - 0.55, HEAD[1] + 0.35, HEAD[2]};
        Sdf cowl = Sdfs.smooth(1.0,
                Sdfs.ellipsoid(hc[0], hc[1], hc[2], 3.05, 3.15, 2.95),
                Sdfs.cone(hc[0] - 1.2, hc[1] + 1.7, hc[2], hc[0] - 3.4, hc[1] + 0.6, hc[2] - 0.2, 1.3, 0.45));
        Sdf opening = Sdfs.sphere(OPEN[0], OPEN[1], OPEN[2], OPEN_R);
        Sdf face = Sdfs.sphere(HEAD[0], HEAD[1], HEAD[2], HEAD_R + 0.12);
        Sdf hood = (u, v, w) -> Math.max(Sdfs.smax(cowl.d(u, v, w), -opening.d(u, v, w), 0.5), -face.d(u, v, w));
        s.add("hood", f.wrap(hood), box(hc[0] - 1.0, hc[1] + 0.5, hc[2], 4.6), 0.5);
        // --- right arm: elbow up and back, the hand cupped behind the right ear, palm toward the bell
        tube("robe", 0.9, new double[]{1.8, 19.6, 4.1, -2.5, 22.5, 7.1}, new double[]{1.3, 1.1});               // upper arm
        tube("robe", 0.7, new double[]{-2.5, 22.5, 7.1, 1.6, 24.0, 4.9}, new double[]{1.1, 0.95});              // forearm
        ell("robe", 0.8, new double[]{-0.9, 21.6, 7.0}, Forms.unit(0.6, -0.8, 0), 1.6, new double[]{0, 0, 1}, 1.0, 0.9); // sleeve
        ell("skin", 0.45, new double[]{2.45, 24.75, 4.35}, Forms.unit(0.25, 1, -0.1), 1.45, new double[]{1, 0, 0}, 0.95, 0.5);
        tube("finger", 0.2, new double[]{3.2, 24.0, 4.45, 3.5, 24.9, 4.0}, new double[]{0.35, 0.3});            // thumb
        // --- left arm reaching up toward the shore, the shard held out at the end of the diagonal
        tube("robe", 0.9, new double[]{2.1, 19.4, -3.4, 5.6, 22.9, -5.0}, new double[]{1.45, 1.25});
        tube("robe", 0.7, new double[]{5.6, 22.9, -5.0, 9.3, 26.5, -4.6}, new double[]{1.25, 1.05});
        // the wide sleeve falling from the raised forearm toward the elbow (gravity, and a softer outline than a pole)
        ell("robe", 0.9, new double[]{6.6, 23.0, -5.0}, Forms.unit(0.55, 0.6, 0.05), 2.3, new double[]{0, 0, 1}, 1.45, 1.15);
        ell("robe", 0.8, new double[]{5.2, 21.6, -5.7}, Forms.unit(0.6, -0.75, -0.2), 1.9, new double[]{0, 0, 1}, 1.05, 0.9); // sleeve
        s.add("skin", f.wrap(Sdfs.sphere(9.9, 27.2, -4.5, 1.15)), box(9.9, 27.2, -4.5, 1.7), 0.4);              // fist
        s.add("shard", f.wrap(Forms.crystal(SHARD_A, SHARD_B, 1.55, 0.45, 0.4)), box(12.0, 31.0, -4.3, 4.6), 0.0);
        // --- the mantle: from the shoulders down the back to the rock, its edges wrapping round the hips, the tail
        // trailing behind the kneeling leg and lifting at the very end
        mantle = Forms.drape(
                new double[]{-0.3, 21.6, -2.3, 16.6, -4.5, 11.2, -6.9, 5.8, -9.8, 2.4, -13.4, 1.3, -15.8, 1.9},
                new double[]{4.0, 4.9, 5.6, 6.1, 6.3, 5.6, 4.2},
                new double[]{0.3, 0.2, -0.1, -0.5, -0.9, -1.3, -1.6},
                new double[]{-2.6, -3.3, -3.4, -3.0, -2.0, -1.0, -0.4},
                new double[]{0.12, 0.3, 0.55, 0.8, 0.95, 0.95, 0.75},
                4.0, 1.6, 0.7, new double[]{1.6, 2.2, 2.8, 3.6, 3.0, 1.6, 0.6});
        s.add("cloak", f.wrap(mantle), f.bounds(-18, 0.3, -9, 3, 23.5, 9), 1.1);
    }

    // ------------------------------------------------------------------ plinth: the stack's crown

    private void plinth() {
        double[] c = f.world(0.5, -1.3, 0);
        Rocks.add(s, Rocks.ROCK, c[0], c[1], c[2], 9.0, 2.5, 7.0, salt + 1, 1.2);
        double[] k = f.world(10.5, -0.7, -2.8);
        Rocks.add(s, Rocks.ROCK, k[0], k[1], k[2], 3.4, 1.8, 3.0, salt + 2, 1.0);       // the planted foot's ledge
        double[] b = f.world(-10.5, -1.4, 1.0);
        Rocks.add(s, Rocks.ROCK, b[0], b[1], b[2], 5.5, 2.0, 4.6, salt + 3, 1.0);       // under the trailing shin
        // shoulders of the stack sloping into the generated rock below
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(20 + 51 * i + 25 * Rand.u(salt, i));
            double r = 8.0 + 2.5 * Rand.u(salt + 4, i);
            double x = f.ox + Math.cos(a) * r, z = f.oz + Math.sin(a) * r;
            int top = ground.top((int) Math.floor(x), (int) Math.floor(z));
            double y0 = Math.max(sea - 2, top - 3);
            Rocks.addColumn(s, Rocks.ROCK, x, z, y0, Math.max(y0 + 2, baseY - 2.5 - Rand.u(salt + 5, i) * 2), 3.0, 2.0,
                    salt + 10 + i, 1.5);
        }
    }

    // ------------------------------------------------------------------ materials

    private Skin skin() {
        Skin rock = Rocks.skin(Rocks.COAST, sea, salt + 20, null, Rocks.ROCK);
        return c -> {
            String p = c.part;
            if (Rocks.ROCK.equals(p)) return rock.pick(c);
            double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
            switch (p) {
                case "skin", "finger" -> {
                    return c.enclosure > 0.6 ? SHADE : QUARTZ;
                }
                case "shard" -> {
                    double t = along(l, SHARD_A, SHARD_B);
                    if (c.depth > 0.6) return LANTERN;
                    if (t < 0.16) return PRISMARINE;
                    return t > 0.55 && c.depth < 0.3 ? GLASS : CYAN_GLASS;
                }
                case "sash" -> {
                    return c.ny > 0.4 ? COPPER_LIT : COPPER_CUT;
                }
                case "cloak" -> {
                    Forms.SheetPoint sp = mantle.at(l[0], l[1], l[2]);
                    // a verdigris trim one block wide along the outer edge of the cloth only (not the filled sides)
                    boolean outer = sp.normal() < 0.5;
                    boolean hem = outer && (sp.t() > 0.9 || Math.abs(sp.s()) > 0.88 && sp.t() > 0.1);
                    if (hem) return c.ny > 0.45 && c.enclosure < 0.4 ? COPPER_LIT : COPPER;
                    return cloth(c);
                }
                case "hood" -> {
                    if (dist(l, OPEN) < OPEN_R + 1.1) return c.enclosure > 0.7 ? TUFF : SHADE;    // inside of the cowl
                    return cloth(c);
                }
                case "skirt" -> {
                    Forms.SheetPoint sp = skirt.at(l[0], l[1], l[2]);
                    if (sp.t() > 0.9) return c.ny > 0.45 ? COPPER_LIT : COPPER;                    // the hem on the rock
                    return cloth(c);
                }
                default -> {
                    return cloth(c);
                }
            }
        };
    }

    /**
     * White marble cloth in broad bands: bright polished calcite on up-facing folds, calcite on the lit sides, polished
     * diorite in creases and undersides. A slow patch only nudges the band edges (no checkers).
     */
    private Mat cloth(Skin.Cell c) {
        if (c.depth > 0.75) return MID;
        double patch = Rand.patch(salt + 30, c.x, c.y, c.z, 7.0);
        double light = 0.58 + 0.36 * c.ny - 0.5 * c.enclosure + 0.05 * patch;
        if (light < 0.22) return SHADE;
        if (light < 0.74) return MID;
        return LIT;
    }

    // ------------------------------------------------------------------ the way out to the stack

    /** Offsets from the site centre: beach head → stack foot, then the stair up the north flank to the crown. */
    private static final double[] CAUSEWAY = {-41, -35, -36, -31, -27, -24, -20, -17, -16, -13};
    private static final double[] STAIR = {-16, -13, -12, -10.5, -8, -9, -5, -7.5, -3, -5.5};

    private void causeway() {
        double[] path = offset(CAUSEWAY), stair = offset(STAIR);
        LanternCauseway.build(plan, ground, sea, path, stair, Math.round(baseY) - 0.5, salt + 900);
        LanternCauseway.cairn(plan, ground, f.ox - 0.5 - 47, f.oz - 0.5 - 33, salt + 950);
    }

    private double[] offset(double[] rel) {
        double[] out = new double[rel.length];
        for (int i = 0; i < rel.length; i += 2) {
            out[i] = f.ox - 0.5 + rel[i];
            out[i + 1] = f.oz - 0.5 + rel[i + 1];
        }
        return out;
    }

    // ------------------------------------------------------------------ details

    private void details(Voxelizer.Result r) {
        // hidden light at the knees and feet (level 10) and around the shard so the figure reads at night
        lightNear(f.world(5.0, 1.2, 4.5), 10, r);
        lightNear(f.world(3.0, 1.2, -6.5), 10, r);
        lightNear(f.world(-8.0, 1.4, 5.5), 9, r);
        lightNear(f.world(-6.0, 1.4, -5.5), 9, r);
        lightNear(f.world(6.0, 22.0, 5.0), 8, r);
        // a gull perch: weathered fence post at the stack's seaward edge
        double[] g = f.world(4.0, 0, 8.5);
        int gx = (int) Math.floor(g[0]), gz = (int) Math.floor(g[2]);
        int gy = surfaceY(r, gx, gz);
        if (gy != Integer.MIN_VALUE) {
            plan.set(gx, gy + 1, gz, BlockSpec.of("SPRUCE_FENCE"));
            plan.set(gx, gy + 2, gz, BlockSpec.of("SPRUCE_FENCE"));
        }
    }

    /** First sculpture-free cell above {@code (x, z)} within the voxel box, or MIN_VALUE. */
    private int surfaceY(Voxelizer.Result r, int x, int z) {
        for (int y = r.y0 + r.ny - 1; y >= r.y0; y--) {
            if (r.solid(x, y, z)) return plan.get(x, y + 1, z) == null ? y : Integer.MIN_VALUE;
        }
        return Integer.MIN_VALUE;
    }

    /** Puts a light block in the nearest empty cell to {@code p} (light blocks are invisible). */
    private void lightNear(double[] p, int level, Voxelizer.Result r) {
        int bx = (int) Math.floor(p[0]), by = (int) Math.floor(p[1]), bz = (int) Math.floor(p[2]);
        for (int rad = 0; rad <= 2; rad++) {
            for (int dy = -rad; dy <= rad; dy++) {
                for (int dx = -rad; dx <= rad; dx++) {
                    for (int dz = -rad; dz <= rad; dz++) {
                        int x = bx + dx, y = by + dy, z = bz + dz;
                        if (r.solid(x, y, z) || plan.get(x, y, z) != null) continue;
                        if (y < ground.top(x, z) + 1) continue;
                        plan.set(x, y, z, BlockSpec.of("LIGHT", "level=" + level));
                        return;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ local shape helpers

    private void tube(String part, double blend, double[] pts, double[] radii) {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        double rm = 0;
        for (double v : radii) rm = Math.max(rm, v);
        for (int i = 0; i < pts.length; i += 3) {
            for (int a = 0; a < 3; a++) {
                b[a] = Math.min(b[a], pts[i + a] - rm);
                b[a + 3] = Math.max(b[a + 3], pts[i + a] + rm);
            }
        }
        s.add(part, f.wrap(Sdfs.tube(pts, radii)), f.bounds(b[0], b[1], b[2], b[3], b[4], b[5]), blend);
    }

    private void ell(String part, double blend, double[] c, double[] a, double ra, double[] b, double rb, double rc) {
        double R = Math.max(ra, Math.max(rb, rc));
        s.add(part, f.wrap(Forms.ellipsoid(c, a, ra, b, rb, rc)), box(c[0], c[1], c[2], R), blend);
    }

    private double[] box(double u, double v, double w, double r) {
        return f.bounds(u - r, v - r, w - r, u + r, v + r, w + r);
    }

    private static double[] add(double[] p, double[] d, double k) {
        return new double[]{p[0] + d[0] * k, p[1] + d[1] * k, p[2] + d[2] * k};
    }

    private static double dist(double[] a, double[] b) {
        return Math.sqrt(sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2]));
    }

    /** Projection parameter of {@code p} on segment a→b (0 at a, 1 at b). */
    private static double along(double[] p, double[] a, double[] b) {
        double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        return ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy + (p[2] - a[2]) * dz) / (dx * dx + dy * dy + dz * dz);
    }

    private static double sq(double v) {
        return v * v;
    }
}
