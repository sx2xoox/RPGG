package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.kit.Scaffold;
import gg.resona.zone.build.kit.Trails;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 종추 (The Clapper), the Hollow Deep's boss ground (docs/WORLD.md §3.7): in the middle of the crater floor the clapper
 * of the Primordial Bell stands upside down where it fell — its bob buried in an impact crater, the shank and eye
 * rising 34 blocks, verdigris bronze (waxed oxidised → weathered copper) split by cracks that glow violet (crying
 * obsidian: the discord is inside it). From the eye a chain of iron links nine blocks long climbs at ~27° from the
 * vertical to the underside of the first sky island (clapper_landing), 160 blocks up — the sight that tells every
 * player where the way to the Belfry is. Round it: the arena floor (r 40) flattened by the fall, a heaved rim, radial
 * fractures, bell shards half buried at the edge, a few soul lamps. Plus the floor trail from the deep_descent
 * waystone round the north-west shore of the abyss pool (a fishing jetty on the way) to the arena.
 */
public final class TheClapper implements SitePlanner {

    public static final String SITE = "the_clapper";
    public static final int VERSION = 1;
    static final int R = 40;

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
        return 40;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xC1A9;
        int cx = ctx.cx(), cz = ctx.cz();
        int G = ctx.y > -64 && ctx.y != 0 ? ctx.y : g.top(cx, cz);
        double ox = cx + 0.5, oz = cz + 0.5;

        // chain attach under the island: toward the island, 27° from vertical
        double[] attach = attach(g, ox, oz, G);
        double ax = attach[0] - ox, az = attach[2] - oz;
        double hl = Math.hypot(ax, az);
        double dirX = ax / hl, dirZ = az / hl;

        floor(plan, g, cx, cz, G, salt);
        double[] eye = clapper(plan, ox, oz, G, dirX, dirZ, salt + 10);
        chain(plan, eye, attach, salt + 20);
        shards(plan, g, ox, oz, G, salt + 30);
        lamps(plan, g, ox, oz, G, dirX, dirZ);
        trail(plan, g, ctx, ox, oz, salt + 40);

        // anchors: entry on the trail side (north-west), boss between it and the clapper, a view from the rim
        double ex, ez;
        double tx = (ctx.waystone("deep_descent") != null ? ctx.waystone("deep_descent")[0] : -30) - ox;
        double tz = (ctx.waystone("deep_descent") != null ? ctx.waystone("deep_descent")[1] : -1070) - oz;
        double tl = Math.hypot(tx, tz);
        ex = tx / tl;
        ez = tz / tl;
        plan.anchor(new BlockPlan.Anchor("entry", ox + ex * (R - 4), G + 1, oz + ez * (R - 4), yaw(-ex, -ez), 0));
        plan.anchor(new BlockPlan.Anchor("boss", ox + ex * 23, G + 1, oz + ez * 23, yaw(ex, ez), 0));
        plan.anchor(new BlockPlan.Anchor("view", ox + ex * (R + 14), G + 3, oz + ez * (R + 14), yaw(-ex, -ez), -28));
        return plan;
    }

    static float yaw(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /**
     * Point on the clapper_landing underside the chain hangs from: along the bearing to the island, where the
     * underside is reached by a line 27° from the vertical from the clapper eye ({x, y, z}).
     */
    static double[] attach(Ground g, double ox, double oz, int G) {
        TerrainModel m = g.model();
        TerrainModel.Column c = new TerrainModel.Column();
        double ix = 215, iz = -1250;   // clapper_landing centre (layout)
        double dx = ix - ox, dz = iz - oz, l = Math.hypot(dx, dz);
        dx /= l;
        dz /= l;
        double eyeY = G + 34;
        double tan = Math.tan(Math.toRadians(27));
        double best = l * 0.8;
        double by = eyeY + best / tan;
        for (double h = 40; h < l + 10; h += 1) {
            m.sample(ox + dx * h, oz + dz * h, c);
            if (Double.isNaN(c.skyBottom)) continue;
            double under = Math.floor(c.skyBottom);
            double lineY = eyeY + h / tan;
            if (lineY >= under - 1) {
                best = h;
                by = under;
                break;
            }
        }
        return new double[]{ox + dx * best, by, oz + dz * best};
    }

    // ------------------------------------------------------------------ floor

    /**
     * Arena floor r 40 at G: open ground cleared to G+44, deepslate with tuff and gravel mottling, a shallow bowl
     * round the bob, a heaved rim of tilted slabs (r 12–17, one-block steps), radial fractures of cracked tiles with
     * violet glints running out from the rim.
     */
    private void floor(BlockPlan plan, Ground g, int cx, int cz, int G, long salt) {
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, R + 2, G + 1, G + 44, 6));
        int nRad = 9;
        double[] rayA = new double[nRad];
        for (int i = 0; i < nRad; i++) rayA[i] = i * Math.PI * 2 / nRad + (Rand.u(salt + 1, i) - 0.5) * 0.5;
        for (int dx = -R - 1; dx <= R + 1; dx++) {
            for (int dz = -R - 1; dz <= R + 1; dz++) {
                int x = cx + dx, z = cz + dz;
                double r = Math.hypot(dx + 0.0, dz + 0.0);
                double wob = 1.8 * Rand.patch(salt, x, 0, z, 6);
                if (r > R + wob) continue;
                int gy = g.top(x, z);
                // bowl and rim height relative to G
                int h = 0;
                if (r < 10.5) h = -1 - (r < 7 ? 1 : 0);
                else if (r < 17 + wob * 0.6) {
                    double t = (r - 10.5) / 6.5;
                    h = (int) Math.round(2.2 * Math.sin(Math.PI * Math.min(1, t)) + 0.6 * Rand.patch(salt + 2, x, 0, z, 2));
                }
                int top = G + h;
                for (int y = Math.min(gy, top) - 2; y <= top; y++) {
                    plan.set(x, y, z, BlockSpec.of(y == top ? surface(salt, x, z, r, Math.atan2(dz, dx), rayA, h) : DeepKit.rubble(salt, x, y, z)));
                }
                for (int y = top + 1; y <= Math.max(gy, top) + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                // heaved slabs on the rim: half steps make it walkable and read as tilted plates
                if (r > 11 && r < 17 && Rand.patch(salt + 3, x, 0, z, 1.4) > 0.25) {
                    Dir out = Dir.of(dx, dz);
                    plan.set(x, top + 1, z, Rand.u(salt + 4, x, z) > 0.5 ? Mat.of("COBBLED_DEEPSLATE").slab(false)
                            : Mat.of("DEEPSLATE_TILES").stairs(out.opposite(), false));
                }
            }
        }
    }

    /** Floor surface at a cell {@code r} from the centre at angle {@code a} (radians); {@code h} = bowl/rim offset. */
    private static String surface(long salt, int x, int z, double r, double a, double[] rayA, int h) {
        // radial fractures: angular distance to the nearest ray, narrowing outward
        if (r > 9 && r < R - 3) {
            for (double ra : rayA) {
                double d = Math.IEEEremainder(a - ra, Math.PI * 2) * r;
                double wig = 0.9 * Rand.patch(salt + 5, x, 0, z, 2.5);
                double w = 1.3 - r / (R * 1.1);
                if (Math.abs(d + wig) < w) {
                    double u = Rand.u(salt + 6, x, z);
                    return u > 0.9 ? "CRYING_OBSIDIAN" : u > 0.55 ? "CRACKED_DEEPSLATE_TILES" : u > 0.25 ? "COBBLED_DEEPSLATE" : "TUFF";
                }
            }
        }
        double p = Rand.patch(salt + 7, x, 0, z, 7.0) + 0.25 * Rand.patch(salt + 8, x, 0, z, 1.6);
        if (r < 10.5) return p > 0.2 ? "CRACKED_DEEPSLATE_TILES" : p > -0.3 ? "COBBLED_DEEPSLATE" : "SMOOTH_BASALT";
        if (h > 0) return p > 0.1 ? "DEEPSLATE_TILES" : p > -0.4 ? "CRACKED_DEEPSLATE_TILES" : "COBBLED_DEEPSLATE";
        // the fall scoured the floor bare: deepslate, darker toward the bowl, tuff and gravel drifts toward the edge
        double edge = (r - 17) / (R - 17);
        return p + 0.5 * edge > 0.75 ? "TUFF" : p > -0.15 ? "DEEPSLATE" : p > -0.6 ? "COBBLED_DEEPSLATE" : "GRAVEL";
    }

    // ------------------------------------------------------------------ the clapper

    /**
     * The clapper sculpted: bob (pear) buried to its shoulder in the bowl, collar, tapering shank leaning a little
     * toward the chain, upper collar, and the eye (a torus across the chain's plane). Returns the top of the eye.
     */
    private double[] clapper(BlockPlan plan, double ox, double oz, int G, double dirX, double dirZ, long salt) {
        double lean = Math.toRadians(6);
        double ux = dirX * Math.sin(lean), uy = Math.cos(lean), uz = dirZ * Math.sin(lean);
        double bx = ox, by = G + 0.5, bz = oz;          // bob centre
        Sculpture s = new Sculpture();
        double[] p6 = at(bx, by, bz, ux, uy, uz, 6), p28 = at(bx, by, bz, ux, uy, uz, 28), p31 = at(bx, by, bz, ux, uy, uz, 31.2);
        Sdf bob = Forms.ellipsoid(new double[]{bx, by, bz}, new double[]{ux, uy, uz}, 8.2, new double[]{1, 0, 0}, 7.6, 7.6);
        Sdf shank = Sdfs.cone(p6[0], p6[1], p6[2], p28[0], p28[1], p28[2], 3.7, 2.5);
        s.add("bronze", Sdfs.smooth(2.5, bob, shank), new double[]{bx - 10, G - 9, bz - 10, bx + 10, G + 31, bz + 10}, 0);
        for (double[] col : new double[][]{{8.5, 4.6, 1.1}, {25.5, 3.4, 0.9}, {27.3, 3.0, 0.7}}) {
            double[] pc = at(bx, by, bz, ux, uy, uz, col[0]);
            s.add("collar", Forms.torus(pc, new double[]{ux, uy, uz}, col[1], col[2]),
                    new double[]{pc[0] - 7, pc[1] - 3, pc[2] - 7, pc[0] + 7, pc[1] + 3, pc[2] + 7}, 0.6);
        }
        // the eye: its axis across the chain direction (horizontal, perpendicular to dir)
        double[] eyeAxis = {-dirZ, 0, dirX};
        s.add("eye", Forms.torus(p31, eyeAxis, 2.9, 1.25), new double[]{p31[0] - 6, p31[1] - 6, p31[2] - 6, p31[0] + 6, p31[1] + 6, p31[2] + 6}, 0.8);
        Mat[] patina = {Mat.of("WAXED_OXIDIZED_COPPER"), Mat.of("WAXED_OXIDIZED_COPPER"), Mat.of("WAXED_WEATHERED_COPPER"),
                Mat.of("WAXED_WEATHERED_COPPER"), Mat.of("WAXED_EXPOSED_COPPER")};
        Skin skin = c -> {
            // cracks: thin lines of a 3D noise's zero set glowing violet
            double crack = Math.abs(Rand.patch(salt + 1, c.x, c.y, c.z, 3.4)) + 0.04 * Rand.patch(salt + 2, c.x, c.y, c.z, 1.0);
            if (c.part.equals("bronze") && crack < 0.05 && c.y > G - 1) {
                return Mat.of(Rand.u(salt + 3, c.x * 7 + c.y, c.z) > 0.82 ? "AMETHYST_BLOCK" : "CRYING_OBSIDIAN", null, null, null);
            }
            if (c.part.equals("collar")) return Mat.of(c.ny > 0.3 ? "WAXED_WEATHERED_CUT_COPPER" : "WAXED_OXIDIZED_CUT_COPPER");
            // verdigris runs down: greener low and in creases, the bronze shows where it is worn high and facing up
            double wear = (c.y - G) / 36.0 + 0.25 * c.ny - 0.6 * c.enclosure + 0.22 * Rand.patch(salt + 4, c.x, c.y, c.z, 2.2);
            return Skin.ramp(patina, wear);
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of("eye", "collar"), G - 8));
        // the clapper glows from inside its cracks: a hidden light core in the shank
        double[] core = at(bx, by, bz, ux, uy, uz, 16);
        plan.set((int) Math.floor(core[0]), (int) Math.floor(core[1]), (int) Math.floor(core[2]), BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
        return new double[]{p31[0], p31[1] + 2.9, p31[2]};
    }

    private static double[] at(double x, double y, double z, double ux, double uy, double uz, double t) {
        return new double[]{x + ux * t, y + uy * t, z + uz * t};
    }

    // ------------------------------------------------------------------ the chain

    /**
     * Iron links nine long from the eye to the island underside, each a stadium ring (two half-circles r 2.2 joined
     * by straight sides), alternate links turned 90°: iron blocks with raw-iron rust on their undersides. An iron
     * staple plate set into the rock under the island holds the top link.
     */
    private void chain(BlockPlan plan, double[] eye, double[] top, long salt) {
        double dx = top[0] - eye[0], dy = top[1] - eye[1], dz = top[2] - eye[2];
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double[] A = {dx / len, dy / len, dz / len};
        double[] N0 = Forms.unit(-A[2], 0, A[0]);                     // horizontal, across the chain
        double[] N1 = Forms.unit(A[1] * N0[2] - A[2] * N0[1], A[2] * N0[0] - A[0] * N0[2], A[0] * N0[1] - A[1] * N0[0]);
        double pitch = 6.9;
        int n = (int) Math.floor((len - 2) / pitch);
        Sculpture s = new Sculpture();
        for (int k = 0; k < n; k++) {
            double t = 1.0 + 4.5 + k * pitch - 2.2;
            double[] c = {eye[0] + A[0] * t, eye[1] + A[1] * t, eye[2] + A[2] * t};
            double[] N = k % 2 == 0 ? N0 : N1;
            double[] B = Forms.unit(N[1] * A[2] - N[2] * A[1], N[2] * A[0] - N[0] * A[2], N[0] * A[1] - N[1] * A[0]);
            Sdf link = linkSdf(c, A, B, N, 2.3, 2.2, 0.9);
            s.add("link" + (k % 2), link, new double[]{c[0] - 6.5, c[1] - 6.5, c[2] - 6.5, c[0] + 6.5, c[1] + 6.5, c[2] + 6.5}, 0);
        }
        Skin skin = c -> {
            double rust = -c.ny + 0.5 * Rand.patch(salt, c.x, c.y, c.z, 1.6);
            return Mat.of(rust > 0.55 ? "RAW_IRON_BLOCK" : "IRON_BLOCK", null, null, null);
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.4, Set.of("link0", "link1"), (int) eye[1] - 4));
        // the staple plate under the island
        int px = (int) Math.floor(top[0]), py = (int) Math.floor(top[1]), pz = (int) Math.floor(top[2]);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) + Math.abs(z) > 3) continue;
                for (int y = 0; y <= 2; y++) plan.set(px + x, py + y, pz + z, BlockSpec.of(y == 0 ? "IRON_BLOCK" : "POLISHED_BLACKSTONE_BRICKS"));
            }
        }
        for (int y = 1; y <= 3; y++) plan.set(px, py - y, pz, BlockSpec.of("IRON_BLOCK"));
    }

    /** Stadium ring: centre c, long axis A, in-plane B, plane normal N, half straight length h, ring radius r, bar t. */
    static Sdf linkSdf(double[] c, double[] A, double[] B, double[] N, double h, double r, double t) {
        return (x, y, z) -> {
            double px = x - c[0], py = y - c[1], pz = z - c[2];
            double a = px * A[0] + py * A[1] + pz * A[2];
            double b = px * B[0] + py * B[1] + pz * B[2];
            double nn = px * N[0] + py * N[1] + pz * N[2];
            double qa = Math.max(Math.abs(a) - h, 0);
            double ring = Math.hypot(qa, b) - r;
            return Math.hypot(ring, nn) - t;
        };
    }

    // ------------------------------------------------------------------ edge dressing

    /**
     * Shards of the bell half buried round the arena edge (r 34–39): curved plates of the same verdigris bronze (arcs
     * of a thick torus), each tipped at its own angle; a few rocks thrown out by the fall.
     */
    private void shards(BlockPlan plan, Ground g, double ox, double oz, int G, long salt) {
        Sculpture s = new Sculpture();
        int n = 6;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + 0.4 + Rand.u(salt, i) * 0.5;
            double r = 35 + Rand.u(salt + 1, i) * 3;
            double x = ox + Math.cos(a) * r, z = oz + Math.sin(a) * r;
            double R0 = 6 + Rand.u(salt + 2, i) * 3;
            double[] axis = Forms.unit(Math.cos(a + 1.2), 0.4 + Rand.u(salt + 3, i) * 0.6, Math.sin(a + 1.2));
            double[] c = {x - axis[0] * 0, G - R0 * 0.55, z};
            Sdf ring = Forms.torus(c, axis, R0, 1.1);
            // keep an arc: intersect with a box round the visible top
            Sdf arc = Sdfs.intersect(ring, Sdfs.box(x, G + 2, z, 4.5, 4, 4.5, 0));
            s.add("plate", arc, new double[]{x - 6, G - 2, z - 6, x + 6, G + 8, z + 6}, 0);
            Rocks.add(s, "rock", ox + Math.cos(a + 0.5) * (r - 3), G + 0.5, oz + Math.sin(a + 0.5) * (r - 3), 1.6, 1.1, 1.4, salt + 10 + i, 0);
        }
        Mat[] patina = {Mat.of("WAXED_OXIDIZED_COPPER"), Mat.of("WAXED_WEATHERED_COPPER"), Mat.of("WAXED_OXIDIZED_CUT_COPPER")};
        Mat[] rock = {Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE"), Mat.of("TUFF"), Mat.of("POLISHED_DEEPSLATE")};
        Skin skin = c -> c.part.equals("plate") ? Skin.ramp(patina, Skin.light(c, Rand.patch(salt + 20, c.x, c.y, c.z, 2)))
                : Skin.ramp(rock, Skin.light(c, Rand.patch(salt + 21, c.x, c.y, c.z, 2)));
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.4, Set.of("plate"), G + 1));
    }

    /** Soul lamps on rough deepslate posts round the rim (outside the fighting floor), one beside the entry. */
    private void lamps(BlockPlan plan, Ground g, double ox, double oz, int G, double dirX, double dirZ) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + Math.PI / 8;
            int x = (int) Math.floor(ox + Math.cos(a) * (R + 2.5)), z = (int) Math.floor(oz + Math.sin(a) * (R + 2.5));
            int y = g.top(x, z);
            if (Math.abs(y - G) > 4) continue;
            DeepKit.lampPost(plan, x, Math.max(y, G), z, 3);
        }
    }

    // ------------------------------------------------------------------ floor trail

    /**
     * The trail from the floor waystone to the arena round the north-west shore of the pool, with a fishing jetty on
     * the north shore.
     */
    private void trail(BlockPlan plan, Ground g, SiteContext ctx, double ox, double oz, long salt) {
        int[] ws = ctx.waystone("deep_descent");
        double wx = ws == null ? -30 : ws[0] + 0.5, wz = ws == null ? -1070 : ws[1] + 0.5;
        double[] p1 = {2, -1104};
        double[] s0 = PriestsStair.toward(wx, wz, p1[0], p1[1], 11);
        double[] end = PriestsStair.toward(ox, oz, 98, -1166, R + 1);
        double[] pts = {s0[0], s0[1], p1[0], p1[1], 20, -1144, 58, -1158, 96, -1166, end[0], end[1]};
        Trails.Graded t = Trails.lay(plan, g, pts, 3, 0.5, DeepKit.FLOOR_TRAIL, "COBBLED_DEEPSLATE", salt);
        int k = 0;
        for (int[] m : Trails.marks(t, 18, 9)) {
            Dir side = (k++ % 2 == 0) ? Dir.NORTH : Dir.SOUTH;
            int lx = m[0] + side.dx * 3, lz = m[1] + side.dz * 3;
            if (t.contains(lx, lz) || g.wet(lx, lz)) continue;
            DeepKit.lampPost(plan, lx, g.top(lx, lz), lz, 2);
        }
        jetty(plan, g, 56, -1150, salt + 1);
    }

    /** A short plank jetty out into the pool from its north shore: piles, a rail on one side, a stool and a lamp. */
    private void jetty(BlockPlan plan, Ground g, int x, int zStart, long salt) {
        int z = zStart;
        while (z < zStart + 30 && !g.wet(x, z)) z++;
        if (!g.wet(x, z)) return;
        int deck = g.water(x, z) + 1;
        int z0 = z - 2, z1 = z + 9;
        for (int zz = z0; zz <= z1; zz++) {
            for (int xx = x - 1; xx <= x + 1; xx++) {
                plan.set(xx, deck, zz, Scaffold.plank(DeepKit.PINE, salt, xx, deck, zz));
                for (int y = deck + 1; y <= deck + 3; y++) plan.setIfAbsent(xx, y, zz, BlockSpec.AIR);
            }
            if ((zz - z0) % 3 == 0) {
                for (int xx : new int[]{x - 1, x + 1}) {
                    for (int y = g.top(xx, zz); y < deck; y++) plan.set(xx, y, zz, BlockSpec.of("SPRUCE_LOG", "axis=y"));
                }
            }
            if (zz > z) plan.set(x + 1, deck + 1, zz, BlockSpec.of("SPRUCE_FENCE"));
        }
        plan.set(x - 1, deck + 1, z1, BlockSpec.of("SPRUCE_STAIRS", "facing=north,half=bottom,shape=straight"));
        plan.set(x + 1, deck + 1, z1, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(x + 1, deck + 2, z1 - 4, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x + 1, deck + 3, z1 - 4, BlockSpec.of(DeepKit.SOUL_LANTERN));
        plan.anchor(new BlockPlan.Anchor("jetty", x + 0.5, deck + 1, z1 - 1.5, 0, 10));
    }
}
