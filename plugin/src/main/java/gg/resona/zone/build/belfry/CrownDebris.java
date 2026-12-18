package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.build.statues.StatueKit;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 종고리 파편 (The Crown Debris) on the crown_shard island (docs/WORLD.md §3.8, top ≈ 214): the loop the Primordial
 * Bell hung from, half a ring 30 across standing out of the island where it fell, leaning back a little, its broad face
 * turned toward the Broken Choir so the arch reads from the bridge. Verdigris outside with weathering runs under the
 * lean, bright worn copper on the inner face where the bell's weight ground it, raised gold bands every 20°, fresh gold
 * at the cracked foot. Round it: the split oak headstock beam with its iron straps lying through the arch, a curved
 * shard of the bell's shoulder half buried, smaller bronze pieces, the knights' votive candles and banners, rubble
 * thrown up where it struck.
 *
 * <p>Also built here: the chain bridge on to the bellmetal reef and that island — bell-bronze "reef" outcrops (bronze
 * shards stuck upright in rock like coral, copper and gold veins through the boulders), a salvagers' camp with a timber
 * crane hoisting a bronze piece, a cart of scrap and a tent — and the broken stone bridge from the reef to the forward
 * watch.
 */
public final class CrownDebris implements SitePlanner {

    public static final String SITE = "crown_debris";
    public static final int VERSION = 1;
    static final String ISLE = "crown_shard";
    static final double[] CHOIR = {800.5, -1659.5};

    /** Ring: centre-line radius, tube half-thicknesses (radial, axial), lean back from vertical. */
    static final double RING_R = 14.5, TUBE_Q = 2.3, TUBE_H = 1.7, LEAN = 12;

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
        return 25;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        Sky sky = new Sky(ctx.model);
        long salt = ctx.seed ^ 0xC20A;
        int cx = ctx.cx(), cz = ctx.cz();

        Links.Built toReef = Links.link(plan, sky, g, ISLE, "bellmetal_reef", "chain", 3, 3, salt + 1);
        Links.Built toWatch = Links.link(plan, sky, g, "bellmetal_reef", "forward_watch", "stone", 4, 3, salt + 2);
        double[] footIn = BelfryKit.foot(sky, sky.isle(ISLE), CHOIR[0], CHOIR[1], 3);
        double[] footOut = toReef.spans().get(0).a;

        // the ring faces the choir: its plane normal points along the bearing to the choir
        double nb = Math.atan2(CHOIR[1] - (cz + 0.5), CHOIR[0] - (cx + 0.5));
        int base = sky.top(cx, cz);
        double[] ring = ring(plan, cx + 0.5, base - 2.5, cz + 0.5, nb, salt + 10);
        crater(plan, g, sky, cx, cz, nb, base, salt + 20);
        headstock(plan, sky, cx, cz, nb, salt + 30);
        shards(plan, sky, cx, cz, nb, salt + 40);
        votive(plan, g, sky, cx, cz, nb, salt + 50);

        // walks: choir bridge → in front of the arch → reef bridge
        double fx = cx + 0.5 + Math.cos(nb) * 11, fz = cz + 0.5 + Math.sin(nb) * 11;
        LastLanding.path(plan, g, sky, new double[]{footIn[0], footIn[2], fx, fz, footOut[0], footOut[2]}, 3, salt + 60);
        islandDressing(plan, g, sky, sky.isle(ISLE), salt + 70);
        reef(plan, g, sky, toReef, toWatch, salt + 100);

        // anchors
        double ax = cx + 0.5 + Math.cos(nb) * 24, az = cz + 0.5 + Math.sin(nb) * 24;
        int ay = sky.top((int) Math.floor(ax), (int) Math.floor(az));
        if (ay == Sky.NONE) ay = base;
        plan.anchor(new BlockPlan.Anchor("front", ax, ay + 1, az, StatueKit.yaw(ax, az, cx + 0.5, cz + 0.5),
                StatueKit.pitch(ax, ay + 2.62, az, cx + 0.5, base + 8, cz + 0.5)));
        plan.anchor(new BlockPlan.Anchor("under", cx + 0.5, base + 1, cz + 0.5, (float) (Math.toDegrees(nb) + 90), -55));
        plan.anchor(new BlockPlan.Anchor("bridge_in", footIn[0], footIn[1], footIn[2], StatueKit.yaw(footIn[0], footIn[2], cx + 0.5, cz + 0.5), -10));
        plan.anchor(new BlockPlan.Anchor("bridge_out", footOut[0], footOut[1], footOut[2], StatueKit.yaw(footOut[0], footOut[2], 990, -1810), 0));
        plan.anchor(new BlockPlan.Anchor("ring_top", ring[0], ring[1], ring[2], 0, 90));
        return plan;
    }

    // ------------------------------------------------------------------ the ring

    /**
     * The half ring: a torus of flattened section round a horizontal-ish axis {@code nb} (tilted back by LEAN), its
     * lower half sunk in the island; raised gold bands every 20°, one end snapped short with a ragged break. Returns
     * the top point {x, y, z}.
     */
    private static double[] ring(BlockPlan plan, double ox, double oy, double oz, double nb, long salt) {
        double t = Math.toRadians(LEAN);
        double nx = Math.cos(nb), nz = Math.sin(nb);
        // axis a (ring plane normal) tilted up; in-plane: u horizontal, v "up" leaning away from the choir
        double[] a = {nx * Math.cos(t), Math.sin(t), nz * Math.cos(t)};
        double[] u = {-nz, 0, nx};
        double[] v = {-nx * Math.sin(t), Math.cos(t), -nz * Math.sin(t)};
        double brk = Math.toRadians(168);                               // one end snapped at 168° (other runs into the ground)
        Sdf sdf = (x, y, z) -> {
            double px = x - ox, py = y - oy, pz = z - oz;
            double h = px * a[0] + py * a[1] + pz * a[2];
            double pu = px * u[0] + py * u[1] + pz * u[2], pv = px * v[0] + py * v[1] + pz * v[2];
            double rho = Math.hypot(pu, pv), ang = Math.atan2(pv, pu);    // 0 = +u, 90° = up
            double band = Math.abs(((Math.toDegrees(ang) % 20) + 20) % 20 - 10);
            double rq = TUBE_Q + (band > 8.6 ? 0.55 : 0), rh = TUBE_H + (band > 8.6 ? 0.45 : 0);
            double q = (rho - RING_R) / rq, hh = h / rh;
            double d = (Math.sqrt(q * q + hh * hh) - 1) * Math.min(rq, rh);
            // the snapped end: cut past brk with a ragged plane
            double rag = 0.15 * Rand.patch(salt, x, y, z, 1.3);
            if (ang > brk + rag || ang < -Math.PI / 2) d = Math.max(d, (ang - (brk + rag)) * RING_R);
            return d;
        };
        Sculpture s = new Sculpture();
        double m = RING_R + TUBE_Q + 2;
        s.add("ring", sdf, new double[]{ox - m, oy - 3, oz - m, ox + m, oy + m, oz + m}, 0);
        Skin skin = c -> {
            double px = c.x + 0.5 - ox, py = c.y + 0.5 - oy, pz = c.z + 0.5 - oz;
            double pu = px * u[0] + py * u[1] + pz * u[2], pv = px * v[0] + py * v[1] + pz * v[2];
            double rho = Math.hypot(pu, pv), ang = Math.toDegrees(Math.atan2(pv, pu));
            double band = Math.abs(((ang % 20) + 20) % 20 - 10);
            if (band > 8.8) return Mat.of(c.ny > 0.3 ? "GOLD_BLOCK" : "RAW_GOLD_BLOCK", null, null, null);
            if (ang > 160) return Rand.u(salt + 1, c.x, c.y, c.z) < 0.55 ? Mat.of("RAW_GOLD_BLOCK", null, null, null) : Mat.of("WAXED_CUT_COPPER");
            if (rho < RING_R - TUBE_Q * 0.55) {
                // inner face: worn bright where the bell hung (the top), duller down the legs
                return ang > 60 && ang < 120 ? Mat.of("WAXED_COPPER_BLOCK") : Mat.of("WAXED_EXPOSED_COPPER");
            }
            double run = Rand.patch(salt + 2, c.x * 1.1, c.y * 0.22, c.z * 1.1, 2.0);
            if (c.ny < -0.3 || run > 0.5) return Mat.of("WAXED_WEATHERED_COPPER");
            if (Math.abs(ang - 90) < 25 && c.ny > 0.5) return Mat.of("WAXED_OXIDIZED_CUT_COPPER");
            return Mat.of("WAXED_OXIDIZED_COPPER");
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), (int) oy + 2));
        // a hidden light inside the crown so the arch reads at dusk
        int lx = (int) Math.floor(ox + v[0] * RING_R), ly = (int) Math.floor(oy + v[1] * RING_R), lz = (int) Math.floor(oz + v[2] * RING_R);
        plan.set(lx, ly, lz, BlockSpec.of("LIGHT", "level=12,waterlogged=false"));
        // chains still hanging from the crown
        for (int k = -1; k <= 1; k += 2) {
            double ang = Math.toRadians(90 + k * 22);
            int hx = (int) Math.floor(ox + (u[0] * Math.cos(ang) + v[0] * Math.sin(ang)) * (RING_R - TUBE_Q - 0.6));
            int hz = (int) Math.floor(oz + (u[2] * Math.cos(ang) + v[2] * Math.sin(ang)) * (RING_R - TUBE_Q - 0.6));
            int hy = (int) Math.floor(oy + v[1] * Math.sin(ang) * (RING_R - TUBE_Q - 0.6));
            int len = 4 + (k > 0 ? 3 : 0);
            for (int i = 0; i < len; i++) if (plan.get(hx, hy - i, hz) == null) plan.set(hx, hy - i, hz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        }
        return new double[]{ox + v[0] * (RING_R + TUBE_Q), oy + v[1] * (RING_R + TUBE_Q) + 1, oz + v[2] * (RING_R + TUBE_Q)};
    }

    /** Ground thrown up where the ring legs went in: a ragged lip of coarse dirt, rooted dirt and broken stone. */
    private static void crater(BlockPlan plan, Ground g, Sky sky, int cx, int cz, double nb, int base, long salt) {
        double ux = -Math.sin(nb), uz = Math.cos(nb);
        for (int leg = -1; leg <= 1; leg += 2) {
            double lx = cx + 0.5 + ux * RING_R * leg, lz = cz + 0.5 + uz * RING_R * leg;
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    int x = (int) Math.floor(lx) + dx, z = (int) Math.floor(lz) + dz;
                    double r = Math.hypot(x + 0.5 - lx, z + 0.5 - lz) + 0.8 * Rand.patch(salt, x, z, 1.6);
                    if (r > 5.8) continue;
                    int t = sky.top(x, z);
                    if (t == Sky.NONE || plan.get(x, t + 1, z) != null) continue;
                    if (r > 3.8) {
                        plan.set(x, t + 1, z, BlockSpec.of(Rand.u(salt + 1, x, z) < 0.6 ? "COARSE_DIRT" : "ROOTED_DIRT"));
                        if (r < 4.6 && Rand.u(salt + 2, x, z) < 0.5) plan.setIfAbsent(x, t + 2, z, BlockSpec.of("TUFF_SLAB", "type=bottom,waterlogged=false"));
                    } else {
                        plan.set(x, t, z, BlockSpec.of(Rand.u(salt + 3, x, z) < 0.5 ? "COARSE_DIRT" : "COBBLED_DEEPSLATE"));
                    }
                }
            }
        }
    }

    /**
     * The headstock: the great oak beam the bell hung from, split in two and lying through the arch, iron straps
     * (chains and iron trapdoors) round it every few blocks, splintered ends of fence and stripped log.
     */
    private static void headstock(BlockPlan plan, Sky sky, int cx, int cz, double nb, long salt) {
        // the beam runs through the arch along the normal, offset a little to one side, in two pieces
        double ux = -Math.sin(nb), uz = Math.cos(nb), nx = Math.cos(nb), nz = Math.sin(nb);
        double[][] pieces = {{-3.0, -14, -2}, {2.5, 3, 15}};       // {side offset, from, to} along the normal
        for (int p = 0; p < pieces.length; p++) {
            double so = pieces[p][0];
            int prevX = Integer.MIN_VALUE, prevZ = 0;
            for (double k = pieces[p][1]; k <= pieces[p][2]; k += 0.5) {
                double bend = p == 1 ? 0.12 * (k - 3) : 0;           // the second half lies askew
                double x = cx + 0.5 + nx * k + ux * (so + bend), z = cz + 0.5 + nz * k + uz * (so + bend);
                int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
                if (bx == prevX && bz == prevZ) continue;
                prevX = bx;
                prevZ = bz;
                String axis = Math.abs(nx) > Math.abs(nz) ? "x" : "z";
                for (int w = 0; w <= 1; w++) {
                    int wx = bx + (Math.abs(nx) > Math.abs(nz) ? 0 : w), wz = bz + (Math.abs(nx) > Math.abs(nz) ? w : 0);
                    int t = sky.top(wx, wz);
                    if (t == Sky.NONE) continue;
                    for (int h = 1; h <= 2; h++) {
                        if (plan.get(wx, t + h, wz) != null) continue;
                        boolean strap = Math.floorMod((int) Math.round(k), 5) == 0;
                        plan.set(wx, t + h, wz, strap ? BlockSpec.of("POLISHED_BASALT", "axis=" + axis)
                                : BlockSpec.of(h == 2 && Rand.patch(salt, wx, wz, 2) > 0.3 ? "STRIPPED_DARK_OAK_LOG" : "DARK_OAK_LOG", "axis=" + axis));
                    }
                }
            }
            // splintered ends
            double ek = p == 0 ? pieces[p][2] + 1 : pieces[p][1] - 1;
            int ex = (int) Math.floor(cx + 0.5 + nx * ek + ux * so), ez = (int) Math.floor(cz + 0.5 + nz * ek + uz * so);
            int et = sky.top(ex, ez);
            if (et != Sky.NONE && plan.get(ex, et + 1, ez) == null) {
                plan.set(ex, et + 1, ez, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
                plan.set(ex, et + 2, ez, BlockSpec.of("DARK_OAK_FENCE"));
            }
        }
    }

    /** The bell's shoulder half buried behind the arch, and smaller bronze pieces strewn round. */
    private static void shards(BlockPlan plan, Sky sky, int cx, int cz, double nb, long salt) {
        Sculpture s = new Sculpture();
        Skin skin = null;
        Set<String> parts = new HashSet<>();
        double bx = cx + 0.5 - Math.cos(nb) * 13 - Math.sin(nb) * 6, bz = cz + 0.5 - Math.sin(nb) * 13 + Math.cos(nb) * 6;
        int bt = sky.top((int) Math.floor(bx), (int) Math.floor(bz));
        if (bt != Sky.NONE) {
            BelfryKit.Bell sh = new BelfryKit.Bell("shoulder", bx, bt - 1.0, bz, Math.toDegrees(nb) + 160, -64, 9, 13, 1.4, 110, 0.45, 1.0, salt);
            sh.addTo(s);
            skin = sh.skin(skin);
            parts.add("shoulder");
        }
        double[][] bits = {{9, -8, 2.2}, {-6, 12, 1.8}, {14, 9, 2.6}, {-15, -5, 2.0}, {4, 17, 1.6}};
        for (int i = 0; i < bits.length; i++) {
            double x = cx + 0.5 + bits[i][0], z = cz + 0.5 + bits[i][1];
            int t = sky.top((int) Math.floor(x), (int) Math.floor(z));
            if (t == Sky.NONE) continue;
            double r = bits[i][2];
            BelfryKit.Bell piece = new BelfryKit.Bell("bit" + i, x, t + 0.6, z, Rand.u(salt + 1, i) * 360, -40 - Rand.u(salt + 2, i) * 40,
                    r, r * 1.7, 0.9, 60 + Rand.u(salt + 3, i) * 50, 0.05, 0.6, salt + 4 + i);
            piece.addTo(s);
            skin = piece.skin(skin);
            parts.add("bit" + i);
        }
        if (skin != null) Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.3, parts, -64));
    }

    /** The knights' votive place in front of the arch: kneeling stones, candles on the shard, two banners. */
    private static void votive(BlockPlan plan, Ground g, Sky sky, int cx, int cz, double nb, long salt) {
        double nx = Math.cos(nb), nz = Math.sin(nb), ux = -nz, uz = nx;
        for (int k = -2; k <= 2; k++) {
            int x = (int) Math.floor(cx + 0.5 + nx * 7 + ux * k * 1.6), z = (int) Math.floor(cz + 0.5 + nz * 7 + uz * k * 1.6);
            int t = sky.top(x, z);
            if (t == Sky.NONE || plan.get(x, t + 1, z) != null) continue;
            if (Math.abs(k) == 2) {
                plan.set(x, t + 1, z, BlockSpec.of("POLISHED_TUFF_WALL"));
                plan.set(x, t + 2, z, BlockSpec.of("CANDLE", "candles=3,lit=true,waterlogged=false"));
            } else {
                plan.set(x, t + 1, z, BlockSpec.of("POLISHED_TUFF_SLAB", "type=bottom,waterlogged=false"));
                if (k == 0) plan.set(x, t + 2, z, BlockSpec.of("CANDLE", "candles=4,lit=true,waterlogged=false"));
            }
        }
        for (int sd = -1; sd <= 1; sd += 2) {
            int x = (int) Math.floor(cx + 0.5 + nx * 9 + ux * sd * 6), z = (int) Math.floor(cz + 0.5 + nz * 9 + uz * sd * 6);
            int t = sky.top(x, z);
            if (t != Sky.NONE && plan.get(x, t + 1, z) == null) {
                Camp.bannerPole(plan, x, t, z, 6, sd < 0 ? BelfryKit.KNIGHT : BelfryKit.KNIGHT2, Props.bannerRotation(nx, nz), BelfryKit.WOOD);
            }
        }
    }

    private static void islandDressing(BlockPlan plan, Ground g, Sky sky, Sky.Isle is, long salt) {
        double[][] trees = {{-22, 12}, {20, 18}, {18, -20}, {-14, -22}};
        for (int i = 0; i < trees.length; i++) {
            int x = (int) Math.floor(is.x() + trees[i][0]), z = (int) Math.floor(is.z() + trees[i][1]);
            if (!LastLanding.clear(plan, g, sky, x, z, 2)) continue;
            BelfryKit.windTree(plan, x, sky.top(x, z), z, 4 + (int) (Rand.u(salt, i) * 3), 20 + Rand.u(salt + 1, i) * 40, salt + 2 + i);
        }
        LastLanding.mossRim(plan, sky, is, salt + 10);
    }

    // ------------------------------------------------------------------ bellmetal reef

    /**
     * The bellmetal reef: bronze shards standing out of the ground in clusters like coral round rock outcrops veined
     * with copper and gold, the salvagers' camp (crane, cart, tent, fire) by the bridge from the crown shard, a walk
     * across to the stone bridge for the forward watch.
     */
    private static void reef(BlockPlan plan, Ground g, Sky sky, Links.Built in, Links.Built out, long salt) {
        Sky.Isle is = sky.isle("bellmetal_reef");
        double[] a = in.spans().get(in.spans().size() - 1).b, b = out.spans().get(0).a;
        LastLanding.path(plan, g, sky, new double[]{a[0], a[2], is.x() + 4, is.z() - 2, b[0], b[2]}, 2.5, salt);
        // outcrops: boulders veined with ore, bronze blades round them
        Sculpture rock = new Sculpture();
        Sculpture bronze = new Sculpture();
        Skin bronzeSkin = null;
        Set<String> bparts = new HashSet<>();
        double[][] spots = {{-18, -10, 5}, {14, -18, 4}, {-8, 20, 6}, {22, 10, 4.5}, {-26, 8, 3.5}, {6, 4, 3}};
        int n = 0;
        for (int i = 0; i < spots.length; i++) {
            double x = is.x() + spots[i][0], z = is.z() + spots[i][1], r = spots[i][2];
            int t = sky.top((int) Math.floor(x), (int) Math.floor(z));
            if (t == Sky.NONE || nearDeck(in, out, x, z, r + 3)) continue;
            Rocks.add(rock, "rock", x, t + r * 0.25, z, r, r * 0.8, r * 0.9, salt + 10 + i, 1.5);
            int blades = 3 + (int) (Rand.u(salt + 20, i) * 3);
            for (int k = 0; k < blades; k++) {
                double ang = Rand.u(salt + 21, i, k) * Math.PI * 2;
                double d = r * (0.7 + Rand.u(salt + 22, i, k) * 0.5);
                double px = x + Math.cos(ang) * d, pz = z + Math.sin(ang) * d;
                int pt = sky.top((int) Math.floor(px), (int) Math.floor(pz));
                if (pt == Sky.NONE) continue;
                double rr = 1.6 + Rand.u(salt + 23, i, k) * 1.6;
                String part = "blade" + (n++);
                BelfryKit.Bell bl = new BelfryKit.Bell(part, px, pt - 0.5, pz, Math.toDegrees(ang) + 180, 8 + Rand.u(salt + 24, i, k) * 25,
                        rr, rr * 2.4, 0.8, 40 + Rand.u(salt + 25, i, k) * 40, 0.0, 0.85, salt + 26 + n);
                bl.addTo(bronze);
                bronzeSkin = bl.skin(bronzeSkin);
                bparts.add(part);
            }
        }
        Skin rockSkin = c -> {
            double vein = Rand.patch(salt + 30, c.x * 0.9, c.y * 1.6, c.z * 0.9, 1.8);
            if (Math.abs(vein) < 0.06) return Mat.of(c.ny > 0 ? "RAW_COPPER_BLOCK" : "WAXED_WEATHERED_COPPER", null, null, null);
            if (Math.abs(vein - 0.45) < 0.03) return Mat.of("RAW_GOLD_BLOCK", null, null, null);
            if (c.ny > 0.55 && Rand.patch(salt + 31, c.x, c.z, 2.5) > 0.2) return Mat.of("MOSS_BLOCK", null, null, null);
            double l = Skin.light(c, Rand.patch(salt + 32, c.x, c.y, c.z, 3.0));
            return Skin.ramp(new Mat[]{Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE"), Mat.of("TUFF"), Mat.of("TUFF"), Mat.of("CALCITE")}, l);
        };
        if (!rock.pieces().isEmpty()) Voxelizer.voxelize(rock, rockSkin, plan, new Voxelizer.Options(2.0, Set.of(), -64));
        if (bronzeSkin != null) Voxelizer.voxelize(bronze, bronzeSkin, plan, new Voxelizer.Options(1.1, bparts, -64));

        // salvagers' camp near the incoming bridge foot
        double dx = is.x() - a[0], dz = is.z() - a[2], l = Math.max(1, Math.hypot(dx, dz));
        int kx = (int) Math.floor(a[0] + dx / l * 10 - dz / l * 7), kz = (int) Math.floor(a[2] + dz / l * 10 + dx / l * 7);
        if (LastLanding.clear(plan, g, sky, kx, kz, 3)) {
            int kt = sky.top(kx, kz);
            crane(plan, sky, kx, kt, kz, Dir.of(dx, dz), salt + 40);
        }
        int tx = (int) Math.floor(a[0] + dx / l * 14 + dz / l * 8), tz = (int) Math.floor(a[2] + dz / l * 14 - dx / l * 8);
        if (LastLanding.clear(plan, g, sky, tx, tz, 3)) {
            Camp.ridgeTent(plan, tx, sky.top(tx, tz), tz, Dir.of(dx, dz).cw(1), 5, 2, Camp.CANVAS_GREY, BelfryKit.WOOD, salt + 41);
        }
        int fx = (int) Math.floor(a[0] + dx / l * 18), fz = (int) Math.floor(a[2] + dz / l * 18);
        if (LastLanding.clear(plan, g, sky, fx, fz, 2)) Camp.firePit(plan, fx, sky.top(fx, fz), fz, Dir.NORTH, BelfryKit.WOOD, salt + 42);
        int cx2 = (int) Math.floor(a[0] + dx / l * 20 - dz / l * 5), cz2 = (int) Math.floor(a[2] + dz / l * 20 + dx / l * 5);
        if (LastLanding.clear(plan, g, sky, cx2, cz2, 2)) {
            int ct = sky.top(cx2, cz2);
            Props.cart(plan, cx2, ct + 1, cz2, Dir.of(dx, dz), false);
            plan.setIfAbsent(cx2, ct + 2, cz2, BlockSpec.of("RAW_COPPER_BLOCK"));
        }
        double[][] trees = {{30, -16}, {-30, -18}, {-14, 32}};
        for (int i = 0; i < trees.length; i++) {
            int x = (int) Math.floor(is.x() + trees[i][0]), z = (int) Math.floor(is.z() + trees[i][1]);
            if (LastLanding.clear(plan, g, sky, x, z, 2)) BelfryKit.windTree(plan, x, sky.top(x, z), z, 5, 30 + i * 20, salt + 50 + i);
        }
        LastLanding.mossRim(plan, sky, is, salt + 60);
    }

    private static boolean nearDeck(Links.Built in, Links.Built out, double x, double z, double r) {
        for (Links.Built b : List.of(in, out)) {
            for (var sp : b.spans()) {
                for (double[] e : new double[][]{sp.a, sp.b}) if (Math.hypot(e[0] - x, e[2] - z) < r + 4) return true;
            }
        }
        return false;
    }

    /**
     * A salvagers' timber crane: an A-frame of stripped logs 9 high, a jib reaching out along {@code reach} with a chain
     * and a bronze piece on the hook, a windlass at the foot, crates.
     */
    private static void crane(BlockPlan plan, Sky sky, int x, int y, int z, Dir reach, long salt) {
        Dir side = reach.cw(1);
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int k = 0; k <= 8; k++) {
                int lean = k >= 6 ? (sd < 0 ? 1 : 1) : 0;
                int bx = x + side.dx * sd * (k < 4 ? 2 : 1), bz = z + side.dz * sd * (k < 4 ? 2 : 1);
                plan.set(bx, y + 1 + k, bz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
                if (lean > 0 && k == 8) plan.set(bx, y + 1 + k, bz, BlockSpec.of("SPRUCE_PLANKS"));
            }
        }
        for (int s = -1; s <= 1; s++) plan.set(x + side.dx * s, y + 10, z + side.dz * s, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=" + (side.dx != 0 ? "x" : "z")));
        // jib
        for (int k = 1; k <= 6; k++) {
            plan.set(x + reach.dx * k, y + 10 - (k > 4 ? 1 : 0), z + reach.dz * k, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=" + (reach.dx != 0 ? "x" : "z")));
        }
        int hx = x + reach.dx * 6, hz = z + reach.dz * 6;
        for (int k = 1; k <= 4; k++) plan.set(hx, y + 9 - k, hz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(hx, y + 4, hz, BlockSpec.of("WAXED_OXIDIZED_COPPER"));
        plan.set(hx, y + 3, hz, BlockSpec.of("WAXED_WEATHERED_COPPER"));
        plan.set(hx + side.dx, y + 4, hz + side.dz, BlockSpec.of("GOLD_BLOCK"));
        // windlass and crates
        plan.set(x - reach.dx, y + 1, z - reach.dz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (side.dx != 0 ? "x" : "z")));
        plan.set(x - reach.dx + side.dx, y + 1, z - reach.dz + side.dz, BlockSpec.of("SPRUCE_FENCE"));
        Props.stack(plan, x - reach.dx * 2 + side.dx * 3, y + 1, z - reach.dz * 2 + side.dz * 3, side, salt);
    }
}
