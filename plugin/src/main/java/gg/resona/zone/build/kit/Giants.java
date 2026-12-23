package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The great shapes of the open country (docs/WORLD.md §2.8): landforms and wrecks 25–50 blocks tall that carry across
 * the view distance, so there is always one on the horizon to walk toward. Each region draws from its own set (elder
 * trees, rock arches, tors, shards of the First Bell, viaducts, half-buried cogs, glass and ice spires, the ribs of
 * old beasts, basalt organs, great mushrooms). Between them lie woods and sweeps of flowers. All of it keeps off layout
 * sites, roads, rivers, waystones and hidden places, and holds nothing that ticks.
 */
public final class Giants {
    private Giants() {
    }

    enum Kind {TREE, IRON_TREE, SPRUCE, DEAD_TREE, ARCH, TOR, SHARD, VIADUCT, GEAR, SPIRES, RIBS, ORGAN, MUSHROOMS}

    /** {@code rock} dark → light, {@code top} what gathers on level rock (null = bare), {@code hues} spire colours. */
    record Set0(String region, Kind[] kinds, Mat[] rock, Mat top, String[] brick, String[][] hues) {
    }

    private static Mat[] mats(String... n) {
        Mat[] m = new Mat[n.length];
        for (int i = 0; i < n.length; i++) m[i] = Mat.of(n[i]);
        return m;
    }

    private static Mat full(String n) {
        return Mat.of(n, null, null, null);
    }

    private static final Set0[] SETS = {
            new Set0("whispering_fields", new Kind[]{Kind.TREE, Kind.SHARD, Kind.ARCH, Kind.VIADUCT, Kind.TOR},
                    mats("TUFF", "STONE", "ANDESITE", "ANDESITE"), full("MOSS_BLOCK"),
                    new String[]{"MOSSY_COBBLESTONE", "MOSSY_STONE_BRICKS", "STONE_BRICKS", "STONE_BRICKS"}, null),
            new Set0("rustwood", new Kind[]{Kind.IRON_TREE, Kind.GEAR, Kind.TOR, Kind.VIADUCT, Kind.SHARD},
                    mats("BROWN_TERRACOTTA", "TERRACOTTA", "GRANITE", "GRANITE"), full("PODZOL"),
                    new String[]{"GRANITE", "BRICKS", "BRICKS", "POLISHED_GRANITE"}, null),
            new Set0("glass_dunes", new Kind[]{Kind.ARCH, Kind.RIBS, Kind.SPIRES, Kind.TOR, Kind.VIADUCT, Kind.SHARD},
                    mats("RED_SANDSTONE", "SMOOTH_RED_SANDSTONE", "SANDSTONE", "SMOOTH_SANDSTONE"), null,
                    new String[]{"SANDSTONE", "CUT_SANDSTONE", "SMOOTH_SANDSTONE", "SMOOTH_SANDSTONE"},
                    new String[][]{{"CYAN_STAINED_GLASS", "LIGHT_BLUE_STAINED_GLASS", "WHITE_STAINED_GLASS"},
                            {"BLUE_STAINED_GLASS", "LIGHT_BLUE_STAINED_GLASS", "WHITE_STAINED_GLASS"},
                            {"MAGENTA_STAINED_GLASS", "PINK_STAINED_GLASS", "WHITE_STAINED_GLASS"}}),
            new Set0("hushed_tundra", new Kind[]{Kind.SPIRES, Kind.SPRUCE, Kind.ARCH, Kind.RIBS, Kind.TOR, Kind.SHARD},
                    mats("COBBLED_DEEPSLATE", "TUFF", "STONE", "ANDESITE"), full("SNOW_BLOCK"),
                    new String[]{"COBBLED_DEEPSLATE", "TUFF_BRICKS", "STONE_BRICKS", "STONE_BRICKS"},
                    new String[][]{{"BLUE_ICE", "PACKED_ICE", "PACKED_ICE"}, {"BLUE_ICE", "BLUE_ICE", "PACKED_ICE"}}),
            new Set0("ashen_mire", new Kind[]{Kind.DEAD_TREE, Kind.ORGAN, Kind.MUSHROOMS, Kind.SHARD, Kind.RIBS},
                    mats("DEEPSLATE", "COBBLED_DEEPSLATE", "TUFF", "TUFF"), full("MOSS_BLOCK"),
                    new String[]{"COBBLED_DEEPSLATE", "TUFF", "DEEPSLATE_BRICKS", "TUFF_BRICKS"}, null),
            new Set0("hollow_deep", new Kind[]{Kind.SPIRES, Kind.MUSHROOMS, Kind.ORGAN, Kind.SHARD},
                    mats("DEEPSLATE", "COBBLED_DEEPSLATE", "TUFF", "TUFF"), null,
                    new String[]{"COBBLED_DEEPSLATE", "TUFF", "DEEPSLATE_BRICKS", "TUFF_BRICKS"},
                    new String[][]{{"AMETHYST_BLOCK", "PURPLE_STAINED_GLASS", "MAGENTA_STAINED_GLASS"},
                            {"AMETHYST_BLOCK", "BLUE_STAINED_GLASS", "LIGHT_BLUE_STAINED_GLASS"}}),
    };

    /** Radius of a giant's footprint; viaducts run longer and are checked along their length. */
    static final int R = 20;
    private static final int CELL = 215;
    /** Radius of a wood or a flower sweep. */
    static final int PATCH = 22;

    /**
     * Adds a region's giants and patches. Returns {x, z, kind, keep-off radius} for each, so smaller scenery stays out
     * from under them.
     */
    public static List<int[]> build(BlockPlan plan, SiteContext ctx, String region, Waysides.Style st, long salt) {
        Set0 set = null;
        for (Set0 s : SETS) if (s.region().equals(region)) set = s;
        if (set == null) throw new IllegalArgumentException("no giants for " + region);
        TerrainModel m = ctx.model;
        Ground g = ctx.ground;
        TerrainModel.Column col = new TerrainModel.Column();
        List<int[]> done = new ArrayList<>();
        int n = 0;
        int cell = region.equals("hollow_deep") ? 150 : CELL;
        for (int gx = -1720; gx <= 1980; gx += cell) {
            for (int gz = -2480; gz <= 400; gz += cell) {
                for (int k = 0; k < 14; k++) {
                    int x = gx + (int) (Rand.u(salt + k, gx, gz) * cell), z = gz + (int) (Rand.u(salt + 40 + k, gx, gz) * cell);
                    m.sample(x, z, col);
                    if (!region.equals(m.regionId(col.region)) || col.sea || col.border < 26) continue;
                    Kind kind = set.kinds()[n % set.kinds().length];
                    double yaw = Rand.u(salt + 80, gx, gz) * Math.PI;
                    if (!clear(ctx, g, x, z, R, done, 110, kind == Kind.TOR || kind == Kind.ARCH ? 16 : 11)) continue;
                    if (kind == Kind.VIADUCT && !line(ctx, g, x, z, yaw)) continue;
                    long s = salt + 1000 + n * 97L;
                    int[] yr = g.range(x, z, R, 4);
                    if (kind == Kind.VIADUCT) {
                        for (int q = -36; q <= 36; q += 12) sweep(plan, g, x + Math.cos(yaw) * q, z + Math.sin(yaw) * q, 9);
                    } else plan.sweep(BlockPlan.SweepOp.circle(x + 0.5, z + 0.5, R + 3, yr[0] - 2, yr[1] + 34, 7));
                    giant(plan, g, set, kind, x, z, yaw, s);
                    done.add(new int[]{x, z, 100 + kind.ordinal(), kind == Kind.VIADUCT ? 48 : R + 9});
                    n++;
                    break;
                }
            }
        }
        if (st != null) patches(plan, ctx, st, region, done, salt + 90_000);
        return done;
    }

    private static void sweep(BlockPlan plan, Ground g, double x, double z, int r) {
        int y = g.top((int) Math.floor(x), (int) Math.floor(z));
        plan.sweep(BlockPlan.SweepOp.circle(x, z, r, y - 6, y + 34, 7));
    }

    private static boolean clear(SiteContext ctx, Ground g, int x, int z, int r, List<int[]> done, double apart, int relief) {
        for (WorldLayout.Site s : ctx.layout.sites) if (Math.hypot(s.x() - x, s.z() - z) < s.radius() + r + 14) return false;
        for (WorldLayout.Waystone w : ctx.layout.waystones) if (Math.hypot(w.x() - x, w.z() - z) < r + 16) return false;
        if (Math.hypot(x, z) < 130 + r) return false;
        for (int[] h : Waysides.HIDDEN) if (Math.hypot(h[0] - x, h[1] - z) < r + 14) return false;
        for (int[] d : done) if (Math.hypot(d[0] - x, d[1] - z) < Math.max(apart, d[3] + r)) return false;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -r; dx <= r; dx += 4) {
            for (int dz = -r; dz <= r; dz += 4) {
                if (dx * dx + dz * dz > r * r) continue;
                Ground.Col c = g.col(x + dx, z + dz);
                if (c.wet() || c.roadClass() > 0 && c.roadD() < c.roadHalf() + 5 || c.river() && c.riverD() < c.riverHalf() + 5) return false;
                lo = Math.min(lo, c.top());
                hi = Math.max(hi, c.top());
            }
        }
        return hi - lo <= relief;
    }

    private static boolean line(SiteContext ctx, Ground g, int x, int z, double yaw) {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int q = -44; q <= 44; q += 4) {
            int px = (int) (x + Math.cos(yaw) * q), pz = (int) (z + Math.sin(yaw) * q);
            Ground.Col c = g.col(px, pz);
            if (c.wet() || c.roadClass() > 0 && c.roadD() < c.roadHalf() + 9) return false;
            for (WorldLayout.Site s : ctx.layout.sites) if (Math.hypot(s.x() - px, s.z() - pz) < s.radius() + 14) return false;
            for (int[] h : Waysides.HIDDEN) if (Math.hypot(h[0] - px, h[1] - pz) < 22) return false;
            lo = Math.min(lo, c.top());
            hi = Math.max(hi, c.top());
        }
        return hi - lo <= 14;
    }

    private static void giant(BlockPlan plan, Ground g, Set0 set, Kind kind, int x, int z, double yaw, long s) {
        switch (kind) {
            case TREE -> tree(plan, g, x, z, s, false);
            case DEAD_TREE -> tree(plan, g, x, z, s, true);
            case IRON_TREE -> IronTrees.grow(plan, x, low(g, x, z, 3), z,
                    new IronTrees.Spec(44 + Rand.u(s, 1) * 8, 3.4, 0.42, 9, 17, IronTrees.AUTUMN, 1.7, 0.12, 0.12, 0.4, s));
            case SPRUCE -> spruce(plan, g, x, z, s);
            case ARCH -> arch(plan, g, set, x, z, yaw, s);
            case TOR -> tor(plan, g, set, x, z, s);
            case SHARD -> shard(plan, g, x, z, yaw * 2, s);
            case VIADUCT -> viaduct(plan, g, set, x, z, yaw, s);
            case GEAR -> gear(plan, g, x, z, yaw, s);
            case SPIRES -> spires(plan, g, set, x, z, s);
            case RIBS -> ribs(plan, g, x, z, yaw * 2, s);
            case ORGAN -> organ(plan, g, set, x, z, s);
            case MUSHROOMS -> mushrooms(plan, g, set, x, z, s);
        }
    }

    /** No warm light reaches the deep: what glows there glows cold. */
    private static String glow(Set0 set) {
        return set.region().equals("hollow_deep") ? "SEA_LANTERN" : "SHROOMLIGHT";
    }

    private static int low(Ground g, int x, int z, int r) {
        return g.range(x, z, r, 1)[0];
    }

    private static double[] box(double x0, double y0, double z0, double x1, double y1, double z1, double pad) {
        return new double[]{Math.min(x0, x1) - pad, Math.min(y0, y1) - pad, Math.min(z0, z1) - pad,
                Math.max(x0, x1) + pad, Math.max(y0, y1) + pad, Math.max(z0, z1) + pad};
    }

    private static void tube(Sculpture s, String part, double[] pts, double[] rad, long salt, double rough, double blend) {
        double[] b = {1e9, 1e9, 1e9, -1e9, -1e9, -1e9};
        double pad = 1.5;
        for (double r : rad) pad = Math.max(pad, r + 1.5);
        for (int i = 0; i < pts.length; i++) {
            b[i % 3] = Math.min(b[i % 3], pts[i] - pad);
            b[3 + i % 3] = Math.max(b[3 + i % 3], pts[i] + pad);
        }
        Sdf t = Sdfs.tube(pts, rad);
        s.add(part, rough > 0 ? Sdfs.displace(t, salt, rough, 3.2) : t, b, blend);
    }

    // ------------------------------------------------------------------ living things

    /** An elder tree: a bole you cannot reach round, buttress roots, long level limbs and a broad broken crown. */
    private static void tree(BlockPlan plan, Ground g, int x, int z, long salt, boolean dead) {
        int y = low(g, x, z, 4);
        double bx = x + 0.5, bz = z + 0.5, h = dead ? 34 + Rand.u(salt, 1) * 8 : 27 + Rand.u(salt, 1) * 6, r0 = 3.4;
        Sculpture s = new Sculpture();
        double lean = Rand.u(salt, 2) * Math.PI * 2, tx = bx + Math.cos(lean) * 3.5, tz = bz + Math.sin(lean) * 3.5;
        tube(s, "bark", new double[]{bx, y - 1, bz, bx - Math.cos(lean), y + h * 0.35, bz - Math.sin(lean), tx, y + h * 0.75, tz,
                tx + Math.cos(lean + 1), y + h, tz + Math.sin(lean + 1)}, new double[]{r0 + 1, r0, r0 * 0.72, 1}, salt + 1, 0.55, 0);
        int roots = 7;
        for (int i = 0; i < roots; i++) {
            double a = i * Math.PI * 2 / roots + Rand.u(salt + 3, i) * 0.5, len = 7 + Rand.u(salt + 4, i) * 4;
            double ex = bx + Math.cos(a) * len, ez = bz + Math.sin(a) * len;
            double gy = g.top((int) Math.floor(ex), (int) Math.floor(ez));
            tube(s, "bark", new double[]{bx + Math.cos(a) * 1.8, y + 6, bz + Math.sin(a) * 1.8, bx + Math.cos(a) * len * 0.5,
                    (y + gy) / 2 + 2, bz + Math.sin(a) * len * 0.5, ex, gy - 0.4, ez}, new double[]{1.5, 1.4, 0.7}, salt, 0, 1.2);
        }
        List<double[]> tips = new ArrayList<>();
        int limbs = dead ? 8 : 9;
        for (int i = 0; i < limbs; i++) {
            double t = 0.42 + 0.5 * i / (limbs - 1), a = lean + i * 2.4 + Rand.u(salt + 5, i) * 0.6;
            double reach = (dead ? 13 : 15) * (1.12 - 0.55 * (t - 0.42) / 0.5) * (0.85 + 0.3 * Rand.u(salt + 6, i));
            double f = Math.max(0, (t - 0.35) / 0.4), ox = bx + (tx - bx) * Math.min(1, f), oz = bz + (tz - bz) * Math.min(1, f);
            double oy = y + h * t, mx = ox + Math.cos(a) * reach * 0.55, mz = oz + Math.sin(a) * reach * 0.55;
            double ex = ox + Math.cos(a + 0.2) * reach, ez = oz + Math.sin(a + 0.2) * reach, ey = oy + reach * (dead ? 0.55 : 0.36);
            tube(s, "limb", new double[]{ox, oy, oz, mx, oy + reach * 0.12, mz, ex, ey, ez}, new double[]{1.7, 1.15, 0.62}, salt, 0, 1);
            tips.add(new double[]{ex, ey, ez});
            for (int q = -1; q <= 1; q += 2) {
                double b = a + q * 0.75, l = reach * 0.5;
                double px = mx + Math.cos(b) * l, pz = mz + Math.sin(b) * l, py = oy + reach * 0.12 + l * (dead ? 0.7 : 0.45);
                tube(s, "limb", new double[]{mx, oy + reach * 0.12, mz, px, py, pz}, new double[]{0.9, 0.56}, salt, 0, 0.5);
                tips.add(new double[]{px, py, pz});
            }
        }
        Mat bark = full(dead ? "MANGROVE_WOOD" : "OAK_WOOD"), inner = full(dead ? "PALE_OAK_WOOD" : "DARK_OAK_WOOD");
        Skin skin = c -> {
            if (!dead && c.ny > 0.55 && c.y < y + h * 0.7 && Rand.patch(salt + 8, c.x, c.z, 3) > -0.1) return full("MOSS_BLOCK");
            if (dead && Rand.patch(salt + 9, c.x, c.y * 0.35, c.z, 3) > 0.5) return inner;
            if (dead && c.enclosure > 0.62 && Rand.patch(salt + 10, c.x, c.y, c.z, 2) > 0.35) return full("SHROOMLIGHT");
            return !dead && c.enclosure > 0.6 ? inner : bark;
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(2.2, Set.of(), y - 5));
        if (dead) {
            for (int i = 0; i < tips.size(); i++) {
                double[] p = tips.get(i);
                int px = (int) Math.floor(p[0]), py = (int) Math.floor(p[1]) - 1, pz = (int) Math.floor(p[2]);
                while (py > y + 8 && plan.get(px, py, pz) != null) py--;
                if (plan.get(px, py + 1, pz) == null) continue;
                int len = 2 + (int) (Rand.u(salt + 11, i) * 4);
                for (int k = 0; k < len; k++) plan.set(px, py - k, pz, BlockSpec.of("PALE_HANGING_MOSS", "tip=" + (k == len - 1)));
            }
            return;
        }
        for (int i = 0; i < tips.size(); i++) {
            double[] p = tips.get(i);
            double r = 4.1 + Rand.u(salt + 12, i) * 1.9;
            Trees.blob(plan, p[0], p[1] + 1, p[2], r, r * 0.62, Rand.u(salt + 13, i) < 0.22 ? "FLOWERING_AZALEA_LEAVES" : "OAK_LEAVES", salt + 20 + i, 0.3);
        }
        Trees.blob(plan, tx, y + h + 1, tz, 7, 4.4, "OAK_LEAVES", salt + 15, 0.3);
        for (int i = 0; i < tips.size(); i += 3) {   // lanterns pilgrims hung on the low limbs
            double[] p = tips.get(i);
            int px = (int) Math.floor(p[0]), py = (int) Math.floor(p[1]) + 1, pz = (int) Math.floor(p[2]);
            while (py > y + 7 && plan.get(px, py, pz) != null) py--;
            if (py <= y + 7) continue;
            plan.set(px, py, pz, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(px, py - 1, pz, BlockSpec.of("LANTERN", "hanging=true"));
        }
    }

    /** A spruce from before the quiet: tier on tier of drooping skirts under snow. */
    private static void spruce(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = low(g, x, z, 3), h = 42 + (int) (Rand.u(salt, 1) * 9);
        for (int k = -1; k < h - 2; k++) {
            double r = 2.9 * (1 - k / (double) h) + 0.4 + (k < 3 ? (3 - k) * 0.5 : 0);
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    if (Math.hypot(dx, dz) + 0.4 * Rand.patch(salt, x + dx, k * 0.2, z + dz, 1.5) <= r) plan.set(x + dx, y + k, z + dz, BlockSpec.of("SPRUCE_WOOD", "axis=y"));
                }
            }
        }
        double step = 5;
        for (int k = 8; k <= h; k++) {
            double up = (k - 8) / (double) (h - 8), in = (k - 8) % step / step;
            double r = (12.5 * (1 - up) + 1.2) * (1.08 - 0.52 * in);
            int e = (int) Math.ceil(r + 1.5);
            for (int dx = -e; dx <= e; dx++) {
                for (int dz = -e; dz <= e; dz++) {
                    double a = Math.atan2(dz, dx), d = Math.hypot(dx, dz);
                    double edge = r * (1 + 0.13 * Math.sin(a * 7 + (int) ((k - 8) / step) * 2.1)) + 1.1 * Rand.patch(salt + 3, x + dx, k, z + dz, 1.8);
                    if (d > edge || d < edge - 3.6 && in > 0.3 && k < h - 4) continue;
                    boolean snow = in > 0.55 && d > edge - 1.7 || k >= h - 1;
                    BlockSpec b = snow ? BlockSpec.of("SNOW_BLOCK") : BlockSpec.of("SPRUCE_LEAVES", "persistent=true");
                    plan.setIfAbsent(x + dx, y + k, z + dz, b);
                }
            }
        }
    }

    /** Great mushrooms, light under their caps. */
    private static void mushrooms(BlockPlan plan, Ground g, Set0 set, int x, int z, long salt) {
        boolean deep = set.region().equals("hollow_deep");
        Mat cap = full(deep ? "WARPED_WART_BLOCK" : "BROWN_MUSHROOM_BLOCK"), cap2 = full(deep ? "CYAN_TERRACOTTA" : "MUD_BRICKS");
        double[][] at = {{0, 0, 27, 9.5}, {11, 4, 18, 6.5}, {-9, 9, 13, 5}, {-5, -11, 20, 7}, {7, -10, 9, 3.6}, {13, -5, 6, 2.6}};
        Sculpture s = new Sculpture();
        double turn = Rand.u(salt, 1) * Math.PI * 2;
        int minY = Integer.MAX_VALUE;
        for (int i = 0; i < at.length; i++) {
            double px = x + 0.5 + at[i][0] * Math.cos(turn) - at[i][1] * Math.sin(turn), pz = z + 0.5 + at[i][0] * Math.sin(turn) + at[i][1] * Math.cos(turn);
            double h = at[i][2] * (0.9 + 0.2 * Rand.u(salt + 2, i)), r = at[i][3];
            int y = g.top((int) Math.floor(px), (int) Math.floor(pz));
            minY = Math.min(minY, y);
            double a = Rand.u(salt + 3, i) * Math.PI * 2, bend = h * 0.12, cx = px + Math.cos(a) * bend, cz = pz + Math.sin(a) * bend, cy = y + h;
            tube(s, "stem", new double[]{px, y - 1, pz, px - Math.cos(a) * bend * 0.4, y + h * 0.5, pz - Math.sin(a) * bend * 0.4, cx, cy, cz},
                    new double[]{r * 0.3 + 0.5, r * 0.19 + 0.3, r * 0.24 + 0.2}, salt, 0, 0);
            double th = r * 0.72;
            Sdf dome = (px2, py, pz2) -> {
                double q = Math.hypot(px2 - cx, pz2 - cz) / r;
                double top = Math.sqrt(q * q + Math.pow(Math.max(0, py - cy) / th, 2)) - 1;
                double under = cy - r * 0.16 + (1 - q * q) * r * 0.24 - py;   // the gills arch up toward the stem
                return Math.max(top * th, under);
            };
            s.add("cap", dome, box(cx - r, cy - r * 0.3, cz - r, cx + r, cy + th, cz + r, 1), 0);
        }
        Voxelizer.voxelize(s, c -> {
            if (c.part.equals("stem")) return full("MUSHROOM_STEM");
            if (c.ny < -0.3) return Rand.patch(salt + 5, c.x, c.z, 1.7) > 0.1 ? full(glow(set)) : full("MUSHROOM_STEM");
            double spot = Rand.patch(salt + 6, c.x, c.y, c.z, 2.6);
            return spot > 0.52 ? full(deep ? "SEA_LANTERN" : "MUSHROOM_STEM") : spot < -0.45 ? cap2 : cap;
        }, plan, new Voxelizer.Options(2, Set.of(), minY - 3, true));
    }

    // ------------------------------------------------------------------ stone

    private static Skin rock(Set0 set, long salt) {
        boolean bands = set.region().equals("glass_dunes") || set.region().equals("rustwood");
        return c -> {
            if (set.top() != null && c.ny > 0.62 && c.enclosure < 0.6 && Rand.patch(salt + 1, c.x, c.z, 4) > -0.35) return set.top();
            if (bands) {   // laid down in beds: the colour follows the height, wavering a little
                double b = Rand.patch(salt + 2, 0, c.y + 1.4 * Rand.patch(salt + 3, c.x, c.z, 9), 0, 2.3);
                if (b > 0.62) return full(set.region().equals("rustwood") ? "RED_TERRACOTTA" : "WHITE_TERRACOTTA");
                return set.rock()[(int) Math.max(0, Math.min(3, (b * 0.8 + 0.5 - c.enclosure * 0.25) * 4))];
            }
            return Skin.ramp(set.rock(), Skin.light(c, Rand.patch(salt, c.x, c.y * 0.14, c.z, 3.2)));
        };
    }

    /** A natural arch: two unequal feet and a span worn thin in the middle. */
    private static void arch(BlockPlan plan, Ground g, Set0 set, int x, int z, double yaw, long salt) {
        double half = 13 + Rand.u(salt, 1) * 3, rise = 22 + Rand.u(salt, 2) * 7, dx = Math.cos(yaw), dz = Math.sin(yaw);
        int ya = g.top((int) (x - dx * half), (int) (z - dz * half)), yb = g.top((int) (x + dx * half), (int) (z + dz * half));
        int n = 13;
        double[] p = new double[n * 3], r = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), a = Math.PI * t, side = 2.4 * Math.sin(t * 5 + salt % 7);
            double along = -Math.cos(a) * half * (1 + 0.1 * Math.sin(a));
            p[i * 3] = x + 0.5 + dx * along - dz * side;
            p[i * 3 + 1] = ya + (yb - ya) * t - 2 + Math.pow(Math.sin(a), 0.8) * rise;
            p[i * 3 + 2] = z + 0.5 + dz * along + dx * side;
            double q = Math.abs(t - 0.56) / 0.56;
            r[i] = 2.7 + 3.4 * q * q + (i == 0 ? 1.6 : 0);
        }
        Sculpture s = new Sculpture();
        tube(s, "rock", p, r, salt + 3, 1.5, 0);
        for (int i = 0; i < 6; i++) {   // what has come down from it
            double a = Rand.u(salt + 4, i) * Math.PI * 2, d = 5 + Rand.u(salt + 5, i) * 13, br = 1.3 + Rand.u(salt + 6, i) * 1.7;
            double px = x + Math.cos(a) * d, pz = z + Math.sin(a) * d;
            Rocks.add(s, "rock", px, g.top((int) Math.floor(px), (int) Math.floor(pz)) + br * 0.4, pz, br * 1.3, br, br * 1.1, salt + 10 + i, 0.8);
        }
        Voxelizer.voxelize(s, rock(set, salt + 7), plan, new Voxelizer.Options(2.2, Set.of(), Math.min(ya, yb) - 7, true));
    }

    /** Weathered towers standing together, waisted where the bed is soft, a cap rock on the tallest. */
    private static void tor(BlockPlan plan, Ground g, Set0 set, int x, int z, long salt) {
        double[][] t = {{0, 0, 33, 6.2}, {9, 5, 23, 4.6}, {-8, 7, 17, 4.2}, {3, -10, 13, 3.8}, {-11, -4, 8, 3.2}};
        double turn = Rand.u(salt, 1) * Math.PI * 2, scale = 0.9 + Rand.u(salt, 2) * 0.3;
        Sculpture s = new Sculpture();
        int minY = Integer.MAX_VALUE;
        for (int i = 0; i < t.length; i++) {
            double cx = x + 0.5 + t[i][0] * Math.cos(turn) - t[i][1] * Math.sin(turn), cz = z + 0.5 + t[i][0] * Math.sin(turn) + t[i][1] * Math.cos(turn);
            int y = g.top((int) Math.floor(cx), (int) Math.floor(cz));
            minY = Math.min(minY, y);
            double h = t[i][2] * scale, r = t[i][3], y0 = y - 4;
            long q = salt + 20 + i * 5L;
            Sdf col = (px, py, pz) -> {
                double k = Math.max(0, Math.min(1, (py - y) / h));
                double rr = r * (1.12 - 0.42 * k) * (1 + 0.17 * Rand.patch(q, 0, py, 0, 3.4)) + (k > 0.84 ? 1.5 : 0);
                double wob = 1.6 * Rand.patch(q + 1, px, py * 0.25, pz, 4.2);
                double off = 1.4 * Rand.patch(q + 2, 0, py, 0, 11);
                double d = Math.max(Math.abs(px - cx - off), Math.abs(pz - cz + off)) * 0.45 + Math.hypot(px - cx - off, pz - cz + off) * 0.62;
                return Math.max(Math.max(d - rr - wob, py - y - h - 0.9 * Rand.patch(q + 3, px, pz, 3)), y0 - py) * 0.8;
            };
            s.add("rock", col, box(cx - r, y0, cz - r, cx + r, y + h, cz + r, 4.5), 0.8);
        }
        Voxelizer.voxelize(s, rock(set, salt + 7), plan, new Voxelizer.Options(2.2, Set.of(), minY - 6, true));
    }

    /** Basalt that cooled in columns, stepped like the pipes of an organ, fire still in the joints. */
    private static void organ(BlockPlan plan, Ground g, Set0 set, int x, int z, long salt) {
        double peak = 26 + Rand.u(salt, 1) * 8, dir = Rand.u(salt, 2) * Math.PI * 2;
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                // offset rows of columns three blocks across
                int row = Math.floorDiv(dz + 60, 3), ci = Math.floorDiv(dx + 60 + (row % 2) * 2, 4);
                double cx = ci * 4 - 60 - (row % 2) * 2 + 2, cz = row * 3 - 60 + 1.5, d = Math.hypot(cx, cz);
                if (d > 16.5) continue;
                double lean = (cx * Math.cos(dir) + cz * Math.sin(dir)) / 16;
                double f = Math.max(0, 1 - d / 17.5);
                int h = (int) Math.round(peak * Math.pow(f, 1.15) * (1 + 0.5 * lean) + 5 * (Rand.u(salt + 3, ci, row) - 0.4));
                if (h < 1) continue;
                boolean joint = Math.floorMod(dx + 60 + (row % 2) * 2, 4) == 0;
                int y0 = g.top(x + dx, z + dz), base = g.top((int) (x + cx), (int) (z + cz));
                int tint = (int) (Rand.u(salt + 4, ci, row) * 3);
                int top = base + h - (joint ? 1 : 0);
                for (int y = Math.min(y0, base) - 1; y <= top; y++) {
                    String m = joint ? "BLACKSTONE" : tint == 0 ? "POLISHED_BASALT" : tint == 1 ? "BASALT" : "SMOOTH_BASALT";
                    if (joint && y > y0 && y < base + h * 0.45 && Rand.patch(salt + 5, x + dx, y * 0.4, z + dz, 2.2) > 0.42) m = glow(set);
                    if (y == top && !joint) m = "SMOOTH_BASALT";
                    plan.set(x + dx, y, z + dz, m.endsWith("BASALT") && !m.startsWith("SMOOTH") ? BlockSpec.of(m, "axis=y") : BlockSpec.of(m));
                }
            }
        }
    }

    /** Glass, ice or amethyst driven up through the ground, light held in the heart of it. */
    private static void spires(BlockPlan plan, Ground g, Set0 set, int x, int z, long salt) {
        Sculpture s = new Sculpture();
        int y = low(g, x, z, 5);
        int n = 13;
        double[] foot = new double[n];
        for (int i = 0; i < n; i++) {
            double a = i * 2.4 + Rand.u(salt + 1, i) * 0.5, d = i == 0 ? 0 : 2.5 + i * 0.75;
            double h = i == 0 ? 40 : (31 - i * 1.7) * (0.8 + 0.4 * Rand.u(salt + 2, i)), r = i == 0 ? 3.9 : 3.0 - i * 0.12;
            double lean = i == 0 ? 0.05 : 0.14 + i * 0.045;
            double px = x + 0.5 + Math.cos(a) * d, pz = z + 0.5 + Math.sin(a) * d;
            foot[i] = g.top((int) Math.floor(px), (int) Math.floor(pz));
            double[] p0 = {px, foot[i] - 4, pz}, p1 = {px + Math.cos(a) * Math.sin(lean) * h, foot[i] + Math.cos(lean) * h, pz + Math.sin(a) * Math.sin(lean) * h};
            s.add("s" + i, Forms.crystal(p0, p1, r, 0.66, a), box(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], r + 1), 0);
        }
        boolean ice = set.region().equals("hushed_tundra");
        for (int i = 0; i < 7; i++) {
            double a = i * 0.9 + Rand.u(salt + 3, i), d = 9 + Rand.u(salt + 4, i) * 4, r = 2.4 + Rand.u(salt + 5, i) * 1.6;
            double px = x + Math.cos(a) * d, pz = z + Math.sin(a) * d;
            Rocks.add(s, "rock", px, g.top((int) Math.floor(px), (int) Math.floor(pz)) + 0.6, pz, r * 1.4, r * 0.9, r * 1.2, salt + 30 + i, 0);
        }
        Skin rock = rock(set, salt + 7);
        Voxelizer.voxelize(s, c -> {
            if (c.part.equals("rock")) return rock.pick(c);
            int i = Integer.parseInt(c.part.substring(1));
            String[] hue = set.hues()[(int) (Rand.u(salt + 6, i) * set.hues().length)];
            if (!ice && c.depth > 1.7 && i < 6) return full("SEA_LANTERN");
            double t = (c.y - foot[i]) / (i == 0 ? 40.0 : 26.0) + 0.18 * Rand.patch(salt + 8, c.x, c.y, c.z, 3.5);
            if (ice && t < 0.12 && c.ny > 0) return full("SNOW_BLOCK");
            return full(hue[t < 0.34 ? 0 : t < 0.68 ? 1 : 2]);
        }, plan, new Voxelizer.Options(ice ? 2.2 : 99, Set.of(), y - 6));
    }

    // ------------------------------------------------------------------ what was left behind

    /** A shard of the First Bell as tall as a tower, driven in on its edge, the lip still curved. */
    private static void shard(BlockPlan plan, Ground g, int x, int z, double yaw, long salt) {
        int y = low(g, x, z, 6);
        double H = 34 + Rand.u(salt, 1) * 8, tilt = 0.26 + Rand.u(salt, 2) * 0.16, ct = Math.cos(tilt), st = Math.sin(tilt);
        double cy = Math.cos(yaw), sy = Math.sin(yaw), sink = 7;
        Sdf bell = (px, py, pz) -> {
            double dx = px - x - 0.5, dz = pz - z - 0.5, u = dx * cy + dz * sy, w = -dx * sy + dz * cy, v = py - y + sink;
            // lean back about the foot; the axis of the bell stands 13 behind the shell
            double u2 = u * ct + v * st, v2 = -u * st + v * ct;
            double k = v2 / H;
            double prof = 16.5 - 8 * Math.pow(Math.max(0, Math.min(1, k)), 0.7) + 2.6 * Math.pow(Math.max(0, 1 - k * 4), 2) - (k > 0.88 ? (k - 0.88) * 28 : 0);
            double ax = u2 + 13, rad = Math.hypot(ax, w), th = Math.atan2(w, ax);
            double thick = 1.25 + 1.3 * Math.max(0, 1 - k * 5);
            double shell = Math.abs(rad - prof) - thick;
            double jag = 0.26 * Rand.patch(salt + 3, v2, th > 0 ? 40 : 0, 0, 5.5);
            double edge = (Math.abs(th + 0.08 * Math.sin(v2 * 0.21)) - 1.3 + 0.5 * k * k - jag) * rad;
            double top = v2 - H * (0.98 - 0.2 * Math.abs(th - 0.35)) - 2.4 * Rand.patch(salt + 4, th * 5, 0, 0, 1);
            return Math.max(Math.max(shell, edge), Math.max(top, -v2)) * 0.85;
        };
        Sculpture s = new Sculpture();
        s.add("bell", bell, new double[]{x - 21, y - 6, z - 21, x + 22, y + H, z + 22}, 0);
        for (int i = 0; i < 5; i++) {   // the ground it threw up
            double a = yaw + Math.PI * (0.35 + i * 0.33), px = x + Math.cos(a) * 7.5, pz = z + Math.sin(a) * 7.5, r = 2 + Rand.u(salt + 5, i) * 1.6;
            Rocks.add(s, "clod", px, g.top((int) Math.floor(px), (int) Math.floor(pz)) + 0.3, pz, r * 1.5, r * 0.8, r * 1.3, salt + 10 + i, 0);
        }
        Mat[] bronze = {Mat.of("BROWN_TERRACOTTA"), full("WAXED_EXPOSED_COPPER"), full("WAXED_EXPOSED_COPPER"), full("WAXED_COPPER_BLOCK"), full("WAXED_COPPER_BLOCK")};
        Voxelizer.voxelize(s, c -> {
            if (c.part.equals("clod")) return c.ny > 0.5 ? full("COARSE_DIRT") : full("ROOTED_DIRT");
            double dx = c.x - x, dz = c.z - z, u = dx * cy + dz * sy, v2 = -u * st + (c.y - y + sink) * ct;
            // the raised courses of the casting: two cords of gold and a band of script between them
            double b = v2 / H;
            if (Math.abs(b - 0.30) < 0.014 || Math.abs(b - 0.46) < 0.014) return full("RAW_GOLD_BLOCK");
            if (b > 0.33 && b < 0.43) {
                return Math.floorMod((int) Math.floor(v2) + Math.floorMod((int) Math.floor(-dx * sy + dz * cy), 3), 3) == 0 ? full("WAXED_EXPOSED_CHISELED_COPPER") : Mat.of("WAXED_EXPOSED_CUT_COPPER");
            }
            double drip = Rand.patch(salt + 6, c.x, c.y * 0.12, c.z, 2.4), l = Skin.light(c, 0) * 0.55 + 0.24 + 0.3 * drip + 0.12 * b;
            return bronze[(int) Math.max(0, Math.min(4, l * 5 - 0.2))];
        }, plan, new Voxelizer.Options(99, Set.of(), y - 6));
    }

    /** A cog as wide as a house, sunk to the axle, another lying flat beside it. */
    private static void gear(BlockPlan plan, Ground g, int x, int z, double yaw, long salt) {
        int y = low(g, x, z, 6);
        Sculpture s = new Sculpture();
        double tilt = 0.2;
        double[] n = {Math.cos(yaw) * Math.cos(tilt), Math.sin(tilt), Math.sin(yaw) * Math.cos(tilt)};
        Gears.add(s, new double[]{x + 0.5, y + 9, z + 0.5}, n, 16, 18, 2.8, 4.6, 6, 4.2, Rand.u(salt, 1) * 20);
        double lx = x - Math.cos(yaw) * 11, lz = z - Math.sin(yaw) * 11;
        int ly = g.top((int) Math.floor(lx), (int) Math.floor(lz));
        Gears.add(s, new double[]{lx, ly + 1.2, lz}, new double[]{0.14, 0.99, 0}, 7, 12, 1.8, 2.6, 5, 2.3, 0);
        Mat[] iron = {full("BROWN_TERRACOTTA"), Mat.of("WAXED_EXPOSED_CUT_COPPER"), full("WAXED_EXPOSED_COPPER"), Mat.of("WAXED_CUT_COPPER"), full("WAXED_COPPER_BLOCK")};
        Voxelizer.voxelize(s, c -> {
            if (Gears.HUB.equals(c.part)) return Skin.light(c, 0) > 0.5 ? full("POLISHED_BLACKSTONE") : full("BLACKSTONE");
            return Skin.ramp(iron, Skin.light(c, 1.4 * Rand.patch(salt + 3, c.x, c.y * 0.4, c.z, 3.4)));
        }, plan, new Voxelizer.Options(99, Set.of(), y - 8, true));
    }

    /** What a beast larger than any now living left behind: spine, ribs, and a horned skull with its jaw in the ground. */
    private static void ribs(BlockPlan plan, Ground g, int x, int z, double yaw, long salt) {
        double dx = Math.cos(yaw), dz = Math.sin(yaw);
        int y = low(g, x, z, 8);
        Sculpture s = new Sculpture();
        int n = 9;
        double[] sp = new double[n * 3], sr = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i / (n - 1.0), a = -23 + 36 * t, w = 2 * Math.sin(t * 3.4);
            sp[i * 3] = x + dx * a - dz * w;
            sp[i * 3 + 1] = y + 18 * Math.sin(Math.PI * (0.02 + 0.8 * t)) - 1;
            sp[i * 3 + 2] = z + dz * a + dx * w;
            sr[i] = 0.8 + 0.9 * Math.sin(Math.PI * t);
        }
        tube(s, "bone", sp, sr, salt, 0, 0);
        for (int i = 2; i < n; i++) {
            double h = sp[i * 3 + 1] - y, w = 4.5 + 5 * Math.sin(Math.PI * (i - 1.2) / (n - 0.6));
            double px = sp[i * 3], pz = sp[i * 3 + 2];
            for (int q = -1; q <= 1; q += 2) {
                double keep = Rand.u(salt + 3, i, q) < 0.18 ? 0.5 : 1;   // some have snapped
                double ox = -dz * q, oz = dx * q;
                double[] p = {px, y + h, pz, px + ox * w * 0.75, y + h * 0.93, pz + oz * w * 0.75, px + ox * w * 1.12, y + h * 0.52, pz + oz * w * 1.12,
                        px + ox * w * 0.8 + dx, y - 1.5, pz + oz * w * 0.8 + dz};
                if (keep < 1) p = java.util.Arrays.copyOf(p, 9);
                double[] r = keep < 1 ? new double[]{0.95, 0.9, 0.6} : new double[]{0.95, 0.95, 0.85, 0.65};
                tube(s, "bone", p, r, salt, 0, 0.4);
            }
        }
        double hx = x + dx * 18.5, hz = z + dz * 18.5, hy = g.top((int) Math.floor(hx), (int) Math.floor(hz)) + 4;
        double len = Math.sqrt(1 + 0.22 * 0.22);
        double[] f = {dx / len, -0.22 / len, dz / len}, side = {-dz, 0, dx};
        s.add("skull", Forms.ellipsoid(new double[]{hx, hy, hz}, f, 5.2, side, 3.9, 3.6), box(hx, hy, hz, hx, hy, hz, 6.5), 0);
        double mx = hx + dx * 5, mz = hz + dz * 5;
        s.add("skull", Forms.ellipsoid(new double[]{mx, hy - 1.7, mz}, f, 4.6, side, 2.4, 2.0), box(mx, hy, mz, mx, hy, mz, 6), 1.4);
        for (int q = -1; q <= 1; q += 2) {
            double ex = hx + dx * 2.6 - dz * q * 2.9, ez = hz + dz * 2.6 + dx * q * 2.9;
            s.carve(Sdfs.sphere(ex, hy + 0.9, ez, 1.45), box(ex, hy, ez, ex, hy, ez, 2.5), 0);
            double b = -dz * q, c = dx * q;
            tube(s, "horn", new double[]{hx + b * 2.6 - dx, hy + 2.2, hz + c * 2.6 - dz, hx + b * 6.5 - dx * 2.5, hy + 4.5, hz + c * 6.5 - dz * 2.5,
                    hx + b * 8.4 + dx * 1.5, hy + 8.5, hz + c * 8.4 + dz * 1.5, hx + b * 7 + dx * 5.5, hy + 11, hz + c * 7 + dz * 5.5}, new double[]{1.7, 1.4, 1.0, 0.5}, salt, 0, 0);
        }
        Voxelizer.voxelize(s, c -> {
            if (c.part.equals("horn")) return Rand.patch(salt + 5, c.x, c.y, c.z, 3) > 0.3 ? full("TUFF") : full("SMOOTH_BASALT");
            double l = Skin.light(c, Rand.patch(salt + 4, c.x, c.y, c.z, 3));
            return l < 0.3 ? full("DRIPSTONE_BLOCK") : l < 0.48 ? full("END_STONE") : l < 0.8 ? full("BONE_BLOCK") : Mat.of("CALCITE");
        }, plan, new Voxelizer.Options(2.2, Set.of(), y - 4, true));
    }

    /** Five bays of an old viaduct, two of them down. */
    private static void viaduct(BlockPlan plan, Ground g, Set0 set, int x, int z, double yaw, long salt) {
        double dx = Math.cos(yaw), dz = Math.sin(yaw);
        int base = Integer.MIN_VALUE;
        for (int q = -40; q <= 40; q += 4) base = Math.max(base, g.top((int) (x + dx * q), (int) (z + dz * q)));
        int deck = base + 21, bay = 15, half = 4;
        int gap = 1 + (int) (Rand.u(salt, 1) * 3);           // the bay that fell
        int ext = 46;
        for (int ix = x - ext; ix <= x + ext; ix++) {
            for (int iz = z - ext; iz <= z + ext; iz++) {
                double u = (ix + 0.5 - x) * dx + (iz + 0.5 - z) * dz, w = -(ix + 0.5 - x) * dz + (iz + 0.5 - z) * dx;
                if (Math.abs(w) > half + 1 || Math.abs(u) > bay * 2.5 + 3) continue;
                double b = u / bay + 2.5, f = b - Math.floor(b);
                int i = (int) Math.floor(b);
                double toPier = Math.min(f, 1 - f) * bay;     // distance along to the nearest pier line
                int pier = (int) Math.round(b);
                int gy = g.top(ix, iz);
                boolean broke = i == gap || i < 0 || i > 4;
                double jag = 1.6 * Rand.patch(salt + 2, ix, iz, 2.4);
                double pw = 2.5;
                boolean inPier = toPier < pw;
                double span = bay / 2.0 - pw, off = Math.min(1, Math.max(0, bay / 2.0 - toPier) / span);
                double soffit = deck - 10 + Math.sqrt(1 - off * off) * span * 0.98;
                int top = deck;
                if (broke) {   // stubs reaching out over the gap
                    double reach = 1.5 + 2.2 * Rand.u(salt + 3, pier) + jag;
                    if (toPier > pw + reach) continue;
                    top = deck - (int) Math.max(0, (toPier - pw) * 1.1 + jag);
                    if (pier <= 0 || pier >= 5) top -= 5 + (int) (Rand.u(salt + 4, pier) * 7);
                }
                for (int y = gy - 1; y <= top + 1; y++) {
                    boolean solid;
                    if (y > deck - 2) solid = y <= deck ? Math.abs(w) <= half + 1 : Math.abs(w) > half - 0.1 && Rand.patch(salt + 5, ix, iz, 2.6) > -0.35;
                    else if (inPier) solid = Math.abs(w) <= half && !(Math.abs(w) < 1.4 && y > deck - 16 && y < deck - 10);
                    else solid = y >= soffit && Math.abs(w) <= half;
                    if (y == gy + 1 || y == gy + 2) solid |= toPier < pw + 1 && Math.abs(w) <= half + 1;
                    if (!solid) continue;
                    double wear = 0.5 + 0.5 * Rand.patch(salt + 6, ix, y * 0.7, iz, 3) - (y < gy + 5 ? 0.3 : 0) - (y >= deck ? 0.12 : 0);
                    if (!inPier && y - soffit < 1 && y >= soffit) wear = 0.99;     // the ring of the arch reads pale
                    plan.set(ix, y, iz, BlockSpec.of(set.brick()[(int) Math.max(0, Math.min(3, wear * 4))]));
                }
            }
        }
        // the fallen bay lies under its gap
        Sculpture s = new Sculpture();
        double gu = (gap + 0.5 - 2.5) * bay;
        for (int i = 0; i < 7; i++) {
            double u = gu + (Rand.u(salt + 8, i) - 0.5) * 9, w = (Rand.u(salt + 9, i) - 0.5) * 11, r = 1.2 + Rand.u(salt + 10, i) * 1.4;
            double px = x + u * dx - w * dz, pz = z + u * dz + w * dx;
            Rocks.add(s, "rock", px, g.top((int) Math.floor(px), (int) Math.floor(pz)) + 0.5, pz, r * 1.3, r * 0.8, r, salt + 20 + i, 0);
        }
        Voxelizer.voxelize(s, c -> Mat.of(set.brick()[Rand.patch(salt + 11, c.x, c.y, c.z, 2) > 0 ? 1 : 0]), plan, new Voxelizer.Options(2, Set.of(), base - 18, true));
    }

    // ------------------------------------------------------------------ woods and flower sweeps

    /** Tall bloom sweeps by region, each a run of colours that drift into one another. */
    private static String[][] blooms(String region) {
        return switch (region) {
            case "whispering_fields" -> new String[][]{{"POPPY", "POPPY", "RED_TULIP", "PINK_TULIP"}, {"CORNFLOWER", "CORNFLOWER", "ALLIUM", "AZURE_BLUET"},
                    {"ORANGE_TULIP", "DANDELION", "DANDELION", "OXEYE_DAISY"}, {"PINK_TULIP", "ALLIUM", "ALLIUM", "WHITE_TULIP"}};
            case "rustwood" -> new String[][]{{"FERN", "ORANGE_TULIP", "ORANGE_TULIP", "BROWN_MUSHROOM"}};
            case "glass_dunes" -> new String[][]{{"SHORT_DRY_GRASS", "TALL_DRY_GRASS", "TALL_DRY_GRASS", "DEAD_BUSH"}};
            case "hushed_tundra" -> new String[][]{{"FERN", "WHITE_TULIP", "FERN", "AZURE_BLUET"}};
            default -> new String[][]{{"FERN", "RED_MUSHROOM", "FERN", "BROWN_MUSHROOM"}};
        };
    }

    private static void patches(BlockPlan plan, SiteContext ctx, Waysides.Style st, String region, List<int[]> done, long salt) {
        TerrainModel m = ctx.model;
        Ground g = ctx.ground;
        TerrainModel.Column col = new TerrainModel.Column();
        boolean fields = region.equals("whispering_fields");
        String[][] blooms = blooms(region);
        int n = 0, cell = 128;
        for (int gx = -1720; gx <= 1980; gx += cell) {
            for (int gz = -2480; gz <= 400; gz += cell) {
                for (int k = 0; k < 6; k++) {
                    int x = gx + (int) (Rand.u(salt + k, gx, gz) * cell), z = gz + (int) (Rand.u(salt + 20 + k, gx, gz) * cell);
                    m.sample(x, z, col);
                    if (!region.equals(m.regionId(col.region)) || col.sea || col.border < 20) continue;
                    if (g.col(x, z).rock() > 0.4 || !clear(ctx, g, x, z, PATCH, done, 60, 12)) continue;
                    long s = salt + 100 + n * 71L;
                    boolean flowers = fields && n % 2 == 0;
                    if (!flowers) wood(plan, g, st, x, z, s);
                    bloom(plan, g, blooms[(n / 2) % blooms.length], x, z, flowers ? 0.62 : 0.3, s + 7);
                    done.add(new int[]{x, z, flowers ? 201 : 200, PATCH + 4});
                    n++;
                    break;
                }
            }
        }
    }

    private static void wood(BlockPlan plan, Ground g, Waysides.Style st, int x, int z, long salt) {
        plan.sweep(BlockPlan.SweepOp.circle(x + 0.5, z + 0.5, PATCH - 2, g.top(x, z) - 10, g.top(x, z) + 30, 6));
        int n = 26;
        for (int i = 0; i < n; i++) {
            // sunflower spacing: close, never touching, a ragged rim
            double r = (PATCH - 3) * Math.sqrt((i + 0.6) / n) * (0.92 + 0.12 * Rand.u(salt, i)), a = i * 2.39996 + salt % 6;
            int tx = (int) Math.floor(x + Math.cos(a) * r), tz = (int) Math.floor(z + Math.sin(a) * r);
            Ground.Col c = g.col(tx, tz);
            if (c.wet() || c.rock() > 0.5) continue;
            st.tree().grow(plan, tx, c.top(), tz, i, salt + 10 + i);
        }
    }

    private static void bloom(BlockPlan plan, Ground g, String[] run, int x, int z, double dense, long salt) {
        for (int dx = -PATCH; dx <= PATCH; dx++) {
            for (int dz = -PATCH; dz <= PATCH; dz++) {
                int px = x + dx, pz = z + dz;
                double d = Math.hypot(dx, dz) / PATCH + 0.25 * Rand.patch(salt + 1, px, pz, 7);
                if (d > 1 || Rand.u(salt, px, pz) > dense * Math.min(1, (1 - d) * 3)) continue;
                Ground.Col c = g.col(px, pz);
                if (c.wet() || c.onRoad() || c.rock() > 0.4) continue;
                if (plan.get(px, c.top(), pz) != null || plan.get(px, c.top() + 1, pz) != null) continue;
                double b = Rand.patch(salt + 2, px, pz, 9) * 0.62 + 0.5;
                plan.set(px, c.top() + 1, pz, BlockSpec.of(run[(int) Math.max(0, Math.min(run.length - 1, b * run.length))]));
            }
        }
    }
}
