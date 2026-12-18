package gg.resona.zone.build.statues;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static gg.resona.zone.build.statues.StatueKit.add;
import static gg.resona.zone.build.statues.StatueKit.dist;
import static gg.resona.zone.build.statues.StatueKit.lerp;
import static gg.resona.zone.build.statues.StatueKit.sub;
import static gg.resona.zone.build.statues.StatueKit.unit;
import static gg.resona.zone.build.statues.StatueKit.v;

/**
 * 해시계 전갈 (The Sundial Scorpion), the Glass Dunes mascot on the Mirror Flats (docs/WORLD.md §3.4), built from the
 * user's drawing docs/world/statues/concept_4_scorpion.png (PLAN.md §3.4).
 *
 * <p>A segmented sandstone scorpion with gold-rimmed plates crouches low at the back of a round sundial plaza: eight
 * arched legs, the right claw raised and open, the left lowered and closed across the dial, and the tail thrown high
 * over its back in one great curl that ends in a floating iridescent bipyramid prism with a thin beam of light under
 * it. The dial is grey flagstone set into a broken sandstone terrace: twelve gold hour lines, two gold rings, and
 * twelve hour stones (tuff pillars on gold pads, a glowing glyph each) round the rim — one of them, behind the tail,
 * dark: the hour the shadow never crosses (the plaque's "rest hour"). The glass of the flats breaks into sand and
 * fallen sandstone round the terrace.
 *
 * <p>Local frame: u = the site facing, v = up from the plaza surface, w = the scorpion's right. A pure function of the
 * terrain model.
 */
public final class ScorpionStatue implements SitePlanner {

    public static final String SITE = "sundial_scorpion";
    public static final int VERSION = 1;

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

    // ------------------------------------------------------------------ layout (local units = blocks)

    /** Dial centre along u (in front of the site centre: the scorpion crouches on the dial's back half). */
    static final double DU = 11.0;
    /** Dial flagstone radius, inner and outer gold ring radii, hour-stone ring radius. */
    static final double RD = 15.0, R1 = 6.0, R2 = 11.4, RS = 13.5;
    /** Sandstone terrace behind the dial under the rear legs and tail: centre u, semi-axes u / w (rounded box). */
    static final double PU = -15.0, PA = 15.5, PW = 16.5;
    /** Angle (degrees from forward, + toward the right) of the first hour line / stone; one every 30°. */
    static final double HOUR0 = 0;
    /** The stone straight behind the dial centre stands under the scorpion's face as a low dark stump: the plaque's
     * "rest hour", the one the shadow never crosses. */
    static final int REST = 6;
    /** Scorpion scale (body authored at 1) and its origin along u in the dial frame. */
    static final double S = 1.2, U0 = -5.6;
    /** The drawing's camera: bearing from the site centre (degrees off the facing, − = the scorpion's left), distance, elevation. */
    static final double DRAW_OFF = -35, DRAW_D = 56, DRAW_PITCH = 17, DRAW_AT = -4;
    /** Hard limit of anything this plan places, from the site centre (docs/WORLD.md §3: region builders keep out). */
    static final double LIMIT = 31.5;

    // ------------------------------------------------------------------ palette

    /** Sandstone carapace, dark (creases, undersides: grey stone) to sunlit. */
    static final Mat[] SHELL = {Mat.of("TUFF"), Mat.of("POLISHED_ANDESITE"), Mat.of("SANDSTONE"), Mat.of("SANDSTONE"),
            Mat.of("CUT_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE")};
    /** Dark grey face and joints. */
    static final Mat[] FACE = {Mat.of("TUFF"), Mat.of("POLISHED_TUFF"), Mat.of("POLISHED_ANDESITE")};
    /** Gold rims: full blocks gold, the half-block edge shapes fall back to smooth sandstone (gold has no shapes). */
    static final Mat GOLD = Mat.of("GOLD_BLOCK", "SMOOTH_SANDSTONE_STAIRS", "SMOOTH_SANDSTONE_SLAB", "SANDSTONE_WALL");
    static final Mat GOLD_SHADE = Mat.of("RAW_GOLD_BLOCK", "SANDSTONE_STAIRS", "SANDSTONE_SLAB", "SANDSTONE_WALL");

    // ------------------------------------------------------------------ body geometry (local u, v, w)

    /** Mesosoma plates front to back: centre u, semi-length, semi-height, semi-width, centre v. */
    static final double[][] PLATES = {
            {-5.3, 1.2, 2.25, 4.8, 5.15},
            {-7.75, 1.2, 2.4, 5.2, 5.25},
            {-10.2, 1.2, 2.4, 5.25, 5.25},
            {-12.6, 1.2, 2.2, 4.9, 5.1},
            {-14.8, 1.05, 1.95, 4.1, 5.0},
    };
    /** Tail spine (u, v) from the last plate up and over the back. */
    static final double[][] TAIL = {
            {-15.4, 5.6, 0}, {-18.0, 8.6, 0}, {-19.4, 13.0, 0}, {-19.3, 18.3, 0}, {-17.8, 23.0, 0},
            {-14.4, 26.6, 0}, {-9.9, 28.0, 0}, {-5.6, 27.0, 0}, {-3.2, 24.8, 0}};
    static final int TAIL_SEGMENTS = 7;
    /** Prism centre, half-width at the girdle, half-height, twist round its axis (degrees). */
    static final double[] PRISM = {0.0, 20.2, 0};
    static final double PRISM_A = 3.3, PRISM_B = 5.5, PRISM_TWIST = 10;

    /** Leg attachment u (both sides), knee / ankle / foot offsets (du, v, |w|) per pair. */
    static final double[] LEG_U = {-1.6, -4.2, -7.0, -9.8};
    static final double[][] LEG_KNEE = {{2.2, 8.2, 7.8}, {0.6, 8.6, 8.3}, {-0.9, 8.5, 8.3}, {-2.5, 8.1, 7.9}};
    static final double[][] LEG_ANKLE = {{4.2, 3.4, 10.4}, {1.5, 3.4, 11.2}, {-1.8, 3.4, 11.2}, {-4.6, 3.4, 10.5}};
    static final double[][] LEG_FOOT = {{5.3, 0.25, 11.2}, {1.9, 0.25, 12.2}, {-2.3, 0.25, 12.2}, {-5.8, 0.25, 11.3}};

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        int cx = ctx.cx(), cz = ctx.cz();
        double facing = ctx.site.facing();
        int ground = ctx.y;                 // mirror flats, fixed 74
        int tileY = ground + 2;             // flagstones; the terrace is two blocks high
        int v0 = tileY + 1;                 // local v = 0
        Frame f = new Frame(cx + 0.5, v0, cz + 0.5, facing);
        double[] o = f.world(U0, 0, 0);
        Frame fs = new Frame(o[0], v0, o[2], facing, 0, S);
        long salt = ctx.seed;

        terrace(plan, f, cx, cz, ground, tileY, salt);

        // the scorpion
        Sculpture s = new Sculpture();
        Parts parts = new Parts();
        sculpt(s, fs, parts);
        Skin skin = c -> skin(c, fs, parts, salt);
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan,
                new Voxelizer.Options(2.2, Set.of("leg", "finger", "tooth", "fang"), v0));
        eyes(plan, vox, fs);

        // the prism: one glass layer round a sea-lantern heart, a thin beam under it
        prism(plan, fs);

        // the hour stones go in last: a stone with a limb or the body over it stands only as tall as its clearance
        hourStones(plan, f, tileY, salt);

        anchors(plan, g, f, fs);
        return plan;
    }

    // ------------------------------------------------------------------ dial and terrace

    private static void terrace(BlockPlan plan, Frame f, int cx, int cz, int ground, int tileY, long salt) {
        Set<Long> lines = hourLines(f, tileY);
        int lim = (int) Math.ceil(LIMIT);
        for (int x = cx - lim; x <= cx + lim; x++) {
            for (int z = cz - lim; z <= cz + lim; z++) {
                double px = x + 0.5, pz = z + 0.5;
                if (Math.hypot(px - (cx + 0.5), pz - (cz + 0.5)) > LIMIT) continue;
                double[] l = f.local(px, tileY + 0.5, pz);
                double u = l[0], w = l[2];
                double du = u - DU, r = Math.hypot(du, w);
                double edge = RD + 0.9 * Rand.patch(salt + 1, px, pz, 5.0) + 0.5 * Rand.patch(salt + 2, px, pz, 2.2);
                boolean dial = r < edge;
                double e = Math.pow(Math.pow(Math.abs(u - PU) / PA, 4) + Math.pow(Math.abs(w) / PW, 4), 0.25);
                boolean pad = e < 1 + 0.10 * Rand.patch(salt + 3, px, pz, 4.0);
                double out = Math.min(r - edge, (e - 1) * Math.min(PA, PW));
                if (dial || pad) {
                    plan.set(x, ground, z, BlockSpec.of("SANDSTONE"));
                    plan.set(x, ground + 1, z, BlockSpec.of(baseMat(salt, x, z)));
                    // broken lip: bites out of the rim show the sandstone course below
                    double bite = Rand.patch(salt + 4, px, pz, 3.0);
                    boolean rim = dial ? r > edge - 2.2 : e > 0.9;
                    if (rim && bite > 0.38 && !(dial && r < RS + 2.6 && nearStone(f, u, w))) {
                        if (bite < 0.5) plan.set(x, tileY, z, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
                        continue;
                    }
                    if (dial) {
                        plan.set(x, tileY, z, BlockSpec.of(tile(salt, x, z, r, lines.contains(BlockPlan.key(x, tileY, z)))));
                    } else {
                        plan.set(x, tileY, z, BlockSpec.of(padMat(salt, x, z)));
                    }
                    continue;
                }
                // round the terrace: the salt glass breaks into sand, fallen sandstone lies about
                double sand = 1 - out / 7.5 + 0.45 * Rand.patch(salt + 5, px, pz, 4.5);
                if (sand > 0.25) plan.set(x, ground, z, BlockSpec.of(sand > 0.9 && out < 2 ? "SANDSTONE" : "SAND"));
                double drift = Rand.patch(salt + 6, px, pz, 3.0);
                if (out < 1.6 && drift > 0.25) {
                    plan.set(x, ground + 1, z, BlockSpec.of("SAND"));
                    continue;
                }
                double p = Rand.u(salt + 7, x, z);
                double dens = 0.16 * Math.exp(-out / 2.6) * (1 + 0.8 * Rand.patch(salt + 8, px, pz, 5.0));
                if (p < dens) {
                    plan.set(x, ground + 1, z, rubble(salt, x, z));
                    if (p < dens * 0.25 && out < 2.5) plan.set(x, ground + 2, z, rubble(salt + 11, x, z));
                }
            }
        }
    }

    /** True within a stone's pad of the hour-stone ring (the rim there stays whole under the pad). */
    private static boolean nearStone(Frame f, double u, double w) {
        for (int k = 0; k < 12; k++) {
            double a = Math.toRadians(HOUR0 + 30 * k);
            double su = DU + RS * Math.cos(a), sw = RS * Math.sin(a);
            if (Math.abs(u - su) < 3.6 && Math.abs(w - sw) < 3.6) return true;
        }
        return false;
    }

    /** Twelve one-block hour lines from the hub to the outer ring: one cell per step along the line's major axis. */
    private static Set<Long> hourLines(Frame f, int tileY) {
        Set<Long> out = new HashSet<>();
        double[] c = f.world(DU, 0, 0);
        for (int k = 0; k < 12; k++) {
            double a = Math.toRadians(HOUR0 + 30 * k);
            double[] e = f.world(DU + Math.cos(a), 0, Math.sin(a));
            double dx = e[0] - c[0], dz = e[2] - c[2];
            boolean xMajor = Math.abs(dx) >= Math.abs(dz);
            double t0 = 3.4, t1 = R2;
            double m0 = xMajor ? c[0] + dx * t0 : c[2] + dz * t0, m1 = xMajor ? c[0] + dx * t1 : c[2] + dz * t1;
            int i0 = (int) Math.floor(Math.min(m0, m1)), i1 = (int) Math.floor(Math.max(m0, m1));
            for (int i = i0; i <= i1; i++) {
                double t = ((i + 0.5) - (xMajor ? c[0] : c[2])) / (xMajor ? dx : dz);
                if (t < t0 - 0.5 || t > t1 + 0.5) continue;
                double minor = (xMajor ? c[2] + dz * t : c[0] + dx * t);
                int j = (int) Math.floor(minor);
                out.add(xMajor ? BlockPlan.key(i, tileY, j) : BlockPlan.key(j, tileY, i));
            }
        }
        return out;
    }

    private static String tile(long salt, int x, int z, double r, boolean line) {
        if (r < 0.75) return "GOLD_BLOCK";
        if (r < 2.0) return "POLISHED_ANDESITE";
        if (r < 3.0) return "GOLD_BLOCK";
        if (line) return "GOLD_BLOCK";
        if (Math.abs(r - R1) < 0.5 || Math.abs(r - R2) < 0.5) return "GOLD_BLOCK";
        double p = Rand.patch(salt + 20, x, z, 3.5);
        double crack = Rand.patch(salt + 21, x, z, 2.0);
        if (r > R2) return p > 0.3 ? "POLISHED_ANDESITE" : "STONE_BRICKS";
        if (crack > 0.58) return "CRACKED_STONE_BRICKS";
        if (r < R1) return p > 0.35 ? "POLISHED_DIORITE" : "SMOOTH_STONE";
        // outer field in broad rings of coursed flags, pale and mid grey
        boolean ring = ((int) Math.floor((r - R1) / 2.4)) % 2 == 0;
        if (ring) return p > 0.4 ? "POLISHED_ANDESITE" : "SMOOTH_STONE";
        return p > 0.4 ? "POLISHED_DIORITE" : "SMOOTH_STONE";
    }

    private static String baseMat(long salt, int x, int z) {
        double p = Rand.patch(salt + 30, x, z, 3.0);
        return p > 0.3 ? "CUT_SANDSTONE" : "SANDSTONE";
    }

    private static String padMat(long salt, int x, int z) {
        double p = Rand.patch(salt + 31, x, z, 3.5);
        double q = Rand.patch(salt + 32, x, z, 6.0);
        if (q > -0.25) return "SAND";
        return p > 0.2 ? "CUT_SANDSTONE" : "SANDSTONE";
    }

    private static BlockSpec rubble(long salt, int x, int z) {
        double k = Rand.u(salt + 9, x, z);
        Dir[] ds = Dir.values();
        Dir d = ds[Rand.range(salt + 10, x * 31 + z, 0, 3)];
        if (k < 0.30) return BlockSpec.of("SANDSTONE");
        if (k < 0.48) return BlockSpec.of("CUT_SANDSTONE");
        if (k < 0.66) return BlockSpec.of("SANDSTONE_STAIRS", "facing=" + d.id() + ",half=bottom,shape=straight");
        if (k < 0.82) return BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom");
        if (k < 0.92) return BlockSpec.of("CUT_SANDSTONE_SLAB", "type=bottom");
        return BlockSpec.of("CHISELED_SANDSTONE");
    }

    // ------------------------------------------------------------------ hour stones

    private static void hourStones(BlockPlan plan, Frame f, int tileY, long salt) {
        double[] dc = f.world(DU, 0, 0);
        for (int k = 0; k < 12; k++) {
            double a = Math.toRadians(HOUR0 + 30 * k);
            double[] c = f.world(DU + RS * Math.cos(a), 0, RS * Math.sin(a));
            int sx = (int) Math.floor(c[0]), sz = (int) Math.floor(c[2]);
            Dir out = Dir.of(c[0] - dc[0], c[2] - dc[2]);
            int y0 = tileY + 1;
            int free = clearance(plan, sx, sz, y0);
            // a full stone is a 3-high pillar, a cap and a knob, with one block of air over it
            int h = Math.min(3, free - y0 - 3);
            boolean rest = k == REST, low = rest || h < 2;
            for (int i = -2; i <= 2; i++) {
                for (int j = -2; j <= 2; j++) {
                    boolean ring = Math.max(Math.abs(i), Math.abs(j)) == 2;
                    String m = ring ? "GOLD_BLOCK" : "POLISHED_ANDESITE";
                    plan.set(sx + i, tileY, sz + j, BlockSpec.of(m));
                    plan.set(sx + i, tileY - 1, sz + j, BlockSpec.of("SANDSTONE"));
                }
            }
            if (low) {
                if (free <= y0) continue;
                // stumps under the scorpion's belly, in its shade at every hour; the rest hour's glyph is dark
                for (int i = -1; i <= 1; i++) {
                    for (int j = -1; j <= 1; j++) {
                        boolean edge = i != 0 && j != 0;
                        plan.setIfAbsent(sx + i, y0, sz + j, edge ? BlockSpec.of("POLISHED_ANDESITE_SLAB", "type=bottom")
                                : BlockSpec.of("POLISHED_ANDESITE"));
                    }
                }
                plan.set(sx + out.dx, y0, sz + out.dz, rest ? BlockSpec.of("CHISELED_STONE_BRICKS")
                        : BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
                continue;
            }
            for (int y = y0; y < y0 + h; y++) {
                for (int i = -1; i <= 1; i++) {
                    for (int j = -1; j <= 1; j++) {
                        String m = y == y0 + h - 1 ? "STONE_BRICKS" : "POLISHED_ANDESITE";
                        plan.set(sx + i, y, sz + j, BlockSpec.of(m));
                    }
                }
            }
            // glyph on the outward face: a glowing mark on a carved socle
            int gx = sx + out.dx, gz = sz + out.dz;
            plan.set(gx, y0, gz, BlockSpec.of("CHISELED_STONE_BRICKS"));
            plan.set(gx, y0 + 1, gz, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
            // hip cap and knob
            int cy = y0 + h;
            plan.set(sx, cy, sz, BlockSpec.of("POLISHED_ANDESITE"));
            stair(plan, sx + 1, cy, sz, Dir.WEST, "straight");
            stair(plan, sx - 1, cy, sz, Dir.EAST, "straight");
            stair(plan, sx, cy, sz + 1, Dir.NORTH, "straight");
            stair(plan, sx, cy, sz - 1, Dir.SOUTH, "straight");
            stair(plan, sx + 1, cy, sz + 1, Dir.NORTH, "outer_left");
            stair(plan, sx - 1, cy, sz + 1, Dir.NORTH, "outer_right");
            stair(plan, sx + 1, cy, sz - 1, Dir.SOUTH, "outer_right");
            stair(plan, sx - 1, cy, sz - 1, Dir.SOUTH, "outer_left");
            plan.set(sx, cy + 1, sz, BlockSpec.of("ANDESITE_WALL"));
        }
    }

    /** The lowest y at or above y0 where anything already stands over a stone's 3x3 footprint (y0 + 8 when clear). */
    static int clearance(BlockPlan plan, int sx, int sz, int y0) {
        for (int y = y0; y < y0 + 8; y++) {
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    if (plan.get(sx + i, y, sz + j) != null) return y;
                }
            }
        }
        return y0 + 8;
    }

    private static void stair(BlockPlan plan, int x, int y, int z, Dir facing, String shape) {
        plan.set(x, y, z, BlockSpec.of("POLISHED_ANDESITE_STAIRS", "facing=" + facing.id() + ",half=bottom,shape=" + shape));
    }

    // ------------------------------------------------------------------ sculpture

    /** Read-back data for the skin. */
    static final class Parts {
        StatueKit.Sweep tail;
        final List<double[]> goldJoints = new ArrayList<>();   // {u, v, w, radius}
        final List<double[]> palms = new ArrayList<>();       // {centre, axis}
    }

    private static void sculpt(Sculpture s, Frame f, Parts parts) {
        // prosoma (head shield): a broad flat-topped shield, its front a low brow over a dark face
        form(s, f, "head", StatueKit.block(v(-1.7, 5.2, 0), v(1, 0, 0), v(0, 1, 0), 3.5, 2.0, 4.6, 4.5), 0.6);
        form(s, f, "head", StatueKit.block(v(1.5, 4.7, 0), v(1, -0.1, 0), v(0, 1, 0), 1.7, 1.75, 3.3, 3.2), 0.8);
        // chelicerae: two short fangs under the face
        for (int sd = -1; sd <= 1; sd += 2) {
            form(s, f, "fang", StatueKit.block(v(3.2, 3.3, 1.15 * sd), v(1, -0.6, 0), v(0, 1, 0), 1.15, 0.8, 0.7, 2.4), 0.3);
        }
        // mesosoma: five flat plates with creases between, a little higher toward the middle
        for (double[] p : PLATES) {
            form(s, f, "plate", StatueKit.block(v(p[0], p[4], 0), v(1, 0, 0), v(0, 1, 0), p[1], p[2], p[3], 4.5), 0.2);
        }
        form(s, f, "belly", StatueKit.block(v(-8.6, 3.8, 0), v(1, 0, 0), v(0, 1, 0), 7.6, 1.2, 3.9, 2.4), 0.6);

        // tail: seven boxy segments pinched at the joints, rising behind and curling forward over the back
        double[] rad = {2.55, 2.45, 2.35, 2.25, 2.15, 2.05, 1.95, 1.85, 1.75};
        StatueKit.Sweep[] holder = new StatueKit.Sweep[1];
        final double[] lenBox = new double[1];
        StatueKit.Sweep tail = new StatueKit.Sweep(TAIL, 8, v(0, 0, 1), 2.6, sArc -> {
            double L = lenBox[0] == 0 ? 38 : lenBox[0];
            double t = Math.max(0, Math.min(1, sArc / L));
            double fi = t * (rad.length - 1);
            int i = (int) Math.min(rad.length - 2, Math.floor(fi));
            double r = rad[i] + (rad[i + 1] - rad[i]) * (fi - i);
            double seg = L / TAIL_SEGMENTS;
            double ph = sArc / seg - Math.floor(sArc / seg);           // 0 at a joint
            double j = Math.min(ph, 1 - ph) * seg;                      // blocks to the nearest joint
            if (sArc > 0.5 && sArc < L - 0.5) r -= 0.55 * Math.max(0, 1 - j / 0.75);
            return r;
        }, 3.2);
        lenBox[0] = tail.length;
        holder[0] = tail;
        parts.tail = tail;
        s.add("tail", f.wrap(tail), f.bounds(tail.box[0], tail.box[1], tail.box[2], tail.box[3], tail.box[4], tail.box[5]), 0.9);

        // claws: right raised and open, left lowered and closed across the dial
        claw(s, f, parts, 1, true, v(1.6, 5.2, 3.6), v(4.6, 8.4, 8.0), v(8.2, 9.0, 9.6), v(1, -0.2, 0.12));
        claw(s, f, parts, -1, false, v(1.6, 4.6, -3.6), v(4.5, 6.8, -9.0), v(7.6, 4.8, -8.6), v(1, -0.16, 0.12));

        // eight legs arching up past the shell rim and down to the flags
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int i = 0; i < 4; i++) {
                double u0 = LEG_U[i];
                double[] a = v(u0, 4.0, 3.6 * sd);
                double[] k = v(u0 + LEG_KNEE[i][0], LEG_KNEE[i][1], LEG_KNEE[i][2] * sd);
                double[] n = v(u0 + LEG_ANKLE[i][0], LEG_ANKLE[i][1], LEG_ANKLE[i][2] * sd);
                double[] ft = v(u0 + LEG_FOOT[i][0], LEG_FOOT[i][1], LEG_FOOT[i][2] * sd);
                double[] pts = {a[0], a[1], a[2], k[0], k[1], k[2], n[0], n[1], n[2], ft[0], ft[1], ft[2]};
                Sdf leg = Sdfs.tube(pts, new double[]{1.6, 1.4, 1.15, 0.85});
                s.add("leg", f.wrap(leg), box(f, a, k, n, ft, 1.5), 0.4);
                parts.goldJoints.add(new double[]{k[0], k[1], k[2], 1.25});
                parts.goldJoints.add(new double[]{n[0], n[1], n[2], 0.95});
            }
        }
    }

    /**
     * A pedipalp: two thick arm segments to a massive boxy palm along {@code dir}, then two curved fingers with teeth
     * on their inner edges — gaping (the movable finger lifted and hooked) or shut (tips crossed).
     */
    private static void claw(Sculpture s, Frame f, Parts parts, int sd, boolean open, double[] sh, double[] el,
                             double[] wr, double[] dir) {
        s.add("arm", f.wrap(Sdfs.cone(sh[0], sh[1], sh[2], el[0], el[1], el[2], 1.8, 1.6)), box(f, sh, el, 2.4), 0.5);
        s.add("arm", f.wrap(Sdfs.cone(el[0], el[1], el[2], wr[0], wr[1], wr[2], 1.6, 1.9)), box(f, el, wr, 2.4), 0.5);
        parts.goldJoints.add(new double[]{el[0], el[1], el[2], 1.6});
        parts.goldJoints.add(new double[]{wr[0], wr[1], wr[2], 1.7});

        double[] ax = unit(dir);
        double[] up = v(0, 1, 0);
        double[] in = unit(sd > 0 ? StatueKit.cross(up, ax) : StatueKit.cross(ax, up));   // toward the body's midline
        // chela: a swollen boxy palm, deepest just behind the fingers
        double[] pc = add(wr, ax, 4.2);
        s.add("palm", f.wrap(StatueKit.block(pc, ax, up, 4.4, 2.6, 2.3, 3.4)), box(f, add(wr, ax, -1), add(wr, ax, 9), 3.2), 0.8);
        double[] base = add(wr, ax, 8.0);
        parts.palms.add(new double[]{pc[0], pc[1], pc[2], ax[0], ax[1], ax[2]});

        double[][] mov, fix;
        if (open) {
            // gaping: the upper finger lifts and hooks down, the lower drops a little; ~3–4 blocks between the tips
            mov = new double[][]{pt(base, ax, in, -0.8, 1.2, 0), pt(base, ax, in, 2.2, 2.5, 0.1), pt(base, ax, in, 4.6, 2.5, 0.4),
                    pt(base, ax, in, 6.4, 1.3, 0.8), pt(base, ax, in, 7.0, -0.2, 1.1)};
            fix = new double[][]{pt(base, ax, in, -0.8, -1.3, 0), pt(base, ax, in, 2.2, -2.0, 0.2), pt(base, ax, in, 4.4, -2.5, 0.5),
                    pt(base, ax, in, 5.6, -2.0, 0.8)};
        } else {
            // shut: both fingers run forward and their hooked tips cross
            mov = new double[][]{pt(base, ax, in, -0.8, 1.1, 0), pt(base, ax, in, 2.4, 1.3, 0.2), pt(base, ax, in, 4.8, 0.6, 0.6),
                    pt(base, ax, in, 6.0, -0.5, 1.0)};
            fix = new double[][]{pt(base, ax, in, -0.8, -1.2, 0), pt(base, ax, in, 2.4, -1.3, 0.2), pt(base, ax, in, 4.6, -0.8, 0.6),
                    pt(base, ax, in, 5.8, 0.3, 1.0)};
        }
        finger(s, f, mov, 1.45, 0.55, fix, open ? 3 : 2);
        finger(s, f, fix, 1.35, 0.6, mov, open ? 3 : 2);
        if (!open) {
            // the slit between the shut fingers, open toward the outside
            double[] slit = pt(base, ax, in, 1.8, -0.05, 0.2);
            s.carve(f.wrap(StatueKit.block(slit, ax, up, 2.0, 0.42, 3.0, 2.0)), box(f, slit, slit, 3.5), 0);
        }
    }

    private static double[] pt(double[] base, double[] ax, double[] in, double along, double up, double inward) {
        double[] p = add(base, ax, along);
        p = add(p, v(0, 1, 0), up);
        return add(p, in, inward);
    }

    /** A finger: tapering tube with three teeth on the edge facing the other finger. */
    private static void finger(Sculpture s, Frame f, double[][] pts, double r0, double r1, double[][] other, int teeth) {
        int n = pts.length;
        double[] flat = new double[n * 3];
        double[] rs = new double[n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(pts[i], 0, flat, i * 3, 3);
            rs[i] = r0 + (r1 - r0) * i / (n - 1.0);
        }
        Sdf tube = Sdfs.tube(flat, rs);
        s.add("finger", f.wrap(tube), box(f, pts, r0 + 1), 0.45);
        // teeth along the middle of the finger, pointing at the other finger
        double[] ts = teeth == 3 ? new double[]{0.3, 0.5, 0.7} : new double[]{0.3, 0.52};
        for (double t : ts) {
            double[] p = along(pts, t), q = along(other, t);
            double[] dir = unit(sub(q, p));
            double r = r0 + (r1 - r0) * t;
            double[] c = add(p, dir, r + 0.15);
            s.add("tooth", f.wrap(Sdfs.sphere(c[0], c[1], c[2], 0.6)), box(f, c, c, 1.2), 0);
        }
    }

    private static double[] along(double[][] pts, double t) {
        double f = t * (pts.length - 1);
        int i = (int) Math.min(pts.length - 2, Math.floor(f));
        return lerp(pts[i], pts[i + 1], f - i);
    }

    private static void form(Sculpture s, Frame f, String part, Sdf local, double blend) {
        // generous local box: every body form lies within 9 blocks of its centre
        s.add(part, f.wrap(local), f.bounds(-22, -1, -16, 24, 34, 16), blend);
    }

    private static double[] box(Frame f, double[] a, double[] b, double pad) {
        return f.bounds(Math.min(a[0], b[0]) - pad, Math.min(a[1], b[1]) - pad, Math.min(a[2], b[2]) - pad,
                Math.max(a[0], b[0]) + pad, Math.max(a[1], b[1]) + pad, Math.max(a[2], b[2]) + pad);
    }

    private static double[] box(Frame f, double[] a, double[] b, double[] c, double[] d, double pad) {
        return box(f, new double[][]{a, b, c, d}, pad);
    }

    private static double[] box(Frame f, double[][] pts, double pad) {
        double[] lo = {1e9, 1e9, 1e9}, hi = {-1e9, -1e9, -1e9};
        for (double[] p : pts) {
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], p[a]);
                hi[a] = Math.max(hi[a], p[a]);
            }
        }
        return f.bounds(lo[0] - pad, lo[1] - pad, lo[2] - pad, hi[0] + pad, hi[1] + pad, hi[2] + pad);
    }

    // ------------------------------------------------------------------ skin


    private static Mat skin(Skin.Cell c, Frame f, Parts parts, long salt) {
        double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
        double patch = Rand.patch(salt + 40, c.x, c.y, c.z, 4.0);
        double light = Skin.light(c, patch);
        switch (c.part == null ? "" : c.part) {
            case "fang":
                return Skin.ramp(FACE, light);
            case "head": {
                // the face: front-facing cells below the brow are dark grey stone; a gold lip runs round the shield
                double[] fw = forwardWorld(f);
                double fn = c.nx * fw[0] + c.nz * fw[1];
                if (fn > 0.5 && l[0] > 2.2 && l[1] < 6.0) return Skin.ramp(FACE, light);
                if (l[1] < 4.0) return Skin.ramp(FACE, light + 0.15);                    // grey underbody
                if (c.ny > 0.25 && l[1] > 6.3 && (l[0] > 2.4 || Math.abs(l[2]) > 4.3)) return rim(c);
                return Skin.ramp(SHELL, light);
            }
            case "plate": {
                // gold lip on each plate's rear edge and its outer rim (upper surfaces only)
                for (double[] p : PLATES) {
                    double rear = p[0] - p[1];
                    if (l[0] >= rear - 0.3 && l[0] < rear + 0.8 && c.ny > -0.3 && l[1] > 4.6) return rim(c);
                }
                if (l[1] < 4.1) return Skin.ramp(FACE, light + 0.15);                    // grey underbody
                return Skin.ramp(SHELL, light);
            }
            case "palm": {
                for (double[] pm : parts.palms) {
                    double t = (l[0] - pm[0]) * pm[3] + (l[1] - pm[1]) * pm[4] + (l[2] - pm[2]) * pm[5];
                    if (t < -3.2 || (t > 3.0 && t < 3.9)) return rim(c);
                    if (l[1] < pm[1] - 1.1 && c.ny < 0.2) return Skin.ramp(FACE, light + 0.2);          // grey under-jaw
                }
                return Skin.ramp(SHELL, light);
            }
            case "tail": {
                double[] a = parts.tail.at(l[0], l[1], l[2]);
                double seg = parts.tail.length / TAIL_SEGMENTS;
                double ph = a[0] / seg - Math.floor(a[0] / seg);
                double toJoint = (1 - ph) * seg;   // blocks to the next joint (distal)
                double fromJoint = ph * seg;
                if (a[0] > 0.6 && a[0] < parts.tail.length - 0.4) {
                    if (fromJoint < 0.35) return Skin.ramp(FACE, light);              // dark pinch
                    if (toJoint < 1.0) return rim(c);                                   // gold rim of the segment
                }
                return Skin.ramp(SHELL, light);
            }
            case "arm":
            case "leg": {
                for (double[] j : parts.goldJoints) {
                    double d = Math.sqrt(sq(l[0] - j[0]) + sq(l[1] - j[1]) + sq(l[2] - j[2]));
                    if (d < j[3] + 0.55) return rim(c);
                }
                return Skin.ramp(SHELL, light);
            }
            case "finger":
            case "tooth":
                return Skin.ramp(SHELL, Math.min(0.999, light + 0.1));
            case "belly":
                return Skin.ramp(FACE, light);
            default:
                return Skin.ramp(SHELL, light);
        }
    }

    /** Gold rim block: bright gold in the open, raw gold in creases and undersides. */
    private static Mat rim(Skin.Cell c) {
        return c.enclosure < 0.55 && c.ny > -0.45 ? GOLD : GOLD_SHADE;
    }

    private static double[] forwardWorld(Frame f) {
        return f.heading();
    }

    private static double sq(double v) {
        return v * v;
    }

    // ------------------------------------------------------------------ details

    /** Two glowing yellow eyes on the face, one block each under the brow. */
    private static void eyes(BlockPlan plan, Voxelizer.Result vox, Frame f) {
        for (int sd = -1; sd <= 1; sd += 2) {
            for (double u = 5.5; u > 0; u -= 0.25) {
                double[] p = f.world(u, 5.0, 1.55 * sd);
                int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
                if (vox.solid(x, y, z)) {
                    plan.set(x, y, z, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
                    break;
                }
            }
        }
    }

    /** Facet colour: eight faces of the bipyramid, clear glass along its edges so each pane reads. */
    private static String facet(double x, double y, double z) {
        double ax = Math.abs(x), az = Math.abs(z);
        if (ax < 0.55 || az < 0.55) return Math.abs(y) > PRISM_B * 0.55 ? "WHITE_STAINED_GLASS" : "GLASS";
        int id = (x > 0 ? 1 : 0) | (z > 0 ? 2 : 0) | (y > 0 ? 4 : 0);
        return switch (id) {
            case 4 -> "LIGHT_BLUE_STAINED_GLASS";
            case 5 -> "WHITE_STAINED_GLASS";
            case 6 -> "PURPLE_STAINED_GLASS";
            case 7 -> "MAGENTA_STAINED_GLASS";
            case 0 -> "YELLOW_STAINED_GLASS";
            case 1 -> "LIME_STAINED_GLASS";
            case 2 -> "ORANGE_STAINED_GLASS";
            default -> "PINK_STAINED_GLASS";
        };
    }

    private static void prism(BlockPlan plan, Frame f) {
        double tw = Math.toRadians(PRISM_TWIST);
        double ct = Math.cos(tw), st = Math.sin(tw);
        double nrm = Math.sqrt(2 / (PRISM_A * PRISM_A) + 1 / (PRISM_B * PRISM_B));
        Sdf local = (u, vv, w) -> {
            double x = u - PRISM[0], y = vv - PRISM[1], z = w - PRISM[2];
            double rx = x * ct - z * st, rz = x * st + z * ct;
            return (Math.abs(rx) / PRISM_A + Math.abs(y) / PRISM_B + Math.abs(rz) / PRISM_A - 1) / nrm;
        };
        Sculpture s = new Sculpture();
        s.add("prism", f.wrap(local), f.bounds(PRISM[0] - 4, PRISM[1] - 6, PRISM[2] - 4, PRISM[0] + 4, PRISM[1] + 6, PRISM[2] + 4), 0);
        Skin glass = c -> {
            double[] l = f.local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
            double x = l[0] - PRISM[0], y = l[1] - PRISM[1], z = l[2] - PRISM[2];
            double rx = x * ct - z * st, rz = x * st + z * ct;
            return Mat.of(facet(rx, y, rz), null, null, null);
        };
        Voxelizer.Result r = Voxelizer.voxelize(s, glass, plan, new Voxelizer.Options(0.9, Set.of(), Integer.MIN_VALUE));
        // heart: sea lanterns on the axis where the glass is hollow
        for (double vv = PRISM[1] - 2; vv <= PRISM[1] + 2.01; vv += 1) {
            double[] p = f.world(PRISM[0], vv, PRISM[2]);
            int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
            if (plan.get(x, y, z) == null) plan.set(x, y, z, BlockSpec.of("SEA_LANTERN"));
        }
        // beam: end rods hanging from the lower point
        double[] tip = f.world(PRISM[0], PRISM[1] - PRISM_B, PRISM[2]);
        int x = (int) Math.floor(tip[0]), z = (int) Math.floor(tip[2]);
        int y = (int) Math.floor(tip[1]);
        while (plan.get(x, y, z) != null) y--;
        for (int i = 0; i < 3; i++) plan.set(x, y - i, z, BlockSpec.of("END_ROD", "facing=down"));
    }

    // ------------------------------------------------------------------ anchors

    private static void anchors(BlockPlan plan, Ground g, Frame f, Frame fs) {
        double[] mid = fs.world(-6, 12, 0);
        // docs/WORLD.md §3.4 view corridors
        StatueKit.anchor(plan, g, "view1", 1120.5, Double.NaN, -929.5, mid);
        StatueKit.anchor(plan, g, "view2", 1295.5, Double.NaN, -959.5, mid);
        StatueKit.anchor(plan, g, "view3", 1190.5, Double.NaN, -834.5, mid);
        // the drawing's camera: from the scorpion's left front and above, looking down across the dial at the body
        double off = Math.toRadians(DRAW_OFF), el = Math.toRadians(DRAW_PITCH);
        double[] at = f.world(DRAW_AT, 12, 0);
        double[] cam = f.world(DRAW_AT + DRAW_D * Math.cos(el) * Math.cos(off), 12 + DRAW_D * Math.sin(el),
                DRAW_D * Math.cos(el) * Math.sin(off));
        plan.anchor(new BlockPlan.Anchor("drawing", cam[0], cam[1] - 1.62, cam[2],
                StatueKit.yaw(cam[0], cam[2], at[0], at[2]), StatueKit.pitch(cam[0], cam[1], cam[2], at[0], at[1], at[2])));
        // close-ups of the four callouts (prism, open claw, closed claw, an hour stone)
        closeUp(plan, fs, "close_a", v(PRISM[0], PRISM[1], PRISM[2]), v(PRISM[0] + 7.5, PRISM[1] - 3, PRISM[2] - 7.5));
        closeUp(plan, fs, "close_b", v(18.0, 7.2, 10.8), v(25.5, 10.0, 3.5));
        closeUp(plan, fs, "close_c", v(17.5, 3.4, -7.2), v(23.5, 7.0, -14.5));
        double a = Math.toRadians(HOUR0 + 30 * 11);
        double[] st = v(DU + RS * Math.cos(a), 2.2, RS * Math.sin(a));
        double[] ey = v(DU + (RS + 6.5) * Math.cos(a + 0.10), 2.0, (RS + 6.5) * Math.sin(a + 0.10));
        closeUp(plan, f, "close_d", st, ey);
    }

    private static void closeUp(BlockPlan plan, Frame f, String name, double[] targetLocal, double[] eyeLocal) {
        double[] t = f.world(targetLocal[0], targetLocal[1], targetLocal[2]);
        double[] e = f.world(eyeLocal[0], eyeLocal[1], eyeLocal[2]);
        double feet = e[1] - 1.62;
        plan.anchor(new BlockPlan.Anchor(name, e[0], feet, e[2], StatueKit.yaw(e[0], e[2], t[0], t[2]),
                StatueKit.pitch(e[0], e[1], e[2], t[0], t[1], t[2])));
    }
}
