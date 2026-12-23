package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Small scenes along the open road (docs/WORLD.md §2.6): groves, waymark shrines, camps, ruined cottages, boulders,
 * broken carts and field walls, one every ~30 blocks on alternating sides, and larger finds ({@link Wilds}) across
 * the land the roads do not reach, so the country between two landmarks is not bare. Each region has its own materials and trees. Scenes keep off every layout site, waystone, road, slope and water
 * and hold nothing that ticks. One planner per region adds them to its own plan.
 */
public final class Waysides {
    private Waysides() {
    }

    /** Grows one tree on ground top (x, y, z). */
    public interface Tree {
        void grow(BlockPlan plan, int x, int y, int z, int i, long salt);
    }

    /**
     * {@code wood} the joinery family, {@code wall} masonry by weathering (dark → light), {@code floor} trodden ground,
     * {@code plants} short plants for drifts, {@code tent} canvas, {@code rock} boulder palette.
     */
    public record Style(String region, String wood, String[] wall, String[] floor, String[] plants, Mat tent,
                        Rocks.Palette rock, Tree tree) {
    }

    public static final Style FIELDS = new Style("whispering_fields", "SPRUCE",
            new String[]{"MOSSY_COBBLESTONE", "COBBLESTONE", "MOSSY_STONE_BRICKS", "STONE_BRICKS"}, new String[]{"COARSE_DIRT", "DIRT_PATH", "GRAVEL"},
            new String[]{"SHORT_GRASS", "POPPY", "OXEYE_DAISY", "CORNFLOWER", "FERN", "SHORT_GRASS", "ALLIUM"}, Camp.CANVAS_WHITE, Rocks.TIDAL,
            (p, x, y, z, i, s) -> {
                if (i % 4 == 3) {
                    for (int k = 1; k <= 4; k++) p.set(x, y + k, z, BlockSpec.of("CHERRY_LOG", "axis=y"));
                    Trees.blob(p, x + 0.5, y + 5.6, z + 0.5, 3.0, 2.1, "CHERRY_LEAVES", s, 0.25);
                } else if (i % 2 == 0) Trees.oak(p, x, y, z, 5 + (int) (Rand.u(s, 1) * 4), s);
                else Trees.slimBirch(p, x, y, z, 6 + (int) (Rand.u(s, 1) * 3), s);
            });

    public static final Style RUST = new Style("rustwood", "DARK_OAK",
            new String[]{"MOSSY_COBBLESTONE", "GRANITE", "POLISHED_GRANITE", "MUD_BRICKS"}, new String[]{"COARSE_DIRT", "PODZOL", "ROOTED_DIRT"},
            new String[]{"FERN", "SHORT_GRASS", "BROWN_MUSHROOM", "FERN", "RED_MUSHROOM", "DEAD_BUSH"}, Camp.CANVAS_OILED, Rocks.TIDAL,
            (p, x, y, z, i, s) -> {
                for (int k = 1; k <= 5; k++) p.set(x, y + k, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
                String leaf = IronTrees.AUTUMN[Math.floorMod(i, 3)];
                Trees.blob(p, x + 0.5, y + 6.4, z + 0.5, 3.1, 2.5, leaf, s, 0.25);
                Trees.blob(p, x + 0.5, y + 8.4, z + 0.5, 1.9, 1.6, leaf, s + 1, 0.2);
            });

    public static final Style DUNES = new Style("glass_dunes", "JUNGLE",
            new String[]{"SANDSTONE", "SMOOTH_SANDSTONE", "CUT_SANDSTONE", "SMOOTH_SANDSTONE"}, new String[]{"PACKED_MUD", "SANDSTONE", "COARSE_DIRT"},
            new String[]{"SHORT_DRY_GRASS", "TALL_DRY_GRASS", "DEAD_BUSH", "SHORT_DRY_GRASS"}, Camp.CANVAS_OILED, null,
            (p, x, y, z, i, s) -> {
                p.set(x, y, z, BlockSpec.of("COARSE_DIRT"));
                Palms.palm(p, x, y, z, 6 + (int) (Rand.u(s, 1) * 5), Rand.u(s, 2) * 360, 0.8 + Rand.u(s, 3) * 1.8, s);
            });

    public static final Style TUNDRA = new Style("hushed_tundra", "SPRUCE",
            new String[]{"COBBLED_DEEPSLATE", "TUFF", "TUFF_BRICKS", "POLISHED_TUFF"}, new String[]{"GRAVEL", "COARSE_DIRT", "SNOW_BLOCK"},
            new String[]{"DEAD_BUSH", "FERN", "FERN"}, Camp.CANVAS_GREY, Frost.ROCK,
            (p, x, y, z, i, s) -> Trees.spruce(p, x, y, z, 7 + (int) (Rand.u(s, 1) * 6), s));

    public static final Style MIRE = new Style("ashen_mire", "MANGROVE",
            new String[]{"COBBLED_DEEPSLATE", "TUFF", "DEEPSLATE_BRICKS", "CRACKED_DEEPSLATE_BRICKS"}, new String[]{"MUD", "PACKED_MUD", "COARSE_DIRT"},
            new String[]{"FERN", "BROWN_MUSHROOM", "DEAD_BUSH", "SHORT_GRASS"}, Camp.CANVAS_OILED, Rocks.TIDAL,
            (p, x, y, z, i, s) -> Snags.snag(p, x, y, z, 6 + (int) (Rand.u(s, 1) * 5), i % 3 == 0, s));

    private static final int R = 6;

    /** Adds the scenes of one region; returns their centres {x, z, kind} (giants also carry their radius). */
    public static List<int[]> build(BlockPlan plan, SiteContext ctx, Style st, long salt) {
        TerrainModel m = ctx.model;
        Ground g = ctx.ground;
        TerrainModel.Column col = new TerrainModel.Column();
        // the great shapes take the land first; everything smaller keeps out from under them
        List<int[]> done = Giants.build(plan, ctx, st.region(), st, salt + 900_000);
        int kind = (int) (Rand.u(salt, 1) * 7);
        for (int i = 0; i < m.roadCount(); i++) {
            double len = m.roadLength(i);
            int side = 1;
            for (double s = 20 + Rand.u(salt + 2, i) * 16; s < len - 12; s += 26 + Rand.u(salt + 3, i, (int) s) * 12) {
                side = -side;
                double[] p = m.roadPoint(i, s), q = m.roadPoint(i, Math.min(len, s + 2));
                double tx = q[0] - p[0], tz = q[1] - p[1], tl = Math.hypot(tx, tz);
                if (tl < 1e-6) continue;
                int[] at = null;
                // the far verge first, then the other side, then a little further out
                for (int k = 0; k < 6 && at == null; k++) {
                    double off = (11 + Rand.u(salt + 4, i, (int) s) * 5 + (k / 2) * 5) * (k % 2 == 0 ? side : -side);
                    int x = (int) Math.floor(p[0] - tz / tl * off), z = (int) Math.floor(p[1] + tx / tl * off);
                    m.sample(x, z, col);
                    if (!st.region().equals(m.regionId(col.region))) continue;
                    if (fits(ctx, g, x, z, done)) at = new int[]{x, z};
                }
                if (at == null) continue;
                int k = kind++ % 7;
                Dir road = Dir.of(p[0] - at[0], p[1] - at[1]);
                scene(plan, g, st, at[0], at[1], k, road, salt + 100 + done.size() * 53L);
                done.add(new int[]{at[0], at[1], k});
            }
        }
        wilds(plan, ctx, st, done, salt + 500_000);
        return done;
    }

    /** Hidden places outside every site: found by reading the land, so nothing may be drawn on them. */
    static final int[][] HIDDEN = {{280, -420}, {-200, -200}, {-560, -700}, {-980, -1180}, {820, -520}, {1350, -800}, {-620, -1900},
            {980, -1900}, {-1200, -180}, {-1500, -650}, {-180, -1080}, {250, -1080}, {990, -1810}, {360, -1370}};
    /** Cell of the jittered grid the open country is filled on. */
    private static final int WILD = 62;

    /** The country between the roads: one find per grid cell that has level ground for it. */
    private static void wilds(BlockPlan plan, SiteContext ctx, Style st, List<int[]> done, long salt) {
        TerrainModel m = ctx.model;
        Ground g = ctx.ground;
        TerrainModel.Column col = new TerrainModel.Column();
        int kind = 0;
        for (int gx = -2170; gx <= 2170; gx += WILD) {
            for (int gz = -2170; gz <= 2170; gz += WILD) {
                for (int k = 0; k < 4; k++) {
                    int x = gx + (int) (Rand.u(salt + k, gx, gz) * 44), z = gz + (int) (Rand.u(salt + 10 + k, gx, gz) * 44);
                    m.sample(x, z, col);
                    if (!st.region().equals(m.regionId(col.region)) || col.sea || col.border < 12) continue;
                    if (g.col(x, z).rock() > 0.5 || !fits(ctx, g, x, z, done)) continue;
                    long s = salt + 100 + done.size() * 53L;
                    int y = g.top(x, z);
                    // two groves for every four finds, so the finds stay finds
                    int pick = kind++ % (Wilds.KINDS + 3);
                    plan.sweep(BlockPlan.SweepOp.circle(x + 0.5, z + 0.5, R + 2.5, y - 4, y + 26, 6));
                    if (pick >= Wilds.KINDS) {
                        grove(plan, g, st, x, z, s);
                        if (st.rock() != null) boulders(plan, g, st, x, z, Dir.values()[pick % 4], s + 7);
                    } else Wilds.scene(plan, g, st, x, z, pick, s);
                    drift(plan, g, st, x, z, s + 9);
                    done.add(new int[]{x, z, 10 + pick});
                    break;
                }
            }
        }
    }

    private static boolean fits(SiteContext ctx, Ground g, int x, int z, List<int[]> done) {
        for (WorldLayout.Site s : ctx.layout.sites) if (Math.hypot(s.x() - x, s.z() - z) < s.radius() + 22) return false;
        for (WorldLayout.Waystone w : ctx.layout.waystones) if (Math.hypot(w.x() - x, w.z() - z) < 24) return false;
        if (Math.hypot(x, z) < 124) return false;
        for (int[] h : HIDDEN) if (Math.hypot(h[0] - x, h[1] - z) < 22) return false;
        for (int[] d : done) if (Math.hypot(d[0] - x, d[1] - z) < (d.length > 3 ? d[3] + 8 : 24)) return false;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -R; dx <= R; dx += 2) {
            for (int dz = -R; dz <= R; dz += 2) {
                Ground.Col c = g.col(x + dx, z + dz);
                if (c.wet() || c.roadClass() > 0 && c.roadD() < c.roadHalf() + 1.5 || c.river() && c.riverD() < c.riverHalf() + 3) return false;
                lo = Math.min(lo, c.top());
                hi = Math.max(hi, c.top());
            }
        }
        return hi - lo <= 4;
    }

    private static void scene(BlockPlan plan, Ground g, Style st, int x, int z, int kind, Dir road, long salt) {
        int y = g.top(x, z);
        plan.sweep(BlockPlan.SweepOp.circle(x + 0.5, z + 0.5, R + 1.5, y - 4, y + 26, 6));
        switch (kind) {
            case 0, 4 -> grove(plan, g, st, x, z, salt);
            case 1 -> shrine(plan, g, st, x, z, road, salt);
            case 2 -> camp(plan, g, st, x, z, road, salt);
            case 3 -> ruin(plan, g, st, x, z, road, salt);
            case 5 -> cart(plan, g, st, x, z, road, salt);
            default -> wall(plan, g, st, x, z, road, salt);
        }
        if (st.rock() != null && kind != 3) boulders(plan, g, st, x, z, road, salt + 7);
        drift(plan, g, st, x, z, salt + 9);
    }

    /** Worn ground in a ragged disc. */
    private static void floor(BlockPlan plan, Ground g, Style st, int x, int z, double r, long salt) {
        for (int dx = -(int) r - 1; dx <= r + 1; dx++) {
            for (int dz = -(int) r - 1; dz <= r + 1; dz++) {
                if (Math.hypot(dx, dz) + 1.2 * Rand.patch(salt, x + dx, z + dz, 2) > r) continue;
                double p = Rand.patch(salt + 1, x + dx, z + dz, 2.2) * 0.5 + 0.5;
                plan.set(x + dx, g.top(x + dx, z + dz), z + dz, BlockSpec.of(st.floor()[(int) Math.min(st.floor().length - 1, p * st.floor().length)]));
            }
        }
    }

    private static void grove(BlockPlan plan, Ground g, Style st, int x, int z, long salt) {
        int n = 4 + (int) (Rand.u(salt, 1) * 3);
        double a0 = Rand.u(salt, 2) * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = a0 + i * 2.4, r = i == 0 ? 0.5 : 3.2 + Rand.u(salt + 3, i) * 2.4;
            int tx = (int) Math.floor(x + Math.cos(a) * r), tz = (int) Math.floor(z + Math.sin(a) * r);
            st.tree().grow(plan, tx, g.top(tx, tz), tz, i + (int) (Rand.u(salt, 4) * 4), salt + 10 + i);
        }
    }

    /** A waymark: a stepped plinth, a pillar with a small bell of the road, lanterns, and a bench facing the road. */
    private static void shrine(BlockPlan plan, Ground g, Style st, int x, int z, Dir road, long salt) {
        floor(plan, g, st, x, z, 3.6, salt);
        int y = top(g, x, z, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int k = g.top(x + dx, z + dz); k <= y; k++) plan.set(x + dx, k, z + dz, BlockSpec.of(st.wall()[0]));
                if (dx != 0 || dz != 0) plan.set(x + dx, y + 1, z + dz, BlockSpec.of("STONE_BRICK_SLAB", "type=bottom"));
            }
        }
        for (int k = 1; k <= 4; k++) plan.set(x, y + k, z, BlockSpec.of(st.wall()[k == 4 ? 3 : Math.min(3, k)]));
        plan.set(x, y + 5, z, BlockSpec.of(st.wood() + "_PLANKS"));
        Dir s = road.cw(1);
        for (int k : new int[]{-1, 1}) {
            plan.set(x + s.dx * k, y + 5, z + s.dz * k, BlockSpec.of(st.wood() + "_SLAB", "type=bottom"));
            plan.set(x + s.dx * k, y + 4, z + s.dz * k, BlockSpec.of(st.wood() + "_FENCE"));
            plan.set(x + s.dx * k, y + 3, z + s.dz * k, BlockSpec.of("LANTERN", "hanging=true"));
        }
        plan.set(x + road.dx, y + 5, z + road.dz, BlockSpec.of(st.wood() + "_SLAB", "type=bottom"));
        plan.set(x, y + 6, z, BlockSpec.of(st.wood() + "_SLAB", "type=bottom"));
        int bx = x + road.dx * 3 + s.dx * 3, bz = z + road.dz * 3 + s.dz * 3;
        Props.bench(plan, bx, g.top(bx, bz) + 1, bz, road.opposite(), s, 1, st.wood());
        int tx = x - road.dx * 4, tz = z - road.dz * 4;
        st.tree().grow(plan, tx, g.top(tx, tz), tz, 0, salt + 3);
    }

    private static int top(Ground g, int x, int z, int r) {
        int t = Integer.MIN_VALUE;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) t = Math.max(t, g.top(x + dx, z + dz));
        return t;
    }

    /** A travellers' halt: a ridge tent, a cold ring of stones with a lantern in it, a log seat and gear. */
    private static void camp(BlockPlan plan, Ground g, Style st, int x, int z, Dir road, long salt) {
        floor(plan, g, st, x, z, 5.2, salt);
        int tx = x - road.dx * 2, tz = z - road.dz * 2;
        Camp.ridgeTent(plan, tx, g.top(tx, tz), tz, road.cw(1), 5, 2, st.tent(), st.wood(), salt + 1);
        int fx = x + road.dx * 3, fz = z + road.dz * 3;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int t = g.top(fx + dx, fz + dz);
                if (dx == 0 && dz == 0) {
                    plan.set(fx, t, fz, BlockSpec.of("COAL_BLOCK"));
                    plan.set(fx, t + 1, fz, BlockSpec.of("LANTERN", "hanging=false"));
                } else plan.set(fx + dx, t, fz + dz, BlockSpec.of(st.wall()[Math.floorMod(dx + dz, 2)]));
            }
        }
        Dir s = road.cw(1);
        int bx = fx + s.dx * 3, bz = fz + s.dz * 3;
        for (int k = -1; k <= 1; k++) {
            int lx = bx + road.dx * k, lz = bz + road.dz * k;
            plan.set(lx, g.top(lx, lz) + 1, lz, BlockSpec.of("STRIPPED_" + st.wood() + "_LOG", "axis=" + (road.dx != 0 ? "x" : "z")));
        }
        int px = fx - s.dx * 4, pz = fz - s.dz * 4;
        Props.stack(plan, px, g.top(px, pz) + 1, pz, road, salt + 2);
    }

    /** The corner of a cottage the years have taken: broken walls, a window, a fallen beam, a tree in the hearth room. */
    private static void ruin(BlockPlan plan, Ground g, Style st, int x, int z, Dir road, long salt) {
        int y = top(g, x, z, 2);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int cx = x + dx, cz = z + dz, t = g.top(cx, cz);
                boolean rim = Math.abs(dx) == 4 || Math.abs(dz) == 3;
                if (!rim) {
                    if (Rand.patch(salt, cx, cz, 2) > -0.1) plan.set(cx, t, cz, BlockSpec.of(Rand.u(salt, cx, cz) < 0.5 ? st.wall()[1] : st.floor()[0]));
                    continue;
                }
                boolean door = (road.dx != 0 ? dz == 0 && dx * road.dx > 0 : dx == 0 && dz * road.dz > 0);
                // highest at the corner away from the road, crumbling round to nothing
                double far = Math.hypot(dx + road.dx * 4 + road.cw(1).dx * 3, dz + road.dz * 3 + road.cw(1).dz * 3);
                int h = (int) Math.round(5.4 - far * 0.52 + 1.3 * Rand.patch(salt + 1, cx, cz, 1.8));
                if (door) h = 0;
                for (int k = Math.min(t, y); k <= y + h; k++) {
                    if (k <= t && k < y) continue;
                    boolean win = k == y + 2 && h >= 4 && (Math.abs(dx) == 2 && Math.abs(dz) == 3 || dz == 1 && Math.abs(dx) == 4);
                    double p = Rand.patch(salt + 2, cx, k, cz, 2.4) * 0.5 + 0.5;
                    if (!win) plan.set(cx, k, cz, BlockSpec.of(st.wall()[(int) Math.min(3, p * 4)]));
                }
            }
        }
        Dir s = road.cw(1);
        for (int k = -2; k <= 2; k++) {           // the ridge beam, fallen across the floor
            int bx = x + s.dx * k + road.dx, bz = z + s.dz * k + road.dz;
            plan.set(bx, Math.max(y, g.top(bx, bz)) + 1, bz, BlockSpec.of("STRIPPED_" + st.wood() + "_LOG", "axis=" + (s.dx != 0 ? "x" : "z")));
        }
        int ax = x - road.dx * 2 - s.dx, az = z - road.dz * 2 - s.dz;
        plan.set(ax, Math.max(y, g.top(ax, az)) + 1, az, BlockSpec.of("DECORATED_POT", "facing=" + road.id()));
        int tx = x + s.dx - road.dx, tz = z + s.dz - road.dz;
        st.tree().grow(plan, tx, g.top(tx, tz), tz, 1, salt + 5);
    }

    /** A cart that got no further, its load still beside it. */
    private static void cart(BlockPlan plan, Ground g, Style st, int x, int z, Dir road, long salt) {
        floor(plan, g, st, x, z, 3.8, salt);
        Props.cart(plan, x, top(g, x, z, 1) + 1, z, road.cw(1), Rand.u(salt, 1) < 0.5);
        int px = x + road.dx * 3, pz = z + road.dz * 3;
        Props.barrel(plan, px, g.top(px, pz) + 1, pz, false, road);
        int hx = x - road.dx * 4, hz = z - road.dz * 4;
        Props.hayPile(plan, hx, g.top(hx, hz) + 1, hz, 2, salt + 2);
        Dir s = road.cw(1);
        int tx = x + s.dx * 5, tz = z + s.dz * 5;
        st.tree().grow(plan, tx, g.top(tx, tz), tz, 0, salt + 4);
        tx = x - s.dx * 5 - road.dx * 2;
        tz = z - s.dz * 5 - road.dz * 2;
        st.tree().grow(plan, tx, g.top(tx, tz), tz, 1, salt + 5);
    }

    /** A drystone wall along the road with a stile gap, a lantern post at the gap and trees behind it. */
    private static void wall(BlockPlan plan, Ground g, Style st, int x, int z, Dir road, long salt) {
        Dir s = road.cw(1);
        for (int k = -7; k <= 7; k++) {
            int wx = x + s.dx * k + road.dx * 3, wz = z + s.dz * k + road.dz * 3, t = g.top(wx, wz);
            if (k == 0 || k == 1) {
                plan.set(wx, t, wz, BlockSpec.of(st.floor()[0]));
                continue;
            }
            int h = Math.abs(k) == 7 ? 1 : 1 + (Rand.patch(salt, wx, wz, 2.5) > -0.2 ? 1 : 0);
            for (int q = 0; q < h; q++) {
                double p = Rand.patch(salt + 1, wx, t + q, wz, 2) * 0.5 + 0.5;
                plan.set(wx, t + 1 + q, wz, BlockSpec.of(st.wall()[(int) Math.min(3, p * 4)]));
            }
        }
        int lx = x - s.dx + road.dx * 3, lz = z - s.dz + road.dz * 3;
        int t = g.top(lx, lz);
        for (int k = 1; k <= 3; k++) plan.set(lx, t + k, lz, BlockSpec.of(k == 1 ? st.wall()[0] : st.wood() + "_FENCE"));
        plan.set(lx, t + 4, lz, BlockSpec.of("LANTERN", "hanging=false"));
        for (int i = 0; i < 3; i++) {
            int tx = x + s.dx * (i * 5 - 5) - road.dx * (1 + i % 2 * 3), tz = z + s.dz * (i * 5 - 5) - road.dz * (1 + i % 2 * 3);
            st.tree().grow(plan, tx, g.top(tx, tz), tz, i, salt + 3 + i);
        }
    }

    private static void boulders(BlockPlan plan, Ground g, Style st, int x, int z, Dir road, long salt) {
        Sculpture s = new Sculpture();
        Dir side = road.cw(1);
        int bx = x + side.dx * 6 - road.dx * 5, bz = z + side.dz * 6 - road.dz * 5;
        if (g.wet(bx, bz)) return;
        double r = 1.4 + Rand.u(salt, 1) * 1.2;
        Rocks.add(s, Rocks.ROCK, bx + 0.5, g.top(bx, bz) + 0.8, bz + 0.5, r * 1.2, r * 0.9, r, salt, 0.7);
        Rocks.add(s, Rocks.ROCK, bx + 2.4, g.top(bx + 2, bz + 1) + 0.6, bz + 1.6, r * 0.6, r * 0.5, r * 0.7, salt + 1, 0.7);
        Voxelizer.voxelize(s, Rocks.skin(st.rock(), Integer.MIN_VALUE / 2, salt + 2, null, Rocks.ROCK), plan,
                new Voxelizer.Options(2.0, Set.of(), g.top(bx, bz) - 1, true));
    }

    /** Plants thickening toward the scene, only on bare natural ground. */
    private static void drift(BlockPlan plan, Ground g, Style st, int x, int z, long salt) {
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                int px = x + dx, pz = z + dz;
                double d = Math.hypot(dx, dz);
                Ground.Col c = g.col(px, pz);
                if (d > 9 || c.wet() || c.onRoad() || c.rock() > 0.4) continue;
                if (Rand.u(salt, px, pz) > (0.42 - d * 0.035) * (0.6 + 0.7 * Rand.patch(salt + 1, px, pz, 3))) continue;
                if (plan.get(px, c.top(), pz) != null || plan.get(px, c.top() + 1, pz) != null) continue;
                String m = st.plants()[(int) ((Rand.patch(salt + 2, px, pz, 2.5) * 0.5 + 0.5) * 0.999 * st.plants().length)];
                plan.set(px, c.top() + 1, pz, BlockSpec.of(m));
            }
        }
    }
}
