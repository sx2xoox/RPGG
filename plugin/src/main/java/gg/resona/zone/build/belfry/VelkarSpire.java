package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Arches;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Cathedral;
import gg.resona.zone.build.statues.StatueKit;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 벨카르의 첨탑 (Velkar's Spire), the end of the road (docs/WORLD.md §3.8): the old belfry tower that held the
 * Primordial Bell, standing alone on the last island (top ≈ 252), overbuilt in black stone by the Order of Silence, with
 * the final boss stage on its crown (Velkar, the Hushed King — the fight itself belongs to the dungeon/quest modules).
 *
 * <p>An octagonal tower (apothem 10.5 → 8.5) rises 40 from a battered plinth: the lower third in the belfry's own tuff
 * and deepslate, the Order's blackstone above it (the seam patchy, never a checkerboard), pilasters on every angle,
 * string courses, two tiers of lancets with violet glass lit from inside, a pointed portal toward the bridge and a
 * glowing rift crack of crying obsidian running up the east face. A broad stair winds 1½ turns round the outside with a
 * broken parapet and soul lanterns, and comes up through a gap in the rim onto the crown: a round stage 33 across on
 * corbels, paved in rings round a crying-obsidian sigil, a broken parapet, six snapped piers, the empty bell frame —
 * two basalt posts and a gold-bound headstock whose chains hang down to an empty hook — and the rift: a jagged crack
 * across the floor with stones hanging in the air above it. A broken needle on the north-east rim leans up to ≈ 312,
 * the tallest thing in the world. At the foot: the walk from the chain bridge across the court, the Order's banners,
 * shards of bell, dead trees.
 *
 * <p>Also built here: the chain bridge from the cathedral island through its two islets.
 */
public final class VelkarSpire implements SitePlanner {

    public static final String SITE = "velkar_spire";
    public static final int VERSION = 1;
    static final String ISLE = "velkar_spire";

    /** Tower: base apothem, top apothem, height of the stage floor above the base floor, stair turns. */
    static final double A0 = 10.5, A1 = 8.5, TURNS = 1.5;
    static final int HT = 40, STAGE_R = 16;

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

    /** Octagonal radius (apothem metric) of a cell centre. */
    static double oct(double dx, double dz) {
        return Math.max(Math.max(Math.abs(dx), Math.abs(dz)), (Math.abs(dx) + Math.abs(dz)) / Math.sqrt(2));
    }

    static double apothem(int y, int y0) {
        double f = Math.max(0, Math.min(1, (y - y0) / (double) HT));
        return f < 0.36 ? A0 : f < 0.72 ? (A0 + A1) / 2 : A1;
    }

    /** Wall stone: the old belfry tuff low down, the Order's blackstone above, a patchy seam between. */
    static Mat stone(int x, int y, int z, int y0, long salt) {
        double f = (y - y0) / (double) HT;
        double seam = 0.36 + 0.12 * Rand.patch(salt + 9, x, y, z, 4.0);
        Cathedral.Style st = f < seam ? Cathedral.BELFRY : Cathedral.CULT;
        return Cathedral.stone(st, x, y, z, y0, salt);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        Sky sky = new Sky(ctx.model);
        long salt = ctx.seed ^ 0x7E1C;
        int cx = ctx.cx(), cz = ctx.cz();
        Sky.Isle is = sky.isle(ISLE);
        int[] tops = new int[32];
        int n = 0;
        for (int a = 0; a < 16; a++) {
            int t = sky.top(cx + (int) Math.round(Math.cos(a * Math.PI / 8) * 9), cz + (int) Math.round(Math.sin(a * Math.PI / 8) * 9));
            if (t != Sky.NONE) tops[n++] = t;
        }
        java.util.Arrays.sort(tops, 0, n);
        int y0 = tops[n / 2] + 1;
        int yt = y0 + HT;

        Links.Built in = Links.link(plan, sky, g, "cathedral", ISLE, "chain", 3, 3, salt + 1);
        double[] foot = in.spans().get(in.spans().size() - 1).b;
        // the stair starts on the side facing the bridge
        double th0 = Math.atan2(foot[2] - (cz + 0.5), foot[0] - (cx + 0.5));

        tower(plan, g, sky, cx, cz, y0, th0, salt + 10);
        stair(plan, cx, cz, y0, th0, salt + 20);
        stage(plan, cx, cz, y0, yt, th0, salt + 30);
        court(plan, g, sky, is, cx, cz, y0, th0, foot, salt + 40);
        LastLanding.mossRim(plan, sky, is, salt + 50);

        // anchors
        double sx = cx + 0.5, sz = cz + 0.5;
        double ex = sx + Math.cos(th0 + Math.PI * 2 * TURNS) * 12.5, ez = sz + Math.sin(th0 + Math.PI * 2 * TURNS) * 12.5;
        plan.anchor(new BlockPlan.Anchor("boss", sx, yt + 1, sz, StatueKit.yaw(sx, sz, ex, ez), 0));
        plan.anchor(new BlockPlan.Anchor("entry", ex, yt + 1, ez, StatueKit.yaw(ex, ez, sx, sz), 0));
        double bx = sx + Math.cos(th0) * 14, bz = sz + Math.sin(th0) * 14;
        plan.anchor(new BlockPlan.Anchor("base", bx, y0 + 1, bz, StatueKit.yaw(bx, bz, sx, sz), -30));
        plan.anchor(new BlockPlan.Anchor("bridge", foot[0], foot[1], foot[2], StatueKit.yaw(foot[0], foot[2], sx, sz),
                StatueKit.pitch(foot[0], foot[1] + 1.62, foot[2], sx, yt, sz)));
        double[] v = BelfryKit.spanPoint(in, sx, sz, 95);
        if (v != null) {
            plan.anchor(new BlockPlan.Anchor("view", v[0], v[1], v[2], StatueKit.yaw(v[0], v[2], sx, sz),
                    StatueKit.pitch(v[0], v[1] + 1.62, v[2], sx, yt + 4, sz)));
        }
        return plan;
    }

    // ------------------------------------------------------------------ tower

    private static void tower(BlockPlan plan, Ground g, Sky sky, int cx, int cz, int y0, double th0, long salt) {
        int R = 14;
        Dir portal = Dir.of(Math.cos(th0), Math.sin(th0));
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int x = cx + dx, z = cz + dz;
                double m = oct(dx + 0.5 - 0.5, dz + 0.5 - 0.5);
                int gt = g.top(x, z);
                // battered plinth: A0 + 1.5 at the foot, three courses
                if (m <= A0 + 1.5) {
                    int foot = Math.min(gt, y0 - 1);
                    for (int y = foot - 1; y < y0; y++) plan.set(x, y, z, Cathedral.BELFRY.foot().block());
                    if (m > A0 + 0.5) {
                        plan.set(x, y0, z, Cathedral.BELFRY.foot().block());
                        plan.set(x, y0 + 1, z, Cathedral.BELFRY.trim().stairs(Dir.of(-dx, -dz), false));
                    } else {
                        plan.set(x, y0, z, m > A0 - 1.5 ? Cathedral.BELFRY.foot().block()
                                : (Rand.patch(salt, x, z, 2) > 0.2 ? Mat.of("POLISHED_BLACKSTONE_BRICKS") : Mat.of("DEEPSLATE_TILES")).block());
                    }
                }
                for (int y = y0 + 1; y < y0 + HT; y++) {
                    double A = apothem(y, y0);
                    if (m > A + 1.01) continue;
                    if (m > A + 0.01) {
                        // pilasters on the eight angles (vertices at 22.5° + k·45°)
                        double ang = Math.toDegrees(Math.atan2(dz, dx));
                        double off = Math.abs(((ang - 22.5) % 45 + 45) % 45 - 22.5);
                        if (off > 22.5 - Math.toDegrees(1.3 / A)) plan.set(x, y, z, stone(x, y, z, y0, salt).block());
                        continue;
                    }
                    if (m > A - 2.01) plan.set(x, y, z, stone(x, y, z, y0, salt).block());
                }
            }
        }
        // string courses
        for (int sc : new int[]{14, 28}) {
            int y = y0 + sc;
            double A = apothem(y, y0);
            for (int dx = -R; dx <= R; dx++) {
                for (int dz = -R; dz <= R; dz++) {
                    double m = oct(dx, dz);
                    if (m > A && m <= A + 1.01) {
                        Mat t = sc == 14 ? Cathedral.BELFRY.trim() : Cathedral.CULT.trim();
                        plan.set(cx + dx, y, cz + dz, t.stairs(Dir.of(-dx, -dz), true));
                    }
                }
            }
        }
        // a gilded band two courses under the stage
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                double m = oct(dx, dz), A = apothem(y0 + HT - 3, y0);
                if (m > A - 1 && m <= A) plan.set(cx + dx, y0 + HT - 3, cz + dz, BlockSpec.of("GILDED_BLACKSTONE"));
            }
        }
        // lancets: two tiers on the eight faces (face centres at 0, 45, ... degrees)
        for (int f = 0; f < 8; f++) {
            double ang = Math.toRadians(f * 45);
            for (int tier = 0; tier < 2; tier++) {
                int wy = y0 + (tier == 0 ? 17 : 31);
                double A = apothem(wy, y0);
                int wh = tier == 0 ? 7 : 5;
                if (f % 2 == 0) {
                    Dir out = Dir.of(Math.cos(ang), Math.sin(ang));
                    Dir along = out.cw(1);
                    int ox = cx + (int) Math.round(Math.cos(ang) * A) - along.dx, oz = cz + (int) Math.round(Math.sin(ang) * A) - along.dz;
                    Cathedral.Style st = tier == 0 ? Cathedral.BELFRY : Cathedral.CULT;
                    Cathedral.lancet(plan, ox, wy, oz, along, out, 3, wh, st.glass()[tier], st, Rand.u(salt + 5, f, tier) < 0.3, salt + 6);
                    plan.set(cx + (int) Math.round(Math.cos(ang) * (A - 3)), wy + 2, cz + (int) Math.round(Math.sin(ang) * (A - 3)),
                            BlockSpec.of("LIGHT", "level=11,waterlogged=false"));
                } else {
                    // diagonal faces: a narrow slit of glass
                    int sx = cx + (int) Math.round(Math.cos(ang) * (A - 0.3)), sz = cz + (int) Math.round(Math.sin(ang) * (A - 0.3));
                    for (int y = wy; y < wy + wh; y++) plan.set(sx, y, sz, BlockSpec.of("PURPLE_STAINED_GLASS_PANE"));
                }
            }
        }
        // portal toward the bridge
        Dir along = portal.cw(1);
        int A = (int) Math.floor(A0);
        int px = cx + portal.dx * A - along.dx * 2, pz = cz + portal.dz * A - along.dz * 2;
        for (int k = 0; k <= 2; k++) {
            Arches.opening(plan, px + portal.dx * (k - 1), y0 + 1, pz + portal.dz * (k - 1), along, 5, 8, Arches.Profile.POINTED,
                    k == 2 ? Cathedral.CULT.dress() : Cathedral.BELFRY.dress());
        }
        for (int s = -1; s <= 3; s++) {
            int x = px + along.dx * s + portal.dx * 2, z = pz + along.dz * s + portal.dz * 2;
            plan.set(x, y0, z, Cathedral.BELFRY.trim().block());
        }
        // inside: a dark hall with soul fire in braziers on posts
        for (int k = 0; k < 4; k++) {
            double ang = th0 + Math.PI / 4 + k * Math.PI / 2;
            int x = cx + (int) Math.round(Math.cos(ang) * 5), z = cz + (int) Math.round(Math.sin(ang) * 5);
            plan.set(x, y0 + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
            plan.set(x, y0 + 2, z, BlockSpec.of("SOUL_LANTERN", "hanging=false,waterlogged=false"));
        }
        // the rift crack up the east face (away from the bridge): crying obsidian zigzag through the wall
        double ra = th0 + Math.PI;
        double cxr = Math.cos(ra), czr = Math.sin(ra), ux = -czr, uz = cxr;
        double wob = 0;
        for (int y = y0 + 3; y <= y0 + HT; y++) {
            wob += (Rand.u(salt + 7, y) - 0.5) * 1.6;
            wob = Math.max(-3, Math.min(3, wob));
            double Ay = apothem(y, y0);
            for (int w = 0; w <= (y % 5 == 0 ? 2 : 1); w++) {
                for (double d = Ay - 2; d <= Ay + 0.5; d += 0.5) {
                    int x = (int) Math.floor(cx + 0.5 + cxr * d + ux * (wob + w)), z = (int) Math.floor(cz + 0.5 + czr * d + uz * (wob + w));
                    BlockSpec b = plan.get(x, y, z);
                    if (b == null || b.isAir()) continue;
                    plan.set(x, y, z, BlockSpec.of(w == 0 ? "CRYING_OBSIDIAN" : (Rand.u(salt + 8, x, y, z) < 0.5 ? "OBSIDIAN" : "AMETHYST_BLOCK")));
                }
            }
        }
    }

    // ------------------------------------------------------------------ stair

    /** Feet height of the stair at a column for turn {@code k}, or NaN when the stair is not there. */
    static double stairQ(double dx, double dz, int y0, double th0, int k) {
        double th = Math.atan2(dz, dx) - th0;
        th = ((th % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI);
        double s = (th + 2 * Math.PI * k) / (2 * Math.PI * TURNS);
        if (s < 0 || s > 1) return Double.NaN;
        return Math.round((y0 + 1 + HT * s) * 2) / 2.0;
    }

    /**
     * The outer stair: a band 3.5 wide outside the tower (octagonal radius A + 1 .. A + 4.5), rising evenly from the
     * base floor to the stage over 1¼ turns, slab/full steps in half blocks, a blackstone underside two deep with corbel
     * stairs, a broken parapet of blackstone wall on the outer edge with soul lanterns every few posts.
     */
    private static void stair(BlockPlan plan, int cx, int cz, int y0, double th0, long salt) {
        int R = 17;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                for (int k = 0; k <= 1; k++) {
                    double q = stairQ(dx + 0.5, dz + 0.5, y0, th0, k);
                    if (Double.isNaN(q)) continue;
                    int fy = (int) Math.floor(q);
                    double A = apothem(fy, y0);
                    double m = oct(dx + 0.5, dz + 0.5);
                    if (m <= A + 1.0 || m > A + 4.6) continue;
                    int x = cx + dx, z = cz + dz;
                    boolean half = q - fy > 0.25;
                    int top = half ? fy : fy - 1;                  // the deck's top solid block
                    Mat deck = Rand.patch(salt, x, z, 1.8) > 0.4 ? Mat.of("POLISHED_BLACKSTONE_BRICKS") : Mat.of("DEEPSLATE_TILES");
                    plan.set(x, top, z, half ? deck.slab(false) : deck.block());
                    for (int y = top - 2; y < top; y++) plan.setIfAbsent(x, y, z, stone(x, y, z, y0, salt).block());
                    boolean outer = m > A + 3.9;
                    if (outer) {
                        plan.setIfAbsent(x, top - 3, z, Mat.of("POLISHED_BLACKSTONE_BRICKS").stairs(Dir.of(-dx, -dz), true));
                        int feet = half ? fy + 1 : fy;
                        // broken parapet: gaps where the noise dips
                        if (Rand.patch(salt + 1, x, z, 3.0) > -0.35) {
                            plan.set(x, feet, z, BlockSpec.of("POLISHED_BLACKSTONE_BRICK_WALL"));
                            if (Math.floorMod(x * 7 + z * 13, 23) == 0) plan.set(x, feet + 1, z, BlockSpec.of("SOUL_LANTERN", "hanging=false,waterlogged=false"));
                        }
                    }
                    int feet = half ? fy + 1 : fy;
                    for (int y = feet; y <= feet + 3; y++) {
                        if (outer && y == feet) continue;
                        if (plan.get(x, y, z) == null) plan.set(x, y, z, BlockSpec.AIR);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ stage

    private static void stage(BlockPlan plan, int cx, int cz, int y0, int yt, double th0, long salt) {
        Cathedral.Style st = Cathedral.CULT;
        double thEnd = th0 + 2 * Math.PI * TURNS;
        for (int dx = -STAGE_R - 1; dx <= STAGE_R + 1; dx++) {
            for (int dz = -STAGE_R - 1; dz <= STAGE_R + 1; dz++) {
                double r = Math.hypot(dx + 0.5 - 0.5, dz + 0.5 - 0.5);
                if (r > STAGE_R + 0.5) continue;
                int x = cx + dx, z = cz + dz;
                double m = oct(dx, dz);
                // the stair comes up through the rim: leave the floor out where the stair is still below the stage
                double q = stairQ(dx + 0.5, dz + 0.5, y0, th0, 1);
                if (!Double.isNaN(q) && q < yt + 0.6 && m > A1 + 0.9) continue;
                Mat f;
                double ang = Math.atan2(dz, dx);
                if (r < 1.5) f = Mat.of("CRYING_OBSIDIAN");
                else if (r < 3.2) f = Mat.of("CHISELED_POLISHED_BLACKSTONE");
                else if (r < 4.2) f = Mat.of("GILDED_BLACKSTONE");
                else if (Math.abs(r - 11) < 0.55) f = Mat.of("GILDED_BLACKSTONE");
                else if (r > STAGE_R - 0.5) f = Mat.of("POLISHED_BLACKSTONE");
                else f = Math.floorMod((int) Math.floor((ang + Math.PI) / (Math.PI / 8)), 2) == 0
                            ? Mat.of("POLISHED_BLACKSTONE_BRICKS") : Mat.of("DEEPSLATE_TILES");
                if (Rand.patch(salt, x, z, 2.2) > 0.55 && r > 4.5) f = Mat.of("CRACKED_POLISHED_BLACKSTONE_BRICKS");
                plan.set(x, yt, z, f.block());
                for (int y = yt + 1; y <= yt + 4; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                // under the overhang: solid, then corbels
                if (m > A1 + 0.9) {
                    plan.set(x, yt - 1, z, r > STAGE_R - 0.6 ? st.trim().stairs(Dir.of(-dx, -dz), true) : stone(x, yt - 1, z, y0, salt).block());
                    if (r <= STAGE_R - 2) plan.setIfAbsent(x, yt - 2, z, st.trim().stairs(Dir.of(-dx, -dz), true));
                } else if (m > A1 - 2.1) {
                    plan.set(x, yt - 1, z, stone(x, yt - 1, z, y0, salt).block());
                }
                // parapet: broken wall at the rim, soul lanterns on a few posts
                if (r > STAGE_R - 0.5) {
                    double keep = Rand.patch(salt + 1, ang * 6, 0, 1.0);
                    if (keep > -0.25) {
                        plan.set(x, yt + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_BRICK_WALL"));
                        if (keep > 0.45) plan.set(x, yt + 2, z, BlockSpec.of("POLISHED_BLACKSTONE_BRICK_WALL"));
                    }
                }
            }
        }
        // six snapped piers on r 13 (none in front of the stair's end)
        for (int k = 0; k < 6; k++) {
            double a = thEnd + Math.PI / 6 + k * Math.PI / 3;
            int x = cx + (int) Math.round(Math.cos(a) * 13), z = cz + (int) Math.round(Math.sin(a) * 13);
            boolean broken = k != 1 && k != 4;
            int top = Cathedral.pier(plan, x, z, yt + 1, yt + (broken ? 4 + (int) (Rand.u(salt + 2, k) * 5) : 12), st, broken, salt + 3 + k);
            if (!broken) {
                plan.set(x, top + 1, z, BlockSpec.of("SOUL_LANTERN", "hanging=false,waterlogged=false"));
            } else {
                plan.setIfAbsent(x + (int) Math.signum(Math.cos(a)), yt + 1, z, st.pier().block());
            }
        }
        // the empty bell frame, its axis across the arrival so it is seen face on from the stair head
        double fa = thEnd + Math.PI / 2;
        Dir across = Dir.of(Math.cos(fa), Math.sin(fa));
        for (int sd = -1; sd <= 1; sd += 2) {
            int px = cx + across.dx * sd * 7, pz = cz + across.dz * sd * 7;
            for (int y = yt + 1; y <= yt + 15; y++) {
                for (int w = 0; w <= 1; w++) {
                    Dir o = across.cw(1);
                    int x = px + o.dx * w, z = pz + o.dz * w;
                    plan.set(x, y, z, y <= yt + 2 ? Mat.of("POLISHED_BLACKSTONE_BRICKS").block()
                            : y == yt + 9 ? BlockSpec.of("GOLD_BLOCK") : BlockSpec.of("POLISHED_BASALT", "axis=y"));
                }
            }
        }
        String axis = across.dx != 0 ? "x" : "z";
        Dir o = across.cw(1);
        for (int s = -8; s <= 8; s++) {
            for (int w = 0; w <= 1; w++) {
                int x = cx + across.dx * s + o.dx * w, z = cz + across.dz * s + o.dz * w;
                plan.set(x, yt + 16, z, Math.floorMod(s, 4) == 0 ? BlockSpec.of("GOLD_BLOCK") : BlockSpec.of("DARK_OAK_LOG", "axis=" + axis));
                if (Math.abs(s) <= 7) plan.set(x, yt + 17, z, Mat.of("POLISHED_BLACKSTONE").slab(false));
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int y = yt + 15; y >= yt + 8 + (s > 0 ? 2 : 0); y--) {
                plan.set(cx + across.dx * s, y, cz + across.dz * s, BlockSpec.of("IRON_CHAIN", "axis=y"));
            }
        }
        for (int y = yt + 15; y >= yt + 11; y--) plan.set(cx, y, cz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(cx, yt + 10, cz, BlockSpec.of("WAXED_COPPER_GRATE"));
        // the rift: a jagged crack across the stage, stones hanging over it
        double ra = fa + 0.4;
        double wob = 0;
        for (double d = -STAGE_R + 1.5; d <= STAGE_R - 1.5; d += 0.5) {
            wob += (Rand.u(salt + 20, (int) Math.round(d * 2)) - 0.5) * 0.9;
            wob = Math.max(-2.5, Math.min(2.5, wob));
            double x0 = cx + 0.5 + Math.cos(ra) * d - Math.sin(ra) * wob, z0 = cz + 0.5 + Math.sin(ra) * d + Math.cos(ra) * wob;
            int x = (int) Math.floor(x0), z = (int) Math.floor(z0);
            if (Math.hypot(x - cx, z - cz) < 1.6) continue;
            BlockSpec b = plan.get(x, yt, z);
            if (b == null) continue;
            double u = Rand.u(salt + 21, x, z);
            plan.set(x, yt, z, BlockSpec.of(u < 0.45 ? "CRYING_OBSIDIAN" : u < 0.8 ? "OBSIDIAN" : "AMETHYST_BLOCK"));
            if (u > 0.9) plan.setIfAbsent(x, yt + 1, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up,waterlogged=false"));
        }
        for (int k = 0; k < 6; k++) {
            double d = -10 + k * 4 + Rand.u(salt + 22, k) * 2;
            int x = (int) Math.floor(cx + 0.5 + Math.cos(ra) * d), z = (int) Math.floor(cz + 0.5 + Math.sin(ra) * d);
            int y = yt + 6 + (int) (Rand.u(salt + 23, k) * 7);
            if (Math.abs(d) < 3) continue;
            plan.set(x, y, z, BlockSpec.of(k % 2 == 0 ? "CRACKED_POLISHED_BLACKSTONE_BRICKS" : "OBSIDIAN"));
            if (Rand.u(salt + 24, k) < 0.6) plan.set(x + 1, y, z, BlockSpec.of("POLISHED_BLACKSTONE_SLAB", "type=top,waterlogged=false"));
            if (Rand.u(salt + 25, k) < 0.5) plan.set(x, y + 1, z, BlockSpec.of("CRYING_OBSIDIAN"));
        }
        // candles round the sigil
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + 0.2;
            int x = cx + (int) Math.round(Math.cos(a) * 5.2), z = cz + (int) Math.round(Math.sin(a) * 5.2);
            if (plan.get(x, yt + 1, z) == null || plan.get(x, yt + 1, z).isAir()) {
                plan.set(x, yt + 1, z, BlockSpec.of("PURPLE_CANDLE", "candles=" + (1 + k % 4) + ",lit=true,waterlogged=false"));
            }
        }
        // the broken needle on the rim opposite the stair head, leaning out a little
        double na = thEnd + Math.PI * 0.85;
        int nx = cx + (int) Math.round(Math.cos(na) * 12), nz = cz + (int) Math.round(Math.sin(na) * 12);
        Dir lean = Dir.of(Math.cos(na), Math.sin(na));
        for (int y = yt + 1; y <= yt + 18; y++) {
            int h = y - yt;
            int w = h < 8 ? 1 : 0;                                  // 3×3 then 1×1
            int off = h / 9;
            for (int ix = -w; ix <= w; ix++) {
                for (int iz = -w; iz <= w; iz++) {
                    int x = nx + ix + lean.dx * off, z = nz + iz + lean.dz * off;
                    plan.set(x, y, z, (h % 6 == 5 ? st.trim() : stone(x, y, z, y0 - 20, salt + 30)).block());
                }
            }
            if (h == 8) {
                for (Dir d : Dir.values()) plan.set(nx + d.dx + lean.dx * off, y, nz + d.dz + lean.dz * off, st.trim().stairs(d.opposite(), false));
            }
        }
        plan.set(nx + lean.dx * 2, yt + 19, nz + lean.dz * 2, st.cracked().slab(false));
    }

    // ------------------------------------------------------------------ court

    private static void court(BlockPlan plan, Ground g, Sky sky, Sky.Isle is, int cx, int cz, int y0, double th0, double[] foot, long salt) {
        // paving ring round the plinth
        for (int dx = -19; dx <= 19; dx++) {
            for (int dz = -19; dz <= 19; dz++) {
                double r = Math.hypot(dx, dz) + 1.2 * Rand.patch(salt, cx + dx, cz + dz, 2.5);
                double m = oct(dx, dz);
                if (m <= A0 + 1.5 || r > 18) continue;
                int x = cx + dx, z = cz + dz, t = sky.top(x, z);
                if (t == Sky.NONE || plan.get(x, t + 1, z) != null) continue;
                double p = Rand.patch(salt + 1, x, z, 2.0);
                plan.set(x, t, z, BlockSpec.of(p > 0.35 ? "POLISHED_BLACKSTONE_BRICKS" : p > -0.1 ? "TUFF_BRICKS" : p > -0.45 ? "COBBLED_DEEPSLATE" : "MOSS_BLOCK"));
            }
        }
        double bx = cx + 0.5 + Math.cos(th0) * 17, bz = cz + 0.5 + Math.sin(th0) * 17;
        LastLanding.path(plan, g, sky, new double[]{foot[0], foot[2], (foot[0] + bx) / 2, (foot[2] + bz) / 2 + 2, bx, bz}, 3.5, salt + 2);
        // the Order's banners either side of the walk, soul lanterns on posts
        double ux = -Math.sin(th0), uz = Math.cos(th0);
        for (int k = 0; k < 3; k++) {
            for (int sd = -1; sd <= 1; sd += 2) {
                double d = 21 + k * 6;
                int x = (int) Math.floor(cx + 0.5 + Math.cos(th0) * d + ux * sd * 4), z = (int) Math.floor(cz + 0.5 + Math.sin(th0) * d + uz * sd * 4);
                int t = sky.top(x, z);
                if (t == Sky.NONE || plan.get(x, t + 1, z) != null) continue;
                if (k % 2 == 0) {
                    Camp.bannerPole(plan, x, t, z, 7, BelfryKit.CULT, gg.resona.zone.build.kit.Props.bannerRotation(Math.cos(th0), Math.sin(th0)), "DARK_OAK");
                } else {
                    plan.set(x, t + 1, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
                    plan.set(x, t + 2, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
                    plan.set(x, t + 3, z, BlockSpec.of("SOUL_LANTERN", "hanging=false,waterlogged=false"));
                }
            }
        }
        // dead trees and bell shards on the island
        double[][] trees = {{-28, -18}, {26, -24}, {30, 20}, {-22, 28}, {6, 34}, {-36, 4}};
        for (int i = 0; i < trees.length; i++) {
            int x = (int) Math.floor(is.x() + trees[i][0]), z = (int) Math.floor(is.z() + trees[i][1]);
            if (!LastLanding.clear(plan, g, sky, x, z, 2)) continue;
            deadTree(plan, x, sky.top(x, z), z, 5 + (int) (Rand.u(salt + 3, i) * 4), salt + 4 + i);
        }
        Mat[] stones = {Mat.of("POLISHED_BLACKSTONE_BRICKS"), Mat.of("CRACKED_POLISHED_BLACKSTONE_BRICKS"), Mat.of("TUFF_BRICKS"), Mat.of("BLACKSTONE")};
        double[][] heaps = {{-20, 12, 3}, {18, 16, 2.5}, {24, -10, 3}, {-14, -24, 2.5}};
        for (int i = 0; i < heaps.length; i++) {
            int x = (int) Math.floor(is.x() + heaps[i][0]), z = (int) Math.floor(is.z() + heaps[i][1]);
            if (!LastLanding.clear(plan, g, sky, x, z, 2)) continue;
            BelfryKit.rubble(plan, g, x + 0.5, z + 0.5, heaps[i][2], stones, salt + 20 + i);
        }
    }

    /** A dead island tree: a bare dark trunk with two or three crooked branches, no leaves. */
    static void deadTree(BlockPlan plan, int x, int y, int z, int h, long salt) {
        for (int k = 1; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of(k == 1 ? "DARK_OAK_WOOD" : "STRIPPED_DARK_OAK_LOG", "axis=y"));
        int branches = 2 + (int) (Rand.u(salt, 0) * 2);
        for (int b = 0; b < branches; b++) {
            Dir d = Dir.values()[(int) (Rand.u(salt + 1, b) * 4)];
            int by = y + h - 1 - b * 2;
            int len = 2 + (int) (Rand.u(salt + 2, b) * 2);
            for (int k = 1; k <= len; k++) {
                plan.setIfAbsent(x + d.dx * k, by + (k > 1 ? 1 : 0), z + d.dz * k, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (d.dx != 0 ? "x" : "z")));
            }
            plan.setIfAbsent(x + d.dx * len, by + 2, z + d.dz * len, BlockSpec.of("DARK_OAK_FENCE"));
        }
    }
}
